import http from './http'

export const createStaffRegistration = (data: any) => http.post('/staff/registrations', data)
export const listStaffRegistrations = (params: any) => http.get('/staff/registrations', { params })
export const getStaffRegistration = (id: number) => http.get(`/staff/registrations/${id}`)
export const arriveRegistration = (id: number, data: any) => http.post(`/staff/registrations/${id}/arrive`, data)
export const cancelStaffRegistration = (id: number, data: any) => http.post(`/staff/registrations/${id}/cancel`, data)

export const createPublicRegistration = (data: any) => http.post('/public/registrations', data)
export const listMyRegistrations = (params?: any) => http.get('/public/registrations', { params })
export const getMyRegistration = (id: number) => http.get(`/public/registrations/${id}`)
export const cancelMyRegistration = (id: number, data: any) => http.post(`/public/registrations/${id}/cancel`, data)
