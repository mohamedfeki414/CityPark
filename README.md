# CityPark - Stationnement connecté

Projet universitaire d'architecture logicielle, sujet 5. Prototype distribué : réception des mesures de capteurs, mise à jour des places, détection de stationnement prolongé et supervision web.

## Prérequis

- Docker Desktop démarré et Docker Compose v2 ou supérieur.
- Environ 6 Go de mémoire disponibles pour l'environnement Docker (à ajuster selon la machine).
- Git pour récupérer le dépôt. Java 17 et les wrappers Maven sont utiles au développement hors Docker ; ils ne sont pas indispensables à l'exécution conteneurisée.
- Ports locaux 8080 à 8083, 3307 à 3309, 5672 et 15672 disponibles.

## 1. Démarrer

Depuis la racine du dépôt, sous Windows CMD :

```cmd
copy .env.example .env
```

**Cette copie est réservée à une première installation.** Si un fichier .env existe, le conserver. Modifier les mots de passe d'exemple avant de lancer une installation neuve. Sur une installation déjà initialisée, utiliser les identifiants effectivement configurés dans les volumes. Le fichier .env reste local et n'est pas versionné.

Le fichier infrastructure/rabbitmq/definitions.json doit être présent. Chaque service possède son Dockerfile. Le projet contient le dashboard dans api-gateway/src/main/resources/static.

```cmd
docker compose config --quiet
docker compose up -d --build
docker compose ps -a
```

Attendre le démarrage des applications. Sur un ordinateur modeste, les images peuvent aussi être construites une par une : `docker compose build ingestion-service`, puis spot-status-service, alert-service et api-gateway, avant `docker compose up -d`.

Le service temporaire rabbitmq-init doit terminer avec Exited (0) : il importe la topologie après démarrage de RabbitMQ. Les trois MySQL et RabbitMQ doivent être healthy, les quatre applications doivent être Up. Lancer les contrôles Actuator même si les conteneurs sont Up, car cet état seul ne garantit pas la disponibilité HTTP.

- Dashboard : http://localhost:8080/index.html
- RabbitMQ Management : http://localhost:15672 (identifiants définis dans .env)

```cmd
curl.exe http://localhost:8080/actuator/health
curl.exe http://localhost:8081/actuator/health
curl.exe http://localhost:8082/actuator/health
curl.exe http://localhost:8083/actuator/health
```

Les quatre réponses attendues sont `{"status":"UP"}`.

### Arrêt, logs et redémarrage

```cmd
docker compose logs --tail=100
docker compose logs -f spot-status-service
docker compose stop
docker compose up -d
```

Ctrl+C quitte seulement le suivi des logs. Ne pas exécuter les applications Eclipse simultanément avec les conteneurs utilisant les mêmes ports. Ne pas utiliser `docker compose down -v` pour un arrêt normal : les volumes de données seraient supprimés.

**RabbitMQ et reprise d'une installation existante :** conserver dans .env RABBITMQ_NODE_HOSTNAME égal au hostname du conteneur qui a initialisé le volume. Avant de recréer un ancien conteneur, consulter ce nom via `docker compose exec rabbitmq hostname`. Une installation neuve utilise le nom stable rabbitmq fourni dans .env.example.

## 2. Architecture et ports

| Composant | Responsabilité | Port hôte | Adresse interne Docker |
|---|---|---|---|
| api-gateway | Entrée REST unique, dashboard Web | 8080 | api-gateway:8080 |
| ingestion-service | Validation, mesures, publication via Outbox | 8081 | ingestion-service:8081 |
| spot-status-service | État des places, consommation idempotente | 8082 | spot-status-service:8082 |
| alert-service | Sessions, dépassement du seuil, alertes | 8083 | alert-service:8083 |
| mysql-ingestion | ingestion_db | 3307 | mysql-ingestion:3306 |
| mysql-spots | spot_db | 3308 | mysql-spots:3306 |
| mysql-alerts | alert_db | 3309 | mysql-alerts:3306 |
| rabbitmq | Broker AMQP et console Management | 5672, 15672 | rabbitmq:5672 |
| rabbitmq-init | Initialisation des définitions | Aucun | Service temporaire |

```mermaid
flowchart LR
    UI[Dashboard / Capteur] -->|REST 8080| G[API Gateway]
    G --> I[Ingestion]
    G --> S[Spot Status]
    G --> A[Alert]
    I --> DB1[(ingestion_db)]
    S --> DB2[(spot_db)]
    A --> DB3[(alert_db)]
    I -->|SensorReadingReceived| Q[RabbitMQ]
    Q --> S
    S -->|SpotOccupied / SpotFreed| Q
    Q --> A
    A -->|OverstayDetected| Q
```

Une base par service, échanges REST synchrones aux frontières, événements asynchrones entre services métier, traitement idempotent par eventId, Outbox transactionnelle, retry borné et dead-letter queues. Ces choix correspondent aux vues logique, processus et physique de la partie A. Les volumes Docker conservent les données entre arrêts.

## 3. API REST

Les appels clients passent par http://localhost:8080.

| Méthode | Route | Description |
|---|---|---|
| POST | /api/sensors | Enregistrer un capteur et son association à une place |
| GET | /api/sensors | Consulter les capteurs |
| POST | /api/readings | Envoyer une mesure ; ACCEPTED ou DUPLICATE |
| GET | /api/spots | Consulter le dernier état connu et sa fraîcheur |
| GET | /api/alerts | Consulter les alertes |
| GET | /api/alerts/config | Consulter le seuil |

Routes secondaires prévues pour l'administration : POST /api/spots, PUT /api/alerts/config, PATCH /api/alerts/{id}. Les actions secondaires doivent être vérifiées séparément si elles font partie de la démonstration.

### Exemples Windows CMD

```cmd
curl.exe http://localhost:8080/api/sensors
curl.exe http://localhost:8080/api/spots
curl.exe http://localhost:8080/api/alerts
curl.exe http://localhost:8080/api/alerts/config
```

Enregistrement d'un capteur (choisir un identifiant inédit lors de chaque essai) :

```cmd
curl.exe -i -X POST http://localhost:8080/api/sensors -H "Content-Type: application/json" -d "{\"sensorId\":\"SENSOR-DEMO-001\",\"spotId\":\"SPOT-DEMO-001\",\"sensorType\":\"MAGNETIC\"}"
```

Exemple de mesure, à adapter avec une date UTC actuelle (ISO 8601) et une séquence supérieure à la dernière mesure du capteur :

```json
{
  "readingId": "READING-DEMO-001",
  "sensorId": "SENSOR-DEMO-001",
  "occupied": true,
  "measuredAt": "2026-12-25T18:15:00Z",
  "sensorEpoch": 1,
  "sequence": 1
}
```

La méthode POST /api/readings accepte ce corps JSON. Le simulateur du dashboard génère automatiquement une date UTC actuelle et un readingId inédit. Une réponse 202 confirme l'acceptation de la requête, pas nécessairement la fin du traitement distribué.

## 4. Événements et topologie RabbitMQ

Exchange principal : **citypark.events**, type topic.
Exchange d'erreurs : **citypark.dlx**, type direct.
Virtual host : /.

| Événement | Routing key | Producteur | File de destination |
|---|---|---|---|
| SensorReadingReceived | sensor.reading.received | Ingestion | spot.readings.q |
| SpotOccupied | spot.occupied | Spot Status | alert.spot.q |
| SpotFreed | spot.freed | Spot Status | alert.spot.q |
| OverstayDetected | alert.overstay.detected | Alert | overstay.observe.q |

Les files spot.readings.dlq et alert.spot.dlq reçoivent les messages rejetés. La file overstay.observe.q est une file d'observation, sans consommateur métier obligatoire. Les bindings complets et arguments des files sont dans infrastructure/rabbitmq/definitions.json ; ce fichier est la référence exécutable de la topologie.

```mermaid
flowchart TD
    E[citypark.events - topic] -->|sensor.reading.received| Q1[spot.readings.q]
    E -->|spot.*| Q2[alert.spot.q]
    E -->|alert.overstay.detected| Q3[overstay.observe.q]
    Q1 --> S[Spot Status]
    Q2 --> A[Alert]
    Q1 -->|rejet après retry| D[citypark.dlx - direct]
    Q2 -->|rejet après retry| D
    D --> DL1[spot.readings.dlq]
    D --> DL2[alert.spot.dlq]
```

Contrat SensorReadingReceived, exemple réel du prototype avec ses champs métier et les dates de réception :

```json
{
  "eventId": "24976ff9-4b84-4722-8660-62882e99c560",
  "type": "SensorReadingReceived",
  "version": 1,
  "occurredAt": "2026-12-25T18:54:26.054770Z",
  "payload": {
    "readingId": "UI-259b9dbc-0e03-4936-ac17-d451c9951bee",
    "sensorId": "SENSOR-PANNE-001",
    "spotId": "SPOT-PANNE-001",
    "occupied": false,
    "measuredAt": "2026-12-25T18:54:26.021Z",
    "receivedAt": "2026-12-25T18:54:26.054770Z",
    "sensorEpoch": 1,
    "sequence": 6
  }
}
```

Les événements de transition transportent notamment spotId, sessionId, stateVersion et la date de mesure. L'événement OverstayDetected transporte notamment alertId, spotId, sessionId, seuil et durée. Consulter les EventContracts des services pour les schémas complets.

## 5. Démonstration - quatre scénarios obligatoires

Utiliser des capteurs dédiés et inédits. Conserver les captures et logs. Toutes les mesures ci-dessous passent par le dashboard et le Gateway sauf les publications RabbitMQ explicitement indiquées.

### 1 - Flux nominal

1. Enregistrer un capteur nommé SENSOR-DEMO-001 associé à SPOT-DEMO-001.
2. Simuler l'occupation (époque 1, séquence 1) ; vérifier HTTP 202 ACCEPTED et OCCUPIED.
3. Attendre le seuil configuré (30 s dans la démonstration) : vérifier une alerte OVERSTAY OPEN.
4. Simuler la libération : vérifier FREE et CLOSED.
5. Renvoyer la dernière mesure identique : vérifier DUPLICATE (déduplication ingestion).

### 2 - Panne du consommateur

Enregistrer un capteur inédit distinct pour ce test. Attendre que les messages précédents soient traités.

```cmd
docker compose stop spot-status-service
docker compose exec rabbitmq rabbitmqctl list_queues name messages consumers
```

Envoyer cinq mesures distinctes en alternant occupation/libération, à partir de sequence=1 et epoch=1. La dernière mesure est une occupation. Vérifier que toutes sont ACCEPTED. Dans spot.readings.q : Ready=5, Consumers=0 (si la file était vide et aucun autre trafic).

```cmd
docker compose start spot-status-service
docker compose exec rabbitmq rabbitmqctl list_queues name messages consumers
docker compose logs --tail=80 spot-status-service
```

Résultat attendu : file vide, consommateur reconnecté, place OCCUPIED, version 5 si les cinq transitions sont les seules de cette place. Vérifier l'absence de nouveaux messages dans la DLQ. Enregistrer les captures avant, pendant et après. Libérer la place à la fin si nécessaire.

### 3 - Retry et DLQ

1. Dans RabbitMQ Management, noter le nombre initial de messages de spot.readings.dlq.
2. Utiliser le JSON complet d'une mesure valide (exemple section 4), choisir un nouvel eventId UUID et un nouveau readingId ; changer sequence en -1.
3. Publier directement dans l'exchange citypark.events : routing key sensor.reading.received, Properties delivery_mode=2 et content_type=application/json, Payload encoding String.
4. Vérifier trois appels au listener et le log Retries exhausted / Mesure invalide. Le compteur de la DLQ doit augmenter de un.
5. Vérifier qu'une autre mesure valide est toujours traitée. Conserver le message en DLQ pour preuve.

```cmd
docker compose logs --tail=150 spot-status-service
docker compose exec rabbitmq rabbitmqctl list_queues name messages consumers
```

### 4 - Idempotence du consommateur

Choisir un eventId d'une mesure réelle acceptée par Ingestion et traitée par Spot Status. L'identifiant est disponible dans le journal du dashboard. Copier son JSON original depuis la table Outbox :

```cmd
docker compose exec mysql-ingestion mysql -u ingestion_user -p ingestion_db
```

Adapter le login si la configuration .env diffère. Saisir la valeur INGESTION_DB_PASSWORD à l'invite password, sans la passer sur la ligne de commande. Dans MySQL :

```sql
SELECT payload FROM outbox_events WHERE event_id = 'EVENT_ID_REEL'\G
exit;
```

Se connecter à spot_db avec le compte configuré (spot_user par défaut) :

```cmd
docker compose exec mysql-spots mysql -u spot_user -p spot_db
```

```sql
SELECT spot_id, status, state_version, session_id
FROM parking_spots WHERE spot_id = 'SPOT_ID_REEL';

SELECT event_id, processed_at FROM processed_events
WHERE event_id = 'EVENT_ID_REEL';

SELECT COUNT(*) AS nombre_traitements FROM processed_events
WHERE event_id = 'EVENT_ID_REEL';
```

Enregistrer les résultats avant le rejeu. Republier le JSON original à l'identique dans citypark.events avec routing key sensor.reading.received et les propriétés du scénario 3. Réexécuter les requêtes : état, version, session, processed_at inchangés, COUNT(*)=1. Dans les logs, rechercher Duplicate event ignored avec le même eventId. La DLQ ne doit pas augmenter.

## 6. Résultats constatés et limites

Tests réalisés le 25/12/2026 sur le poste du projet :

| Test | Résultat observé |
|---|---|
| Flux nominal REST et interface | ACCEPTED, OCCUPIED, OVERSTAY OPEN, FREE, CLOSED ; DUPLICATE lors du renvoi identique |
| Panne et reprise | 0 -> 5 -> 0 messages ; 1 -> 0 -> 1 consommateur ; cinq transitions appliquées |
| Retry et DLQ | Trois tentatives (19:50:56.290, 19:50:57.320, 19:50:59.329) ; un message rejeté |
| Rejeu | Log Duplicate event ignored ; SPOT-PANNE-001 FREE, version 6, COUNT(*)=1, date de traitement inchangée |
| Dockerisation | Quatre images construites, conteneurs démarrés, quatre endpoints health UP, trois places et trois alertes fermées retrouvées |

Les quatre scénarios ont été démontrés avec les services Java lancés depuis Eclipse et l'infrastructure Docker. Le déploiement conteneurisé et la conservation des données ont ensuite été vérifiés. Les commandes Docker proposées permettent de reproduire les scénarios sans Eclipse ; refaire les tests sur une installation neuve avant la remise pour confirmer le démarrage à froid complet.

Le dashboard affiche une vue schématique et la fraîcheur du dernier état, pas une carte géographique. Les mesures sont simulées ; le rafraîchissement à ~1 s ne constitue pas une preuve du temps de réponse sous 670 messages/s. La cible de charge, la conservation sur cinq ans et la latence sous charge restent à qualifier ; le prototype local n'est pas un déploiement haute disponibilité ou sécurisé pour la production. Le service stats-service est optionnel et n'est pas implémenté.

## 7. Organisation du dépôt

```text
CityPark/
  api-gateway/
  ingestion-service/
  spot-status-service/
  alert-service/
  infrastructure/rabbitmq/definitions.json
  docker-compose.yml
  .env.example
  .gitignore
  README.md
```

Chaque projet contient pom.xml, src/, Dockerfile, .dockerignore et les wrappers Maven. Le rapport LaTeX et les captures de validation peuvent être placés dans docs/ sans données d'authentification. Ne jamais publier .env, mots de passe réels, PDF d'identifiants, archives de bases de données ou dossiers target/.
