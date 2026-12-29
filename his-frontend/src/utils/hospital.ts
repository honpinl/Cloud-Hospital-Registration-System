import type { Hospital } from '../api/hospital'

export function localizedHospitalName(h: Pick<Hospital, 'nameZh' | 'nameEn'>, locale: string): string {
  return locale === 'en-US' ? (h.nameEn || h.nameZh) : (h.nameZh || h.nameEn)
}

export function localizedHospitalAddress(h: Pick<Hospital, 'addressZh' | 'addressEn'>, locale: string): string {
  return locale === 'en-US' ? (h.addressEn || h.addressZh) : (h.addressZh || h.addressEn)
}

export function localizedHospitalIntro(h: Pick<Hospital, 'introZh' | 'introEn'>, locale: string): string {
  return locale === 'en-US' ? (h.introEn || h.introZh || '') : (h.introZh || h.introEn || '')
}

/** 取括号中的院区短名，例如“东软云医院（高新院区）”→“高新院区”。 */
export function shortHospitalName(h: Pick<Hospital, 'nameZh' | 'nameEn'>, locale: string): string {
  const full = localizedHospitalName(h, locale)
  const matched = full.match(/[（(]([^）)]+)[）)]/)
  return matched ? matched[1] : full
}

/** 高德 URI：无需 JS Key 即可打开高德地图网页查看/导航到院区（GCJ-02）。 */
export function amapNavigationUrl(h: Pick<Hospital, 'longitude' | 'latitude' | 'nameZh' | 'addressZh'>): string {
  return `https://uri.amap.com/marker?position=${h.longitude},${h.latitude}` +
    `&name=${encodeURIComponent(h.nameZh)}&address=${encodeURIComponent(h.addressZh)}` +
    '&src=neusoft-cloud-hospital&coordinate=gaode&callnative=0'
}
