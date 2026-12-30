import http from './http'

export type PriorityStatus = 'APPROVED' | 'REPLACED' | 'WITHDRAWN'

export interface PriorityPolicyOption {
  code: string
  nameZh: string
  nameEn: string
  conditionZh: string
  conditionEn: string
  selected: boolean
}

export interface PriorityCurrent {
  id: number
  applicationNo: string
  policyCode: string
  policyNameZh: string
  policyNameEn: string
  declaredStatement: string
  status: PriorityStatus
  approvalMode: string
  submittedAt: string | null
}

export interface PriorityHistory {
  id: number
  applicationNo: string
  policyCode: string
  policyNameZh: string
  policyNameEn: string
  declaredStatement: string
  status: PriorityStatus
  approvalMode: string
  submittedAt: string | null
  endedAt: string | null
}

export interface PatientPriorityStatus {
  patientId: number
  patientName: string
  current: PriorityCurrent | null
  policies: PriorityPolicyOption[]
  history: PriorityHistory[]
}

export const listMyPriorityPolicies = async (): Promise<PatientPriorityStatus[]> =>
  ((await http.get('/public/me/priority-policies')) as any).list || []

export const applyPriorityPolicy = async (
  patientId: number, policyCode: string, statement: string, confirmed: boolean,
): Promise<PatientPriorityStatus> =>
  ((await http.post('/public/me/priority-policies/applications', { patientId, policyCode, statement, confirmed })) as any).list[0]

export const withdrawPriorityPolicy = async (applicationId: number): Promise<PatientPriorityStatus> =>
  ((await http.delete(`/public/me/priority-policies/applications/${applicationId}`)) as any).list[0]
