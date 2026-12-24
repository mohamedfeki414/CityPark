package com.citypark.ingestion.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.citypark.ingestion.dto.SensorDto;
import com.citypark.ingestion.entity.Sensor;
import com.citypark.ingestion.repository.SensorRepository;

@Service
public class SensorService {

    private final SensorRepository sensorRepository;

    public SensorService(SensorRepository sensorRepository) {
        this.sensorRepository = sensorRepository;
    }

    public SensorDto register(SensorDto dto) {

        if (sensorRepository.existsBySensorId(dto.sensorId())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Ce capteur existe deja"
            );
        }

        if (sensorRepository.existsBySpotId(dto.spotId())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Cette place possede deja un capteur"
            );
        }

        Sensor sensor = new Sensor(
            dto.sensorId(),
            dto.spotId(),
            dto.sensorType()
        );

        try {
            return toDto(sensorRepository.saveAndFlush(sensor));
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Capteur ou place deja enregistre"
            );
        }
    }

    public List<SensorDto> findAll() {
        return sensorRepository.findAll()
                .stream()
                .map(this::toDto)
                .toList();
    }

    public Sensor findSensor(String sensorId) {
        return sensorRepository.findBySensorId(sensorId)
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Capteur inconnu"
                    )
                );
    }

    private SensorDto toDto(Sensor sensor) {
        return new SensorDto(
            sensor.getSensorId(),
            sensor.getSpotId(),
            sensor.getSensorType()
        );
    }
}