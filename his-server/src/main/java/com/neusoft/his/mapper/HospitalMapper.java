package com.neusoft.his.mapper;

import com.neusoft.his.domain.Hospital;
import com.neusoft.his.domain.HospitalAnnouncement;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HospitalMapper {
    List<Hospital> listEnabled();
    Hospital selectById(@Param("id") Long id);
    List<HospitalAnnouncement> listAnnouncementsByHospitalId(@Param("hospitalId") Long hospitalId);
}
