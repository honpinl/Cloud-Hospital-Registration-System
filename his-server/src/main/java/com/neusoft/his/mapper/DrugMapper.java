package com.neusoft.his.mapper;

import com.neusoft.his.domain.Drug;
import com.neusoft.his.vo.DrugVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 药品目录与库存（只读目录 + 库存 CAS 更新）。 */
public interface DrugMapper {
    List<Drug> list(@Param("keyword") String keyword);
    /** 范天辰医生域：开方仅可选择启用药品。 */
    List<Drug> listEnabled();

    List<DrugVO> listVo(@Param("keyword") String keyword);

    Drug selectById(@Param("id") Long id);

    Drug selectByIdForUpdate(@Param("id") Long id);

    DrugVO findVoById(@Param("id") Long id);

    /** 仅当当前库存仍等于 expectedBefore 时写入新库存，防止并发覆盖。 */
    int compareAndSetStock(@Param("id") Long id, @Param("stockQuantity") int stockQuantity,
                           @Param("expectedBefore") int expectedBefore);
}
