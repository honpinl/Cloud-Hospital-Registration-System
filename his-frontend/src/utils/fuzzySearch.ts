/**
 * 面向中文/英文混合列表的轻量模糊匹配（不依赖拼音库或网络）。
 * 支持：完整包含、跨字按序匹配（如“心内”命中“心血管内科”）、英文词首字母（如 chd 命中 Coronary Heart Disease Clinic）、
 * 以及词长≥3时的少量错字/漏字/多字近似（如“内分秘”命中“内分泌门诊”）。不宣称拼音/语音识别或医学症状搜索。
 */
const normalize = (value: unknown): string => String(value ?? '')
  .normalize('NFKC').toLowerCase().replace(/[^\p{L}\p{N}]+/gu, '')

function editDistanceWithin(a: string, b: string, limit: number): number {
  if (Math.abs(a.length - b.length) > limit) return limit + 1
  let previous = Array.from({ length: b.length + 1 }, (_, i) => i)
  for (let i = 1; i <= a.length; i++) {
    const current = [i]
    let rowMin = i
    for (let j = 1; j <= b.length; j++) {
      const cost = a[i - 1] === b[j - 1] ? 0 : 1
      const value = Math.min(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
      current.push(value)
      rowMin = Math.min(rowMin, value)
    }
    if (rowMin > limit) return limit + 1
    previous = current
  }
  return previous[b.length]
}

function approximateContainment(text: string, query: string, tolerance: number): number {
  const shortest = Math.max(1, query.length - tolerance)
  const longest = Math.min(text.length, query.length + tolerance)
  let best = tolerance + 1
  for (let length = shortest; length <= longest; length++) {
    for (let start = 0; start + length <= text.length; start++) {
      const distance = editDistanceWithin(query, text.slice(start, start + length), Math.min(tolerance, best - 1))
      if (distance < best) best = distance
    }
  }
  return best
}

function latinInitials(text: string): string {
  return text.normalize('NFKD').replace(/[\u0300-\u036f]/g, '').toLowerCase()
    .split(/[^a-z0-9]+/).filter((token) => token && !['and', 'of', 'the', 'for'].includes(token))
    .map((token) => token[0]).join('')
}

/** 返回越高越相关的分数；0表示不匹配。空query由filter按“全部保留”处理。 */
export function fuzzyScore(query: string, target: unknown): number {
  const q = normalize(query)
  if (!q) return 0
  const raw = String(target ?? '')
  const text = normalize(raw)
  if (!text) return 0
  if (text === q) return 1200 + q.length
  const exactPosition = text.indexOf(q)
  if (exactPosition >= 0) return 950 - Math.min(exactPosition, 80) - Math.min(text.length - q.length, 80) * 0.25
  // 英文按词首缩写搜索，如 chd -> Coronary Heart Disease Clinic；对中文则无副作用。
  if (/^[a-z0-9]{2,}$/.test(q)) {
    const initials = latinInitials(raw)
    const at = initials.indexOf(q)
    if (at >= 0) return 700 - at * 4
  }
  // 跨字按序匹配，宽容中间的修饰字；优先连续紧凑、靠前的匹配。
  let cursor = 0; let matched = 0; let gapPenalty = 0; let previous = -1; let first = -1
  for (let i = 0; i < text.length && matched < q.length; i++) {
    if (text[i] !== q[matched]) continue
    if (first < 0) first = i
    if (previous >= 0) gapPenalty += i - previous - 1
    previous = i; matched++; cursor = i + 1
  }
  if (matched === q.length) return Math.max(520, 720 - gapPenalty * 10 - first * 2 - Math.max(0, q.length - matched))
  // 少量错字/漏字容错只对较长的查询开启，避免“内科/外科”这类短词被误检。
  if (q.length >= 3) {
    const tolerance = Math.min(2, Math.max(1, Math.floor(q.length / 4)))
    const distance = approximateContainment(text, q, tolerance)
    if (distance <= tolerance) {
      const coverage = q.length / Math.max(text.length, q.length)
      return Math.max(220, 480 - distance * 42 - (1 - coverage) * 40)
    }
  }
  return 0
}

function flatten(value: unknown, output: string[], depth = 0): void {
  if (value == null || depth > 3) return
  if (typeof value === 'string' || typeof value === 'number') { output.push(String(value)); return }
  if (Array.isArray(value)) { for (const item of value) flatten(item, output, depth + 1); return }
  if (value instanceof Date) { output.push(value.toISOString()); return }
  if (typeof value === 'object') {
    for (const [key, item] of Object.entries(value as Record<string, unknown>)) {
      if (/password|hash|token|secret/i.test(key)) continue
      flatten(item, output, depth + 1)
    }
  }
}

export function fuzzyScoreOf(query: string, target: unknown): number {
  if (!normalize(query)) return 0
  const fields: string[] = []
  flatten(target, fields)
  return fields.reduce((best, field) => Math.max(best, fuzzyScore(query, field)), 0)
}

/** 过滤并按相关度稳定排序；空查询原样返回。 */
export function fuzzyFilter<T>(items: T[], query: string, accessor: (item: T) => unknown = (item) => item): T[] {
  if (!normalize(query)) return items
  return items.map((item, index) => ({ item, index, score: fuzzyScoreOf(query, accessor(item)) }))
    .filter((entry) => entry.score > 0)
    .sort((a, b) => b.score - a.score || a.index - b.index)
    .map((entry) => entry.item)
}

export interface HighlightPart { text: string; matched: boolean }

/** 给结果说明中的命中字段着色：连续命中按原位置，跨字/缩写按命中的单字；近似错字不误标不存在的字。 */
export function highlightParts(text: string, query: string): HighlightPart[] {
  const source = String(text ?? '')
  if (!normalize(query) || !source) return [{ text: source, matched: false }]
  const rawLower = source.toLowerCase()
  const qLower = query.normalize('NFKC').toLowerCase().trim()
  const exact = rawLower.indexOf(qLower)
  if (exact >= 0) {
    const parts: HighlightPart[] = []
    if (exact > 0) parts.push({ text: source.slice(0, exact), matched: false })
    parts.push({ text: source.slice(exact, exact + qLower.length), matched: true })
    if (exact + qLower.length < source.length) parts.push({ text: source.slice(exact + qLower.length), matched: false })
    return parts
  }
  const q = normalize(query); let pointer = 0; const matched = new Set<number>()
  for (let i = 0; i < source.length && pointer < q.length; i++) {
    if (normalize(source[i]) === q[pointer]) { matched.add(i); pointer++ }
  }
  if (pointer < q.length) return [{ text: source, matched: false }]
  const parts: HighlightPart[] = []
  for (let i = 0; i < source.length; i++) {
    const last = parts[parts.length - 1]; const hit = matched.has(i)
    if (last && last.matched === hit) last.text += source[i]
    else parts.push({ text: source[i], matched: hit })
  }
  return parts
}
