import http from './http'
import type { Hospital } from './hospital'

/** 龙泉驿区真实医院参考（二乙及以上）；字段结构与 Hospital 对齐，可直接复用 HospitalMap。 */
export interface RealHospital extends Hospital {
  gradeCode: string
  gradeLabelZh: string
  gradeLabelEn: string
  introZh: string
  introEn?: string | null
  officialWebsite?: string | null
  sourceUrl: string
  sourceName: string
  verifiedAt: string
  departmentCount: number
}

export interface RealHospitalDepartment {
  id: number
  hospitalId: number
  nameZh: string
  nameEn?: string | null
  categoryZh: string
  categoryEn: string
  buildingZh?: string | null
  buildingEn?: string | null
  floorZh?: string | null
  floorEn?: string | null
  areaZh?: string | null
  areaEn?: string | null
  locationNoteZh?: string | null
  locationNoteEn?: string | null
  locationPublished: boolean
  sourceUrl?: string | null
  verifiedAt: string
  /** 非空表示已关联教学模拟挂号科室：可进入该医院的模拟预约挂号（医生/排班/号源为教学模拟）。 */
  bookingDepartmentId?: number | null
}

export interface RealHospitalDetail {
  hospital: RealHospital
  departments: RealHospitalDepartment[]
}

/** 公开龙泉驿区真实医院参考列表；带定位参数时后端按直线距离升序返回 distanceKm。 */
export const listRealHospitals = (params?: { lat?: number; lng?: number }) =>
  http.get('/public/real-hospitals', { params: params || {} })

/** 公开真实医院详情：官方公开科室与院内位置参考。 */
export const getRealHospital = (id: number | string) => http.get(`/public/real-hospitals/${id}`)
