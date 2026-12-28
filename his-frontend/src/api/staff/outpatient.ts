import http, { type RestBean } from '../http'

export interface OutpatientVisitVO {
  registrationId: number
  registrationNo: string
  patientId: number
  patientNo: string
  patientName: string
  maskedDocumentNo: string
  maskedPhone: string
  scheduleId: number
  departmentId: number
  departmentNameZh: string
  departmentNameEn: string
  doctorId: number
  doctorNameZh: string
  doctorNameEn: string
  workDate: string
  period: string
  queueNo: string
  queueVoided: boolean
  channel: string
  status: string
  registrationFee: number
  paidAt: string | null
  createdAt: string | null
  updatedAt: string | null
}

export interface MedicalRecordVO {
  id: number
  registrationId: number
  doctorId: number
  chiefComplaint: string
  presentIllness: string
  pastHistory: string
  preliminaryDiagnosis: string
  finalDiagnosis: string
  doctorAdvice: string
  createdAt: string | null
  updatedAt: string | null
  readOnly: boolean
}

export interface SaveMedicalRecordCommand {
  chiefComplaint: string
  presentIllness: string
  pastHistory: string
  preliminaryDiagnosis: string
  finalDiagnosis: string
  doctorAdvice: string
}

function typed<T>(promise: Promise<unknown>): Promise<RestBean<T>> {
  return promise as Promise<RestBean<T>>
}

export const listCurrentVisits = (params?: { keyword?: string }) =>
  typed<OutpatientVisitVO>(http.get('/staff/outpatient/visits/current', { params }))

export const listCompletedVisits = (params?: { keyword?: string }) =>
  typed<OutpatientVisitVO>(http.get('/staff/outpatient/visits/completed', { params }))

export const acceptRegistration = (registrationId: number) =>
  typed<OutpatientVisitVO>(http.post(`/staff/outpatient/registrations/${registrationId}/accept`))

export const getMedicalRecord = (registrationId: number) =>
  typed<MedicalRecordVO>(http.get(`/staff/outpatient/registrations/${registrationId}/medical-record`))

export const saveMedicalRecord = (registrationId: number, command: SaveMedicalRecordCommand) =>
  typed<MedicalRecordVO>(http.put(`/staff/outpatient/registrations/${registrationId}/medical-record`, command))

export const completeConsultation = (registrationId: number) =>
  typed<OutpatientVisitVO>(http.post(`/staff/outpatient/registrations/${registrationId}/complete`))
