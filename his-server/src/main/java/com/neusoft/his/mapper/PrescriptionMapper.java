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
    /** 范天辰医生域：按挂号单列出本人诊次的正式处方。 */
    List<Prescription> listByRegistrationId(@Param("registrationId") Long registrationId);
    int update(Prescription prescription);

    /** 药房工作台列表：处方 + 患者/挂号 + 收费单 + 发药记录 + 退药单（按状态/关键字过滤）。 */
    List<PrescriptionVO> listPharmacyVo(@Param("status") String status, @Param("keyword") String keyword);

    PrescriptionVO findPharmacyVoById(@Param("id") Long id);
}
