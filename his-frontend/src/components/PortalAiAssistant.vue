<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { askAiQuestion, type AiAnswerVO, type AiRouteKey } from '../api/public/ai'
import { usePreferenceStore } from '../stores/preference'

interface UserMessage {
  id: number
  role: 'user'
  text: string
}

interface AssistantMessage {
  id: number
  role: 'assistant'
  text: string
  result?: AiAnswerVO
  error?: boolean
}

type ChatMessage = UserMessage | AssistantMessage

const MAX_QUESTION_LENGTH = 300
const QUICK_KEYS = ['cancel', 'arrival', 'online', 'elder', 'return'] as const
/** 白名单路由映射：只导航到本工程已注册的公众页面，绝不读取模型返回的 URL/脚本。 */
const PORTAL_ROUTE_BY_KEY: Record<AiRouteKey, string> = {
  SCHEDULE_SEARCH: '/',
  MY_REGISTRATIONS: '/my-registrations',
  PREFERENCES: '/preferences',
  NOTIFICATIONS: '/notifications',
}

const { t } = useI18n()
const router = useRouter()
const prefs = usePreferenceStore()

const open = ref(false)
const thinking = ref(false)
const input = ref('')
const messages = ref<ChatMessage[]>([])
const fab = ref<HTMLButtonElement | null>(null)
const drawer = ref<HTMLElement | null>(null)
const inputEl = ref<HTMLInputElement | null>(null)
const messagesBox = ref<HTMLElement | null>(null)
let nextId = 1
let session = 0

const quickQuestions = computed(() => QUICK_KEYS.map((key) => t(`ai.quick.${key}`)))

function focusInput(): void {
  void nextTick(() => {
    inputEl.value?.focus()
  })
}

function openDrawer(): void {
  if (open.value) {
    return
  }
  open.value = true
  focusInput()
}

/** 关闭即清空当前会话内存并返回焦点到入口按钮（不写 localStorage/cookie）。 */
function closeDrawer(): void {
  if (!open.value) {
    return
  }
  session += 1
  open.value = false
  thinking.value = false
  messages.value = []
  input.value = ''
  void nextTick(() => {
    fab.value?.focus()
  })
}

async function scrollToBottom(): Promise<void> {
  await nextTick()
  const box = messagesBox.value
  if (box) {
    box.scrollTop = box.scrollHeight
  }
}

function localizedError(error: unknown): string {
  const status = (error as { status?: number } | null)?.status
  const message = error instanceof Error ? error.message : ''
  if (status === 0 || (status !== undefined && status >= 500)) {
    return t('ai.error.network')
  }
  if (!message || /network error|timeout|failed to fetch|ECONN|ERR_NETWORK/i.test(message)) {
    return t('ai.error.network')
  }
  return message
}

async function send(raw: string): Promise<void> {
  if (thinking.value) {
    return
  }
  const question = raw.replace(/\s+/g, ' ').trim()
  if (!question) {
    return
  }
  if (question.length > MAX_QUESTION_LENGTH) {
    messages.value.push({ id: nextId++, role: 'user', text: question.slice(0, MAX_QUESTION_LENGTH) })
  } else {
    messages.value.push({ id: nextId++, role: 'user', text: question })
  }
  input.value = ''
  thinking.value = true
  const activeSession = session
  const language = prefs.language
  void scrollToBottom()
  try {
    const result = await askAiQuestion({ question: question.slice(0, MAX_QUESTION_LENGTH), language })
    if (activeSession !== session) {
      return
    }
    messages.value.push({ id: nextId++, role: 'assistant', text: result.answerText, result })
  } catch (error) {
    if (activeSession !== session) {
      return
    }
    messages.value.push({ id: nextId++, role: 'assistant', text: localizedError(error), error: true })
  } finally {
    if (activeSession === session) {
      thinking.value = false
      void scrollToBottom()
    }
  }
}

function sourceLabel(key: string): string {
  // 本工程语言资源使用扁平的带点键；知识条目 key 中的 . 映射为 _ 后直接取译文，缺失时回退原 key
  const path = `ai.source.${key.replace(/\./g, '_')}`
  const label = t(path)
  return label !== path ? label : key
}

function goRoute(routeKey: AiRouteKey): void {
  const target = PORTAL_ROUTE_BY_KEY[routeKey]
  if (!target) {
    return
  }
  void router.push(target)
  closeDrawer()
}

function onDrawerKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') {
    event.preventDefault()
    closeDrawer()
    return
  }
  if (event.key !== 'Tab') {
    return
  }
  const root = drawer.value
  if (!root) {
    return
  }
  const focusable = Array.from(
    root.querySelectorAll<HTMLElement>(
      'button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), a[href], [tabindex]:not([tabindex="-1"])',
    ),
  )
  if (focusable.length === 0) {
    return
  }
  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  const active = document.activeElement
  if (event.shiftKey) {
    if (active === first || !root.contains(active)) {
      event.preventDefault()
      last.focus()
    }
  } else if (active === last) {
    event.preventDefault()
    first.focus()
  }
}
</script>

<template>
  <div class="ai-root">
    <button
      ref="fab"
      class="ai-fab"
      type="button"
      :aria-label="t('ai.open')"
      :aria-expanded="open"
      aria-controls="portal-ai-drawer"
      @click="openDrawer"
    >
      <span class="ai-spark" aria-hidden="true">✦</span>
      <span class="ai-fab-text">
        <strong>{{ t('ai.title') }}</strong>
        <small>{{ t('ai.fabSub') }}</small>
      </span>
    </button>

    <template v-if="open">
      <div class="ai-overlay" data-testid="ai-overlay" @click="closeDrawer"></div>
      <aside
        id="portal-ai-drawer"
        ref="drawer"
        class="ai-drawer"
        role="dialog"
        aria-modal="true"
        :aria-label="t('ai.title')"
        @keydown="onDrawerKeydown"
      >
        <header class="ai-head">
          <div class="ai-avatar" aria-hidden="true">✦</div>
          <div class="ai-heading">
            <h2>{{ t('ai.title') }}</h2>
            <p>{{ t('ai.subtitle') }}</p>
          </div>
          <button class="ai-close" type="button" :aria-label="t('ai.close')" @click="closeDrawer">✕</button>
        </header>

        <p class="ai-disclaimer" role="note">
          <span aria-hidden="true">ⓘ</span>
          <span>{{ t('ai.disclaimer') }}</span>
        </p>

        <div
          ref="messagesBox"
          class="ai-messages"
          role="log"
          aria-live="polite"
          aria-relevant="additions"
          :aria-label="t('ai.messagesLabel')"
        >
          <div v-if="messages.length === 0" class="ai-welcome">
            <h3>{{ t('ai.welcomeTitle') }}</h3>
            <p>{{ t('ai.welcomeBody') }}</p>
            <p class="ai-privacy-hint">{{ t('ai.privacyHint') }}</p>
          </div>

          <template v-for="message in messages" :key="message.id">
            <div v-if="message.role === 'user'" class="ai-msg user">
              <span class="ai-badge">{{ t('ai.me') }}</span>
              <div class="ai-bubble">{{ message.text }}</div>
            </div>
            <div v-else class="ai-msg bot">
              <span class="ai-badge" aria-hidden="true">✦</span>
              <div class="ai-msg-content">
                <div class="ai-bubble" :class="{ 'ai-bubble-error': message.error }">{{ message.text }}</div>
                <template v-if="message.result">
                  <div v-if="message.result.suggestedActions.length" class="ai-actions">
                    <button
                      v-for="action in message.result.suggestedActions"
                      :key="action.routeKey"
                      type="button"
                      class="btn btn-sm ai-action-btn"
                      @click="goRoute(action.routeKey)"
                    >
                      {{ action.label }} →
                    </button>
                  </div>
                  <p class="ai-note">
                    {{ t(`ai.mode.${message.result.answerMode}`) }} · {{ t(`ai.modeNote.${message.result.answerMode}`) }}
                  </p>
                  <div v-if="message.result.citedKnowledgeKeys.length" class="ai-sources" :aria-label="t('ai.sourcesLabel')">
                    <span v-for="key in message.result.citedKnowledgeKeys" :key="key" class="ai-source">
                      {{ sourceLabel(key) }}
                    </span>
                  </div>
                  <p v-else-if="message.result.answerMode === 'LLM_RAG'" class="ai-note">{{ t('ai.generalNote') }}</p>
                  <p v-else class="ai-note ai-boundary-note">{{ t('ai.boundaryNote') }}</p>
                </template>
              </div>
            </div>
          </template>

          <div v-if="thinking" class="ai-msg bot">
            <span class="ai-badge" aria-hidden="true">✦</span>
            <div class="ai-bubble ai-thinking">
              {{ t('ai.thinking') }}
              <span class="ai-dots" aria-hidden="true"><i></i><i></i><i></i></span>
            </div>
          </div>
        </div>

        <div class="ai-quick" :aria-label="t('ai.quickLabel')">
          <button
            v-for="question in quickQuestions"
            :key="question"
            type="button"
            class="ai-quick-btn"
            :disabled="thinking"
            @click="send(question)"
          >
            {{ question }}
          </button>
        </div>

        <form class="ai-form" @submit.prevent="send(input)">
          <label class="sr-only" for="ai-question-input">{{ t('ai.inputLabel') }}</label>
          <input
            id="ai-question-input"
            ref="inputEl"
            v-model="input"
            class="ai-input"
            type="text"
            :maxlength="MAX_QUESTION_LENGTH"
            autocomplete="off"
            :placeholder="t('ai.placeholder')"
            :disabled="thinking"
          />
          <span class="ai-count" aria-hidden="true">{{ input.length }}/{{ MAX_QUESTION_LENGTH }}</span>
          <button class="ai-send" type="submit" :disabled="thinking || !input.trim()">
            {{ t('ai.send') }}
          </button>
        </form>
      </aside>
    </template>
  </div>
</template>

<style scoped>
.ai-root {
  font-family: var(--font-sans);
}

.ai-fab {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 65;
  border: 0;
  border-radius: 18px;
  padding: 13px 18px 13px 15px;
  display: flex;
  align-items: center;
  gap: 10px;
  color: #fff;
  background: var(--color-ai-gradient);
  box-shadow: 0 14px 34px rgba(20, 74, 130, 0.32);
  font-weight: 800;
  letter-spacing: 0.02em;
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.ai-fab:hover {
  transform: translateY(-2px);
  box-shadow: 0 17px 38px rgba(20, 74, 130, 0.4);
}

.ai-spark {
  display: grid;
  place-items: center;
  width: 1.8em;
  height: 1.8em;
  border-radius: 0.62em;
  background: rgba(255, 255, 255, 0.19);
  font-size: 0.95em;
}

.ai-fab-text {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.25;
  text-align: left;
}

.ai-fab-text small {
  display: block;
  font-size: 0.66em;
  font-weight: 500;
  opacity: 0.85;
  letter-spacing: 0.03em;
  margin-top: 2px;
}

.ai-overlay {
  position: fixed;
  inset: 0;
  background: var(--color-backdrop);
  z-index: 70;
  backdrop-filter: blur(2px);
}

.ai-drawer {
  position: fixed;
  z-index: 75;
  right: 24px;
  bottom: 24px;
  width: min(425px, calc(100vw - 28px));
  height: min(680px, calc(100vh - 48px));
  background: var(--color-surface);
  color: var(--color-text);
  border: 1.5px solid var(--color-border);
  border-radius: 1.5em;
  box-shadow: var(--shadow-modal);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  animation: ai-in 0.22s ease;
}

@keyframes ai-in {
  from {
    opacity: 0;
    transform: translateY(14px) scale(0.98);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

.ai-head {
  padding: 1em 1.1em 0.9em;
  background: var(--color-ai-head);
  color: #fff;
  display: flex;
  gap: 0.75em;
  align-items: flex-start;
}

.ai-avatar {
  flex: 0 0 auto;
  width: 2.45em;
  height: 2.45em;
  border-radius: 0.82em;
  background: rgba(255, 255, 255, 0.17);
  display: grid;
  place-items: center;
  font-weight: 900;
  font-size: 1.05em;
}

.ai-heading {
  min-width: 0;
}

.ai-head h2 {
  margin: 0;
  font-size: 1.03em;
  line-height: 1.4;
}

.ai-head p {
  margin: 0.15em 0 0;
  font-size: 0.72em;
  color: #d8ecff;
  letter-spacing: 0.02em;
  line-height: 1.45;
}

.ai-close {
  margin-left: auto;
  background: rgba(255, 255, 255, 0.15);
  color: #fff;
  border: 0;
  border-radius: 0.62em;
  width: 2.1em;
  height: 2.1em;
  font-size: 1em;
  line-height: 1;
  flex: 0 0 auto;
}

.ai-disclaimer {
  margin: 0;
  padding: 0.6em 0.95em;
  background: var(--color-bg-soft);
  border-bottom: 1px solid var(--color-border);
  color: var(--color-text-2);
  font-size: 0.76em;
  line-height: 1.6;
  display: flex;
  gap: 0.4em;
  align-items: flex-start;
}

.ai-messages {
  flex: 1;
  overflow-y: auto;
  padding: 1em 0.95em 0.7em;
  display: flex;
  flex-direction: column;
  gap: 0.8em;
}

.ai-welcome {
  text-align: left;
  padding: 0.2em 0;
}

.ai-welcome h3 {
  margin: 0.25em 0 0.35em;
  font-size: 1.04em;
}

.ai-welcome p {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.84em;
  line-height: 1.75;
}

.ai-welcome .ai-privacy-hint {
  margin-top: 0.55em;
  padding: 0.55em 0.7em;
  border-radius: 0.7em;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-size: 0.78em;
}

.ai-msg {
  max-width: 94%;
  display: flex;
  gap: 0.5em;
  align-items: flex-start;
}

.ai-msg.user {
  align-self: flex-end;
  flex-direction: row-reverse;
}

.ai-badge {
  flex: 0 0 auto;
  width: 1.85em;
  height: 1.85em;
  border-radius: 0.58em;
  background: var(--color-ai-gradient);
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 0.76em;
  font-weight: 800;
}

.ai-msg.user .ai-badge {
  background: var(--color-bg-soft);
  color: var(--color-brand-ink);
}

.ai-msg-content {
  min-width: 0;
}

.ai-bubble {
  padding: 0.72em 0.85em;
  border-radius: 1em;
  background: var(--color-surface-2);
  border: 1px solid var(--color-border);
  font-size: 0.88em;
  line-height: 1.72;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.ai-msg.user .ai-bubble {
  background: linear-gradient(135deg, #1a5585, #0d7b7c);
  color: #fff;
  border: 0;
  border-radius: 1em 1em 0.25em 1em;
}

.ai-msg.bot .ai-bubble {
  border-top-left-radius: 0.28em;
}

.ai-bubble-error {
  background: var(--color-danger-bg);
  border-color: var(--color-danger);
  color: var(--color-danger);
}

.ai-note {
  margin: 0.4em 0 0;
  font-size: 0.73em;
  color: var(--color-text-2);
  line-height: 1.55;
}

.ai-boundary-note {
  color: var(--color-warn);
}

.ai-sources {
  display: flex;
  flex-wrap: wrap;
  gap: 0.35em;
  margin-top: 0.45em;
}

.ai-source {
  font-size: 0.7em;
  padding: 0.22em 0.5em;
  border-radius: 0.45em;
  background: var(--color-bg-soft);
  color: var(--color-text-2);
  border: 1px solid var(--color-border);
}

.ai-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 0.42em;
  margin-top: 0.55em;
}

.ai-action-btn {
  font-size: 0.8em;
  padding: 0.45em 0.72em;
  min-height: 2.2em;
  background: var(--color-surface);
  border-color: var(--color-brand-2);
  color: var(--color-brand-ink);
}

.ai-quick {
  padding: 0.35em 0.95em 0.65em;
  display: flex;
  flex-wrap: wrap;
  gap: 0.38em;
}

.ai-quick-btn {
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text-2);
  border-radius: 999px;
  padding: 0.36em 0.68em;
  font-size: 0.74em;
  font-weight: 650;
  line-height: 1.45;
  text-align: left;
}

.ai-quick-btn:hover:not(:disabled) {
  border-color: var(--color-brand);
  color: var(--color-brand-ink);
  background: var(--color-bg-soft);
}

.ai-quick-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.ai-form {
  display: flex;
  align-items: center;
  gap: 0.45em;
  padding: 0.72em 0.9em calc(0.88em + env(safe-area-inset-bottom, 0px));
  border-top: 1px solid var(--color-border);
  background: var(--color-surface);
  position: relative;
}

.ai-input {
  flex: 1;
  min-width: 0;
  border: 1.5px solid var(--color-border);
  border-radius: 0.9em;
  background: var(--color-surface-2);
  color: var(--color-text);
  padding: 0.72em 3.3em 0.72em 0.8em;
  font-size: 0.87em;
}

.ai-count {
  position: absolute;
  right: 6.3em;
  bottom: 1.65em;
  font-size: 0.66em;
  color: var(--color-text-2);
  pointer-events: none;
}

.ai-send {
  border: 0;
  border-radius: 0.82em;
  background: var(--color-ai-gradient);
  color: #fff;
  font-weight: 800;
  padding: 0.68em 1em;
  font-size: 0.84em;
  flex: 0 0 auto;
}

.ai-send:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.ai-thinking {
  display: inline-flex;
  align-items: center;
  gap: 0.35em;
}

.ai-dots {
  display: inline-flex;
  gap: 3px;
}

.ai-dots i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.4;
  animation: ai-blink 1s infinite;
}

.ai-dots i:nth-child(2) {
  animation-delay: 0.2s;
}

.ai-dots i:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes ai-blink {
  50% {
    opacity: 1;
  }
}

:global(html.elder-mode) .ai-fab {
  font-size: 1.06em;
  padding: 15px 20px;
}

:global(html.elder-mode) .ai-drawer {
  font-size: 1.04em;
}

:global(html.elder-mode) .ai-quick-btn,
:global(html.elder-mode) .ai-action-btn,
:global(html.elder-mode) .ai-send {
  min-height: 2.75em;
}

@media (max-width: 600px) {
  .ai-fab {
    right: 14px;
    bottom: 16px;
    padding: 12px 15px;
  }

  .ai-drawer {
    right: 0;
    bottom: 0;
    width: 100vw;
    height: 86vh;
    max-height: none;
    border-radius: 1.3em 1.3em 0 0;
    border-left: 0;
    border-right: 0;
    border-bottom: 0;
  }
}
</style>
