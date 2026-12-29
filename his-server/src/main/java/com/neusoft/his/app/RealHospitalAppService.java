package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.RealHospital;
import com.neusoft.his.domain.RealHospitalDepartment;
import com.neusoft.his.mapper.RealHospitalMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.RealHospitalDepartmentVO;
import com.neusoft.his.vo.RealHospitalDetailVO;
import com.neusoft.his.vo.RealHospitalVO;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

/**
 * 成都真实医院参考（方案A试点）：只读官方公开医院、科室与院内位置。
 * 仅作就医指引参考，不代表医院官方挂号；不参与号源、挂号或写库。
 */
@Service
public class RealHospitalAppService {

    private static final double EARTH_RADIUS_KM = 6371.0088;

    private final RealHospitalMapper realHospitalMapper;

    public RealHospitalAppService(RealHospitalMapper realHospitalMapper) {
        this.realHospitalMapper = realHospitalMapper;
    }

    public List<RealHospitalVO> list(Double lat, Double lng) {
        boolean hasLat = lat != null;
        boolean hasLng = lng != null;
        if (hasLat != hasLng) {
            throw BusinessException.badRequest("hospital.location.invalid");
        }
        boolean locate = hasLat;
        if (locate && (!validLat(lat) || !validLng(lng))) {
            throw BusinessException.badRequest("hospital.location.invalid");
        }
        List<RealHospitalVO> list = realHospitalMapper.listEnabled().stream()
                .map(h -> toVO(h, locate ? haversineKm(
                        lat, lng, h.getLatitude().doubleValue(), h.getLongitude().doubleValue()) : null))
                .toList();
        if (!locate) return list;
        return list.stream()
                .sorted(Comparator.comparing(RealHospitalVO::distanceKm)
                        .thenComparing(RealHospitalVO::displayOrder)
                        .thenComparing(RealHospitalVO::id))
                .toList();
    }

    public RealHospitalDetailVO detail(Long id) {
        if (id == null) throw BusinessException.badRequest("realHospital.notFound");
        RealHospital hospital = realHospitalMapper.selectById(id);
        if (hospital == null) throw BusinessException.badRequest("realHospital.notFound");
        List<RealHospitalDepartmentVO> departments = realHospitalMapper.listDepartmentsByHospitalId(id).stream()
                .map(RealHospitalAppService::toDepartmentVO)
                .toList();
        return new RealHospitalDetailVO(toVO(hospital, null), departments);
    }

    private static RealHospitalVO toVO(RealHospital h, Double rawDistanceKm) {
        Double distanceKm = rawDistanceKm == null ? null : Math.round(rawDistanceKm * 100.0) / 100.0;
        return new RealHospitalVO(h.getId(), h.getHospitalCode(), h.getNameZh(), h.getNameEn(),
                h.getGradeCode(), h.getGradeLabelZh(), h.getGradeLabelEn(), h.getDistrict(),
                h.getAddressZh(), h.getAddressEn(), h.getPhone(),
                h.getLongitude().doubleValue(), h.getLatitude().doubleValue(),
                h.getIntroZh(), h.getIntroEn(), h.getOfficialWebsite(), h.getSourceUrl(), h.getSourceName(),
                DateFormats.format(h.getVerifiedAt()),
                h.getDisplayOrder() == null ? 0 : h.getDisplayOrder(),
                h.getDepartmentCount() == null ? 0 : h.getDepartmentCount(), distanceKm);
    }

    private static RealHospitalDepartmentVO toDepartmentVO(RealHospitalDepartment d) {
        return new RealHospitalDepartmentVO(d.getId(), d.getHospitalId(), d.getNameZh(), d.getNameEn(),
                d.getCategoryZh(), d.getCategoryEn(), d.getBuildingZh(), d.getBuildingEn(),
                d.getFloorZh(), d.getFloorEn(), d.getAreaZh(), d.getAreaEn(),
                d.getLocationNoteZh(), d.getLocationNoteEn(),
                Boolean.TRUE.equals(d.getLocationPublished()), d.getSourceUrl(),
                DateFormats.format(d.getVerifiedAt()));
    }

    static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    private static boolean validLat(Double lat) {
        return lat != null && !lat.isNaN() && !lat.isInfinite() && lat >= -90.0 && lat <= 90.0;
    }

    private static boolean validLng(Double lng) {
        return lng != null && !lng.isNaN() && !lng.isInfinite() && lng >= -180.0 && lng <= 180.0;
    }
}
