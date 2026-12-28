package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.TechOrderType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TechItemTest {

    private TechItem validItem() {
        TechItem item = new TechItem();
        item.setItemCode("CHECK-CT-CHEST");
        item.setTechType(TechOrderType.CHECK);
        item.setDepartmentId(4L);
        item.setNameZh("胸部CT平扫");
        item.setNameEn("Chest CT Plain Scan");
        item.setUnitPrice(new BigDecimal("120.00"));
        item.setEnabled(true);
        return item;
    }

    private String keyOf(Throwable ex) {
        return ((BusinessException) ex).getMessageKey();
    }

    @Test
    void validItemAndHisSeedCodesPass() {
        assertThatCode(() -> validItem().validate()).doesNotThrowAnyException();
        for (String code : new String[]{"CHECK-US-ABD", "LAB-CBC", "LAB-LFT", "TREAT-DEBRIDE", "TREAT-NEB"}) {
            TechItem item = validItem();
            item.setItemCode(code);
            assertThatCode(item::validate).doesNotThrowAnyException();
        }
    }

    @Test
    void rejectsInvalidCode() {
        TechItem item = validItem();
        item.setItemCode("ct01");
        assertThatThrownBy(item::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.code_invalid"));
        TechItem tooLong = validItem();
        tooLong.setItemCode("CHECK-" + "A".repeat(30));
        assertThatThrownBy(tooLong::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.code_invalid"));
    }

    @Test
    void rejectsMissingTypeAndDepartment() {
        TechItem noType = validItem();
        noType.setTechType(null);
        assertThatThrownBy(noType::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.type_required"));
        TechItem noDept = validItem();
        noDept.setDepartmentId(null);
        assertThatThrownBy(noDept::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.department_required"));
    }

    @Test
    void rejectsBlankOrControlCharNames() {
        TechItem blankZh = validItem();
        blankZh.setNameZh(" ");
        assertThatThrownBy(blankZh::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.name_zh_invalid"));
        TechItem blankEn = validItem();
        blankEn.setNameEn("");
        assertThatThrownBy(blankEn::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.name_en_invalid"));
        TechItem control = validItem();
        control.setNameZh("胸\u0007部CT");
        assertThatThrownBy(control::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.name_invalid"));
    }

    @Test
    void rejectsInvalidPrice() {
        TechItem negative = validItem();
        negative.setUnitPrice(new BigDecimal("-0.01"));
        assertThatThrownBy(negative::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.price_invalid"));
        TechItem tooPrecise = validItem();
        tooPrecise.setUnitPrice(new BigDecimal("10.123"));
        assertThatThrownBy(tooPrecise::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.price_invalid"));
        TechItem nullPrice = validItem();
        nullPrice.setUnitPrice(null);
        assertThatThrownBy(nullPrice::validate).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.item.price_invalid"));
    }
}
