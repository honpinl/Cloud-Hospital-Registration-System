<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'

const props = defineProps<{ registration: any }>()
const emit = defineEmits<{ (event: 'expired'): void }>()
const { t } = useI18n()
const remaining = ref(0)
const locallyExpired = ref(false)
let timer: ReturnType<typeof setInterval> | null = null
let deadlineMs = 0

const isSameDayWindow = computed(() => props.registration?.cancelRuleCode === 'SAME_DAY_FIVE_MINUTES')
const canCancelNow = computed(() => !!props.registration?.canCancel && !locallyExpired.value)
const countdownText = computed(() => {
  const total = Math.max(0, remaining.value)
  const minutes = Math.floor(total / 60).toString().padStart(2, '0')
  const seconds = (total % 60).toString().padStart(2, '0')
  return `${minutes}:${seconds}`
})

function clearTimer() {
  if (timer) clearInterval(timer)
  timer = null
}

function tick() {
  remaining.value = Math.max(0, Math.ceil((deadlineMs - Date.now()) / 1000))
  if (remaining.value <= 0) {
    clearTimer()
    locallyExpired.value = true
    emit('expired')
  }
}

function syncFromServer() {
  clearTimer()
  locallyExpired.value = false
  remaining.value = Math.max(0, Number(props.registration?.cancelRemainingSeconds) || 0)
  if (props.registration?.canCancel && isSameDayWindow.value && remaining.value > 0) {
    deadlineMs = Date.now() + remaining.value * 1000
    timer = setInterval(tick, 1000)
  }
}

watch(() => [props.registration?.canCancel, props.registration?.cancelRuleCode, props.registration?.cancelRemainingSeconds], syncFromServer)
onMounted(syncFromServer)
onBeforeUnmount(clearTimer)
</script>

<template>
  <div class="cancel-deadline" data-testid="cancel-deadline-notice">
    <template v-if="canCancelNow">
      <template v-if="isSameDayWindow">
        <span>{{ t('portal.reg.countdownLabel') }}</span>
        <el-tag type="warning" effect="plain" data-testid="cancel-countdown">{{ t('portal.reg.countdownValue', { time: countdownText }) }}</el-tag>
        <small>{{ t('portal.reg.deadline', { time: registration.cancellableUntil }) }} · {{ t('portal.reg.countdownHint') }}</small>
      </template>
      <template v-else>
        <span>{{ t('portal.reg.beforeDateDeadline', { time: registration.cancellableUntil }) }}</span>
        <small>{{ t('portal.reg.countdownHint') }}</small>
      </template>
    </template>
    <span v-else class="hint">{{ locallyExpired ? t('portal.reg.expired') : t('portal.reg.cannotCancel') }}</span>
  </div>
</template>

<style scoped>
.cancel-deadline { display: flex; flex-direction: column; align-items: flex-start; gap: 4px; line-height: 1.5; }
.cancel-deadline small { color: var(--color-text-2); font-size: 0.78em; }
</style>
