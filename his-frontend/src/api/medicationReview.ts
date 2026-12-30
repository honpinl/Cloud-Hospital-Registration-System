import http from './http'

export interface ReviewRuleHit { ruleId: string; level: string; messageZh: string; messageEn: string }
export interface ReviewItem { id: number; drugName: string; specification: string; quantity: number; usageMethod: string; dosage: string; frequency: string; days: number }
export interface PrescriptionReview {
  id: number; prescriptionId: number; prescriptionNo: string; versionNo: number; status: 'PENDING' | 'APPROVED' | 'RETURNED' | 'CANCELLED'
  patientId: number; patientName: string; patientAge: number | null; patientGender: string | null
  doctorId: number; doctorName: string | null; totalAmount: number; prescriptionStatus: string
  ruleVersion: string | null; ruleHits: ReviewRuleHit[]; items: ReviewItem[]
  submittedAt: string | null; reviewerName: string | null; reviewedAt: string | null; reviewComment: string | null
  doctorResponse: string | null
}
export const listPrescriptionReviews = async (status = ''): Promise<PrescriptionReview[]> =>
  ((await http.get('/staff/pharmacy/reviews', { params: status ? { status } : {} })) as any).list || []
export const decidePrescriptionReview = async (id: number, decision: 'APPROVE' | 'RETURN', comment: string): Promise<PrescriptionReview> =>
  ((await http.post(`/staff/pharmacy/reviews/${id}/decision`, { decision, comment })) as any).list[0]
export const listMyPrescriptionReviews = async (): Promise<PrescriptionReview[]> => ((await http.get('/staff/prescriptions/reviews/mine')) as any).list || []
export const resubmitPrescriptionReview = async (prescriptionId: number, response: string): Promise<PrescriptionReview> =>
  ((await http.post(`/staff/prescriptions/${prescriptionId}/review/resubmit`, { response })) as any).list[0]
