import http from './http'

export interface IdCardDemoVO {
  demo: boolean
  success: boolean
  name: string
  documentType: string
  documentNo: string
  phone: string
  gender: string
  birthDate: string
  addressZh: string
  addressEn: string
}

export interface MedicalCardReadVO {
  demo: boolean
  success: boolean
  scenario: string
  cardLabelZh?: string
  cardLabelEn?: string
  maskedCardNo?: string
  authorizationToken?: string
  messageKey: string
  expiresAt?: string
}

// 收费窗口模拟外设：只调用本机后端固定虚构数据，不接真实读卡器/医保网络。
export const readIdCardDemo = () => http.post('/staff/demo/id-card/read')
export const readMedicalCardDemo = (scenario: 'SUCCESS' | 'FAILURE') =>
  http.post('/staff/demo/medical-card/read', { scenario })

export const listMySmsNotifications = () => http.get('/public/notifications')
export const getMyRefundProgress = (settlementId: number) =>
  http.get(`/public/me/settlements/${settlementId}/refund-progress`)
export const reportMyRefundException = (settlementId: number, reason: string) =>
  http.post(`/public/me/settlements/${settlementId}/refund-exceptions`, { reason })
export const getMyVisitGuide = (registrationId: number) =>
  http.get(`/public/registrations/${registrationId}/visit-guide`)

export const getStaffRefundProgress = (settlementId: number) =>
  http.get(`/staff/settlements/${settlementId}/refund-progress`)
export const simulateStaffRefundArrival = (settlementId: number) =>
  http.post(`/staff/settlements/${settlementId}/simulate-refund-arrival`)
export const listStaffRefundExceptions = (status?: string) =>
  http.get('/staff/refund-reviews', { params: status ? { status } : {} })
export const resolveStaffRefundException = (id: number, data: { reviewResult: string; reviewNote: string }) =>
  http.post(`/staff/refund-reviews/${id}/resolve`, data)
