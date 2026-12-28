package com.neusoft.his.handler;

import com.neusoft.his.common.enums.TechOrderType;
import org.springframework.stereotype.Component;

import java.util.List;

/** 检查（CHECK）结果校验：必填「检查所见」「检查结论」，正式提交要求两项齐全。 */
@Component
public class CheckOrderHandler extends AbstractTechOrderHandler {

    public static final String LABEL_FINDINGS = "检查所见";
    public static final String LABEL_IMPRESSION = "检查结论";

    public CheckOrderHandler() {
        super(List.of(LABEL_FINDINGS, LABEL_IMPRESSION), List.of(LABEL_FINDINGS, LABEL_IMPRESSION));
    }

    @Override
    public TechOrderType supportedType() {
        return TechOrderType.CHECK;
    }

    @Override
    protected String templateDescription() {
        return "检查所见：…；检查结论：…";
    }

    @Override
    protected String exampleTemplate() {
        return "检查所见：双肺纹理清晰，未见明显实质性病变（演示）；检查结论：胸部CT平扫未见明显异常（演示）";
    }
}
