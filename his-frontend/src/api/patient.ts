import http from './http'

export const searchStaffPatients = (params: any) => http.get('/staff/patients', { params })
export const createStaffPatient = (data: any) => http.post('/staff/patients', data)
export const getStaffPatient = (id: number) => http.get(`/staff/patients/${id}`)

export const listMyPatients = () => http.get('/public/me/patients')
export const createMyPatient = (data: any) => http.post('/public/me/patients', data)
export const updateMyPatient = (id: number, data: any) => http.put(`/public/me/patients/${id}`, data)
