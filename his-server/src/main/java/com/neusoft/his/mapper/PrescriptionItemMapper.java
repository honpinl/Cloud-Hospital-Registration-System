package com.neusoft.his.mapper;

import com.neusoft.his.domain.PrescriptionItem;
import com.neusoft.his.vo.PrescriptionItemVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface PrescriptionItemMapper {
    /** 范天辰医生域：开立处方时写入价格/名称快照明细。 */
    int insert(PrescriptionItem item);
    List<PrescriptionItem> listByPrescriptionId(@Param("prescriptionId") Long prescriptionId);

    List<PrescriptionItemVO> listVoByPrescriptionId(@Param("prescriptionId") Long prescriptionId);
}
