'use strict';

const $ = (id) => document.getElementById(id);
const state = {
  data: { sensors: null, spots: null, alerts: null, config: null },
  online: { gateway: null, sensors: null, spots: null, alerts: null, config: null },
  journal: [],
  lastSent: null,
  busy: false,
  selectedSensor: '',
  simulation: loadSimulation(),
  lastSync: null
};
const labelStatus = { FREE: 'Libre', OCCUPIED: 'Occupée', UNKNOWN: 'Inconnue',
  OPEN: 'Ouverte', ACKNOWLEDGED: 'Prise en compte', CLOSED: 'Fermée' };
const serviceDescriptions = [
  ['gateway','API Gateway','/actuator/health'],
  ['sensors','Ingestion Service','/api/sensors'],
  ['spots','Spot Status Service','/api/spots'],
  ['alerts','Alert Service','/api/alerts']
];

function loadSimulation() {
  try {
    const stored = JSON.parse(localStorage.getItem('citypark.simulation.v1') || '{}');
    return stored && typeof stored === 'object' && !Array.isArray(stored) ? stored : {};
  } catch (_) { return {}; }
}
function saveSimulation() {
  try { localStorage.setItem('citypark.simulation.v1', JSON.stringify(state.simulation)); }
  catch (_) { /* no storage access: simulation still works for the current tab */ }
}
function elem(tag, classes, text) {
  const node = document.createElement(tag);
  if (classes) node.className = classes;
  if (text !== undefined && text !== null) node.textContent = String(text);
  return node;
}
function badge(text, color) { return elem('span','pill '+color,text); }
function row(cells) {
  const tr = elem('tr');
  cells.forEach(cell => {
    const td = elem('td');
    if (cell instanceof Node) td.append(cell);
    else td.textContent = cell == null ? '—' : String(cell);
    tr.append(td);
  });
  return tr;
}
function emptyRow(n, text) {
  const tr = elem('tr'); const td = elem('td','empty-cell',text);
  td.colSpan = n; tr.append(td); return tr;
}
function fmtDate(value) {
  if (!value) return '—';
  const d = new Date(value);
  if (!Number.isFinite(d.getTime())) return '—';
  return d.toLocaleString('fr-FR', {day:'2-digit',month:'2-digit',hour:'2-digit',minute:'2-digit',second:'2-digit'});
}
function fmtDuration(seconds) {
  if (!Number.isFinite(Number(seconds))) return '—';
  const n = Math.max(0, Math.floor(Number(seconds)));
  const h = Math.floor(n/3600), m = Math.floor(n%3600/60), s = n%60;
  if (h) return h+' h '+m+' min '+s+' s';
  return m ? m+' min '+s+' s' : s+' s';
}
function result(id, text, kind) {
  const out = $(id); out.textContent = text; out.className = 'form-result '+kind;
}
function record(method,path,response,detail,ok=true) {
  state.journal.unshift({date:new Date().toISOString(),method,path,response,detail:detail||'',ok});
  state.journal = state.journal.slice(0,100);
  renderJournal();
}

async function request(path, { method='GET', body, timeout=4500 }={}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeout);
  try {
    const options = {method,signal:controller.signal,cache:'no-store',headers:{Accept:'application/json'}};
    if (body !== undefined) {
      options.headers['Content-Type']='application/json';
      options.body = JSON.stringify(body);
    }
    const response = await fetch(path,options);
    let data = null;
    const raw = await response.text();
    if (raw) {
      try { data = JSON.parse(raw); }
      catch (_) { data = raw; }
    }
    if (!response.ok) {
      const error = new Error(data?.message || data?.error || response.statusText || 'Erreur HTTP');
      error.status = response.status; error.data = data; throw error;
    }
    return {status:response.status,data};
  } catch(error) {
    if (error.name==='AbortError') throw new Error('Délai de connexion dépassé');
    throw error;
  } finally { clearTimeout(timer); }
}

function errorMessage(error) {
  return (error.status ? 'HTTP '+error.status+' · ' : '') + (error.message || 'Service inaccessible');
}

function renderOnline() {
  const gateway = state.online.gateway;
  const services = ['gateway','sensors','spots','alerts'];
  const ready = services.every(k=>state.online[k]===true);
  const unknown = services.every(k=>state.online[k]===null);
  $('live-indicator').className='live-indicator '+(ready?'ok':gateway===false?'bad':unknown?'':'warn');
  $('live-label').textContent=ready?'API accessibles':unknown?'Connexion…':gateway===false?'Gateway inaccessible':'Disponibilité partielle';
  $('gateway-dot').className='live-dot '+(gateway===true?'ok':gateway===false?'bad':'');
  $('gateway-state').textContent=gateway===true?'Gateway accessible':gateway===false?'Gateway inaccessible':'Connexion au Gateway…';
  $('services-list').replaceChildren(...serviceDescriptions.map(([key,title,path])=>{
    const item=elem('div','service-row');
    const name=elem('div','service-name',title);
    name.append(elem('small','',path));
    const status=state.online[key];
    item.append(name,badge(status===null?'…':status?'Accessible':'Indisponible',status===null?'neutral':status?'ok':'bad'));
    return item;
  }));
  const failed=services.filter(k=>state.online[k]===false);
  const notice=$('connection-notice');
  const unsupported=location.protocol==='file:';
  notice.hidden=!failed.length&&!unsupported;
  if(unsupported) notice.textContent='Ouvrez cette interface via http://localhost:8080 après installation dans le Gateway ; le fichier HTML seul ne peut pas accéder aux API.';
  else if(failed.length) notice.textContent='Une ou plusieurs API ne répondent pas. Les dernières données disponibles restent affichées et peuvent être obsolètes.';
  $('last-sync').textContent=fmtDate(state.lastSync);
}
function renderMetrics() {
  const {spots,alerts,sensors}=state.data;
  $('count-spots').textContent=spots===null?'—':spots.length;
  $('count-free').textContent=spots===null?'—':spots.filter(s=>s.status==='FREE').length;
  $('count-occupied').textContent=spots===null?'—':spots.filter(s=>s.status==='OCCUPIED').length;
  const active=alerts===null?null:alerts.filter(a=>a.status!=='CLOSED').length;
  $('count-alerts').textContent=active===null?'—':active;
  $('nav-alert-count').textContent=active===null?'—':active;
  $('metric-spots-label').textContent=spots===null?'En attente des données':state.online.spots===false?'Dernières données · API indisponible':spots.length+' places dans la base';
  $('sensor-count').textContent=sensors===null?'— capteurs':sensors.length+' capteur'+(sensors.length===1?'':'s');
}
function isStale(spot) {
  return state.online.spots!==true || spot.fresh!==true || spot.status==='UNKNOWN';
}
function renderSpots() {
  const grid=$('parking-grid'); const filter=$('spot-filter').value;
  const all=state.data.spots;
  if(all===null){
    grid.replaceChildren(elem('div','empty',state.online.spots===false?'Spot Status Service inaccessible.':'Connexion à Spot Status Service…'));
    $('spot-freshness').textContent='Aucune donnée disponible';
    return;
  }
  const stale=all.filter(isStale).length;
  $('spot-freshness').textContent=stale+' place'+(stale===1?'':'s')+' non actualisée'+(stale===1?'':'s');
  const list=all.filter(s=>filter==='all'||(filter==='stale'?isStale(s):s.status===filter)).sort((a,b)=>String(a.spotId).localeCompare(String(b.spotId),'fr'));
  if(!list.length){grid.replaceChildren(elem('div','empty',all.length?'Aucune place dans ce filtre.':'Aucune place enregistrée. Simulez une mesure ou ajoutez les coordonnées d’une place.'));return;}
  grid.replaceChildren(...list.map(s=>{
    const stale=isStale(s);
    const bay=elem('article','bay '+(stale?'stale':s.status==='OCCUPIED'?'occupied':s.status==='FREE'?'free':'unknown'));
    bay.append(elem('span','bay-id',s.spotId||'Place inconnue'));
    bay.append(elem('span','bay-mark'));
    const tag=labelStatus[s.status]||s.status||'Inconnue';
    bay.append(elem('span','bay-label',stale?'À vérifier · '+tag:tag));
    bay.append(elem('small','',s.sensorId||'Aucun capteur'));
    bay.append(elem('span','bay-details','v'+(s.stateVersion??'—')+' · '+fmtDate(s.lastMeasuredAt)));
    if(s.latitude!=null&&s.longitude!=null) bay.title='Coordonnées : '+s.latitude+', '+s.longitude;
    return bay;
  }));
}
function syncSelectedSensor(force=false){
  const id=$('sensor-select').value;
  if(!force&&id===state.selectedSensor) return;
  state.selectedSensor=id;
  const stored=Object.prototype.hasOwnProperty.call(state.simulation,id)?state.simulation[id]:null;
  const sensor=state.data.sensors?.find(s=>s.sensorId===id);
  const spot=state.data.spots?.find(s=>s.spotId===sensor?.spotId);
  if(stored&&Number.isSafeInteger(stored.epoch)&&Number.isSafeInteger(stored.next)){
    $('epoch').value=stored.epoch; $('sequence').value=stored.next;
    $('sequence-help').textContent='Suite de la simulation enregistrée sur ce navigateur.';
  }else if(spot?.lastMeasuredAt){
    $('epoch').value=1;$('sequence').value=1;
    $('sequence-help').textContent='Capteur déjà utilisé : vérifiez l’époque et la prochaine séquence avant l’envoi, ou créez un capteur dédié au dashboard.';
  }else{
    $('epoch').value=1;$('sequence').value=1;
    $('sequence-help').textContent='Nouveau capteur : époque 1 et première séquence. Utilisez un capteur dédié aux tests du dashboard.';
  }
}
function rebuildSensorOptions(){
  const select=$('sensor-select'), previous=select.value;
  const options=state.data.sensors;
  if(options===null){
    if(!select.options.length)select.append(new Option('Aucun capteur disponible',''));
    return;
  }
  // Only modify the select when the options changed, to avoid disrupting the user's interaction.
  const signature=JSON.stringify(options.map(s=>[s.sensorId,s.spotId]));
  if(select.dataset.signature!==signature){
    select.dataset.signature=signature;
    select.replaceChildren(new Option(options.length?'Choisir un capteur':'Aucun capteur enregistré',''));
    options.forEach(s=>select.append(new Option(s.sensorId+' → '+s.spotId,s.sensorId)));
    if(options.some(s=>s.sensorId===previous))select.value=previous;
    else if(options.length===1)select.value=options[0].sensorId;
    syncSelectedSensor();
  }
}
function renderSensors(){
  const tbody=$('sensor-body');
  const all=state.data.sensors;
  if(all===null){tbody.replaceChildren(emptyRow(4,state.online.sensors===false?'Ingestion Service inaccessible.':'Chargement…'));return;}
  if(!all.length)tbody.replaceChildren(emptyRow(4,'Aucun capteur enregistré.'));
  else tbody.replaceChildren(...all.map(s=>{
    const action=elem('button','btn outline compact','Simuler');
    action.type='button';action.addEventListener('click',()=>{
      $('sensor-select').value=s.sensorId;syncSelectedSensor();
      $('measure-form').scrollIntoView({behavior:'smooth',block:'center'});
    });
    return row([s.sensorId,s.spotId,s.sensorType,action]);
  }));
  rebuildSensorOptions();
}
function renderAlerts(){
  const tbody=$('alert-body'),all=state.data.alerts;
  if(all===null){tbody.replaceChildren(emptyRow(6,state.online.alerts===false?'Alert Service inaccessible.':'Chargement…'));return;}
  const filter=$('alert-filter').value;
  const list=all.filter(a=>filter==='all'||(filter==='active'?a.status!=='CLOSED':a.status===filter))
    .sort((a,b)=>String(b.detectedAt||'').localeCompare(String(a.detectedAt||'')));
  if(!list.length){tbody.replaceChildren(emptyRow(6,'Aucune alerte pour cette sélection.'));return;}
  tbody.replaceChildren(...list.map(a=>{
    const action=elem('button','btn outline compact',a.status==='OPEN'?'Prendre en compte':'—');
    action.type='button';action.disabled=a.status!=='OPEN'||state.online.alerts===false;
    if(a.status==='OPEN') action.addEventListener('click',()=>acknowledge(a.alertId));
    const tr=row([a.spotId,badge(labelStatus[a.status]||a.status,a.status==='CLOSED'?'ok':a.status==='OPEN'?'bad':'warn'),fmtDuration(a.durationSeconds),fmtDuration(a.thresholdSeconds),fmtDate(a.detectedAt),action]);
    tr.title='Alerte : '+a.alertId+' | Session : '+a.sessionId;
    return tr;
  }));
}
function renderConfig(){
  const threshold=state.data.config?.thresholdSeconds;
  $('current-threshold').textContent=threshold===undefined?'—':fmtDuration(threshold);
  if(document.activeElement!==$('threshold')&&!$('threshold').dataset.edited&&threshold!==undefined) $('threshold').value=threshold;
}
function renderJournal(){
  const tbody=$('journal-body');
  if(!state.journal.length){tbody.replaceChildren(emptyRow(4,'Aucune action pour le moment.'));return;}
  tbody.replaceChildren(...state.journal.map(j=>{
    const tr=row([fmtDate(j.date),j.method+' '+j.path,badge(j.response,j.ok?'ok':'bad'),j.detail]);
    tr.lastChild.classList.add('detail');
    return tr;
  }));
}
let refreshInFlight=null;
async function refresh(){
  if(refreshInFlight) return refreshInFlight;
  refreshInFlight=(async()=>{
    $('refresh-btn').disabled=true;
    const definitions=[
      ['gateway','/actuator/health'],['sensors','/api/sensors'],['spots','/api/spots'],['alerts','/api/alerts'],['config','/api/alerts/config']
    ];
    await Promise.all(definitions.map(async ([key,path])=>{
      try {
        const {data}=await request(path);
        if(key==='gateway'&&data?.status!=='UP')throw new Error('Gateway non UP');
        if(['sensors','spots','alerts'].includes(key)&&!Array.isArray(data))throw new Error('Réponse API inattendue');
        if(key==='config'&&(!data||!Number.isFinite(Number(data.thresholdSeconds))))throw new Error('Configuration invalide');
        state.online[key]=true;
        if(key!=='gateway')state.data[key]=data;
      }catch(_){state.online[key]=false;}
    }));
    state.lastSync=new Date().toISOString();
    renderOnline();renderMetrics();renderSpots();renderSensors();renderAlerts();renderConfig();
  })().finally(()=>{$('refresh-btn').disabled=false;refreshInFlight=null;});
  return refreshInFlight;
}
async function action(path,method,body,resultId,success,button){
  if(button)button.disabled=true;
  result(resultId,'Requête en cours…','warn');
  try{
    const response=await request(path,{method,body,timeout:10000});
    const detail=success(response);
    record(method,path,'HTTP '+response.status,detail,true);
    result(resultId,detail,'ok');
    await refresh();
    return response;
  }catch(error){
    const message=errorMessage(error);
    record(method,path,error.status?'HTTP '+error.status:'Connexion',message,false);
    result(resultId,message,'bad');
    return null;
  }finally{if(button)button.disabled=false;}
}

$('sensor-form').addEventListener('submit',async e=>{
  e.preventDefault();
  const body={sensorId:$('sensor-id').value.trim(),spotId:$('sensor-spot').value.trim(),sensorType:$('sensor-type').value.trim()};
  if(!Object.values(body).every(Boolean)){result('sensor-result','Renseignez les trois champs.','bad');return;}
  const response=await action('/api/sensors','POST',body,'sensor-result',r=>'HTTP '+r.status+' · '+body.sensorId+' enregistré.',e.submitter);
  if(response){$('sensor-select').value=body.sensorId;syncSelectedSensor();}
});
$('sensor-select').addEventListener('change',()=>syncSelectedSensor(true));
$('new-epoch').addEventListener('click',()=>{
  const previous=Number($('epoch').value);
  $('epoch').value=Number.isSafeInteger(previous)&&previous>=0?previous+1:1;
  $('sequence').value=1;
  $('sequence-help').textContent='Époque incrémentée. Vérifiez qu’elle dépasse la dernière époque connue du capteur avant d’envoyer une mesure.';
});
function uuid(){
  if(typeof crypto!=='undefined'&&typeof crypto.randomUUID==='function')return crypto.randomUUID();
  return Date.now().toString(36)+'-'+Math.random().toString(36).slice(2);
}
function setMeasureBusy(busy){
  state.busy=busy;
  $('measure-form').querySelectorAll('button').forEach(b=>b.disabled=busy || (b.id==='replay-btn'&&!state.lastSent));
}
async function sendReading(body, replay=false){
  if(state.busy)return;
  setMeasureBusy(true);result('measure-result','Envoi de la mesure…','warn');
  try {
    const {status,data}=await request('/api/readings',{method:'POST',body,timeout:10000});
    const detail=(data?.status||'Reçue')+' · '+(data?.readingId||body.readingId)+' · eventId : '+(data?.eventId||'—');
    state.lastSent={body:{...body},eventId:data?.eventId};
    if(!replay){
      const next=body.sequence+1;
      if(Number.isSafeInteger(next)){
        Object.defineProperty(state.simulation,body.sensorId,{value:{epoch:body.sensorEpoch,next},enumerable:true,configurable:true,writable:true});
        saveSimulation();
        if($('sensor-select').value===body.sensorId)$('sequence').value=next;
      }
    }
    const message='HTTP '+status+' · '+detail+(data?.status==='DUPLICATE'?' · Aucun nouvel événement d’ingestion.':' · Traitement asynchrone en cours ou terminé.');
    result('measure-result',message,'ok');record('POST','/api/readings','HTTP '+status,detail,true);
    await refresh();
  }catch(error){
    result('measure-result',errorMessage(error),'bad');record('POST','/api/readings',error.status?'HTTP '+error.status:'Connexion',errorMessage(error),false);
  }finally{setMeasureBusy(false);}
}
$('measure-form').addEventListener('submit',e=>{
  e.preventDefault();
  if(state.busy)return;
  const sensorId=$('sensor-select').value,epoch=Number($('epoch').value),sequence=Number($('sequence').value);
  if(!sensorId||!Number.isSafeInteger(epoch)||epoch<0||!Number.isSafeInteger(sequence)||sequence<0||sequence>=Number.MAX_SAFE_INTEGER){
    result('measure-result','Sélectionnez un capteur et des entiers valides pour l’époque et la séquence.','bad');return;
  }
  if(!e.submitter||!['free','occupied'].includes(e.submitter.value))return;
  sendReading({readingId:'UI-'+uuid(),sensorId,occupied:e.submitter.value==='occupied',measuredAt:new Date().toISOString(),sensorEpoch:epoch,sequence});
});
$('replay-btn').addEventListener('click',()=>{if(state.lastSent)sendReading({...state.lastSent.body},true);});
$('show-coordinates').addEventListener('click',()=>{
  const form=$('coordinates-form');form.hidden=!form.hidden;
  if(!form.hidden){const s=state.data.sensors?.find(v=>v.sensorId===$('sensor-select').value);if(s)$('coord-spot').value=s.spotId;$('coord-spot').focus();}
});
$('coordinates-form').addEventListener('submit',e=>{
  e.preventDefault();
  const latitude=Number($('latitude').value),longitude=Number($('longitude').value);
  const body={spotId:$('coord-spot').value.trim(),latitude,longitude};
  if(!body.spotId||!Number.isFinite(latitude)||!Number.isFinite(longitude)){result('coord-result','Coordonnées invalides.','bad');return;}
  action('/api/spots','POST',body,'coord-result',r=>'HTTP '+r.status+' · Coordonnées enregistrées pour '+body.spotId+'.',e.submitter);
});
$('threshold').addEventListener('input',()=>{$('threshold').dataset.edited='true';});
$('threshold-form').addEventListener('submit',async e=>{
  e.preventDefault();
  const thresholdSeconds=Number($('threshold').value);
  if(!Number.isSafeInteger(thresholdSeconds)||thresholdSeconds<=0){result('threshold-result','Le seuil doit être un entier strictement positif.','bad');return;}
  const response=await action('/api/alerts/config','PUT',{thresholdSeconds},'threshold-result',r=>'HTTP '+r.status+' · Seuil enregistré : '+fmtDuration(thresholdSeconds)+'.',e.submitter);
  if(response){delete $('threshold').dataset.edited;renderConfig();}
});
async function acknowledge(id){
  if(!id)return;
  await action('/api/alerts/'+encodeURIComponent(id),'PATCH',{status:'ACKNOWLEDGED'},'alert-result',r=>'HTTP '+r.status+' · Alerte prise en compte.');
}
$('spot-filter').addEventListener('change',renderSpots);
$('alert-filter').addEventListener('change',renderAlerts);
$('refresh-btn').addEventListener('click',refresh);
$('export-btn').addEventListener('click',()=>{
  const blob=new Blob([JSON.stringify({exportedAt:new Date().toISOString(),lastSync:state.lastSync,online:state.online,data:state.data,journal:state.journal},null,2)],{type:'application/json'});
  const a=document.createElement('a'),url=URL.createObjectURL(blob);
  a.href=url;a.download='citypark-session-'+new Date().toISOString().replace(/[:.]/g,'-')+'.json';document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),1000);
});
document.querySelectorAll('.nav-link').forEach(a=>a.addEventListener('click',()=>{
  document.querySelectorAll('.nav-link').forEach(b=>b.classList.toggle('active',b===a));
}));
renderOnline();renderJournal();
(async function poll(){
  await refresh();
  setTimeout(poll,1000);
})();
