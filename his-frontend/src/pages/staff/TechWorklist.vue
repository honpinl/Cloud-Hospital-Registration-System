<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import BusinessLogTimeline from '../../components/BusinessLogTimeline.vue'
import TechResultForm from '../../components/TechResultForm.vue'
import {
  completeTechOrder,
  getTechOrderLogs,
  getTechWorklist,
  saveTechResultDraft,
  startTechExecution,
  type BusinessLogVO,
  type PaymentMethod,
  type SettlementStatus,
  type TechOrderStatus,
  type TechOrderVO,
  type TechOrderType,
} from '../../api/tech'
import { useAuthStore } from '../../stores/auth'
import { formatDateTime, formatMoney } from '../../utils/format'
import {
  composeResultContent,
  emptyResultFields,
  parseResultContent,
  type TechResultFields,
} from '../../utils/techResult'

const { t } = useI18n()
const auth = useAuthStore()

const activeTab = ref<'pending' | 'completed'>('pending')
const pending = ref<TechOrderVO[]>([])
const completed = ref<TechOrderVO[]>([])
const loading = ref(false)
const loadError = ref('')
const busyOrderId = ref<number | null>(null)
const forms = reactive<Record<number, TechResultFields>>({})
const logsOpen = reactive<Record<number, boolean>>({})
const logsLoading = reactive<Record<number, boolean>>({})
const logsByOrder = reactive<Record<number, BusinessLogVO[]>>({})

const myType = computed<TechOrderType | null>(() => {
  switch (auth.roleCode) {
    case 'CHECK_DOCTOR':
      return 'CHECK'
    case 'LAB_DOCTOR':
      return 'LAB'
    case 'TREATMENT_DOCTOR':
      return 'TREATMENT'
    default:
      return null
  }
})

const kpi = computed(() => {
  const started = pending.value.filter((order) => Boolean(order.startedAt)).length
  const draftOnly = pending.value.filter((order) => Boolean(order.resultContentDraft) && !order.startedAt).length
  return {
    pending: pending.value.length,
    completed: completed.value.length,
    started,
    draftOnly,
  }
})

const visibleOrders = computed(() => (activeTab.value === 'pending' ? pending.value : completed.value))

function errorMessage(error: unknown): string {
  if (error instanceof Error && error.message) {
    return error.message
  }
  return t('common.actionFailed', { msg: '' })
}

function typeLabel(type: TechOrderType): string {
  return t(`enum.techType.${type}`)
}

function paymentLabel(method: PaymentMethod | null | undefined): string {
  return method ? t(`enum.paymentMethod.${method}`) : '—'
}

function settlementStatusLabel(status: SettlementStatus | null | undefined): string {
  return status ? t(`enum.settlementStatus.${status}`) : '—'
}

function statusTone(status: TechOrderStatus): string {
  switch (status) {
    case 'WAIT_EXECUTE':
      return 'blue'
    case 'COMPLETED':
      return 'green'
    case 'WAIT_PAY':
      return 'amber'
    case 'REFUNDED':
      return 'red'
    default:
      return ''
  }
}

function itemsTitle(order: TechOrderVO): string {
  return order.items.map((item) => `${item.itemNameSnapshot}×${item.quantity}`).join('、')
}

function orderMeta(order: TechOrderVO): string {
  return t('tech.orderMeta', {
    orderNo: order.orderNo,
    patient: order.patientName || t('tech.patientFallback'),
    gender: order.patientGender || '—',
    regNo: order.registrationNo || '—',
  })
}

function ensureForms(): void {
  const pendingIds = new Set<number>()
  for (const order of pending.value) {
    pendingIds.add(order.id)
    if (!forms[order.id]) {
      forms[order.id] = parseResultContent(order.techType, order.resultContentDraft)
    }
  }
  for (const key of Object.keys(forms)) {
    const id = Number(key)
    if (!pendingIds.has(id)) {
      delete forms[id]
    }
  }
}

async function load(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const [pendingList, completedList] = await Promise.all([
      getTechWorklist('pending'),
      getTechWorklist('completed'),
    ])
    pending.value = pendingList
    completed.value = completedList
    ensureForms()
  } catch (error) {
    loadError.value = error instanceof Error ? error.message : String(error)
  } finally {
    loading.value = false
  }
}

function onFormUpdate(orderId: number, value: TechResultFields): void {
  forms[orderId] = value
}

async function startExecution(order: TechOrderVO): Promise<void> {
  try {
    await ElMessageBox.confirm(t('tech.confirmStartBody'), t('tech.confirmStartTitle'), {
      confirmButtonText: t('common.confirm'),
      cancelButtonText: t('common.cancel'),
      type: 'warning',
    })
  } catch {
    return
  }
  busyOrderId.value = order.id
  try {
    await startTechExecution(order.id)
    ElMessage.success(t('tech.startedSuccess'))
    await load()
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    busyOrderId.value = null
  }
}

async function saveDraft(order: TechOrderVO): Promise<void> {
  const content = composeResultContent(order.techType, forms[order.id] ?? emptyResultFields(order.techType))
  if (!content.trim()) {
    ElMessage.warning(t('tech.draftEmpty'))
    return
  }
  busyOrderId.value = order.id
  try {
    const updated = await saveTechResultDraft(order.id, content)
    ElMessage.success(t('tech.savedDraft'))
    await load()
    forms[order.id] = parseResultContent(updated.techType, updated.resultContentDraft)
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    busyOrderId.value = null
  }
}

async function submitResult(order: TechOrderVO): Promise<void> {
  const content = composeResultContent(order.techType, forms[order.id] ?? emptyResultFields(order.techType))
  if (!content.trim()) {
    ElMessage.warning(t('tech.submitEmpty'))
    return
  }
  try {
    await ElMessageBox.confirm(t('tech.confirmSubmitBody'), t('tech.confirmSubmitTitle'), {
      confirmButtonText: t('common.confirm'),
      cancelButtonText: t('common.cancel'),
      type: 'warning',
    })
  } catch {
    return
  }
  busyOrderId.value = order.id
  try {
    await completeTechOrder(order.id, content)
    ElMessage.success(t('tech.completedSuccess'))
    delete forms[order.id]
    await load()
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    busyOrderId.value = null
  }
}

async function toggleLogs(order: TechOrderVO): Promise<void> {
  if (logsOpen[order.id]) {
    logsOpen[order.id] = false
    return
  }
  logsOpen[order.id] = true
  if (logsByOrder[order.id]) {
    return
  }
  logsLoading[order.id] = true
  try {
    logsByOrder[order.id] = await getTechOrderLogs(order.id)
  } catch (error) {
    logsOpen[order.id] = false
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    logsLoading[order.id] = false
  }
}

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="tech-page">
    <header class="page-head">
      <div>
        <h1>{{ t('tech.worklistTitle') }}</h1>
        <p>{{ t('tech.worklistSubtitle') }}</p>
      </div>
      <div class="role-badges">
        <span class="tag-demo">{{ t(`enum.role.${auth.roleCode}`) }}</span>
        <span v-if="myType" class="pill blue">{{ typeLabel(myType) }} · {{ (auth.staffUser?.departmentNameZh || '') }}</span>
      </div>
    </header>

    <section class="kpi-grid" aria-label="统计">
      <div class="card kpi-card teal">
        <span class="kpi-label">{{ t('tech.kpiPending') }}</span>
        <strong class="kpi-num">{{ kpi.pending }}</strong>
        <small>{{ t('tech.kpiPendingSub', { dept: (auth.staffUser?.departmentNameZh || ''), type: myType ? typeLabel(myType) : '—' }) }}</small>
      </div>
      <div class="card kpi-card blue">
        <span class="kpi-label">{{ t('tech.kpiCompleted') }}</span>
        <strong class="kpi-num">{{ kpi.completed }}</strong>
        <small>{{ t('tech.kpiCompletedSub') }}</small>
      </div>
      <div class="card kpi-card amber">
        <span class="kpi-label">{{ t('tech.kpiStarted') }}</span>
        <strong class="kpi-num">{{ kpi.started }}</strong>
        <small>{{ t('tech.kpiStartedSub') }}</small>
      </div>
      <div class="card kpi-card rose">
        <span class="kpi-label">{{ t('tech.kpiDraftOnly') }}</span>
        <strong class="kpi-num">{{ kpi.draftOnly }}</strong>
        <small>{{ t('tech.kpiDraftOnlySub') }}</small>
      </div>
    </section>

    <div class="tab-row" role="tablist" aria-label="医技申请列表">
      <button
        type="button"
        role="tab"
        class="tab-btn"
        :class="{ active: activeTab === 'pending' }"
        :aria-selected="activeTab === 'pending'"
        @click="activeTab = 'pending'"
      >
        {{ t('tech.pendingTab') }} ({{ pending.length }})
      </button>
      <button
        type="button"
        role="tab"
        class="tab-btn"
        :class="{ active: activeTab === 'completed' }"
        :aria-selected="activeTab === 'completed'"
        @click="activeTab = 'completed'"
      >
        {{ t('tech.completedTab') }} ({{ completed.length }})
      </button>
      <button class="btn btn-sm btn-outline refresh-btn" type="button" :disabled="loading" @click="load">
        {{ loading ? t('tech.loading') : t('common.refresh') }}
      </button>
    </div>

    <div v-if="loadError" class="notice danger" role="alert">
      {{ t('tech.loadError', { msg: loadError }) }}
      <button class="btn btn-sm btn-outline" type="button" @click="load">{{ t('common.retry') }}</button>
    </div>

    <div v-if="loading && visibleOrders.length === 0" class="empty">{{ t('tech.loading') }}</div>

    <template v-else>
      <!-- 待执行申请 -->
      <template v-if="activeTab === 'pending'">
        <div v-if="pending.length === 0" class="empty">
          <strong>{{ t('tech.emptyPendingTitle') }}</strong>
          {{ t('tech.emptyPendingBody') }}
        </div>
        <article v-for="order in pending" :key="order.id" class="card order-card">
          <div class="order-head">
            <div class="order-title-block">
              <h2>{{ typeLabel(order.techType) }} · {{ itemsTitle(order) }}</h2>
              <p class="order-meta">{{ orderMeta(order) }}</p>
            </div>
            <div class="order-badges">
              <span class="pill" :class="statusTone(order.status)">{{ t(`enum.status.${order.status}`) }}</span>
              <span class="settlement-note">收费单 {{ order.settlementNo || '—' }} · {{ settlementStatusLabel(order.settlementStatus) }}</span>
            </div>
          </div>

          <div class="order-body">
            <div class="mini-flow">
              <div>
                <span class="mini-label">{{ t('tech.prescribedBy') }}</span>
                <span>{{ order.prescribingDoctorName || '—' }}</span>
              </div>
              <div>
                <span class="mini-label">{{ t('tech.amountPaid') }}</span>
                <span>
                  {{ formatMoney(order.totalAmount) }} ·
                  {{ paymentLabel(order.actualPaymentMethod || order.selectedPaymentMethod) }}（{{ settlementStatusLabel(order.settlementStatus) }}）
                </span>
              </div>
              <div>
                <span class="mini-label">{{ t('tech.dept') }}</span>
                <span>{{ order.executingDepartmentName || '—' }}</span>
              </div>
            </div>

            <div v-if="order.startedAt" class="notice warn started-hint">
              {{ t('tech.startedHint', { time: formatDateTime(order.startedAt), name: order.startedByName || '—' }) }}
            </div>
            <div v-else class="notice started-hint">{{ t('tech.notStartedHint') }}</div>

            <p v-if="order.resultContentDraft" class="hint draft-hint">
              {{ t('tech.draftSavedHint', { time: formatDateTime(order.draftSavedAt) }) }}
            </p>

            <div class="result-label">{{ t('tech.resultLabel', { type: typeLabel(order.techType) }) }}</div>
            <TechResultForm
              :tech-type="order.techType"
              :model-value="forms[order.id] ?? emptyResultFields(order.techType)"
              :disabled="busyOrderId === order.id"
              @update:model-value="(value) => onFormUpdate(order.id, value)"
            />

            <div class="order-actions">
              <button
                class="btn btn-sm"
                :class="order.startedAt ? 'btn-soft' : 'btn-primary'"
                type="button"
                :disabled="Boolean(order.startedAt) || busyOrderId === order.id"
                @click="startExecution(order)"
              >
                {{ order.startedAt ? t('tech.btnStarted') : t('tech.btnStart') }}
              </button>
              <button class="btn btn-outline btn-sm" type="button" :disabled="busyOrderId === order.id" @click="saveDraft(order)">
                {{ t('tech.btnSaveDraft') }}
              </button>
              <button
                class="btn btn-primary btn-sm"
                type="button"
                :disabled="!order.startedAt || busyOrderId === order.id"
                @click="submitResult(order)"
              >
                {{ t('tech.btnSubmit') }}
              </button>
              <button class="btn btn-ghost btn-sm" type="button" :aria-expanded="Boolean(logsOpen[order.id])" @click="toggleLogs(order)">
                {{ logsOpen[order.id] ? t('tech.btnHideLogs') : t('tech.btnViewLogs') }}
              </button>
              <span class="hint action-hint">{{ order.startedAt ? t('tech.startedActionHint') : t('tech.notStartedActionHint') }}</span>
            </div>

            <BusinessLogTimeline v-if="logsOpen[order.id]" :logs="logsByOrder[order.id] ?? []" :loading="logsLoading[order.id]" />
          </div>
        </article>
      </template>

      <!-- 已完成记录（只读） -->
      <template v-else>
        <div v-if="completed.length === 0" class="empty">
          <strong>{{ t('tech.emptyCompletedTitle') }}</strong>
          {{ t('tech.emptyCompletedBody') }}
        </div>
        <article v-for="order in completed" :key="order.id" class="card order-card">
          <div class="order-head">
            <div class="order-title-block">
              <h2>{{ typeLabel(order.techType) }} · {{ itemsTitle(order) }}</h2>
              <p class="order-meta">{{ t('tech.completedMeta', { orderNo: order.orderNo, patient: order.patientName || '—', time: formatDateTime(order.completedAt) }) }}</p>
            </div>
            <span class="pill green">{{ t('tech.completedReadOnly') }}</span>
          </div>
          <div class="order-body">
            <div class="mini-flow">
              <div>
                <span class="mini-label">{{ t('tech.startedAt') }}</span>
                <span>{{ formatDateTime(order.startedAt) }}</span>
              </div>
              <div>
                <span class="mini-label">{{ t('tech.resultDoctor') }}</span>
                <span>{{ order.resultDoctorName || '—' }}</span>
              </div>
              <div>
                <span class="mini-label">{{ t('tech.formalResult') }}</span>
                <span>{{ t('tech.formalResultLocked') }}</span>
              </div>
            </div>
            <div class="result-readonly pre-wrap">{{ order.resultContent }}</div>
            <div class="order-actions">
              <button class="btn btn-ghost btn-sm" type="button" :aria-expanded="Boolean(logsOpen[order.id])" @click="toggleLogs(order)">
                {{ logsOpen[order.id] ? t('tech.btnHideLogs') : t('tech.btnViewLogs') }}
              </button>
            </div>
            <BusinessLogTimeline v-if="logsOpen[order.id]" :logs="logsByOrder[order.id] ?? []" :loading="logsLoading[order.id]" />
          </div>
        </article>
      </template>
    </template>
  </div>
</template>

<style scoped>
.tech-page {
  display: flex;
  flex-direction: column;
  gap: 1em;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 1em;
  flex-wrap: wrap;
}

.page-head h1 {
  margin: 0 0 0.2em;
  font-size: 1.5em;
}

.page-head p {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.88em;
  line-height: 1.65;
  max-width: 48em;
}

.role-badges {
  display: flex;
  align-items: center;
  gap: 0.45em;
  flex-wrap: wrap;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 0.75em;
}

.kpi-card {
  padding: 1em 1.1em;
  box-shadow: none;
  border-top: 4px solid var(--color-brand);
  display: flex;
  flex-direction: column;
  gap: 0.15em;
}

.kpi-card.blue {
  border-top-color: var(--color-link);
}

.kpi-card.amber {
  border-top-color: var(--color-warn);
}

.kpi-card.rose {
  border-top-color: var(--color-accent);
}

.kpi-label {
  font-size: 0.8em;
  font-weight: 700;
  color: var(--color-text-2);
}

.kpi-num {
  font-size: 1.9em;
  line-height: 1.25;
  font-variant-numeric: tabular-nums;
}

.kpi-card small {
  font-size: 0.74em;
  color: var(--color-text-2);
  line-height: 1.5;
}

.tab-row {
  display: flex;
  align-items: center;
  gap: 0.4em;
  flex-wrap: wrap;
}

.tab-btn {
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text-2);
  border-radius: 0.75em;
  padding: 0.55em 0.9em;
  font-weight: 700;
  font-size: 0.88em;
}

.tab-btn.active {
  background: var(--color-brand-gradient);
  border-color: transparent;
  color: #fff;
}

.refresh-btn {
  margin-left: auto;
}

.order-card {
  padding: 1.1em 1.2em;
  box-shadow: none;
}

.order-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.8em;
  flex-wrap: wrap;
}

.order-title-block {
  min-width: 0;
}

.order-title-block h2 {
  margin: 0 0 0.2em;
  font-size: 1.02em;
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.order-meta {
  margin: 0;
  color: var(--color-text-2);
  font-size: 0.82em;
  line-height: 1.55;
}

.order-badges {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 0.25em;
}

.settlement-note {
  font-size: 0.74em;
  color: var(--color-text-2);
}

.order-body {
  margin-top: 0.8em;
}

.mini-flow {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
  gap: 0.4em 1em;
  margin-bottom: 0.7em;
}

.mini-flow > div {
  display: flex;
  flex-direction: column;
  gap: 0.1em;
  font-size: 0.84em;
}

.mini-label {
  color: var(--color-text-2);
  font-size: 0.86em;
  font-weight: 700;
}

.started-hint {
  margin-bottom: 0.6em;
}

.draft-hint {
  margin: 0 0 0.6em;
  color: var(--color-warn);
}

.result-label {
  font-size: 0.86em;
  font-weight: 800;
  color: var(--color-text-2);
  margin-bottom: 0.35em;
}

.order-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.45em;
  margin-top: 0.75em;
}

.action-hint {
  margin-left: 0.2em;
}

.result-readonly {
  padding: 0.85em 0.95em;
  border-radius: 0.85em;
  background: var(--color-success-bg);
  border: 1px solid var(--color-border);
  color: var(--color-text);
  font-size: 0.9em;
  line-height: 1.75;
}

@media (max-width: 640px) {
  .order-card {
    padding: 0.9em 0.85em;
  }

  .order-badges {
    align-items: flex-start;
  }

  .refresh-btn {
    margin-left: 0;
  }
}
</style>
