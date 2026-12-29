package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.RealHospital;
import com.neusoft.his.domain.RealHospitalDepartment;
import com.neusoft.his.mapper.RealHospitalMapper;
import com.neusoft.his.vo.RealHospitalDetailVO;
import com.neusoft.his.vo.RealHospitalVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RealHospitalAppServiceTest {

    @Mock private RealHospitalMapper mapper;
    @InjectMocks private RealHospitalAppService service;

    private static RealHospital hospital(long id, String name, double lng, double lat, int order, int deptCount) {
        RealHospital h = new RealHospital();
        h.setId(id);
        h.setHospitalCode("H" + id);
        h.setNameZh(name);
        h.setNameEn(name + " EN");
        h.setGradeCode("TERTIARY_A");
        h.setGradeLabelZh("三级甲等");
        h.setGradeLabelEn("Tertiary A");
        h.setDistrict("青羊区");
        h.setAddressZh("地址" + id);
        h.setAddressEn("Address " + id);
        h.setPhone("028-0000-000" + id);
        h.setLongitude(BigDecimal.valueOf(lng));
        h.setLatitude(BigDecimal.valueOf(lat));
        h.setOfficialWebsite("https://example.test/" + id);
        h.setSourceUrl("https://example.test/" + id + "/departments");
        h.setSourceName("官网科室导航");
        h.setVerifiedAt(LocalDate.of(2026, 12, 29));
        h.setIntroZh("简介" + id);
        h.setIntroEn("Intro " + id);
        h.setDisplayOrder(order);
        h.setEnabled(true);
        h.setDepartmentCount(deptCount);
        return h;
    }

    private static List<RealHospital> twoHospitals() {
        return List.of(
                hospital(1, "市中心医院", 104.0660, 30.6415, 1, 37),
                hospital(2, "城西医院", 104.0430, 30.6615, 2, 45));
    }

    @Test
    void listWithoutLocationKeepsDisplayOrderAndSetsDepartmentCount() {
        when(mapper.listEnabled()).thenReturn(twoHospitals());

        List<RealHospitalVO> result = service.list(null, null);

        assertThat(result).extracting(RealHospitalVO::id).containsExactly(1L, 2L);
        assertThat(result).extracting(RealHospitalVO::departmentCount).containsExactly(37, 45);
        assertThat(result.get(0).verifiedAt()).isEqualTo("2026-12-29");
        assertThat(result).allSatisfy(h -> assertThat(h.distanceKm()).isNull());
    }

    @Test
    void listWithLocationSortsByDistanceNearestFirst() {
        when(mapper.listEnabled()).thenReturn(twoHospitals());

        List<RealHospitalVO> result = service.list(30.6620, 104.0435);

        assertThat(result).extracting(RealHospitalVO::id).containsExactly(2L, 1L);
        assertThat(result.get(0).distanceKm()).isLessThan(0.2);
        assertThat(result.get(1).distanceKm()).isBetween(3.0, 3.3);
    }

    @Test
    void listRejectsInvalidCoordinates() {
        assertThatThrownBy(() -> service.list(30.6, null))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("hospital.location.invalid");
        assertThatThrownBy(() -> service.list(91.0, 104.0))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("hospital.location.invalid");
        assertThatThrownBy(() -> service.list(Double.NaN, 104.0))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("hospital.location.invalid");
    }

    @Test
    void detailReturnsOfficialDepartmentsAndLocationFlags() {
        when(mapper.selectById(1L)).thenReturn(twoHospitals().get(0));
        RealHospitalDepartment published = new RealHospitalDepartment();
        published.setId(101L);
        published.setHospitalId(1L);
        published.setNameZh("眼科门诊");
        published.setCategoryZh("专科");
        published.setCategoryEn("Specialty");
        published.setBuildingZh("3号楼");
        published.setBuildingEn("Building 3");
        published.setFloorZh("1层");
        published.setFloorEn("1F");
        published.setAreaZh("眼科门诊");
        published.setLocationNoteZh("3号楼一楼设眼科门诊；具体诊室以现场为准。");
        published.setLocationNoteEn("Location from official guide.");
        published.setLocationPublished(true);
        published.setSourceUrl("https://example.test/guide");
        published.setVerifiedAt(LocalDate.of(2026, 12, 29));
        published.setBookingDepartmentId(101L);
        RealHospitalDepartment unpublished = new RealHospitalDepartment();
        unpublished.setId(102L);
        unpublished.setHospitalId(1L);
        unpublished.setNameZh("心脏内科");
        unpublished.setCategoryZh("内科");
        unpublished.setCategoryEn("Internal Medicine");
        unpublished.setLocationNoteZh("官网未公开固定诊室，以现场为准。");
        unpublished.setLocationPublished(false);
        unpublished.setSourceUrl("https://example.test/departments");
        unpublished.setVerifiedAt(LocalDate.of(2026, 12, 29));
        when(mapper.listDepartmentsByHospitalId(1L)).thenReturn(List.of(published, unpublished));

        RealHospitalDetailVO detail = service.detail(1L);

        assertThat(detail.hospital().id()).isEqualTo(1L);
        assertThat(detail.hospital().nameZh()).isEqualTo("市中心医院");
        assertThat(detail.departments()).hasSize(2);
        assertThat(detail.departments().get(0).locationPublished()).isTrue();
        assertThat(detail.departments().get(0).buildingZh()).isEqualTo("3号楼");
        assertThat(detail.departments().get(0).floorZh()).isEqualTo("1层");
        assertThat(detail.departments().get(0).areaZh()).isEqualTo("眼科门诊");
        assertThat(detail.departments().get(0).bookingDepartmentId()).isEqualTo(101L);
        assertThat(detail.departments().get(1).locationPublished()).isFalse();
        assertThat(detail.departments().get(1).buildingZh()).isNull();
        assertThat(detail.departments().get(1).locationNoteZh()).contains("官网未公开");
        assertThat(detail.departments().get(1).bookingDepartmentId()).isNull();
    }

    @Test
    void detailRejectsMissingOrNullHospital() {
        when(mapper.selectById(99L)).thenReturn(null);
        assertThatThrownBy(() -> service.detail(99L))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("realHospital.notFound");
        assertThatThrownBy(() -> service.detail(null))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("realHospital.notFound");
    }
}
