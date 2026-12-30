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

/**
 * 地图/小卡片短名：
 * - 教学模拟院区名（如“东软云医院（高新院区）”）取括号内的院区名；
 * - 真实医院去掉“成都市”前缀与括号内别名（如“四川省第三人民医院（…）”→“四川省第三人民医院”）。
 */
export function shortHospitalName(h: Pick<Hospital, 'nameZh' | 'nameEn'>, locale: string): string {
  const full = localizedHospitalName(h, locale)
  if (full.startsWith('东软云医院')) {
    const matched = full.match(/[（(]([^）)]+)[）)]/)
    return matched ? matched[1] : full
  }
  const short = full.replace(/^成都市/, '').replace(/[（(][^）)]*[）)]/g, '').trim()
  return short || full
}

/** 高德 URI：无需 JS Key 即可打开高德地图网页查看/导航到院区（GCJ-02）。 */
export function amapNavigationUrl(h: Pick<Hospital, 'longitude' | 'latitude' | 'nameZh' | 'addressZh'>): string {
  return `https://uri.amap.com/marker?position=${h.longitude},${h.latitude}` +
    `&name=${encodeURIComponent(h.nameZh)}&address=${encodeURIComponent(h.addressZh)}` +
    '&src=neusoft-cloud-hospital&coordinate=gaode&callnative=0'
}
