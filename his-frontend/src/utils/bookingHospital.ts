/** 当前预约医院（龙泉驿区真实医院参考 ID）本地记忆；仅保存编号等非敏感信息。 */
const KEY = 'his.bookingHospitalId'

export function getSelectedBookingHospitalId(): number | null {
  try {
    const raw = localStorage.getItem(KEY)
    const n = raw == null || raw === '' ? NaN : Number(raw)
    return Number.isFinite(n) && n > 0 ? Math.trunc(n) : null
  } catch {
    return null
  }
}

export function setSelectedBookingHospitalId(id: number | null): void {
  try {
    if (id == null || !Number.isFinite(id) || id <= 0) localStorage.removeItem(KEY)
    else localStorage.setItem(KEY, String(Math.trunc(id)))
  } catch {
    /* 浏览器禁用存储时忽略，仅本次会话有效 */
  }
}
