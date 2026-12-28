import http from './http'

export const listStaffSettlements = (params: any) => http.get('/staff/settlements', { params })
export const getStaffSettlement = (id: number) => http.get(`/staff/settlements/${id}`)
export const paySettlement = (id: number, data: any) => http.post(`/staff/settlements/${id}/pay`, data)
export const refundSettlement = (id: number, data: any) => http.post(`/staff/settlements/${id}/refund`, data)
export const refundReturnOrder = (returnOrderId: number, data: any) => http.post(`/staff/return-orders/${returnOrderId}/refund`, data)
export const sendReceiptEmail = (id: number, data: any) => http.post(`/staff/settlements/${id}/receipt/email`, data)

export const listMySettlements = () => http.get('/public/me/settlements')
export const getMySettlement = (id: number) => http.get(`/public/me/settlements/${id}`)
