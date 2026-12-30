package com.neusoft.his.mapper;

import com.neusoft.his.domain.PrescriptionGuidance;
import com.neusoft.his.domain.PrescriptionReview;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface PrescriptionReviewMapper {
    int insert(PrescriptionReview review);
    PrescriptionReview selectById(@Param("id") Long id);
    PrescriptionReview selectByIdForUpdate(@Param("id") Long id);
    PrescriptionReview selectLatestByPrescriptionId(@Param("prescriptionId") Long prescriptionId);
    List<PrescriptionReview> listAll(@Param("status") String status);
    Integer selectMaxVersion(@Param("prescriptionId") Long prescriptionId);
    int decide(PrescriptionReview review);
    int insertGuidance(PrescriptionGuidance guidance);
    PrescriptionGuidance selectGuidanceByPrescriptionId(@Param("prescriptionId") Long prescriptionId);
}
