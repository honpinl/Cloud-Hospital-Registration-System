import http from './http'
import type { BusinessLogVO } from './tech'

export type { BusinessLogVO } from './tech'

export type PrescriptionStatus = 'WAIT_PAY' | 'WAIT_DISPENSE' | 'DISPENSED' | 'VOIDED' | 'REFUNDED' | 'RETURNED'
export type ReturnOrderStatus = 'WAIT_REFUND' | 'COMPLETED'
export type StockFlowType = 'INBOUND' | 'DISPENSE_OUT' | 'RETURN_IN' | 'ADJUST_INCREASE' | 'ADJUST_DECREASE'
export type PaymentMethod = 'SIMULATED_CASH' | 'SIMULATED_ONLINE' | 'MEDICAL_INSURANCE_CARD_DEMO'
export type SettlementStatus = 'WAIT_PAY' | 'PAID' | 'REFUNDED' | 'CANCELLED'

export interface PrescriptionItemVO {
  id: number
  prescriptionId: number
  drugId: number
  drugCode: string
  drugName: string
  drugUnit: string
  currentStock: number
  drugEnabled: boolean
  drugNameSnapshot: string
  specSnapshot: string
  unitPriceSnapshot: number
  quantity: number
  usageMethod: string | null
  dosage: string | null
  frequency: string | null
  days: number | null
  amount: number
}

export interface PrescriptionVO {
  id: number
  prescriptionNo: string
  registrationId: number
  registrationNo: string | null
  patientId: number | null
  patientName: string | null
  patientNo: string | null
  patientGender: string | null
  doctorId: number | null
  doctorName: string | null
  status: PrescriptionStatus
  totalAmount: number
  selectedPaymentMethod: PaymentMethod | null
  dispensedAt: string | null
  createdAt: string | null
  updatedAt: string | null
  settlementId: number | null
  settlementNo: string | null
  settlementStatus: SettlementStatus | null
  paidAmount: number | null
  actualPaymentMethod: PaymentMethod | null
  paidAt: string | null
  dispenseRecordId: number | null
  dispenseNo: string | null
  pharmacistId: number | null
  pharmacistName: string | null
  dispenseRecordAt: string | null
  returnOrderId: number | null
  returnNo: string | null
  returnOrderStatus: ReturnOrderStatus | null
  returnOrderReason: string | null
  returnAcceptedAt: string | null
  returnRefundedAt: string | null
  canDispense: boolean
  canReturn: boolean
  items: PrescriptionItemVO[]
}

export interface ReturnOrderItemVO {
  id: number
  returnOrderId: number
  drugId: number
  drugNameSnapshot: string
  drugSpec: string | null
  drugUnit: string | null
  quantity: number
}

export interface ReturnOrderVO {
  id: number
  returnNo: string
  dispenseRecordId: number
  dispenseNo: string | null
  prescriptionId: number
  prescriptionNo: string | null
  settlementId: number
  settlementNo: string | null
  settlementStatus: SettlementStatus | null
  paidAmount: number | null
  registrationId: number | null
  registrationNo: string | null
  patientId: number | null
  patientName: string | null
  pharmacistId: number | null
  pharmacistName: string | null
  status: ReturnOrderStatus
  reason: string | null
  acceptedAt: string | null
  refundedAt: string | null
  refundedByName: string | null
  createdAt: string | null
  updatedAt: string | null
  items: ReturnOrderItemVO[]
}

export interface DrugVO {
  id: number
  drugCode: string
  nameZh: string
  nameEn: string
  spec: string
  unit: string
  unitPrice: number
  stockQuantity: number
  enabled: boolean
  lowStock: boolean
  updatedAt: string | null
}

export interface StockFlowVO {
  id: number
  drugId: number
  drugCode: string
  drugName: string
  drugSpec: string
  drugUnit: string
  flowType: StockFlowType
  quantityChange: number
  beforeQuantity: number
  afterQuantity: number
  businessType: string
  businessId: number | null
  operatorId: number | null
  operatorName: string | null
  occurredAt: string
  remark: string | null
}

async function getList<T>(url: string, params?: Record<string, any>): Promise<T[]> {
  const res: any = await http.get(url, { params })
  return (res?.list ?? []) as T[]
}

async function getSingle<T>(url: string): Promise<T> {
  const res: any = await http.get(url)
  return res?.list?.[0] as T
}

async function postSingle<T>(url: string, data?: any): Promise<T> {
  const res: any = await http.post(url, data ?? {})
  return res?.list?.[0] as T
}

async function putSingle<T>(url: string, data?: any): Promise<T> {
  const res: any = await http.put(url, data ?? {})
  return res?.list?.[0] as T
}

export interface DrugCatalogCommand {
  drugCode?: string
  nameZh: string
  nameEn?: string
  spec: string
  unit: string
  unitPrice: number
  enabled?: boolean
}

// ---------- 药房处方 / 发药 / 退药核收 ----------

export function listPrescriptions(status?: PrescriptionStatus, keyword?: string): Promise<PrescriptionVO[]> {
  return getList<PrescriptionVO>('/staff/pharmacy/prescriptions', { status, keyword })
}

export function getPrescription(prescriptionId: number): Promise<PrescriptionVO> {
  return getSingle<PrescriptionVO>(`/staff/pharmacy/prescriptions/${prescriptionId}`)
}

export function dispensePrescription(prescriptionId: number): Promise<PrescriptionVO> {
  return postSingle<PrescriptionVO>(`/staff/pharmacy/prescriptions/${prescriptionId}/dispense`, {})
}

export function acceptReturn(prescriptionId: number, reason: string): Promise<ReturnOrderVO> {
  return postSingle<ReturnOrderVO>(`/staff/pharmacy/prescriptions/${prescriptionId}/return`, { reason })
}

export function getPrescriptionLogs(prescriptionId: number): Promise<BusinessLogVO[]> {
  return getList<BusinessLogVO>(`/staff/pharmacy/prescriptions/${prescriptionId}/logs`)
}

// ---------- 退药单 ----------

export function listReturnOrders(status?: ReturnOrderStatus, keyword?: string): Promise<ReturnOrderVO[]> {
  return getList<ReturnOrderVO>('/staff/pharmacy/return-orders', { status, keyword })
}

export function getReturnOrder(returnOrderId: number): Promise<ReturnOrderVO> {
  return getSingle<ReturnOrderVO>(`/staff/pharmacy/return-orders/${returnOrderId}`)
}

export function getReturnOrderLogs(returnOrderId: number): Promise<BusinessLogVO[]> {
  return getList<BusinessLogVO>(`/staff/pharmacy/return-orders/${returnOrderId}/logs`)
}

// ---------- 药品目录 / 入库 / 调整 / 库存流水 ----------

export function listDrugs(keyword?: string): Promise<DrugVO[]> {
  return getList<DrugVO>('/staff/drugs', { keyword })
}

export function createDrug(command: DrugCatalogCommand): Promise<DrugVO> {
  return postSingle<DrugVO>('/staff/drugs', command)
}

export function updateDrug(drugId: number, command: DrugCatalogCommand): Promise<DrugVO> {
  return putSingle<DrugVO>(`/staff/drugs/${drugId}`, command)
}

export function inboundStock(drugId: number, quantity: number, reason: string): Promise<DrugVO> {
  return postSingle<DrugVO>(`/staff/drugs/${drugId}/inbound`, { quantity, reason })
}

export function adjustStock(drugId: number, signedQuantityChange: number, reason: string): Promise<DrugVO> {
  return postSingle<DrugVO>(`/staff/drugs/${drugId}/adjust`, { signedQuantityChange, reason })
}

export function listStockFlows(params?: { drugId?: number; flowType?: StockFlowType; keyword?: string; limit?: number }): Promise<StockFlowVO[]> {
  return getList<StockFlowVO>('/staff/stock-flows', params)
}
