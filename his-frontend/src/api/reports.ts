import http from './http'

export type ReportStatus = 'DRAFT' | 'SUBMITTED' | 'RETURNED' | 'PUBLISHED' | 'SUPERSEDED'
export type AbnormalFlag = 'NORMAL' | 'ABNORMAL' | 'CRITICAL'

export interface ReportRow {
  itemName: string
  resultText: string
  unit?: string | null
  referenceRange?: string | null
  abnormalFlag: AbnormalFlag | string
}

export interface TechReportVO {
  id: number
  techOrderId: number
  versionNo: number
  status: ReportStatus
  reportTitle: string
  findings: string
  conclusion: string
  rows: ReportRow[]
  critical: boolean
  createdBy: number
  createdAt: string | null
  updatedAt: string | null
  submittedBy: number | null
  submittedAt: string | null
  reviewedBy: number | null
  reviewedAt: string | null
  reviewComment: string | null
  publishedBy: number | null
  publishedAt: string | null
}

export interface ReportOrderVO {
  techOrderId: number
  orderNo: string
  registrationId: number
  patientName: string
  techType: string
  departmentNameZh: string | null
  departmentNameEn: string | null
  completedAt: string | null
  legacyResult: string | null
  reports: TechReportVO[]
}

export interface ReportAlertVO {
  id: number
  reportId: number
  versionNo: number | null
  reportTitle: string | null
  techOrderId: number
  orderNo: string | null
  registrationId: number | null
  patientName: string | null
  techType: string | null
  status: 'PENDING' | 'ACKNOWLEDGED'
  disposition: string | null
  createdAt: string | null
  acknowledgedAt: string | null
}

export interface ReportDraftPayload {
  reportTitle: string
  findings: string
  conclusion: string
  rows: ReportRow[]
}

export const listReportOrders = async (): Promise<ReportOrderVO[]> => ((await http.get('/staff/reports/orders')) as any).list || []
export const listReportAlerts = async (): Promise<ReportAlertVO[]> => ((await http.get('/staff/reports/alerts')) as any).list || []
export const createReportDraft = async (techOrderId: number, payload: ReportDraftPayload): Promise<TechReportVO> =>
  ((await http.post('/staff/reports', { techOrderId, ...payload })) as any).list[0]
export const saveReportDraft = async (id: number, payload: ReportDraftPayload): Promise<TechReportVO> =>
  ((await http.put(`/staff/reports/${id}`, payload)) as any).list[0]
export const submitReportDraft = async (id: number): Promise<TechReportVO> => ((await http.post(`/staff/reports/${id}/submit`, {})) as any).list[0]
export const reviewReport = async (id: number, decision: 'APPROVE' | 'RETURN', comment: string): Promise<TechReportVO> =>
  ((await http.post(`/staff/reports/${id}/review`, { decision, comment })) as any).list[0]
export const acknowledgeReportAlert = async (id: number, disposition: string): Promise<ReportAlertVO> =>
  ((await http.post(`/staff/reports/alerts/${id}/acknowledge`, { disposition })) as any).list[0]
