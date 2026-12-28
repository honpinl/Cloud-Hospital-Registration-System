package com.neusoft.his.app;

import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.domain.BusinessLog;
import com.neusoft.his.mapper.BusinessLogMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 统一审计日志能力（NFR-04）：只追加，不修改、不删除；不替代业务单据状态。 */
@Service
public class BusinessLogService {

    private final BusinessLogMapper businessLogMapper;

    public BusinessLogService(BusinessLogMapper businessLogMapper) {
        this.businessLogMapper = businessLogMapper;
    }

    public void log(BusinessObjectType businessType, Long businessId, String action,
                    String fromStatus, String toStatus,
                    OperatorType operatorType, Long operatorId, String operatorName,
                    Long patientId, Long registrationId, BigDecimal amount,
                    String reason, String remark) {
        BusinessLog log = new BusinessLog();
        log.setBusinessType(businessType.name());
        log.setBusinessId(businessId);
        log.setAction(action);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setOperatorType(operatorType.name());
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setPatientId(patientId);
        log.setRegistrationId(registrationId);
        log.setAmount(amount);
        log.setReason(reason);
        log.setRemark(remark);
        log.setOccurredAt(LocalDateTime.now());
        businessLogMapper.insert(log);
    }
}
