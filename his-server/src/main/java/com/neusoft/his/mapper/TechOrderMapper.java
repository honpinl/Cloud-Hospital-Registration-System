package com.neusoft.his.mapper;

import com.neusoft.his.domain.TechOrder;
import com.neusoft.his.vo.TechOrderVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TechOrderMapper {
    int insert(TechOrder order);
    TechOrder selectById(@Param("id") Long id);
    TechOrder selectByIdForUpdate(@Param("id") Long id);
    TechOrderVO findVoById(@Param("id") Long id);
    List<TechOrderVO> listWorklist(@Param("techType") String techType,
                                   @Param("departmentId") Long departmentId,
                                   @Param("status") String status);
    /** A1报告审核：仅开单医生本人已完成待审核的医技单。 */
    List<TechOrderVO> listCompletedByDoctor(@Param("doctorId") Long doctorId);
    List<TechOrderVO> listByRegistrationId(@Param("registrationId") Long registrationId);
    /** 收费/退费联动通用更新（调用方已持有行锁与状态守卫）。 */
    int update(TechOrder order);
    /** 以下条件更新均带当前状态/执行事实守卫，影响行数不为 1 即表示并发状态变化。 */
    int voidUnpaid(TechOrder order);
    int startExecution(TechOrder order);
    int saveResultDraft(TechOrder order);
    int complete(TechOrder order);
    int markRefunded(TechOrder order);
}
