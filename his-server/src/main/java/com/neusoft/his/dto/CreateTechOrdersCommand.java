package com.neusoft.his.dto;

import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.TechOrderType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

/**
 * 开立一张或多张医技申请（WF-CLIN-03 / FR-30 / BR-18）。
 * 每张申请只对应一个医技类型和一个执行科室（由所选项目推导）；
 * 每张申请都必须记录医生询问患者后选定的支付方式。
 */
public class CreateTechOrdersCommand {

    @NotNull(message = "registrationId 必填")
    private Long registrationId;

    @NotEmpty(message = "至少开立一张医技申请")
    @Size(max = 20, message = "一次最多开立 20 张医技申请")
    private List<@Valid OrderLine> orders = new ArrayList<>();

    public Long getRegistrationId() {
        return registrationId;
    }

    public void setRegistrationId(Long registrationId) {
        this.registrationId = registrationId;
    }

    public List<OrderLine> getOrders() {
        return orders;
    }

    public void setOrders(List<OrderLine> orders) {
        this.orders = orders;
    }

    public static class OrderLine {

        @NotNull(message = "techType 必填")
        private TechOrderType techType;

        @NotNull(message = "paymentMethod 必填：须先询问患者再选择支付方式")
        private PaymentMethod paymentMethod;

        @NotEmpty(message = "每张医技申请至少包含一个项目")
        @Size(max = 20, message = "单张申请最多 20 个明细")
        private List<@Valid ItemLine> items = new ArrayList<>();

        public TechOrderType getTechType() {
            return techType;
        }

        public void setTechType(TechOrderType techType) {
            this.techType = techType;
        }

        public PaymentMethod getPaymentMethod() {
            return paymentMethod;
        }

        public void setPaymentMethod(PaymentMethod paymentMethod) {
            this.paymentMethod = paymentMethod;
        }

        public List<ItemLine> getItems() {
            return items;
        }

        public void setItems(List<ItemLine> items) {
            this.items = items;
        }
    }

    public static class ItemLine {

        @NotNull(message = "techItemId 必填")
        private Long techItemId;

        @NotNull(message = "quantity 必填")
        @Min(value = 1, message = "数量须为 1～99 的整数")
        @Max(value = 99, message = "数量须为 1～99 的整数")
        private Integer quantity = 1;

        public Long getTechItemId() {
            return techItemId;
        }

        public void setTechItemId(Long techItemId) {
            this.techItemId = techItemId;
        }

        public Integer getQuantity() {
            return quantity;
        }

        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }
    }
}
