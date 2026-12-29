package com.neusoft.his.mapper;

import com.neusoft.his.domain.TechItem;
import com.neusoft.his.vo.TechItemVO;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface TechItemMapper {
    List<TechItemVO> listEnabledVo(@Param("techType") String techType, @Param("keyword") String keyword);
    List<TechItem> findByIds(@Param("ids") Collection<Long> ids);
    List<TechItem> findAll();
    List<TechItemVO> listAllVoForAdmin();
    int insert(TechItem item);
    int updateCatalog(TechItem item);
}
