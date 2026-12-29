import http, { type RestBean } from '../http'

export type PaymentMethod = 'SIMULATED_CASH' | 'SIMULATED_ONLINE' | 'MEDICAL_INSURANCE_CARD_DEMO'

export interface DrugVO {
  id: number
  drugCode: string
  nameZh: string
  nameEn: string
  spec: string
  unit: string
  unitPrice: number
  stockQuantity: number
}

export interface PrescriptionItemVO {
  id: number
  drugId: number
  drugNameSnapshot: string
  specSnapshot: string
  unitPriceSnapshot: number
  quantity: number
  usageMethod: string
  dosage: string
  frequency: string
  days: number
  amount: number
}

export interface PrescriptionVO {
  id: number
  prescriptionNo: string
  registrationId: number
  doctorId: number
  status: string
  totalAmount: number
  selectedPaymentMethod: PaymentMethod | null
  paymentMethod: string | null
  paymentMethodChangedReason: string | null
  createdAt: string | null
  dispensedAt: string | null
  items: PrescriptionItemVO[]
  canVoid: boolean
}

export interface PrescriptionItemDraft {
  drugId: number | null
  quantity: number
  usageMethod: string
  dosage: string
  frequency: string
  days: number
}

export interface PrescriptionDraft {
  selectedPaymentMethod: PaymentMethod | ''
  items: PrescriptionItemDraft[]
}

export interface CreatePrescriptionsCommand {
  registrationId: number
  prescriptions: Array<{
    selectedPaymentMethod: PaymentMethod
    items: Array<Omit<PrescriptionItemDraft, 'drugId'> & { drugId: number }>
  }>
}

function typed<T>(promise: Promise<unknown>): Promise<RestBean<T>> {
  return promise as Promise<RestBean<T>>
}

export const listEnabledDrugs = () => typed<DrugVO>(http.get('/staff/prescriptions/drugs'))

export const listPrescriptions = (registrationId: number) =>
  typed<PrescriptionVO>(http.get('/staff/prescriptions', { params: { registrationId } }))

export const createPrescriptions = (command: CreatePrescriptionsCommand) =>
  typed<PrescriptionVO>(http.post('/staff/prescriptions', command))

export const voidPrescription = (prescriptionId: number, reason?: string) =>
  typed<PrescriptionVO>(http.post(`/staff/prescriptions/${prescriptionId}/void`, reason ? { reason } : {}))
