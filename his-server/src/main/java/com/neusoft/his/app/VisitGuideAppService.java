package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.RealHospital;
import com.neusoft.his.domain.RealHospitalDepartment;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.RealHospitalMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.VisitGuideStepVO;
import com.neusoft.his.vo.VisitGuideVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * P1-A FR-16：就医位置指引。业务节点（本人、科室、医生、挂号时段）读自本人挂号记录。
 * 新挂号关联龙泉驿区真实医院公开科室：仅当医院官网公开了该科固定位置时才展示参考位置（标注来源为医院官网公开信息），
 * 具体诊室以现场为准；医生/排班/号源为教学模拟，不代表医院真实出诊。
 * 历史未关联医院的教学挂号保留“历史教学模拟”占位说明，不再展示虚构医院院区作为真实医院。
 */
@Service
public class VisitGuideAppService {
    private static final String LEGACY_CAMPUS_ZH = "东软云医院·教学模拟（历史教学数据，非真实院区）";
    private static final String LEGACY_CAMPUS_EN = "Dongruan Cloud Hospital · teaching simulation (legacy demo data, not a real campus)";
    private static final Map<Long, Place> LEGACY_PLACES = Map.of(
            1L, new Place("门诊楼", "Outpatient Building", "1层", "1F", "A区", "Area A", "101诊室（教学模拟）", "Room 101 (simulated)"),
            2L, new Place("门诊楼", "Outpatient Building", "2层", "2F", "B区", "Area B", "205诊室（教学模拟）", "Room 205 (simulated)"),
            3L, new Place("门诊楼", "Outpatient Building", "3层", "3F", "C区", "Area C", "310诊室（教学模拟）", "Room 310 (simulated)"),
            4L, new Place("医技楼", "Diagnostics Building", "1层", "1F", "检查区", "Imaging Area", "放射检查登记窗口", "Radiology Reception"),
            5L, new Place("医技楼", "Diagnostics Building", "2层", "2F", "检验区", "Laboratory Area", "标本采集登记窗口", "Specimen Collection Reception"),
            6L, new Place("门诊楼", "Outpatient Building", "2层", "2F", "处置区", "Treatment Area", "门诊处置室", "Outpatient Treatment Room"),
            7L, new Place("门诊楼", "Outpatient Building", "1层", "1F", "药房区", "Pharmacy Area", "门诊药房取药窗口", "Outpatient Pharmacy Pick-up"),
            8L, new Place("门诊楼", "Outpatient Building", "1层", "1F", "收费区", "Cashier Area", "挂号收费窗口", "Registration & Cashier Windows")
    );

    private final RegistrationMapper registrationMapper;
    private final PatientMapper patientMapper;
    private final RealHospitalMapper realHospitalMapper;

    public VisitGuideAppService(RegistrationMapper registrationMapper, PatientMapper patientMapper,
                                RealHospitalMapper realHospitalMapper) {
        this.registrationMapper = registrationMapper;
        this.patientMapper = patientMapper;
        this.realHospitalMapper = realHospitalMapper;
    }

    public VisitGuideVO getForPublicRegistration(Long registrationId) {
        AuthPrincipal principal = AuthContext.requirePublic();
        Registration r = registrationMapper.selectById(registrationId);
        if (r == null) throw BusinessException.badRequest("registration.notFound");
        Patient patient = patientMapper.selectById(r.getPatientId());
        if (patient == null || patient.getPatientAccountId() == null || !patient.getPatientAccountId().equals(principal.getId())) {
            throw BusinessException.forbidden("registration.notOwned");
        }
        RealHospital hospital = r.getRealHospitalId() == null ? null : realHospitalMapper.selectById(r.getRealHospitalId());
        if (hospital != null) {
            RealHospitalDepartment dept = r.getRealDepartmentId() == null ? null
                    : realHospitalMapper.selectDepartmentById(r.getRealDepartmentId());
            return realHospitalGuide(r, hospital, dept);
        }
        return legacyGuide(r);
    }

    /** 关联龙泉驿区真实医院公开科室的新挂号：位置有官网公开依据才展示，并明确标注教学模拟。 */
    private VisitGuideVO realHospitalGuide(Registration r, RealHospital hospital, RealHospitalDepartment dept) {
        String hospitalEn = hospital.getNameEn() == null || hospital.getNameEn().isBlank()
                ? hospital.getNameZh() : hospital.getNameEn();
        String addressEn = hospital.getAddressEn() == null || hospital.getAddressEn().isBlank()
                ? hospital.getAddressZh() : hospital.getAddressEn();
        String campusZh = hospital.getNameZh() + "（医院信息来自官网公开资料；挂号与排班为教学模拟）";
        String campusEn = hospitalEn + " (hospital information from official public sources; booking and schedules are a teaching simulation)";
        if (dept == null || !Boolean.TRUE.equals(dept.getLocationPublished())) {
            return new VisitGuideVO(true, false, r.getId(), r.getRegistrationNo(), r.getDepartmentNameZh(),
                    r.getDepartmentNameEn(), r.getDoctorNameZh(), r.getDoctorNameEn(),
                    DateFormats.format(r.getScheduleWorkDate()), r.getSchedulePeriod(), campusZh, campusEn,
                    null, null, null, null, null, null, null, null, null, null,
                    "guide.locationUnavailable", List.of());
        }
        String buildingZh = dept.getBuildingZh() == null ? "医院相应楼栋" : dept.getBuildingZh();
        String buildingEn = dept.getBuildingEn() == null ? "the relevant hospital building" : dept.getBuildingEn();
        String floorZh = dept.getFloorZh() == null ? "" : dept.getFloorZh();
        String floorEn = dept.getFloorEn() == null ? "" : dept.getFloorEn();
        String areaZh = dept.getAreaZh() == null ? dept.getNameZh() : dept.getAreaZh();
        String areaEn = dept.getAreaEn() == null ? dept.getNameEn() == null ? dept.getNameZh() : dept.getNameEn() : dept.getAreaEn();
        String placeZh = (floorZh + " " + areaZh).trim();
        String placeEn = (floorEn + ", " + areaEn).trim();
        String roomZh = "具体诊室以现场挂号单、叫号屏和分诊台安排为准";
        String roomEn = "Exact room follows your appointment slip, queue screen and triage staff";
        List<VisitGuideStepVO> steps = new ArrayList<>();
        steps.add(new VisitGuideStepVO(1,
                "前往" + hospital.getNameZh() + "（" + hospital.getAddressZh() + "）。位置来自医院官网公开信息，仅供参考；本挂号及医生排班为教学模拟，不是医院官方挂号。",
                "Go to " + hospitalEn + " (" + addressEn + "). The location comes from official public hospital information and is for reference only; this booking and doctor schedule are a teaching simulation, not an official hospital appointment."));
        steps.add(new VisitGuideStepVO(2,
                "进入" + buildingZh + "，前往" + placeZh + "（官网公开位置，具体诊室以现场为准）。",
                "Enter " + buildingEn + " and go to " + placeEn + " (published location; the exact room follows on-site signs)."));
        steps.add(new VisitGuideStepVO(3,
                "到" + placeZh + "分诊台或候诊区出示挂号信息并留意叫号；该号源为教学模拟，不代表医院真实出诊安排。",
                "At the triage desk or waiting area of " + placeEn + ", show your registration and watch for your queue number; this slot is a teaching simulation, not the hospital's real outpatient schedule."));
        return new VisitGuideVO(true, true, r.getId(), r.getRegistrationNo(), r.getDepartmentNameZh(),
                r.getDepartmentNameEn(), r.getDoctorNameZh(), r.getDoctorNameEn(),
                DateFormats.format(r.getScheduleWorkDate()), r.getSchedulePeriod(), campusZh, campusEn,
                buildingZh, buildingEn, floorZh, floorEn, areaZh, areaEn, roomZh, roomEn, null, null,
                "guide.locationUnavailable", steps);
    }

    /** 历史教学模拟挂号（未关联真实医院）：保留模拟占位，不退化成虚构医院院区。 */
    private VisitGuideVO legacyGuide(Registration r) {
        Place place = LEGACY_PLACES.get(r.getDepartmentId());
        if (place == null) {
            return new VisitGuideVO(true, false, r.getId(), r.getRegistrationNo(), r.getDepartmentNameZh(),
                    r.getDepartmentNameEn(), r.getDoctorNameZh(), r.getDoctorNameEn(),
                    DateFormats.format(r.getScheduleWorkDate()), r.getSchedulePeriod(), LEGACY_CAMPUS_ZH, LEGACY_CAMPUS_EN,
                    null, null, null, null, null, null, null, null, null, null,
                    "guide.legacyLocationUnavailable", List.of());
        }
        String arrival = visitPhase(r.getStatus() == null ? "" : r.getStatus().name());
        List<VisitGuideStepVO> steps = List.of(
                new VisitGuideStepVO(1, "从历史教学模拟入口进入，前往" + place.buildingZh + "。",
                        "Enter through the legacy teaching-simulation entrance and go to the " + place.buildingEn + "."),
                new VisitGuideStepVO(2, "到" + place.floorZh + place.areaZh + "，寻找" + place.roomZh + "。",
                        "Go to " + place.floorEn + ", " + place.areaEn + " and find " + place.roomEn + "."),
                new VisitGuideStepVO(3, "到" + place.roomZh + "候诊区，向分诊台或自助机出示挂号信息并留意叫号。" + arrival,
                        "At the waiting area near " + place.roomEn + ", show your registration at the triage desk or kiosk and watch for your queue number. " + arrivalEn(r.getStatus() == null ? "" : r.getStatus().name()))
        );
        return new VisitGuideVO(true, true, r.getId(), r.getRegistrationNo(),
                r.getDepartmentNameZh(), r.getDepartmentNameEn(), r.getDoctorNameZh(), r.getDoctorNameEn(),
                DateFormats.format(r.getScheduleWorkDate()), r.getSchedulePeriod(), LEGACY_CAMPUS_ZH, LEGACY_CAMPUS_EN,
                place.buildingZh, place.buildingEn, place.floorZh, place.floorEn, place.areaZh, place.areaEn,
                place.roomZh, place.roomEn, null, null, "guide.locationUnavailable", steps);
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
