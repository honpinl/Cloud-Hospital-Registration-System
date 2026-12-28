package com.neusoft.his.ai.privacy;

import com.neusoft.his.ai.model.MaskResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiPrivacyMaskerTest {

    private final AiPrivacyMasker masker = new AiPrivacyMasker();

    @Test
    void masksPhoneNumberButKeepsProcessQuestion() {
        MaskResult result = masker.mask("我的手机号13800138000，挂号后怎么退号？");
        assertThat(result.maskedCount()).isEqualTo(1);
        assertThat(result.maskedText()).isEqualTo("我的手机号[PHONE_REDACTED]，挂号后怎么退号？");
        assertThat(result.maskedText()).doesNotContain("13800138000");
        assertThat(result.maskedText()).contains("退号");
    }

    @Test
    void masksIdCardBankCardAndEmail() {
        assertThat(masker.mask("证件号51010119900101001X怎么办").maskedText()).contains("[ID_REDACTED]").doesNotContain("19900101001X");
        assertThat(masker.mask("身份证510101199001010011").maskedText()).contains("[ID_REDACTED]");
        assertThat(masker.mask("银行卡6222020200112233").maskedText()).contains("[CARD_REDACTED]");
        assertThat(masker.mask("邮箱test.user@example.com").maskedText()).contains("[EMAIL_REDACTED]");
        MaskResult many = masker.mask("电话13800138000，证件51010119900101001X，邮箱a@b.com");
        assertThat(many.maskedCount()).isEqualTo(3);
        assertThat(many.maskedText()).doesNotContain("13800138000", "51010119900101001X", "a@b.com");
    }

    @Test
    void leavesTextWithoutPatternsUntouched() {
        MaskResult result = masker.mask("挂号后怎么退号？");
        assertThat(result.maskedCount()).isZero();
        assertThat(result.maskedText()).isEqualTo("挂号后怎么退号？");
        assertThat(masker.mask(null).maskedText()).isEmpty();
        assertThat(masker.mask("").maskedCount()).isZero();
    }
}
