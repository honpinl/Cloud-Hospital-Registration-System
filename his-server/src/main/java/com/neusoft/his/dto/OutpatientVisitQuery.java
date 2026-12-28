package com.neusoft.his.dto;

/** 门诊医生本人队列查询；keyword 只匹配本人诊次的挂号号/队列号/患者姓名/档案号。 */
public record OutpatientVisitQuery(String keyword) {
}
