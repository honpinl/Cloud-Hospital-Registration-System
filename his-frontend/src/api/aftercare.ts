import http from './http'

export interface AftercareVisitSummary {
  registrationId: number
  registrationNo: string
  visitDate: string | null
  period: string | null
  departmentNameZh: string | null
  departmentNameEn: string | null
  doctorNameZh: string | null
  doctorNameEn: string | null
}

export interface AftercareMedication {
  drugName: string | null
  specification: string | null
  quantity: number | null
  usageMethod: string | null
  dosage: string | null
  frequency: string | null
  days: number | null
}

export interface AftercareExamination {
  orderNo: string | null
  techType: 'CHECK' | 'LAB' | 'TREATMENT' | string | null
  itemNames: string[]
  completedAt: string | null
}

export interface AftercareVisitDetail {
  registrationId: number
  registrationNo: string
  visitDate: string | null
  period: string | null
  departmentNameZh: string | null
  departmentNameEn: string | null
  doctorNameZh: string | null
  doctorNameEn: string | null
  finalDiagnosis: string | null
  doctorAdvice: string | null
  medications: AftercareMedication[]
  examinations: AftercareExamination[]
  releasedReports: AftercareReleasedReport[]
  medicationGuidances: AftercareMedicationGuidance[]
  publishedSummary: AftercarePublishedSummary | null
}

export interface AftercareReleasedReport {
  reportId: number
  orderNo: string | null
  techType: string | null
  reportTitle: string
  versionNo: number
  findings: string
  conclusion: string
  rows: Array<{ itemName: string; resultText: string; unit: string | null; referenceRange: string | null; abnormalFlag: string }>
  critical: boolean
  publishedAt: string | null
}

export interface AftercareMedicationGuidance {
  generalNoteZh: string
  generalNoteEn: string
  templateVersion: string
  items: Array<{ drugName: string; specification: string; usageMethod: string; dosage: string; frequency: string; days: number | null; noteZh: string; noteEn: string }>
}

export interface AftercarePublishedSummary {
  summaryId: number
  versionNo: number
  title: string
  summaryText: string
  adviceText: string
  followupNote: string | null
  publishedAt: string | null
}

/** P1-D0：只读，不包含任何写操作。归属由公众token+服务端实际就诊人关系决定。 */
export const listMyVisits = () => http.get<never, { list: AftercareVisitSummary[] }>('/public/me/visits')
export const getMyVisit = (registrationId: number) =>
  http.get<never, { list: AftercareVisitDetail[] }>(`/public/me/visits/${registrationId}`)
