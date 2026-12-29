<script setup lang="ts">
import { useI18n } from 'vue-i18n'

defineProps<{ pending?: boolean; savedAt?: string; disabled?: boolean }>()
defineEmits<{ (event: 'restore'): void; (event: 'discard'): void }>()
const { t, locale } = useI18n()

function displayTime(value?: string): string {
  if (!value) return ''
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return value
  return d.toLocaleString(locale.value === 'en-US' ? 'en-US' : 'zh-CN', { hour12: false })
}
</script>

<template>
  <div v-if="pending" class="draft-banner pending" role="status" data-testid="form-draft-prompt">
    <div>
      <strong>{{ t('draft.foundTitle') }}</strong>
      <span>{{ t('draft.savedAt', { time: displayTime(savedAt) }) }} · {{ t('draft.localOnly') }}</span>
    </div>
    <div class="draft-actions">
      <el-button type="primary" size="small" :disabled="disabled" @click="$emit('restore')">{{ t('draft.restore') }}</el-button>
      <el-button size="small" :disabled="disabled" @click="$emit('discard')">{{ t('draft.discard') }}</el-button>
    </div>
  </div>
  <div v-else-if="savedAt" class="draft-banner saved" role="status" data-testid="form-draft-saved">
    <span>{{ t('draft.autoSaved', { time: displayTime(savedAt) }) }} · {{ t('draft.notSubmitted') }}</span>
  </div>
</template>

<style scoped>
.draft-banner { border: 1px solid var(--color-border); border-radius: 12px; padding: 10px 12px; margin-bottom: 12px; font-size: 0.88em; line-height: 1.55; }
.draft-banner.pending { background: var(--color-warning-soft); display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px; }
.draft-banner.pending strong { margin-right: 8px; color: var(--color-text); }
.draft-banner.saved { background: var(--color-bg-soft); color: var(--color-text-2); }
.draft-actions { display: flex; gap: 6px; }
</style>
