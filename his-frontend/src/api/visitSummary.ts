import http from './http'

export interface VisitSummaryVO {
  id: number; registrationId: number; registrationNo: string; patientName: string; doctorName: string
  visitDate: string; period: string; versionNo: number; status: 'DRAFT' | 'PUBLISHED' | 'SUPERSEDED'
  title: string; summaryText: string; adviceText: string; followupNote: string | null
  createdAt: string; updatedAt: string; publishedAt: string | null
}
export interface CompletedVisitVO { registrationId: number; registrationNo: string; patientName: string; visitDate: string; period: string; departmentNameZh: string }
export interface SummaryDraftPayload { title: string; summaryText: string; adviceText: string; followupNote: string }

export const listMyCompletedVisits = async (): Promise<CompletedVisitVO[]> => ((await http.get('/staff/outpatient/visits/completed')) as any).list || []
export const listMySummaryVersions = async (): Promise<VisitSummaryVO[]> => ((await http.get('/staff/visit-summaries')) as any).list || []
export const createVisitSummaryDraft = async (registrationId: number, p: SummaryDraftPayload): Promise<VisitSummaryVO> =>
  ((await http.post(`/staff/visit-summaries/registrations/${registrationId}`, p)) as any).list[0]
export const updateVisitSummaryDraft = async (id: number, p: SummaryDraftPayload): Promise<VisitSummaryVO> =>
  ((await http.put(`/staff/visit-summaries/${id}`, p)) as any).list[0]
export const publishVisitSummary = async (id: number): Promise<VisitSummaryVO> => ((await http.post(`/staff/visit-summaries/${id}/publish`, {})) as any).list[0]
export const reviseVisitSummary = async (registrationId: number): Promise<VisitSummaryVO> =>
  ((await http.post(`/staff/visit-summaries/registrations/${registrationId}/revision`, {})) as any).list[0]
