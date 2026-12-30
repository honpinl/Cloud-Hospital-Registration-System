package com.neusoft.his.mapper;

import com.neusoft.his.domain.Prescription;
import com.neusoft.his.vo.PrescriptionVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface PrescriptionMapper {
    Prescription selectById(@Param("id") Long id);
    Prescription selectByIdForUpdate(@Param("id") Long id);
    /** 范天辰医生域：开立处方时插入主单。 */
    int insert(Prescription prescription);
    /** A2：新处方提交即创建待药师审方v1；旧种子没有审方记录时按历史兼容处理。 */
    int insertPendingReview(@Param("prescriptionId") Long prescriptionId, @Param("doctorId") Long doctorId,
                            @Param("submittedAt") java.time.LocalDateTime submittedAt);
    /** A2收费/发药门禁：NULL=历史无审方记录；非APPROVED必须拒绝。 */
    String selectLatestReviewStatus(@Param("prescriptionId") Long prescriptionId);
    /** A2：医生作废未缴费处方时，同步关闭尚未审方的待审记录（PENDING→CANCELLED），避免药房队列残留僵尸待审。 */
    int cancelPendingReviews(@Param("prescriptionId") Long prescriptionId);
    /** 范天辰医生域：按挂号单列出本人诊次的正式处方。 */
    List<Prescription> listByRegistrationId(@Param("registrationId") Long registrationId);
    int update(Prescription prescription);

    /** 药房工作台列表：处方 + 患者/挂号 + 收费单 + 发药记录 + 退药单（按状态/关键字过滤）。 */
    List<PrescriptionVO> listPharmacyVo(@Param("status") String status, @Param("keyword") String keyword);

    PrescriptionVO findPharmacyVoById(@Param("id") Long id);
}
