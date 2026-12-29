package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.Hospital;
import com.neusoft.his.domain.HospitalAnnouncement;
import com.neusoft.his.mapper.HospitalMapper;
import com.neusoft.his.vo.HospitalDetailVO;
import com.neusoft.his.vo.HospitalVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HospitalAppServiceTest {

    @Mock private HospitalMapper hospitalMapper;
    @InjectMocks private HospitalAppService service;

    private static Hospital hospital(long id, String code, String nameZh, double lng, double lat, int order) {
        Hospital h = new Hospital();
        h.setId(id);
        h.setHospitalCode(code);
        h.setNameZh(nameZh);
        h.setNameEn(nameZh + " EN");
        h.setDistrict("成都市");
        h.setAddressZh("地址" + id);
        h.setAddressEn("Address " + id);
        h.setPhone("028-8600-100" + id);
        h.setLongitude(BigDecimal.valueOf(lng));
        h.setLatitude(BigDecimal.valueOf(lat));
        h.setIntroZh("简介" + id);
        h.setIntroEn("Intro " + id);
        h.setDisplayOrder(order);
        h.setEnabled(true);
        return h;
    }

    private static List<Hospital> threeHospitals() {
        return List.of(
                hospital(1, "MAIN", "主院区", 104.0665, 30.6575, 1),
                hospital(2, "GAOXIN", "高新院区", 104.0680, 30.5680, 2),
                hospital(3, "CHENGDONG", "城东院区", 104.1050, 30.6760, 3));
    }

    @Test
    void listWithoutLocationKeepsDisplayOrderAndLeavesDistanceNull() {
        when(hospitalMapper.listEnabled()).thenReturn(threeHospitals());

        List<HospitalVO> result = service.listHospitals(null, null);

        assertThat(result).extracting(HospitalVO::id).containsExactly(1L, 2L, 3L);
        assertThat(result).allSatisfy(h -> assertThat(h.distanceKm()).isNull());
    }

    @Test
    void listWithLocationSortsByHaversineDistanceAndRoundsToTwoDecimals() {
        when(hospitalMapper.listEnabled()).thenReturn(threeHospitals());

        List<HospitalVO> result = service.listHospitals(30.5680, 104.0680);

        assertThat(result).extracting(HospitalVO::id).containsExactly(2L, 1L, 3L);
        assertThat(result.get(0).distanceKm()).isEqualTo(0.0);
        assertThat(result.get(1).distanceKm()).isBetween(9.9, 10.0);
        assertThat(result.get(2).distanceKm()).isBetween(12.4, 12.6);
        assertThat(result).allSatisfy(h -> assertThat(h.distanceKm()).isNotNull());
    }

    @Test
    void listRejectsPartialOrOutOfRangeCoordinates() {
        assertThatThrownBy(() -> service.listHospitals(30.5, null))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("hospital.location.invalid");
        assertThatThrownBy(() -> service.listHospitals(91.0, 104.0))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("hospital.location.invalid");
        assertThatThrownBy(() -> service.listHospitals(30.5, 181.0))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("hospital.location.invalid");
        assertThatThrownBy(() -> service.listHospitals(Double.NaN, 104.0))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("hospital.location.invalid");
    }

    @Test
    void detailReturnsHospitalAndOrderedAnnouncements() {
        when(hospitalMapper.selectById(2L)).thenReturn(threeHospitals().get(1));
        HospitalAnnouncement a1 = new HospitalAnnouncement();
        a1.setId(11L);
        a1.setHospitalId(2L);
        a1.setCategory("CLOSURE");
        a1.setTitleZh("停诊提醒");
        a1.setTitleEn("Closure notice");
        a1.setContentZh("内容");
        a1.setContentEn("Content");
        a1.setPublishedAt(LocalDateTime.of(2026, 12, 29, 8, 30, 0));
        a1.setEnabled(true);
        HospitalAnnouncement a2 = new HospitalAnnouncement();
        a2.setId(12L);
        a2.setHospitalId(2L);
        a2.setCategory("NOTICE");
        a2.setTitleZh("试运行公告");
        a2.setTitleEn("Soft opening");
        a2.setContentZh("内容2");
        a2.setContentEn("Content 2");
        a2.setPublishedAt(LocalDateTime.of(2026, 12, 28, 9, 0, 0));
        a2.setEnabled(true);
        when(hospitalMapper.listAnnouncementsByHospitalId(2L)).thenReturn(List.of(a1, a2));

        HospitalDetailVO detail = service.getHospitalDetail(2L);

        assertThat(detail.hospital().id()).isEqualTo(2L);
        assertThat(detail.hospital().nameZh()).isEqualTo("高新院区");
        assertThat(detail.hospital().longitude()).isEqualTo(104.0680);
        assertThat(detail.hospital().latitude()).isEqualTo(30.5680);
        assertThat(detail.hospital().distanceKm()).isNull();
        assertThat(detail.announcements()).extracting("id").containsExactly(11L, 12L);
        assertThat(detail.announcements().get(0).publishedAt()).isEqualTo("2026-12-29 08:30:00");
        assertThat(detail.announcements().get(0).category()).isEqualTo("CLOSURE");
        assertThat(detail.announcements().get(0).titleZh()).isEqualTo("停诊提醒");
    }

    @Test
    void detailRejectsMissingOrNullHospital() {
        when(hospitalMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> service.getHospitalDetail(99L))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("hospital.notFound");
        assertThatThrownBy(() -> service.getHospitalDetail(null))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("hospital.notFound");
    }
}
