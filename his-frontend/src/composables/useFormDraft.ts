import { ref, watch, type Ref } from 'vue'
import { useAuthStore } from '../stores/auth'

export const FORM_DRAFT_PREFIX = 'his.form-draft.v1:'
const VERSION = 1
const DEFAULT_MAX_AGE_MS = 7 * 24 * 60 * 60 * 1000
const SENSITIVE_KEY = /password|passwd|token|authorization|documentNo|idCard|cardNo/i

export interface FormDraftEnvelope<T> {
  version: number
  savedAt: string
  data: T
}

interface UseFormDraftOptions<T> {
  /** 业务表单命名空间，例如 staff-medical-record。 */
  namespace: string
  /** 业务实例作用域，例如 registrationId；保存键还包含当前登录账号/角色。 */
  scope: () => string | number
  enabled: () => boolean
  onRestore: (data: T) => void
  maxAgeMs?: number
}

/** 仅保留普通对象/数组/字符串/数字/布尔/null，并剔除凭据类字段的防御性白名单清洗。 */
export function sanitizeDraftValue<T>(value: T): T {
  return scrub(value, 0) as T
}

function scrub(value: unknown, depth: number): unknown {
  if (depth > 12) return undefined
  if (value === null || typeof value === 'string' || typeof value === 'number' || typeof value === 'boolean') return value
  if (Array.isArray(value)) return value.map((item) => scrub(item, depth + 1)).filter((item) => item !== undefined)
  if (typeof value === 'object') {
    const output: Record<string, unknown> = {}
    for (const [key, item] of Object.entries(value as Record<string, unknown>)) {
      if (SENSITIVE_KEY.test(key) || typeof item === 'function') continue
      const clean = scrub(item, depth + 1)
      if (clean !== undefined) output[key] = clean
    }
    return output
  }
  return undefined
}

/**
 * FR-37 / NFR-11 通用表单草稿：按“命名空间 + 登录主体 + 业务作用域”隔离在浏览器localStorage。
 * 草稿只用于恢复未提交输入，不调用业务接口、不改变正式业务状态；刷新/重开时由调用方提示恢复或放弃。
 * 调用方只传明确的可恢复字段，成功提交/明确重置后必须 clearDraft()。
 */
export function useFormDraft<T>(options: UseFormDraftOptions<T>) {
  const auth = useAuthStore()
  const pendingDraft = ref<FormDraftEnvelope<T> | null>(null) as Ref<FormDraftEnvelope<T> | null>
  const savedAt = ref('')
  let timer: ReturnType<typeof setTimeout> | null = null

  function key(): string | null {
    if (!options.enabled() || options.scope() === undefined || options.scope() === null || options.scope() === '') return null
    // 员工登录VO主键为staffId；公众账号对象主键为id。绝不使用undefined作为隔离主体。
    const owner = auth.staffUser?.staffId != null
      ? `staff:${auth.staffUser.staffId}`
      : auth.publicAccount?.id != null ? `public:${auth.publicAccount.id}` : 'anonymous'
    return `${FORM_DRAFT_PREFIX}${options.namespace}:${owner}:${String(options.scope())}`
  }

  function readDraft(): void {
    pendingDraft.value = null
    savedAt.value = ''
    const storageKey = key()
    if (!storageKey) return
    try {
      const raw = localStorage.getItem(storageKey)
      if (!raw) return
      const envelope = JSON.parse(raw) as FormDraftEnvelope<T>
      const savedMs = Date.parse(envelope.savedAt)
      const maxAge = options.maxAgeMs ?? DEFAULT_MAX_AGE_MS
      if (envelope.version !== VERSION || !envelope.data || !Number.isFinite(savedMs) || Date.now() - savedMs > maxAge) {
        localStorage.removeItem(storageKey)
        return
      }
      pendingDraft.value = envelope
      savedAt.value = envelope.savedAt
    } catch {
      // 损坏草稿不应阻塞正式表单；直接清除。
      localStorage.removeItem(storageKey)
    }
  }

  function restoreDraft(): boolean {
    const draft = pendingDraft.value
    if (!draft) return false
    pendingDraft.value = null
    savedAt.value = draft.savedAt
    options.onRestore(sanitizeDraftValue(draft.data))
    return true
  }

  function discardDraft(): void {
    clearDraft()
  }

  function clearDraft(): void {
    if (timer) clearTimeout(timer)
    timer = null
    const storageKey = key()
    if (storageKey) {
      try { localStorage.removeItem(storageKey) } catch { /* storage unavailable: business submit still succeeds */ }
    }
    pendingDraft.value = null
    savedAt.value = ''
  }

  function saveNow(data: T): void {
    if (!options.enabled() || pendingDraft.value) return
    const storageKey = key()
    if (!storageKey) return
    const savedIso = new Date().toISOString()
    try {
      const envelope: FormDraftEnvelope<T> = { version: VERSION, savedAt: savedIso, data: sanitizeDraftValue(data) }
      localStorage.setItem(storageKey, JSON.stringify(envelope))
      savedAt.value = savedIso
    } catch {
      // 存储满或被禁用时自动保存降级为不保存，绝不阻断正式业务提交。
    }
  }

  /** 输入防抖自动保存；存在待恢复旧草稿时先不覆盖，等用户选择恢复或放弃。 */
  function scheduleDraft(data: T, delayMs = 450): void {
    if (!options.enabled() || pendingDraft.value) return
    if (timer) clearTimeout(timer)
    timer = setTimeout(() => { timer = null; saveNow(data) }, delayMs)
  }

  function reload(): void {
    if (timer) clearTimeout(timer)
    timer = null
    readDraft()
  }

  watch(() => [options.enabled(), options.scope(), auth.staffUser?.staffId, auth.publicAccount?.id], reload, { immediate: true })

  return { pendingDraft, savedAt, key, reload, restoreDraft, discardDraft, clearDraft, scheduleDraft, saveNow }
}
