package com.neusoft.his.vo;

public record PatientVO(Long id, String patientNo, Long patientAccountId, String name, String documentType, String documentNoMasked, String phoneMasked, String gender, String birthDate, String createdAt) {
}
