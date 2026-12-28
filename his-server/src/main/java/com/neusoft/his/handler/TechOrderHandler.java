package com.neusoft.his.handler;

import com.neusoft.his.common.enums.TechOrderType;

/**
 * 医技类型策略接口（命名约定：TechOrderHandler / CheckOrderHandler / LabOrderHandler / TreatmentOrderHandler）。
 * TechOrder 自身负责状态与通用合法性检查；各实现只处理类型特有的结果字段与校验规则。
 */
public interface TechOrderHandler {

    TechOrderType supportedType();

    /** 校验类型特有的结果草稿（允许只填写部分字段，不改变申请状态）。 */
    void validateResultDraft(String draft);

    /** 校验类型特有的正式结果（必须满足全部必填字段与类型规则）。 */
    void validateCompletion(String resultContent);
}
