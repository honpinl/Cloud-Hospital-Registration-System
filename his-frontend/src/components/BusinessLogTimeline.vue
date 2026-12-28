<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { BusinessLogVO } from '../api/tech'
import { formatDateTime } from '../utils/format'

defineProps<{
  logs: BusinessLogVO[]
  loading?: boolean
}>()

const { t } = useI18n()

// 本工程语言资源为扁平的带点键，t() 找不到时返回键名本身，据此回退原始编码
function actionLabel(action: string): string {
  const key = `tech.logAction.${action}`
  const label = t(key)
  return label !== key ? label : action
}

function operatorTypeLabel(type: string | null): string {
  if (!type) {
    return '—'
  }
  const key = `enum.operatorType.${type}`
  const label = t(key)
  return label !== key ? label : type
}

function statusLabel(status: string | null): string {
  if (!status) {
    return '—'
  }
  const key = `enum.status.${status}`
  const label = t(key)
  return label !== key ? label : status
}
</script>

<template>
  <div class="log-panel" aria-live="polite">
    <p v-if="loading" class="hint">{{ t('tech.logsLoading') }}</p>
    <p v-else-if="logs.length === 0" class="hint">{{ t('tech.logsEmpty') }}</p>
    <ol v-else class="log-list">
      <li v-for="log in logs" :key="log.id" class="log-item">
        <div class="log-head">
          <strong>{{ actionLabel(log.action) }}</strong>
          <span class="log-time">{{ formatDateTime(log.occurredAt) }}</span>
        </div>
        <div class="log-meta">
          {{ operatorTypeLabel(log.operatorType) }} · {{ log.operatorName || '—' }} ·
          {{ t('tech.logOperator', { id: log.operatorId ?? '—' }) }}
        </div>
        <div class="log-status">
          <template v-if="log.fromStatus || log.toStatus">
            <span v-if="log.fromStatus && log.toStatus && log.fromStatus !== log.toStatus">
              {{ t('tech.logStatusChange', { from: statusLabel(log.fromStatus), to: statusLabel(log.toStatus) }) }}
            </span>
            <span v-else>{{ t('tech.logStatusSame', { status: statusLabel(log.toStatus || log.fromStatus) }) }}</span>
          </template>
          <span v-if="log.amount !== null" class="log-amount">{{ t('tech.logAmount', { amount: Number(log.amount).toFixed(2) }) }}</span>
        </div>
        <p v-if="log.remark" class="log-remark">{{ log.remark }}</p>
        <p v-if="log.reason" class="log-reason">{{ t('tech.logReason', { reason: log.reason }) }}</p>
      </li>
    </ol>
  </div>
</template>

<style scoped>
.log-panel {
  margin-top: 0.8em;
  padding: 0.75em 0.85em;
  border-radius: 0.9em;
  background: var(--color-surface-2);
  border: 1px solid var(--color-border);
}

.log-list {
  list-style: none;
  margin: 0;
  padding: 0 0 0 0.9em;
  border-left: 2px solid var(--color-border);
  display: flex;
  flex-direction: column;
  gap: 0.65em;
}

.log-item {
  position: relative;
  font-size: 0.82em;
  line-height: 1.6;
}

.log-item::before {
  content: '';
  position: absolute;
  left: -1.24em;
  top: 0.45em;
  width: 0.55em;
  height: 0.55em;
  border-radius: 50%;
  background: var(--color-brand-2);
  border: 2px solid var(--color-surface-2);
}

.log-head {
  display: flex;
  justify-content: space-between;
  gap: 0.6em;
  flex-wrap: wrap;
}

.log-time {
  color: var(--color-text-2);
  font-size: 0.92em;
  font-variant-numeric: tabular-nums;
}

.log-meta {
  color: var(--color-text-2);
  font-size: 0.92em;
}

.log-status {
  display: flex;
  gap: 0.6em;
  flex-wrap: wrap;
  margin-top: 0.15em;
}

.log-amount {
  font-weight: 700;
  color: var(--color-accent);
}

.log-remark,
.log-reason {
  margin: 0.2em 0 0;
  color: var(--color-text-2);
  overflow-wrap: anywhere;
}

.log-reason {
  color: var(--color-danger);
}
</style>
