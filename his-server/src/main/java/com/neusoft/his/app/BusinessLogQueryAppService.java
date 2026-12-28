package com.neusoft.his.app;

import com.neusoft.his.domain.BusinessLog;
import com.neusoft.his.mapper.BusinessLogMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.PageResult;
import com.neusoft.his.vo.BusinessLogVO;
import org.springframework.stereotype.Service;

import java.util.List;

/** ROOT 只读审计日志查询（NFR-04）；日志只追加，不提供修改/删除接口。 */
@Service
public class BusinessLogQueryAppService {

    private final BusinessLogMapper businessLogMapper;

    public BusinessLogQueryAppService(BusinessLogMapper businessLogMapper) {
        this.businessLogMapper = businessLogMapper;
    }

    public PageResult<BusinessLogVO> page(String businessType, Long businessId, Long registrationId,
                                          String keyword, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 200);
        String type = trimToNull(businessType);
        String kw = trimToNull(keyword);
        long total = businessLogMapper.count(type, businessId, registrationId, kw);
        List<BusinessLogVO> list = businessLogMapper.list(type, businessId, registrationId, kw,
                        (safePage - 1) * safeSize, safeSize)
                .stream().map(BusinessLogQueryAppService::toVO).toList();
        return new PageResult<>(list, total);
    }

    private static BusinessLogVO toVO(BusinessLog log) {
        return new BusinessLogVO(log.getId(), log.getBusinessType(), log.getBusinessId(), log.getAction(),
                log.getFromStatus(), log.getToStatus(), log.getOperatorType(), log.getOperatorId(),
                log.getOperatorName(), log.getPatientId(), log.getRegistrationId(), log.getAmount(),
                log.getReason(), log.getRemark(), DateFormats.format(log.getOccurredAt()));
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
