package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.VisitGuideStepVO;
import com.neusoft.his.vo.VisitGuideVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * P1-A FR-16：模拟场景就医位置指引。业务节点（本人、科室、医生、挂号时段）读自真实挂号记录；
 * 院区/楼层/房间为固定教学模拟数据，不调用地图、不采集实时定位、不声称院内导航。
 */
@Service
public class VisitGuideAppService {
    private static final String DEMO_CAMPUS_ZH = "东软云医院·教学模拟院区";
    private static final String DEMO_CAMPUS_EN = "Dongruan Cloud Hospital · simulated teaching campus";
    private static final Map<Long, Place> PLACES = Map.of(
            1L, new Place("门诊楼", "Outpatient Building", "1层", "1F", "A区", "Area A", "101诊室", "Room 101"),
            2L, new Place("门诊楼", "Outpatient Building", "2层", "2F", "B区", "Area B", "205诊室", "Room 205"),
            3L, new Place("门诊楼", "Outpatient Building", "3层", "3F", "C区", "Area C", "310诊室", "Room 310"),
            4L, new Place("医技楼", "Diagnostics Building", "1层", "1F", "检查区", "Imaging Area", "放射检查登记窗口", "Radiology Reception"),
            5L, new Place("医技楼", "Diagnostics Building", "2层", "2F", "检验区", "Laboratory Area", "标本采集登记窗口", "Specimen Collection Reception"),
            6L, new Place("门诊楼", "Outpatient Building", "2层", "2F", "处置区", "Treatment Area", "门诊处置室", "Outpatient Treatment Room"),
            7L, new Place("门诊楼", "Outpatient Building", "1层", "1F", "药房区", "Pharmacy Area", "门诊药房取药窗口", "Outpatient Pharmacy Pick-up"),
            8L, new Place("门诊楼", "Outpatient Building", "1层", "1F", "收费区", "Cashier Area", "挂号收费窗口", "Registration & Cashier Windows")
    );

    private final RegistrationMapper registrationMapper;
    private final PatientMapper patientMapper;

    public VisitGuideAppService(RegistrationMapper registrationMapper, PatientMapper patientMapper) {
        this.registrationMapper = registrationMapper;
        this.patientMapper = patientMapper;
    }

    public VisitGuideVO getForPublicRegistration(Long registrationId) {
        AuthPrincipal principal = AuthContext.requirePublic();
        Registration r = registrationMapper.selectById(registrationId);
        if (r == null) throw BusinessException.badRequest("registration.notFound");
        Patient patient = patientMapper.selectById(r.getPatientId());
        if (patient == null || patient.getPatientAccountId() == null || !patient.getPatientAccountId().equals(principal.getId())) {
            throw BusinessException.forbidden("registration.notOwned");
        }
        Place place = PLACES.get(r.getDepartmentId());
        if (place == null) {
            return new VisitGuideVO(true, false, r.getId(), r.getRegistrationNo(), r.getDepartmentNameZh(),
                    r.getDepartmentNameEn(), r.getDoctorNameZh(), r.getDoctorNameEn(),
                    DateFormats.format(r.getScheduleWorkDate()), r.getSchedulePeriod(), DEMO_CAMPUS_ZH, DEMO_CAMPUS_EN,
                    null, null, null, null, null, null, null, null, null, null,
                    "guide.locationUnavailable", List.of());
        }
        String arrival = visitPhase(r.getStatus() == null ? "" : r.getStatus().name());
        List<VisitGuideStepVO> steps = List.of(
                new VisitGuideStepVO(1, "从教学模拟院区主入口进入，前往" + place.buildingZh + "。",
                        "Enter the simulated campus main entrance and go to the " + place.buildingEn + "."),
                new VisitGuideStepVO(2, "到" + place.floorZh + place.areaZh + "，寻找" + place.roomZh + "（" + place.areaEn + " · " + place.roomEn + "）。",
                        "Go to " + place.floorEn + ", " + place.areaEn + " and find " + place.roomEn + "."),
                new VisitGuideStepVO(3, "到" + place.roomZh + "候诊区，向分诊台或自助机出示挂号信息并留意叫号。" + arrival,
                        "At the waiting area near " + place.roomEn + ", show your registration at the triage desk or kiosk and watch for your queue number. " + arrivalEn(r.getStatus() == null ? "" : r.getStatus().name()))
        );
        return new VisitGuideVO(true, true, r.getId(), r.getRegistrationNo(),
                r.getDepartmentNameZh(), r.getDepartmentNameEn(), r.getDoctorNameZh(), r.getDoctorNameEn(),
                DateFormats.format(r.getScheduleWorkDate()), r.getSchedulePeriod(), DEMO_CAMPUS_ZH, DEMO_CAMPUS_EN,
                place.buildingZh, place.buildingEn, place.floorZh, place.floorEn, place.areaZh, place.areaEn,
                place.roomZh, place.roomEn, null, null, null, steps);
    }

    private static String visitPhase(String status) {
        return switch (status) {
            case "RESERVED" -> "线上预约请按挂号时段提前到院，在窗口办理取号/缴费。";
            case "WAIT_PAY" -> "如为窗口挂号，请先按现场流程缴纳挂号费。";
            case "WAIT_CONSULTATION" -> "当前为待诊，请在该诊室外候诊。";
            case "IN_CONSULTATION" -> "当前为就诊中，请按医生指引完成检查/缴费。";
            case "COMPLETED" -> "本次就诊已完成，就诊路线仅供回看。";
            case "CANCELLED" -> "该挂号已取消，路线仅供回看，请勿凭此候诊。";
            default -> "";
        };
    }

    private static String arrivalEn(String status) {
        return switch (status) {
            case "RESERVED" -> "Online booking: arrive in your time slot and collect your ticket/pay at the window.";
            case "WAIT_PAY" -> "If you registered at the window, pay the registration fee first.";
            case "WAIT_CONSULTATION" -> "You are waiting for consultation. Please wait outside this room.";
            case "IN_CONSULTATION" -> "You are in consultation. Follow your doctor's instructions.";
            case "COMPLETED" -> "This visit is complete; this route is for reference only.";
            case "CANCELLED" -> "This registration was cancelled; the route is for reference only.";
            default -> "";
        };
    }

    private record Place(String buildingZh, String buildingEn, String floorZh, String floorEn, String areaZh,
                         String areaEn, String roomZh, String roomEn) {
    }
}
