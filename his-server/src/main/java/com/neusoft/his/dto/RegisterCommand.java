package com.neusoft.his.dto;

public record RegisterCommand(Long patientId, Long scheduleId, String language) {
}
