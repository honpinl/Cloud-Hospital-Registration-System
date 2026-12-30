import http from './http'

/** 公开号源查询；realHospitalId 仅返回该龙泉驿区真实医院公开科室对应的教学模拟排班。 */
export const getPublicSchedules = (params: any) => http.get('/public/schedules', { params })
/** 公开可预约科室；realHospitalId 仅返回该医院的模拟挂号科室（含官方科室类别）。 */
export const getPublicDepartments = (params?: { realHospitalId?: number | null }) =>
  http.get('/public/departments', { params: params || {} })
export const getPublicSpecialtyCategories = () => http.get('/public/specialty-categories')
export const getStaffSchedules = (params: any) => http.get('/staff/schedules', { params })
