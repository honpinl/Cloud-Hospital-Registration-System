/** 地图组件通用的医院/院区展示结构；真实医院参考（realHospital.ts）在此基础上扩展等级与来源字段。 */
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
