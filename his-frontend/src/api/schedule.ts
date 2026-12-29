import http from './http'

export const getPublicSchedules = (params: any) => http.get('/public/schedules', { params })
export const getPublicDepartments = (params?: { hospitalId?: number | null }) =>
  http.get('/public/departments', { params: params || {} })
export const getPublicSpecialtyCategories = () => http.get('/public/specialty-categories')
export const getStaffSchedules = (params: any) => http.get('/staff/schedules', { params })
