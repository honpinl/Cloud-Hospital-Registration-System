package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.PrescriptionStatus;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.SettlementSourceType;
import com.neusoft.his.domain.Drug;
import com.neusoft.his.domain.Prescription;
import com.neusoft.his.domain.PrescriptionItem;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.dto.CreatePrescriptionsCommand;
import com.neusoft.his.dto.CreateSettlementCommand;
import com.neusoft.his.dto.CreatePrescriptionsCommand.PrescriptionDraft;
import com.neusoft.his.dto.CreatePrescriptionsCommand.PrescriptionItemDraft;
import com.neusoft.his.mapper.DrugMapper;
import com.neusoft.his.mapper.PrescriptionItemMapper;
import com.neusoft.his.mapper.PrescriptionMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.SettlementMapper;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.PrescriptionVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PrescriptionAppServiceTest {

    @Mock private RegistrationMapper registrationMapper;
    @Mock private PrescriptionMapper prescriptionMapper;
    @Mock private PrescriptionItemMapper prescriptionItemMapper;
    @Mock private DrugMapper drugMapper;
    @Mock private SettlementMapper settlementMapper;
    @Mock private SettlementAppService settlementAppService;
    @Mock private NoGenerator noGenerator;
    @Mock private BusinessLogService businessLogService;
    @InjectMocks private PrescriptionAppService service;

    @BeforeEach
    void loginDoctor() {
        AuthContext.set(new AuthPrincipal(3L, "doctor01", "李医生", AuthPrincipal.CHANNEL_STAFF,
                RoleCode.OUTPATIENT_DOCTOR, 1L, List.of("doctor.workbench")));
    }

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    private Registration registration() {
        Registration registration = new Registration();
        registration.setId(1L);
        registration.setPatientId(10L);
        registration.setDoctorId(3L);
        registration.setStatus(RegistrationStatus.IN_CONSULTATION);
        return registration;
    }

    private Drug drug() {
        Drug drug = new Drug();
        drug.setId(20L);
        drug.setNameZh("测试药品");
        drug.setNameEn("Test drug");
        drug.setSpec("10mg×10片");
        drug.setUnit("盒");
        drug.setUnitPrice(new BigDecimal("12.50"));
        drug.setEnabled(true);
        drug.setStockQuantity(5);
        return drug;
    }

    @Test
    void createCalculatesSnapshotsAndDelegatesPendingSettlement() {
        Registration registration = registration();
        Drug drug = drug();
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(registration);
        when(drugMapper.selectById(20L)).thenReturn(drug);
        when(noGenerator.nextPrescriptionNo()).thenReturn("RX-TEST-0001");
        doAnswer(invocation -> {
            Prescription prescription = invocation.getArgument(0);
            prescription.setId(101L);
            return 1;
        }).when(prescriptionMapper).insert(any(Prescription.class));
        when(settlementMapper.selectBySource(SettlementSourceType.PRESCRIPTION.name(), 101L)).thenReturn(null);

        CreatePrescriptionsCommand command = new CreatePrescriptionsCommand(1L,
                List.of(new PrescriptionDraft(PaymentMethod.SIMULATED_ONLINE,
                        List.of(new PrescriptionItemDraft(20L, 2, " 口服 ", " 每次1片 ", " 每日3次 ", 3)))));

        List<PrescriptionVO> result = service.createPrescriptions(command);

        assertEquals(1, result.size());
        assertEquals(PrescriptionStatus.WAIT_PAY.name(), result.get(0).getStatus());
        assertEquals(new BigDecimal("25.00"), result.get(0).getTotalAmount());
        assertEquals(PaymentMethod.SIMULATED_ONLINE.name(), result.get(0).getSelectedPaymentMethod());
        assertNull(result.get(0).getPaymentMethod());
        assertTrue(result.get(0).isCanVoid());

        ArgumentCaptor<Prescription> prescriptionCaptor = ArgumentCaptor.forClass(Prescription.class);
        verify(prescriptionMapper).insert(prescriptionCaptor.capture());
        Prescription inserted = prescriptionCaptor.getValue();
        assertEquals(3L, inserted.getDoctorId());
        assertEquals(PaymentMethod.SIMULATED_ONLINE, inserted.getSelectedPaymentMethod());
        assertEquals(3L, inserted.getSelectedBy());
        assertEquals(new BigDecimal("25.00"), inserted.getTotalAmount());

        ArgumentCaptor<PrescriptionItem> itemCaptor = ArgumentCaptor.forClass(PrescriptionItem.class);
        verify(prescriptionItemMapper).insert(itemCaptor.capture());
        PrescriptionItem item = itemCaptor.getValue();
        assertEquals("测试药品", item.getDrugNameSnapshot());
        assertEquals("10mg×10片", item.getSpecSnapshot());
        assertEquals(new BigDecimal("12.50"), item.getUnitPriceSnapshot());
        assertEquals("口服", item.getUsageMethod());
        assertEquals(new BigDecimal("25.00"), item.getAmount());

        ArgumentCaptor<CreateSettlementCommand> settlementCaptor = ArgumentCaptor.forClass(CreateSettlementCommand.class);
        verify(settlementAppService).createPendingSettlement(settlementCaptor.capture(), eq(OperatorType.STAFF),
                eq(3L), eq("李医生"));
        CreateSettlementCommand settlement = settlementCaptor.getValue();
        assertEquals(SettlementSourceType.PRESCRIPTION, settlement.sourceType());
        assertEquals(101L, settlement.sourceId());
        assertEquals(new BigDecimal("25.00"), settlement.receivableAmount());
        assertEquals(1, settlement.items().size());
        verify(businessLogService).log(eq(BusinessObjectType.PRESCRIPTION), eq(101L), eq("CREATE"),
                eq(null), eq("WAIT_PAY"), eq(OperatorType.STAFF), eq(3L), eq("李医生"),
                eq(10L), eq(1L), eq(new BigDecimal("25.00")), eq(null), any(String.class));
    }

    @Test
    void insuranceCardDemoCanBeSelectedByDoctorWithoutCollectingPayment() {
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(registration());
        when(drugMapper.selectById(20L)).thenReturn(drug());
        when(noGenerator.nextPrescriptionNo()).thenReturn("RX-TEST-INSURANCE");
        doAnswer(invocation -> {
            Prescription prescription = invocation.getArgument(0);
            prescription.setId(102L);
            return 1;
        }).when(prescriptionMapper).insert(any(Prescription.class));
        when(settlementMapper.selectBySource(SettlementSourceType.PRESCRIPTION.name(), 102L)).thenReturn(null);
        CreatePrescriptionsCommand command = new CreatePrescriptionsCommand(1L,
                List.of(new PrescriptionDraft(PaymentMethod.MEDICAL_INSURANCE_CARD_DEMO,
                        List.of(new PrescriptionItemDraft(20L, 1, "口服", "1片", "每日1次", 1)))));
        List<PrescriptionVO> result = service.createPrescriptions(command);
        assertEquals(1, result.size());
        assertEquals(PrescriptionStatus.WAIT_PAY.name(), result.get(0).getStatus());
        assertEquals(PaymentMethod.MEDICAL_INSURANCE_CARD_DEMO.name(), result.get(0).getSelectedPaymentMethod());
        // 医生只记录患者所选方式，不实际收款；实际医保卡收费必须由收费员模拟读卡成功取得授权。
        assertNull(result.get(0).getPaymentMethod());
        verify(prescriptionMapper).insert(any(Prescription.class));
        verify(settlementAppService).createPendingSettlement(any(), eq(OperatorType.STAFF), eq(3L), eq("李医生"));
        verify(settlementAppService, never()).pay(anyLong(), any());
    }

    @Test
    void disabledDrugOrEmptyItemsNeverCreatePartialBusinessRecords() {
        Registration registration = registration();
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(registration);
        Drug disabled = drug();
        disabled.setEnabled(false);
        when(drugMapper.selectById(20L)).thenReturn(disabled);
        CreatePrescriptionsCommand disabledDrug = new CreatePrescriptionsCommand(1L,
                List.of(new PrescriptionDraft(PaymentMethod.SIMULATED_CASH,
                        List.of(new PrescriptionItemDraft(20L, 1, "口服", "1片", "每日1次", 1)))));
        BusinessException e = assertThrows(BusinessException.class, () -> service.createPrescriptions(disabledDrug));
        assertEquals("prescription.drug.unavailable", e.getMessageKey());
        verify(prescriptionMapper, never()).insert(any());
        verify(settlementAppService, never()).createPendingSettlement(any(), any(), anyLong(), any());

        CreatePrescriptionsCommand noItems = new CreatePrescriptionsCommand(1L,
                List.of(new PrescriptionDraft(PaymentMethod.SIMULATED_CASH, List.of())));
        BusinessException empty = assertThrows(BusinessException.class, () -> service.createPrescriptions(noItems));
        assertEquals("prescription.items.empty", empty.getMessageKey());
        verify(noGenerator, never()).nextPrescriptionNo();
    }

    @Test
    void completedVisitRejectsOpeningPrescription() {
        Registration registration = registration();
        registration.setStatus(RegistrationStatus.COMPLETED);
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(registration);
        CreatePrescriptionsCommand command = new CreatePrescriptionsCommand(1L,
                List.of(new PrescriptionDraft(PaymentMethod.SIMULATED_CASH,
                        List.of(new PrescriptionItemDraft(20L, 1, "口服", "1片", "每日1次", 1)))));
        BusinessException e = assertThrows(BusinessException.class, () -> service.createPrescriptions(command));
        assertEquals("outpatient.visit.notInConsultation", e.getMessageKey());
        verify(prescriptionMapper, never()).insert(any());
    }
}
