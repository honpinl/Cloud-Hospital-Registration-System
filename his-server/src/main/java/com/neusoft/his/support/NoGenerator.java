package com.neusoft.his.support;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

/** 业务单号生成：前缀 + 毫秒时间戳 + 3 位循环序号；数据库唯一约束兜底。 */
@Component
public class NoGenerator {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private final AtomicInteger counter = new AtomicInteger(0);

    private String next(String prefix) {
        int seq = Math.floorMod(counter.getAndIncrement(), 1000);
        return prefix + LocalDateTime.now().format(FORMATTER) + String.format("%03d", seq);
    }

    public String nextRegistrationNo() { return next("REG"); }
    public String nextSettlementNo() { return next("STL"); }
    public String nextReceiptNo() { return next("RCP"); }
    public String nextPatientNo() { return next("P"); }
    public String nextStaffNo() { return next("S"); }
    /** 处方号：RX + 毫秒时间戳 + 3 位循环序号（与种子 RX-DEMO-xxxx 前缀一致）。 */
    public String nextPrescriptionNo() { return next("RX"); }
    /** 医技申请号：TO- + 毫秒时间戳 + 3 位循环序号（与种子 TO-DEMO-xxxx 前缀一致）。 */
    public String nextTechOrderNo() { return next("TO-"); }
    public String nextDispenseNo() { return next("DSP"); }
    public String nextReturnOrderNo() { return next("RO"); }
    /** P1-A 模拟短信发送记录号。 */
    public String nextNotificationNo() { return next("SMS"); }
    /** P1-A 退费异常复核单号。 */
    public String nextRefundExceptionNo() { return next("RFE"); }
    /** P1-B 非患者原因替诊告知单号。 */
    public String nextReplacementOfferNo() { return next("RPO"); }
    /** P2教学模拟优待申请号。 */
    public String nextPriorityApplicationNo() { return next("PRI"); }
}
