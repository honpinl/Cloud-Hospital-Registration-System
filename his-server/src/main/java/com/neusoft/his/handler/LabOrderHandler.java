package com.neusoft.his.handler;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.TechOrderType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 检验（LAB）结果校验：必填「检验结果」，可选「检验备注」；
 * 正式提交时检验结果至少包含一个数值或明确的结果词（阴性/阳性/未见异常/正常/异常等，演示校验）。
 */
@Component
public class LabOrderHandler extends AbstractTechOrderHandler {

    public static final String LABEL_RESULT = "检验结果";
    public static final String LABEL_REMARK = "检验备注";

    private static final Pattern HAS_RESULT_VALUE = Pattern.compile(
            "(\\d|阴性|阳性|未见异常|正常|异常|合格|不合格|negative|positive|normal|abnormal)",
            Pattern.CASE_INSENSITIVE);

    public LabOrderHandler() {
        super(List.of(LABEL_RESULT, LABEL_REMARK), List.of(LABEL_RESULT));
    }

    @Override
    public TechOrderType supportedType() {
        return TechOrderType.LAB;
    }

    @Override
    protected void validateTypedCompletion(Map<String, String> fields) {
        String result = fields.get(LABEL_RESULT);
        if (result == null || !HAS_RESULT_VALUE.matcher(result).find()) {
            throw BusinessException.badRequest("tech.result.lab_value_missing");
        }
    }

    @Override
    protected String templateDescription() {
        return "检验结果：…；检验备注：…（选填）";
    }

    @Override
    protected String exampleTemplate() {
        return "检验结果：白细胞 6.8×10⁹/L，中性粒细胞 62%，淋巴细胞 31%（演示）；检验备注：其余指标在演示参考范围内（演示）";
    }
}
