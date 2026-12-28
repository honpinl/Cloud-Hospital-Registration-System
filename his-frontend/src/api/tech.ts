import http from './http'
import type { TechOrderType } from '../utils/techResult'

export type { TechOrderType } from '../utils/techResult'

export type TechOrderStatus = 'WAIT_PAY' | 'WAIT_EXECUTE' | 'COMPLETED' | 'VOIDED' | 'REFUNDED'
export type PaymentMethod = 'SIMULATED_CASH' | 'SIMULATED_ONLINE' | 'MEDICAL_INSURANCE_CARD_DEMO'
export type SettlementStatus = 'WAIT_PAY' | 'PAID' | 'REFUNDED' | 'CANCELLED'

export interface TechItemVO {
  id: number
  itemCode: string
  techType: TechOrderType
  departmentId: number
  departmentNameZh: string
  departmentNameEn: string
  nameZh: string
  nameEn: string
  unitPrice: number
  enabled: boolean
}

export interface TechOrderItemVO {
  id: number
  techOrderId: number
  techItemId: number
  itemNameSnapshot: string
  unitPriceSnapshot: number
  quantity: number
  amount: number
}

export interface TechOrderVO {
  id: number
  orderNo: string
  registrationId: number
  registrationNo: string | null
  patientId: number | null
  patientName: string | null
  patientNo: string | null
  patientGender: string | null
  prescribingDoctorId: number | null
  prescribingDoctorName: string | null
  executingDepartmentId: number
  executingDepartmentName: string | null
  executingDepartmentNameEn: string | null
  techType: TechOrderType
  status: TechOrderStatus
  totalAmount: number
  selectedPaymentMethod: PaymentMethod | null
  selectedPaymentBy: number | null
  selectedPaymentByName: string | null
  selectedPaymentAt: string | null
  startedAt: string | null
  startedBy: number | null
  startedByName: string | null
  resultContentDraft: string | null
  draftSavedAt: string | null
  draftSavedBy: number | null
  resultContent: string | null
  resultDoctorId: number | null
  resultDoctorName: string | null
  completedAt: string | null
  voidedAt: string | null
  voidedBy: number | null
  refundedAt: string | null
  refundedBy: number | null
  refundReason: string | null
  createdAt: string | null
  updatedAt: string | null
  settlementId: number | null
  settlementNo: string | null
  settlementStatus: SettlementStatus | null
  actualPaymentMethod: PaymentMethod | null
  settlementPaidAt: string | null
  items: TechOrderItemVO[]
}

export interface BusinessLogVO {
  id: number
  businessType: string
  businessId: number | null
  action: string
  fromStatus: string | null
  toStatus: string | null
  operatorType: string
  operatorId: number | null
  operatorName: string | null
  patientId: number | null
  registrationId: number | null
  amount: number | null
  reason: string | null
  remark: string | null
  occurredAt: string
}

export interface TechRefundEligibilityVO {
  techOrderId: number
  orderNo: string
  refundable: boolean
  requiresNotice: boolean
  reasonCode: 'ELIGIBLE' | 'NOT_PAID' | 'STARTED_EXECUTION' | 'COMPLETED' | 'REFUNDED' | 'VOIDED'
  reasonZh: string
  reasonEn: string
  status: TechOrderStatus
  startedAt: string | null
  totalAmount: number
}

export interface CreateTechOrdersCommand {
  registrationId: number
  orders: Array<{
    techType: TechOrderType
    paymentMethod: PaymentMethod
    items: Array<{ techItemId: number; quantity: number }>
  }>
}

async function getList<T>(url: string, params?: Record<string, any>): Promise<T[]> {
  const res: any = await http.get(url, { params })
  return (res?.list ?? []) as T[]
}

async function getSingle<T>(url: string): Promise<T> {
  const res: any = await http.get(url)
  return res?.list?.[0] as T
}

async function postList<T>(url: string, data?: any): Promise<T[]> {
  const res: any = await http.post(url, data ?? {})
  return (res?.list ?? []) as T[]
}

async function postSingle<T>(url: string, data?: any): Promise<T> {
  const res: any = await http.post(url, data ?? {})
  return res?.list?.[0] as T
}

async function putSingle<T>(url: string, data?: any): Promise<T> {
  const res: any = await http.put(url, data ?? {})
  return res?.list?.[0] as T
}

export function getTechWorklist(view: 'pending' | 'completed'): Promise<TechOrderVO[]> {
  return getList<TechOrderVO>('/staff/tech-orders/worklist', { view })
}

export function getTechOrder(techOrderId: number): Promise<TechOrderVO> {
  return getSingle<TechOrderVO>(`/staff/tech-orders/${techOrderId}`)
}

export function getDoctorOrders(registrationId: number): Promise<TechOrderVO[]> {
  return getList<TechOrderVO>('/staff/tech-orders', { registrationId })
}

export function createTechOrders(command: CreateTechOrdersCommand): Promise<TechOrderVO[]> {
  return postList<TechOrderVO>('/staff/tech-orders', command)
}

export function voidTechOrder(techOrderId: number, reason?: string): Promise<TechOrderVO> {
  return postSingle<TechOrderVO>(`/staff/tech-orders/${techOrderId}/void`, { reason: reason ?? '' })
}

export function startTechExecution(techOrderId: number): Promise<TechOrderVO> {
  return postSingle<TechOrderVO>(`/staff/tech-orders/${techOrderId}/start-execution`, {})
}

export function saveTechResultDraft(techOrderId: number, resultContentDraft: string): Promise<TechOrderVO> {
  return putSingle<TechOrderVO>(`/staff/tech-orders/${techOrderId}/result-draft`, { resultContentDraft })
}

export function completeTechOrder(techOrderId: number, resultContent: string): Promise<TechOrderVO> {
  return postSingle<TechOrderVO>(`/staff/tech-orders/${techOrderId}/complete`, { resultContent })
}

export function getTechOrderLogs(techOrderId: number): Promise<BusinessLogVO[]> {
  return getList<BusinessLogVO>(`/staff/tech-orders/${techOrderId}/logs`)
}

export function getRefundEligibility(techOrderId: number): Promise<TechRefundEligibilityVO> {
  return getSingle<TechRefundEligibilityVO>(`/staff/tech-orders/${techOrderId}/refund-eligibility`)
}

export function listTechItems(params?: { techType?: TechOrderType; keyword?: string }): Promise<TechItemVO[]> {
  return getList<TechItemVO>('/staff/tech-items', params)
}
