package com.neusoft.his.handler;

import com.neusoft.his.common.enums.TechOrderType;
import org.springframework.stereotype.Component;

import java.util.List;

/** 处置（TREATMENT）结果校验：必填「处置措施」「处置后情况」，正式提交要求两项齐全。 */
@Component
public class TreatmentOrderHandler extends AbstractTechOrderHandler {

    public static final String LABEL_PROCEDURE = "处置措施";
    public static final String LABEL_OUTCOME = "处置后情况";

    public TreatmentOrderHandler() {
        super(List.of(LABEL_PROCEDURE, LABEL_OUTCOME), List.of(LABEL_PROCEDURE, LABEL_OUTCOME));
    }

    @Override
    public TechOrderType supportedType() {
        return TechOrderType.TREATMENT;
    }

    @Override
    protected String templateDescription() {
        return "处置措施：…；处置后情况：…";
    }

    @Override
    protected String exampleTemplate() {
        return "处置措施：予雾化吸入处置 15 分钟（演示）；处置后情况：患者诉症状缓解，无不适，嘱不适随诊（演示）";
    }
}
