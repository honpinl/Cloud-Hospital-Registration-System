import http from './http'

export const getPublicSchedules = (params: any) => http.get('/public/schedules', { params })
export const getPublicDepartments = () => http.get('/public/departments')
export const getStaffSchedules = (params: any) => http.get('/staff/schedules', { params })
