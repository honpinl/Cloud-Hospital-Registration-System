package com.neusoft.his.mapper;

import com.neusoft.his.domain.SpecialtyCategory;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface SpecialtyCategoryMapper {
    @Select("SELECT id, parent_id, category_code, name_zh, name_en, level_no, sort_no, enabled "
            + "FROM specialty_category WHERE enabled = 1 ORDER BY level_no, sort_no, id")
    List<SpecialtyCategory> listEnabled();
}
