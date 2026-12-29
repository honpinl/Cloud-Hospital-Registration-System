import http from './http'

// 规则公开：游客也能读取当前后端实际生效的教学候选参数；不包含任何个人分值。
export const getPublicP1bRules = () => http.get('/public/p1b/rules')
export const getMyCredits = () => http.get('/public/p1b/credit')
export const checkMyDuplicate = (patientId: number, scheduleId: number) => http.get('/public/p1b/duplicate-check', { params: { patientId, scheduleId } })
export const recordMyAttendance = (registrationId: number, actionType: 'PICKUP' | 'CHECKIN') => http.post(`/public/p1b/registrations/${registrationId}/attendance`, { actionType })
export const listMyReplacementOffers = () => http.get('/public/p1b/replacement-offers')
export const respondReplacementOffer = (id: number, accept: boolean) => http.post(`/public/p1b/replacement-offers/${id}/respond`, { accept })

export const checkStaffDuplicate = (patientId: number, scheduleId: number) => http.get('/staff/p1b/duplicate-check', { params: { patientId, scheduleId } })
export const recordStaffAttendance = (registrationId: number, actionType: 'PICKUP' | 'CHECKIN') => http.post(`/staff/p1b/registrations/${registrationId}/attendance`, { actionType })
export const getStaffCredit = (patientId: number) => http.get(`/staff/p1b/credit/${patientId}`)
export const listStaffReplacementOffers = () => http.get('/staff/p1b/replacements')
export const getEligibleReplacementSchedules = (registrationId: number) => http.get('/staff/p1b/replacements/eligible', { params: { registrationId } })
export const createReplacementOffer = (data: { registrationId: number; proposedScheduleId: number; reason: string }) => http.post('/staff/p1b/replacements', data)
export const followUpReplacementOffer = (id: number, note: string) => http.post(`/staff/p1b/replacements/${id}/follow-up`, { note })
export const getTechItemsForAdmin = () => http.get('/staff/tech-items/admin/all')
export const createTechItemForAdmin = (data: any) => http.post('/staff/tech-items', data)
export const updateTechItemForAdmin = (id: number, data: any) => http.put(`/staff/tech-items/${id}`, data)
