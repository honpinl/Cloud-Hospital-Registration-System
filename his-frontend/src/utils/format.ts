export function formatDateTime(value?: string | null): string {
  if (!value) {
    return '—'
  }
  return value.replace('T', ' ').replace(/\.\d+.*$/, '').replace(/Z$/, '')
}

export function formatMoney(value?: number | string | null): string {
  const num = Number(value ?? 0)
  return Number.isFinite(num) ? `¥${num.toFixed(2)}` : '¥0.00'
}
