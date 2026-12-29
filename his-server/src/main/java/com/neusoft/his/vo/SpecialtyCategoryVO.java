package com.neusoft.his.vo;

public record SpecialtyCategoryVO(Long id, Long parentId, String categoryCode, String nameZh,
                                  String nameEn, Integer levelNo, Integer sortNo) {
}
