package com.neusoft.his.handler;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.TechOrderType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TechOrderHandlersTest {

    private final CheckOrderHandler check = new CheckOrderHandler();
    private final LabOrderHandler lab = new LabOrderHandler();
    private final TreatmentOrderHandler treatment = new TreatmentOrderHandler();

    private String keyOf(Throwable ex) {
        return ((BusinessException) ex).getMessageKey();
    }

    @Test
    void handlersSupportTheirOwnType() {
        assertThat(check.supportedType()).isEqualTo(TechOrderType.CHECK);
        assertThat(lab.supportedType()).isEqualTo(TechOrderType.LAB);
        assertThat(treatment.supportedType()).isEqualTo(TechOrderType.TREATMENT);
    }

    @Test
    void checkDraftAllowsPartialButCompletionRequiresFindingsAndImpression() {
        assertThatCode(() -> check.validateResultDraft("检查所见：双肺纹理清晰（演示）")).doesNotThrowAnyException();
        assertThatCode(() -> check.validateResultDraft("检查结论：未见明显异常（演示）")).doesNotThrowAnyException();
        assertThatThrownBy(() -> check.validateResultDraft("检查所见：   ")).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.draft_empty"));
        assertThatThrownBy(() -> check.validateCompletion("检查所见：双肺纹理清晰（演示）"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.required_field_missing"));
        assertThatCode(() -> check.validateCompletion("检查所见：双肺纹理清晰（演示）\n检查结论：胸部CT平扫未见明显异常（演示）"))
                .doesNotThrowAnyException();
    }

    @Test
    void labRequiresResultAndAReadableValueOrResultTerm() {
        assertThatCode(() -> lab.validateResultDraft("检验备注：待复核（演示）")).doesNotThrowAnyException();
        assertThatThrownBy(() -> lab.validateCompletion("检验备注：待复核（演示）"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.required_field_missing"));
        assertThatThrownBy(() -> lab.validateCompletion("检验结果：待复查"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.lab_value_missing"));
        assertThatCode(() -> lab.validateCompletion("检验结果：白细胞 6.8×10⁹/L，中性粒细胞 62%（演示）")).doesNotThrowAnyException();
        assertThatCode(() -> lab.validateCompletion("检验结果：阴性（演示）")).doesNotThrowAnyException();
        assertThatCode(() -> lab.validateCompletion("检验结果：negative (demo)")).doesNotThrowAnyException();
    }

    @Test
    void treatmentCompletionRequiresProcedureAndOutcome() {
        assertThatThrownBy(() -> treatment.validateCompletion("处置措施：雾化吸入 15 分钟（演示）"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.required_field_missing"));
        assertThatCode(() -> treatment.validateCompletion("处置措施：雾化吸入 15 分钟（演示）\n处置后情况：症状缓解，无不适（演示）"))
                .doesNotThrowAnyException();
    }

    @Test
    void commonFormatSafetyAndLengthRules() {
        assertThatThrownBy(() -> check.validateResultDraft("   ")).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.empty"));
        assertThatThrownBy(() -> check.validateResultDraft("没有字段标签的一行文字")).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.format_invalid"));
        assertThatThrownBy(() -> check.validateResultDraft("检验结果：不是检查字段")).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.label_invalid"));
        assertThatThrownBy(() -> check.validateResultDraft("检查所见：A\n检查所见：B")).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.label_duplicate"));
        assertThatThrownBy(() -> check.validateResultDraft("检查所见：<script>alert(1)</script>")).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.html_not_allowed"));
        String tooLong = "检查所见：" + "a".repeat(2100);
        assertThatThrownBy(() -> check.validateResultDraft(tooLong)).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.too_long"));
        String fieldTooLong = "检查所见：" + "a".repeat(1001);
        assertThatThrownBy(() -> check.validateResultDraft(fieldTooLong)).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.result.field_too_long"));
    }
}
