package com.neusoft.his.dto;

public record UpdatePreferenceCommand(String language, String theme, String fontSize, Boolean elderlyMode) {
}
