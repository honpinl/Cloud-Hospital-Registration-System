package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.Hospital;
import com.neusoft.his.domain.HospitalAnnouncement;
import com.neusoft.his.mapper.HospitalMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.HospitalAnnouncementVO;
import com.neusoft.his.vo.HospitalDetailVO;
import com.neusoft.his.vo.HospitalVO;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

/** 公众端院区导航：院区列表（可选按直线距离排序）与院区详情/消息，只读。 */
@Service
public class HospitalAppService {

    private static final double EARTH_RADIUS_KM = 6371.0088;

    private final HospitalMapper hospitalMapper;

    public HospitalAppService(HospitalMapper hospitalMapper) {
        this.hospitalMapper = hospitalMapper;
    }

    public List<HospitalVO> listHospitals(Double lat, Double lng) {
        boolean hasLat = lat != null;
        boolean hasLng = lng != null;
        if (hasLat != hasLng) {
            throw BusinessException.badRequest("hospital.location.invalid");
        }
        boolean locate = hasLat;
        if (locate && (!validLat(lat) || !validLng(lng))) {
            throw BusinessException.badRequest("hospital.location.invalid");
        }
        List<HospitalVO> list = hospitalMapper.listEnabled().stream()
                .map(h -> toVO(h, locate ? haversineKm(lat, lng, h.getLatitude().doubleValue(), h.getLongitude().doubleValue()) : null))
                .toList();
        if (!locate) {
            return list;
        }
        return list.stream()
                .sorted(Comparator.comparing(HospitalVO::distanceKm)
                        .thenComparing(HospitalVO::displayOrder)
                        .thenComparing(HospitalVO::id))
                .toList();
    }

    public HospitalDetailVO getHospitalDetail(Long id) {
        if (id == null) {
            throw BusinessException.badRequest("hospital.notFound");
        }
        Hospital hospital = hospitalMapper.selectById(id);
        if (hospital == null) {
            throw BusinessException.badRequest("hospital.notFound");
        }
        List<HospitalAnnouncementVO> announcements = hospitalMapper.listAnnouncementsByHospitalId(id).stream()
                .map(HospitalAppService::toAnnouncementVO)
                .toList();
        return new HospitalDetailVO(toVO(hospital, null), announcements);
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

    private static HospitalVO toVO(Hospital h, Double rawDistanceKm) {
        Double distanceKm = rawDistanceKm == null ? null : Math.round(rawDistanceKm * 100.0) / 100.0;
        return new HospitalVO(h.getId(), h.getHospitalCode(), h.getNameZh(), h.getNameEn(), h.getDistrict(),
                h.getAddressZh(), h.getAddressEn(), h.getPhone(),
                h.getLongitude().doubleValue(), h.getLatitude().doubleValue(),
                h.getIntroZh(), h.getIntroEn(),
                h.getDisplayOrder() == null ? 0 : h.getDisplayOrder(), distanceKm);
    }

    private static HospitalAnnouncementVO toAnnouncementVO(HospitalAnnouncement a) {
        return new HospitalAnnouncementVO(a.getId(), a.getCategory(), a.getTitleZh(), a.getTitleEn(),
                a.getContentZh(), a.getContentEn(), DateFormats.format(a.getPublishedAt()));
    }

    private static boolean validLat(Double lat) {
        return lat != null && !lat.isNaN() && !lat.isInfinite() && lat >= -90.0 && lat <= 90.0;
    }

    private static boolean validLng(Double lng) {
        return lng != null && !lng.isNaN() && !lng.isInfinite() && lng >= -180.0 && lng <= 180.0;
    }
}
