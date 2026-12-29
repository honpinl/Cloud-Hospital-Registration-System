// P1-B展示用枚举标签：界面不得直接暴露 ATTENDING/PENDING_PATIENT/NONE 等后端码。
export function doctorLevelLabel(code: string | null | undefined, english = false): string {
  const labels: Record<string, [string, string]> = {
    ATTENDING: ['主治医师', 'Attending physician'],
    ASSOCIATE_CHIEF: ['副主任医师', 'Associate chief physician'],
    CHIEF: ['主任医师', 'Chief physician'],
  }
  if (!code) return '-'
  const pair = labels[code]
  return pair ? (english ? pair[1] : pair[0]) : code
}

export function replacementStatusLabel(code: string | null | undefined, english = false): string {
  const labels: Record<string, [string, string]> = {
    PENDING_PATIENT: ['待患者选择', 'Awaiting patient choice'],
    ACCEPTED: ['已接受替诊', 'Accepted'],
    REJECTED: ['已拒绝，待人工跟进', 'Declined · staff follow-up pending'],
    MANUAL_CLOSED: ['已拒绝，人工跟进已办结', 'Declined · staff follow-up closed'],
    INVALIDATED: ['已失效（原挂号状态已变或日期已过）', 'Invalidated (registration changed or original date passed)'],
  }
  if (!code) return '-'
  const pair = labels[code]
  return pair ? (english ? pair[1] : pair[0]) : code
}

export function replacementFollowUpLabel(code: string | null | undefined, english = false): string {
  const labels: Record<string, [string, string]> = {
    NONE: ['无需人工跟进', 'No follow-up required'],
    OPEN: ['待人工跟进', 'Follow-up pending'],
    CLOSED: ['人工跟进已关闭', 'Follow-up closed'],
  }
  if (!code) return '-'
  const pair = labels[code]
  return pair ? (english ? pair[1] : pair[0]) : code
}
