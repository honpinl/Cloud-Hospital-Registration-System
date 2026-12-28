package com.neusoft.his.dto;

public record PatientCommand(String name, String documentType, String documentNo, String phone, String gender, String birthDate) {
}
