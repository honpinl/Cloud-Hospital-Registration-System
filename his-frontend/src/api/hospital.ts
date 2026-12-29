import http from './http'

export interface Hospital {
  id: number
  hospitalCode: string
  nameZh: string
  nameEn: string
  district: string
  addressZh: string
  addressEn: string
  phone: string
  longitude: number
  latitude: number
  introZh?: string | null
  introEn?: string | null
  displayOrder: number
  distanceKm?: number | null
}

export interface HospitalAnnouncement {
  id: number
  category: 'NOTICE' | 'CLOSURE' | 'GUIDE' | string
  titleZh: string
  titleEn: string
  contentZh: string
  contentEn: string
  publishedAt: string
}

export interface HospitalDetail {
  hospital: Hospital
  announcements: HospitalAnnouncement[]
}

/** 公开院区列表；传 lat/lng 时后端按直线距离从近到远排序并返回 distanceKm。 */
export const listPublicHospitals = (params?: { lat?: number; lng?: number }) =>
  http.get('/public/hospitals', { params: params || {} })

/** 公开院区详情与院区消息/公告。 */
export const getPublicHospital = (id: number | string) => http.get(`/public/hospitals/${id}`)
