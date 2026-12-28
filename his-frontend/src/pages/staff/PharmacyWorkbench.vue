<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import BusinessLogTimeline from '../../components/BusinessLogTimeline.vue'
import {
  acceptReturn,
  adjustStock,
  createDrug,
  dispensePrescription,
  getPrescriptionLogs,
  getReturnOrderLogs,
  inboundStock,
  listDrugs,
  listPrescriptions,
  listReturnOrders,
  listStockFlows,
  updateDrug,
  type BusinessLogVO,
  type DrugCatalogCommand,
  type DrugVO,
  type PaymentMethod,
  type PrescriptionVO,
  type ReturnOrderVO,
  type SettlementStatus,
  type StockFlowType,
  type StockFlowVO,
} from '../../api/pharmacy'
import { useAuthStore } from '../../stores/auth'
import { formatDateTime, formatMoney } from '../../utils/format'

const { t } = useI18n()
const auth = useAuthStore()

type TabKey = 'dispense' | 'returns' | 'orders' | 'stock' | 'catalog' | 'flows'

const activeTab = ref<TabKey>('dispense')
const loading = ref(false)
const loadError = ref('')
const pending = ref<PrescriptionVO[]>([])
const dispensed = ref<PrescriptionVO[]>([])
const orders = ref<ReturnOrderVO[]>([])
const drugs = ref<DrugVO[]>([])
const flows = ref<StockFlowVO[]>([])
const busyKey = ref('')

const logsOpen = reactive<Record<string, boolean>>({})
const logsLoading = reactive<Record<string, boolean>>({})
const logsByKey = reactive<Record<string, BusinessLogVO[]>>({})

const flowFilter = reactive<{ flowType: '' | StockFlowType; keyword: string }>({ flowType: '', keyword: '' })
const flowFilterOptions: StockFlowType[] = ['INBOUND', 'DISPENSE_OUT', 'RETURN_IN', 'ADJUST_INCREASE', 'ADJUST_DECREASE']

const inboundDialog = reactive<{ visible: boolean; drug: DrugVO | null; quantity: number; reason: string }>({
  visible: false,
  drug: null,
  quantity: 1,
  reason: '',
})
const adjustDialog = reactive<{ visible: boolean; drug: DrugVO | null; delta: number; reason: string }>({
  visible: false,
  drug: null,
  delta: 1,
  reason: '',
})
const catalogDialog = reactive<{
  visible: boolean
  drug: DrugVO | null
  drugCode: string
  nameZh: string
  nameEn: string
  spec: string
  unit: string
  unitPrice: number
  enabled: boolean
}>({
  visible: false,
  drug: null,
  drugCode: '',
  nameZh: '',
  nameEn: '',
  spec: '',
  unit: '',
  unitPrice: 0,
  enabled: true,
})

const kpi = computed(() => ({
  pending: pending.value.length,
  returnable: dispensed.value.filter((rx) => rx.canReturn).length,
  waitingRefund: orders.value.filter((order) => order.status === 'WAIT_REFUND').length,
  lowStock: drugs.value.filter((drug) => drug.lowStock).length,
}))

const returnable = computed(() => dispensed.value.filter((rx) => rx.canReturn))

function errorMessage(error: unknown): string {
  if (error instanceof Error && error.message) {
    return error.message
  }
  return String(error ?? '')
}

function paymentLabel(method: PaymentMethod | null | undefined): string {
  return method ? t(`enum.paymentMethod.${method}`) : '—'
}

function settlementLabel(status: SettlementStatus | null | undefined): string {
  return status ? t(`enum.settlementStatus.${status}`) : '—'
}

function statusLabel(status: string | null | undefined): string {
  if (!status) {
    return '—'
  }
  const key = `enum.status.${status}`
  const label = t(key)
  return label !== key ? label : status
}

function flowTypeLabel(type: StockFlowType): string {
  return t(`enum.flowType.${type}`)
}

function flowTone(type: StockFlowType): string {
  switch (type) {
    case 'DISPENSE_OUT':
      return 'amber'
    case 'RETURN_IN':
      return 'green'
    case 'INBOUND':
      return 'teal'
    default:
      return ''
  }
}

function businessLabel(type: string): string {
  const key = `pharmacy.biz.${type}`
  const label = t(key)
  return label !== key ? label : type
}

function itemsText(rx: PrescriptionVO): string {
  return rx.items.map((item) => `${item.drugNameSnapshot} × ${item.quantity}${item.drugUnit}`).join('、')
}

function returnItemsText(order: ReturnOrderVO): string {
  return order.items.map((item) => `${item.drugNameSnapshot} × ${item.quantity}${item.drugUnit || ''}`).join('、')
}

async function loadAll(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const [pendingList, dispensedList, orderList, drugList, flowList] = await Promise.all([
      listPrescriptions('WAIT_DISPENSE'),
      listPrescriptions('DISPENSED'),
      listReturnOrders(),
      listDrugs(),
      listStockFlows({ limit: 200 }),
    ])
    pending.value = pendingList
    dispensed.value = dispensedList
    orders.value = orderList
    drugs.value = drugList
    flows.value = flowList
  } catch (error) {
    loadError.value = errorMessage(error)
  } finally {
    loading.value = false
  }
}

async function loadFlows(): Promise<void> {
  try {
    flows.value = await listStockFlows({
      flowType: flowFilter.flowType || undefined,
      keyword: flowFilter.keyword.trim() || undefined,
      limit: 200,
    })
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  }
}

async function refreshStock(): Promise<void> {
  try {
    const [drugList, flowList] = await Promise.all([listDrugs(), listStockFlows({ limit: 200 })])
    drugs.value = drugList
    flows.value = flowList
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  }
}

async function dispense(rx: PrescriptionVO): Promise<void> {
  try {
    await ElMessageBox.confirm(
      t('pharmacy.dispenseConfirmBody', { no: rx.prescriptionNo, items: itemsText(rx) }),
      t('pharmacy.dispenseConfirmTitle'),
      { confirmButtonText: t('pharmacy.dispenseConfirmBtn'), cancelButtonText: t('common.cancel'), type: 'warning' },
    )
  } catch {
    return
  }
  busyKey.value = `rx-${rx.id}`
  try {
    const updated = await dispensePrescription(rx.id)
    ElMessage.success(t('pharmacy.dispensedSuccess', { no: updated.dispenseNo || '' }))
    await loadAll()
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    busyKey.value = ''
  }
}

async function openReturnDialog(rx: PrescriptionVO): Promise<void> {
  let reason = ''
  try {
    const result = await ElMessageBox.prompt(
      t('pharmacy.returnPromptBody', { no: rx.prescriptionNo, items: itemsText(rx) }),
      t('pharmacy.returnDialogTitle', { no: rx.prescriptionNo }),
      {
        confirmButtonText: t('pharmacy.returnConfirmBtn'),
        cancelButtonText: t('common.cancel'),
        inputPlaceholder: t('pharmacy.returnReasonPlaceholder'),
        inputValidator: (value: string) => {
          const text = (value || '').trim()
          if (!text) {
            return t('pharmacy.returnReasonRequired')
          }
          if (text.length > 200) {
            return t('pharmacy.returnReasonTooLong')
          }
          return true
        },
      },
    )
    reason = (result.value || '').trim()
  } catch {
    return
  }
  busyKey.value = `rx-${rx.id}`
  try {
    const order = await acceptReturn(rx.id, reason)
    ElMessage.success(t('pharmacy.returnAcceptedSuccess', { no: order.returnNo }))
    await loadAll()
    activeTab.value = 'orders'
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    busyKey.value = ''
  }
}

function openInbound(drug: DrugVO): void {
  inboundDialog.drug = drug
  inboundDialog.quantity = 1
  inboundDialog.reason = ''
  inboundDialog.visible = true
}

async function submitInbound(): Promise<void> {
  const drug = inboundDialog.drug
  if (!drug) {
    return
  }
  const qty = Number(inboundDialog.quantity)
  if (!Number.isInteger(qty) || qty <= 0) {
    ElMessage.warning(t('pharmacy.inboundInvalid'))
    return
  }
  const reason = inboundDialog.reason.trim()
  if (!reason) {
    ElMessage.warning(t('pharmacy.inboundReasonRequired'))
    return
  }
  busyKey.value = `drug-${drug.id}`
  try {
    const updated = await inboundStock(drug.id, qty, reason)
    ElMessage.success(t('pharmacy.inboundSuccess', { name: updated.nameZh, qty }))
    inboundDialog.visible = false
    await refreshStock()
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    busyKey.value = ''
  }
}

function openAdjust(drug: DrugVO): void {
  adjustDialog.drug = drug
  adjustDialog.delta = 1
  adjustDialog.reason = ''
  adjustDialog.visible = true
}

async function submitAdjust(): Promise<void> {
  const drug = adjustDialog.drug
  if (!drug) {
    return
  }
  const delta = Number(adjustDialog.delta)
  if (!Number.isInteger(delta) || delta === 0) {
    ElMessage.warning(t('pharmacy.adjustInvalid'))
    return
  }
  const reason = adjustDialog.reason.trim()
  if (!reason) {
    ElMessage.warning(t('pharmacy.adjustReasonRequired'))
    return
  }
  busyKey.value = `drug-${drug.id}`
  try {
    const updated = await adjustStock(drug.id, delta, reason)
    ElMessage.success(t('pharmacy.adjustSuccess', { name: updated.nameZh, delta: delta > 0 ? `+${delta}` : `${delta}` }))
    adjustDialog.visible = false
    await refreshStock()
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    busyKey.value = ''
  }
}

function suggestDrugCode(): string {
  const used = new Set(drugs.value.map((d) => d.drugCode))
  let seq = 1
  while (used.has('D-DEMO-' + String(seq).padStart(2, '0'))) {
    seq++
  }
  return 'D-DEMO-' + String(seq).padStart(2, '0')
}

function openCreateDrug(): void {
  catalogDialog.drug = null
  catalogDialog.drugCode = suggestDrugCode()
  catalogDialog.nameZh = ''
  catalogDialog.nameEn = ''
  catalogDialog.spec = ''
  catalogDialog.unit = ''
  catalogDialog.unitPrice = 0
  catalogDialog.enabled = true
  catalogDialog.visible = true
}

function openEditDrug(drug: DrugVO): void {
  catalogDialog.drug = drug
  catalogDialog.drugCode = drug.drugCode
  catalogDialog.nameZh = drug.nameZh
  catalogDialog.nameEn = drug.nameEn
  catalogDialog.spec = drug.spec
  catalogDialog.unit = drug.unit
  catalogDialog.unitPrice = drug.unitPrice
  catalogDialog.enabled = drug.enabled
  catalogDialog.visible = true
}

async function submitCatalog(): Promise<void> {
  const isEdit = catalogDialog.drug !== null
  const nameZh = catalogDialog.nameZh.trim()
  const spec = catalogDialog.spec.trim()
  const unit = catalogDialog.unit.trim()
  const price = Number(catalogDialog.unitPrice)
  const code = catalogDialog.drugCode.trim()
  if ((!isEdit && !code) || !nameZh || !spec || !unit || !Number.isFinite(price) || price < 0) {
    ElMessage.warning(t('pharmacy.catalog.requiredInvalid'))
    return
  }
  const command: DrugCatalogCommand = {
    nameZh,
    nameEn: catalogDialog.nameEn.trim() || nameZh,
    spec,
    unit,
    unitPrice: price,
    enabled: catalogDialog.enabled,
  }
  if (!isEdit) {
    command.drugCode = code
  }
  busyKey.value = isEdit ? `drug-${catalogDialog.drug?.id}` : 'drug-create'
  try {
    const saved = isEdit
      ? await updateDrug(catalogDialog.drug!.id, command)
      : await createDrug(command)
    ElMessage.success(t(isEdit ? 'pharmacy.catalogUpdateSuccess' : 'pharmacy.catalogCreateSuccess', { code: saved.drugCode }))
    catalogDialog.visible = false
    await refreshStock()
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    busyKey.value = ''
  }
}

async function toggleDrugEnabled(drug: DrugVO): Promise<void> {
  try {
    await ElMessageBox.confirm(
      t(drug.enabled ? 'pharmacy.catalog.disableConfirm' : 'pharmacy.catalog.enableConfirm', { code: drug.drugCode, name: drug.nameZh }),
      t('pharmacy.catalog.toggleTitle'),
      { type: 'warning', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') }
    )
  } catch {
    return
  }
  busyKey.value = `drug-${drug.id}`
  try {
    const saved = await updateDrug(drug.id, {
      nameZh: drug.nameZh,
      nameEn: drug.nameEn,
      spec: drug.spec,
      unit: drug.unit,
      unitPrice: drug.unitPrice,
      enabled: !drug.enabled,
    })
    ElMessage.success(t('pharmacy.catalogUpdateSuccess', { code: saved.drugCode }))
    await refreshStock()
  } catch (error) {
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    busyKey.value = ''
  }
}

async function toggleLogs(key: string, loader: () => Promise<BusinessLogVO[]>): Promise<void> {
  if (logsOpen[key]) {
    logsOpen[key] = false
    return
  }
  logsOpen[key] = true
  if (logsByKey[key]) {
    return
  }
  logsLoading[key] = true
  try {
    logsByKey[key] = await loader()
  } catch (error) {
    logsOpen[key] = false
    ElMessage.error(t('common.actionFailed', { msg: errorMessage(error) }))
  } finally {
    logsLoading[key] = false
  }
}

function togglePrescriptionLogs(rx: PrescriptionVO): void {
  void toggleLogs(`rx-${rx.id}`, () => getPrescriptionLogs(rx.id))
}

function toggleOrderLogs(order: ReturnOrderVO): void {
  void toggleLogs(`ro-${order.id}`, () => getReturnOrderLogs(order.id))
}

onMounted(() => {
  void loadAll()
})
</script>

<template>
  <div class="pharmacy-page">
    <header class="page-head">
      <div>
        <h1>{{ t('pharmacy.title') }}</h1>
        <p>{{ t('pharmacy.subtitle') }}</p>
      </div>
      <div class="role-badges">
        <span class="tag-demo">{{ t(`enum.role.${auth.roleCode}`) }}</span>
        <span class="pill blue">{{ auth.staffUser?.departmentNameZh || t('pharmacy.deptFallback') }}</span>
      </div>
    </header>

    <section class="kpi-grid" :aria-label="t('pharmacy.kpiAria')">
      <div class="card kpi-card teal">
        <span class="kpi-label">{{ t('pharmacy.kpiPending') }}</span>
        <strong class="kpi-num">{{ kpi.pending }}</strong>
        <small>{{ t('pharmacy.kpiPendingSub') }}</small>
      </div>
      <div class="card kpi-card amber">
        <span class="kpi-label">{{ t('pharmacy.kpiReturnable') }}</span>
        <strong class="kpi-num">{{ kpi.returnable }}</strong>
        <small>{{ t('pharmacy.kpiReturnableSub') }}</small>
      </div>
      <div class="card kpi-card blue">
        <span class="kpi-label">{{ t('pharmacy.kpiWaitingRefund') }}</span>
        <strong class="kpi-num">{{ kpi.waitingRefund }}</strong>
        <small>{{ t('pharmacy.kpiWaitingRefundSub') }}</small>
      </div>
      <div class="card kpi-card rose">
        <span class="kpi-label">{{ t('pharmacy.kpiLowStock') }}</span>
        <strong class="kpi-num">{{ kpi.lowStock }}</strong>
        <small>{{ t('pharmacy.kpiLowStockSub') }}</small>
      </div>
    </section>

    <div class="tab-row" role="tablist" :aria-label="t('pharmacy.tabsAria')">
      <button type="button" role="tab" class="tab-btn" :class="{ active: activeTab === 'dispense' }" :aria-selected="activeTab === 'dispense'" @click="activeTab = 'dispense'">
        {{ t('pharmacy.tabDispense') }} ({{ pending.length }})
      </button>
      <button type="button" role="tab" class="tab-btn" :class="{ active: activeTab === 'returns' }" :aria-selected="activeTab === 'returns'" @click="activeTab = 'returns'">
        {{ t('pharmacy.tabReturns') }} ({{ returnable.length }})
      </button>
      <button type="button" role="tab" class="tab-btn" :class="{ active: activeTab === 'orders' }" :aria-selected="activeTab === 'orders'" @click="activeTab = 'orders'">
        {{ t('pharmacy.tabOrders') }} ({{ orders.length }})
      </button>
      <button type="button" role="tab" class="tab-btn" :class="{ active: activeTab === 'stock' }" :aria-selected="activeTab === 'stock'" @click="activeTab = 'stock'">
        {{ t('pharmacy.tabStock') }} ({{ drugs.length }})
      </button>
      <button type="button" role="tab" class="tab-btn" :class="{ active: activeTab === 'catalog' }" :aria-selected="activeTab === 'catalog'" @click="activeTab = 'catalog'">
        {{ t('pharmacy.tabCatalog') }} ({{ drugs.length }})
      </button>
      <button type="button" role="tab" class="tab-btn" :class="{ active: activeTab === 'flows' }" :aria-selected="activeTab === 'flows'" @click="activeTab = 'flows'">
        {{ t('pharmacy.tabFlows') }} ({{ flows.length }})
      </button>
      <button class="btn btn-sm btn-outline refresh-btn" type="button" :disabled="loading" @click="loadAll">
        {{ loading ? t('common.loading') : t('common.refresh') }}
      </button>
    </div>

    <div v-if="loadError" class="notice danger" role="alert">
      {{ t('pharmacy.loadError', { msg: loadError }) }}
      <button class="btn btn-sm btn-outline" type="button" @click="loadAll">{{ t('common.retry') }}</button>
    </div>

    <div v-if="loading && pending.length === 0 && drugs.length === 0" class="empty">{{ t('common.loading') }}</div>

    <template v-else>
      <!-- 1. 待发药处方 -->
      <section v-if="activeTab === 'dispense'" class="tab-panel">
        <div class="notice blue">{{ t('pharmacy.dispenseRuleHint') }}</div>
        <div v-if="pending.length === 0" class="empty">
          <strong>{{ t('pharmacy.emptyPendingTitle') }}</strong>
          {{ t('pharmacy.emptyPendingBody') }}
        </div>
        <article v-for="rx in pending" :key="rx.id" class="card order-card">
          <div class="order-head">
            <div class="order-title-block">
              <h2>{{ t('pharmacy.rxTitle', { no: rx.prescriptionNo, patient: rx.patientName || '—' }) }}</h2>
              <p class="order-meta">
                {{ t('pharmacy.rxMeta', { reg: rx.registrationNo || '—', doctor: rx.doctorName || '—' }) }}
                · {{ rx.settlementNo || '—' }} · {{ settlementLabel(rx.settlementStatus) }} {{ formatMoney(rx.paidAmount ?? rx.totalAmount) }}
              </p>
            </div>
            <div class="order-badges">
              <span class="pill amber">{{ statusLabel(rx.status) }}</span>
              <span class="settlement-note">{{ paymentLabel(rx.actualPaymentMethod || rx.selectedPaymentMethod) }}</span>
            </div>
          </div>
          <div class="order-body">
            <ul class="item-list">
              <li v-for="item in rx.items" :key="item.id">
                <strong>{{ item.drugNameSnapshot }}</strong>
                <span class="muted">{{ item.specSnapshot }}</span>
                <span class="qty">× {{ item.quantity }}{{ item.drugUnit }}</span>
                <span class="pill" :class="item.currentStock < item.quantity ? 'red' : 'teal'">
                  {{ t('pharmacy.stockNow', { stock: item.currentStock, unit: item.drugUnit }) }}
                </span>
              </li>
            </ul>
            <div class="order-actions">
              <button class="btn btn-primary btn-sm" type="button" :disabled="busyKey === `rx-${rx.id}`" @click="dispense(rx)">
                {{ t('pharmacy.btnDispense') }}
              </button>
              <button class="btn btn-ghost btn-sm" type="button" :aria-expanded="Boolean(logsOpen[`rx-${rx.id}`])" @click="togglePrescriptionLogs(rx)">
                {{ logsOpen[`rx-${rx.id}`] ? t('pharmacy.btnHideLogs') : t('pharmacy.btnViewLogs') }}
              </button>
              <span class="hint">{{ t('pharmacy.dispenseActionHint') }}</span>
            </div>
            <BusinessLogTimeline v-if="logsOpen[`rx-${rx.id}`]" :logs="logsByKey[`rx-${rx.id}`] ?? []" :loading="logsLoading[`rx-${rx.id}`]" />
          </div>
        </article>
      </section>

      <!-- 2. 退药核收 -->
      <section v-if="activeTab === 'returns'" class="tab-panel">
        <div class="notice warn">{{ t('pharmacy.returnRuleHint') }}</div>
        <div v-if="dispensed.length === 0" class="empty">
          <strong>{{ t('pharmacy.emptyDispensedTitle') }}</strong>
          {{ t('pharmacy.emptyDispensedBody') }}
        </div>
        <article v-for="rx in dispensed" :key="rx.id" class="card order-card">
          <div class="order-head">
            <div class="order-title-block">
              <h2>{{ t('pharmacy.rxTitle', { no: rx.prescriptionNo, patient: rx.patientName || '—' }) }}</h2>
              <p class="order-meta">
                {{ t('pharmacy.dispensedMeta', { disp: rx.dispenseNo || '—', time: formatDateTime(rx.dispensedAt), settlement: rx.settlementNo || '—' }) }}
                · {{ formatMoney(rx.paidAmount ?? rx.totalAmount) }} · {{ paymentLabel(rx.actualPaymentMethod || rx.selectedPaymentMethod) }}
              </p>
            </div>
            <div class="order-badges">
              <span class="pill green">{{ statusLabel(rx.status) }}</span>
              <span v-if="rx.returnNo" class="pill" :class="rx.returnOrderStatus === 'COMPLETED' ? 'teal' : 'amber'">
                {{ rx.returnNo }} · {{ statusLabel(rx.returnOrderStatus) }}
              </span>
              <span v-else class="settlement-note">{{ t('pharmacy.canReturnNote') }}</span>
            </div>
          </div>
          <div class="order-body">
            <ul class="item-list">
              <li v-for="item in rx.items" :key="item.id">
                <strong>{{ item.drugNameSnapshot }}</strong>
                <span class="muted">{{ item.specSnapshot }}</span>
                <span class="qty">× {{ item.quantity }}{{ item.drugUnit }}</span>
              </li>
            </ul>
            <div v-if="rx.returnNo" class="notice">
              {{ t('pharmacy.returnProgressNote', { no: rx.returnNo, status: statusLabel(rx.returnOrderStatus), reason: rx.returnOrderReason || '—' }) }}
            </div>
            <div class="order-actions">
              <button v-if="rx.canReturn" class="btn btn-amber btn-sm" type="button" :disabled="busyKey === `rx-${rx.id}`" @click="openReturnDialog(rx)">
                {{ t('pharmacy.btnAcceptReturn') }}
              </button>
              <button class="btn btn-ghost btn-sm" type="button" :aria-expanded="Boolean(logsOpen[`rx-${rx.id}`])" @click="togglePrescriptionLogs(rx)">
                {{ logsOpen[`rx-${rx.id}`] ? t('pharmacy.btnHideLogs') : t('pharmacy.btnViewLogs') }}
              </button>
              <span class="hint">{{ rx.canReturn ? t('pharmacy.returnActionHint') : t('pharmacy.returnBlockedHint') }}</span>
            </div>
            <BusinessLogTimeline v-if="logsOpen[`rx-${rx.id}`]" :logs="logsByKey[`rx-${rx.id}`] ?? []" :loading="logsLoading[`rx-${rx.id}`]" />
          </div>
        </article>
      </section>

      <!-- 3. 退药单 -->
      <section v-if="activeTab === 'orders'" class="tab-panel">
        <div class="notice blue">{{ t('pharmacy.orderRuleHint') }}</div>
        <div v-if="orders.length === 0" class="empty">
          <strong>{{ t('pharmacy.emptyOrdersTitle') }}</strong>
          {{ t('pharmacy.emptyOrdersBody') }}
        </div>
        <article v-for="order in orders" :key="order.id" class="card order-card">
          <div class="order-head">
            <div class="order-title-block">
              <h2>{{ t('pharmacy.orderTitle', { no: order.returnNo, patient: order.patientName || '—' }) }}</h2>
              <p class="order-meta">
                {{ t('pharmacy.orderMeta', { rx: order.prescriptionNo || '—', disp: order.dispenseNo || '—', pharmacist: order.pharmacistName || '—', time: formatDateTime(order.acceptedAt) }) }}
              </p>
            </div>
            <span class="pill" :class="order.status === 'WAIT_REFUND' ? 'amber' : 'green'">
              {{ order.status === 'WAIT_REFUND' ? t('pharmacy.orderWaitingRefund') : t('pharmacy.orderCompleted') }}
            </span>
          </div>
          <div class="order-body">
            <p class="order-line">
              <strong>{{ t('pharmacy.returnItems') }}</strong>{{ returnItemsText(order) }}
            </p>
            <p class="order-line">
              <strong>{{ t('pharmacy.returnReason') }}</strong>{{ order.reason || '—' }}
              · {{ t('pharmacy.returnSettlement', { no: order.settlementNo || '—', amount: formatMoney(order.paidAmount), status: settlementLabel(order.settlementStatus) }) }}
            </p>
            <div v-if="order.status === 'COMPLETED'" class="notice">
              {{ t('pharmacy.orderCompletedNote', { name: order.refundedByName || '—', time: formatDateTime(order.refundedAt) }) }}
            </div>
            <div v-else class="notice warn">{{ t('pharmacy.orderWaitingNote') }}</div>
            <div class="order-actions">
              <button class="btn btn-ghost btn-sm" type="button" :aria-expanded="Boolean(logsOpen[`ro-${order.id}`])" @click="toggleOrderLogs(order)">
                {{ logsOpen[`ro-${order.id}`] ? t('pharmacy.btnHideLogs') : t('pharmacy.btnViewLogs') }}
              </button>
            </div>
            <BusinessLogTimeline v-if="logsOpen[`ro-${order.id}`]" :logs="logsByKey[`ro-${order.id}`] ?? []" :loading="logsLoading[`ro-${order.id}`]" />
          </div>
        </article>
      </section>

      <!-- 4. 库存与入库调整 -->
      <section v-if="activeTab === 'stock'" class="tab-panel">
        <div class="notice blue">{{ t('pharmacy.stockRuleHint') }}</div>
        <div class="card table-card">
          <div class="table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>{{ t('pharmacy.colCode') }}</th>
                  <th>{{ t('pharmacy.colDrug') }}</th>
                  <th>{{ t('pharmacy.colSpec') }}</th>
                  <th class="num">{{ t('pharmacy.colPrice') }}</th>
                  <th class="num">{{ t('pharmacy.colStock') }}</th>
                  <th>{{ t('pharmacy.colStatus') }}</th>
                  <th>{{ t('pharmacy.colActions') }}</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="drug in drugs" :key="drug.id">
                  <td><code>{{ drug.drugCode }}</code></td>
                  <td>
                    <strong>{{ drug.nameZh }}</strong>
                    <div class="sub">{{ drug.nameEn }}</div>
                  </td>
                  <td>{{ drug.spec }} / {{ drug.unit }}</td>
                  <td class="num">{{ formatMoney(drug.unitPrice) }}</td>
                  <td class="num">
                    <strong>{{ drug.stockQuantity }}</strong> {{ drug.unit }}
                    <span v-if="drug.lowStock" class="pill red">{{ t('pharmacy.lowStock') }}</span>
                  </td>
                  <td>
                    <span class="pill" :class="drug.enabled ? 'green' : 'red'">{{ drug.enabled ? t('pharmacy.drugEnabled') : t('pharmacy.drugDisabled') }}</span>
                  </td>
                  <td class="actions-cell">
                    <button class="btn btn-sm btn-primary" type="button" :disabled="busyKey === `drug-${drug.id}`" @click="openInbound(drug)">
                      {{ t('pharmacy.btnInbound') }}
                    </button>
                    <button class="btn btn-sm btn-outline" type="button" :disabled="busyKey === `drug-${drug.id}`" @click="openAdjust(drug)">
                      {{ t('pharmacy.btnAdjust') }}
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
        <p class="hint">{{ t('pharmacy.catalogReadOnlyHint') }}</p>
      </section>

      <!-- 5. 药品目录维护（AP-01 已确认归药房管理员） -->
      <section v-if="activeTab === 'catalog'" class="tab-panel">
        <div class="notice blue">{{ t('pharmacy.catalogRuleHint') }}</div>
        <div class="filter-row">
          <span class="hint grow">{{ t('pharmacy.catalogAp01Hint') }}</span>
          <button class="btn btn-sm btn-primary" type="button" :disabled="busyKey === 'drug-create'" @click="openCreateDrug">
            {{ t('pharmacy.btnCreateDrug') }}
          </button>
        </div>
        <div class="card table-card">
          <div class="table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>{{ t('pharmacy.colCode') }}</th>
                  <th>{{ t('pharmacy.colDrug') }}</th>
                  <th>{{ t('pharmacy.colSpec') }}</th>
                  <th class="num">{{ t('pharmacy.colPrice') }}</th>
                  <th class="num">{{ t('pharmacy.colStock') }}</th>
                  <th>{{ t('pharmacy.colStatus') }}</th>
                  <th>{{ t('pharmacy.colActions') }}</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="drug in drugs" :key="drug.id">
                  <td><code>{{ drug.drugCode }}</code></td>
                  <td>
                    <strong>{{ drug.nameZh }}</strong>
                    <div class="sub">{{ drug.nameEn }}</div>
                  </td>
                  <td>{{ drug.spec }} / {{ drug.unit }}</td>
                  <td class="num">{{ formatMoney(drug.unitPrice) }}</td>
                  <td class="num">{{ drug.stockQuantity }} {{ drug.unit }}</td>
                  <td>
                    <span class="pill" :class="drug.enabled ? 'green' : 'red'">{{ drug.enabled ? t('pharmacy.drugEnabled') : t('pharmacy.drugDisabled') }}</span>
                  </td>
                  <td class="actions-cell">
                    <button class="btn btn-sm btn-outline" type="button" :disabled="busyKey === `drug-${drug.id}`" @click="openEditDrug(drug)">
                      {{ t('pharmacy.btnEditDrug') }}
                    </button>
                    <button class="btn btn-sm" :class="drug.enabled ? 'btn-danger' : 'btn-primary'" type="button" :disabled="busyKey === `drug-${drug.id}`" @click="toggleDrugEnabled(drug)">
                      {{ drug.enabled ? t('pharmacy.btnDisableDrug') : t('pharmacy.btnEnableDrug') }}
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <!-- 6. 库存流水 -->
      <section v-if="activeTab === 'flows'" class="tab-panel">
        <div class="notice blue">{{ t('pharmacy.flowRuleHint') }}</div>
        <div class="filter-row">
          <label class="field-inline">
            <span>{{ t('pharmacy.flowTypeLabel') }}</span>
            <select v-model="flowFilter.flowType" class="select" @change="loadFlows">
              <option value="">{{ t('common.all') }}</option>
              <option v-for="type in flowFilterOptions" :key="type" :value="type">{{ flowTypeLabel(type) }}</option>
            </select>
          </label>
          <label class="field-inline grow">
            <span>{{ t('pharmacy.flowKeywordLabel') }}</span>
            <input v-model="flowFilter.keyword" class="input" type="text" :placeholder="t('pharmacy.flowKeywordPlaceholder')" @keyup.enter="loadFlows" />
          </label>
          <button class="btn btn-sm btn-outline" type="button" @click="loadFlows">{{ t('common.search') }}</button>
        </div>
        <div v-if="flows.length === 0" class="empty">
          <strong>{{ t('pharmacy.emptyFlowsTitle') }}</strong>
          {{ t('pharmacy.emptyFlowsBody') }}
        </div>
        <div v-else class="card table-card">
          <div class="table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>{{ t('common.time') }}</th>
                  <th>{{ t('pharmacy.colDrug') }}</th>
                  <th>{{ t('pharmacy.colFlowType') }}</th>
                  <th class="num">{{ t('pharmacy.colChange') }}</th>
                  <th class="num">{{ t('pharmacy.colBeforeAfter') }}</th>
                  <th>{{ t('pharmacy.colOperator') }}</th>
                  <th>{{ t('pharmacy.colRemark') }}</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="flow in flows" :key="flow.id">
                  <td class="nowrap">{{ formatDateTime(flow.occurredAt) }}</td>
                  <td>
                    <strong>{{ flow.drugName }}</strong>
                    <div class="sub">{{ flow.drugCode }} · {{ flow.drugSpec }}</div>
                  </td>
                  <td><span class="pill" :class="flowTone(flow.flowType)">{{ flowTypeLabel(flow.flowType) }}</span></td>
                  <td class="num" :class="flow.quantityChange < 0 ? 'minus' : 'plus'">
                    {{ flow.quantityChange > 0 ? '+' : '' }}{{ flow.quantityChange }}
                  </td>
                  <td class="num nowrap">{{ flow.beforeQuantity }} → {{ flow.afterQuantity }}</td>
                  <td>
                    {{ flow.operatorName || '—' }}
                    <div class="sub">{{ businessLabel(flow.businessType) }} #{{ flow.businessId ?? '—' }}</div>
                  </td>
                  <td class="remark-cell">{{ flow.remark || '—' }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>
    </template>

    <!-- 入库弹窗 -->
    <el-dialog v-model="inboundDialog.visible" :title="t('pharmacy.inboundTitle', { name: inboundDialog.drug?.nameZh || '' })" width="460px" append-to-body>
      <div v-if="inboundDialog.drug" class="dialog-body">
        <p class="dialog-meta">
          {{ inboundDialog.drug.drugCode }} · {{ inboundDialog.drug.spec }} · {{ t('pharmacy.currentStock', { stock: inboundDialog.drug.stockQuantity, unit: inboundDialog.drug.unit }) }}
        </p>
        <div class="field">
          <label>{{ t('pharmacy.inboundQuantity') }}</label>
          <input v-model.number="inboundDialog.quantity" class="input" type="number" min="1" max="99999" step="1" />
        </div>
        <div class="field">
          <label>{{ t('pharmacy.inboundReason') }}</label>
          <textarea v-model="inboundDialog.reason" class="textarea" maxlength="200" :placeholder="t('pharmacy.inboundReasonPlaceholder')"></textarea>
        </div>
        <p class="hint">{{ t('pharmacy.inboundDialogHint') }}</p>
      </div>
      <template #footer>
        <button class="btn btn-sm btn-outline" type="button" @click="inboundDialog.visible = false">{{ t('common.cancel') }}</button>
        <button class="btn btn-sm btn-primary" type="button" :disabled="busyKey === `drug-${inboundDialog.drug?.id}`" @click="submitInbound">{{ t('pharmacy.btnConfirmInbound') }}</button>
      </template>
    </el-dialog>

    <!-- 库存调整弹窗 -->
    <el-dialog v-model="adjustDialog.visible" :title="t('pharmacy.adjustTitle', { name: adjustDialog.drug?.nameZh || '' })" width="460px" append-to-body>
      <div v-if="adjustDialog.drug" class="dialog-body">
        <p class="dialog-meta">
          {{ adjustDialog.drug.drugCode }} · {{ adjustDialog.drug.spec }} · {{ t('pharmacy.currentStock', { stock: adjustDialog.drug.stockQuantity, unit: adjustDialog.drug.unit }) }}
        </p>
        <div class="field">
          <label>{{ t('pharmacy.adjustDelta') }}</label>
          <input v-model.number="adjustDialog.delta" class="input" type="number" step="1" />
          <small class="hint">{{ t('pharmacy.adjustDeltaHint') }}</small>
        </div>
        <div class="field">
          <label>{{ t('pharmacy.adjustReason') }}</label>
          <textarea v-model="adjustDialog.reason" class="textarea" maxlength="200" :placeholder="t('pharmacy.adjustReasonPlaceholder')"></textarea>
        </div>
        <p class="hint">{{ t('pharmacy.adjustDialogHint') }}</p>
      </div>
      <template #footer>
        <button class="btn btn-sm btn-outline" type="button" @click="adjustDialog.visible = false">{{ t('common.cancel') }}</button>
        <button class="btn btn-sm btn-primary" type="button" :disabled="busyKey === `drug-${adjustDialog.drug?.id}`" @click="submitAdjust">{{ t('pharmacy.btnConfirmAdjust') }}</button>
      </template>
    </el-dialog>

    <!-- 药品目录新增 / 编辑弹窗（AP-01 已确认归药房管理员） -->
    <el-dialog v-model="catalogDialog.visible" :title="t(catalogDialog.drug ? 'pharmacy.catalogEditTitle' : 'pharmacy.catalogCreateTitle')" width="520px" append-to-body>
      <div class="dialog-body">
        <p class="hint">{{ t('pharmacy.catalogDialogHint') }}</p>
        <div class="field">
          <label>{{ t('pharmacy.colCode') }} *</label>
          <input v-model="catalogDialog.drugCode" class="input" type="text" maxlength="30" :disabled="catalogDialog.drug !== null" />
          <small v-if="catalogDialog.drug" class="hint">{{ t('pharmacy.catalogCodeImmutable') }}</small>
        </div>
        <div class="field">
          <label>{{ t('pharmacy.catalogNameZh') }}</label>
          <input v-model="catalogDialog.nameZh" class="input" type="text" maxlength="100" />
        </div>
        <div class="field">
          <label>{{ t('pharmacy.catalogNameEn') }}</label>
          <input v-model="catalogDialog.nameEn" class="input" type="text" maxlength="150" />
        </div>
        <div class="field">
          <label>{{ t('pharmacy.catalogSpec') }}</label>
          <input v-model="catalogDialog.spec" class="input" type="text" maxlength="80" />
        </div>
        <div class="field">
          <label>{{ t('pharmacy.catalogUnit') }}</label>
          <input v-model="catalogDialog.unit" class="input" type="text" maxlength="20" />
        </div>
        <div class="field">
          <label>{{ t('pharmacy.catalogPrice') }}</label>
          <input v-model.number="catalogDialog.unitPrice" class="input" type="number" min="0" max="99999999.99" step="0.01" />
        </div>
        <label class="field-inline">
          <input v-model="catalogDialog.enabled" type="checkbox" />
          <span>{{ t('pharmacy.catalogEnabled') }}</span>
        </label>
      </div>
      <template #footer>
        <button class="btn btn-sm btn-outline" type="button" @click="catalogDialog.visible = false">{{ t('common.cancel') }}</button>
        <button class="btn btn-sm btn-primary" type="button" :disabled="busyKey === 'drug-create' || (catalogDialog.drug !== null && busyKey === `drug-${catalogDialog.drug.id}`)" @click="submitCatalog">
          {{ t('pharmacy.catalogSubmit') }}
        </button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.pharmacy-page {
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
  max-width: 52em;
}

.role-badges {
  display: flex;
  align-items: center;
  gap: 0.45em;
  flex-wrap: wrap;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
  gap: 0.75em;
}

.kpi-card {
  padding: 1em 1.1em;
  box-shadow: none;
  border-top: 4px solid var(--color-brand);
  display: flex;
  flex-direction: column;
  gap: 0.15em;
  min-width: 0;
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
  cursor: pointer;
  font-family: inherit;
}

.tab-btn.active {
  background: var(--color-brand-gradient);
  border-color: transparent;
  color: #fff;
}

.refresh-btn {
  margin-left: auto;
}

.tab-panel {
  display: flex;
  flex-direction: column;
  gap: 0.85em;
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
  overflow-wrap: anywhere;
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
  display: flex;
  flex-direction: column;
  gap: 0.6em;
}

.item-list {
  list-style: none;
  margin: 0;
  padding: 0.6em 0.8em;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-surface-2);
  display: flex;
  flex-direction: column;
  gap: 0.45em;
}

.item-list li {
  display: flex;
  align-items: center;
  gap: 0.55em;
  flex-wrap: wrap;
  font-size: 0.88em;
}

.item-list .qty {
  font-weight: 700;
}

.order-line {
  margin: 0;
  font-size: 0.86em;
  line-height: 1.7;
  overflow-wrap: anywhere;
}

.order-line strong {
  margin-right: 0.4em;
}

.order-actions {
  display: flex;
  align-items: center;
  gap: 0.5em;
  flex-wrap: wrap;
}

.order-actions .hint {
  font-size: 0.78em;
}

.table-card {
  padding: 0.35em;
  box-shadow: none;
  min-width: 0;
}

.table-wrap {
  width: 100%;
  overflow-x: auto;
}

.data-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.85em;
}

.data-table th,
.data-table td {
  padding: 0.62em 0.7em;
  border-bottom: 1px solid var(--color-border);
  text-align: left;
  vertical-align: top;
}

.data-table th {
  font-size: 0.92em;
  color: var(--color-text-2);
  font-weight: 700;
  white-space: nowrap;
  background: var(--color-surface-2);
}

.data-table tbody tr:last-child td {
  border-bottom: none;
}

.data-table .num {
  text-align: right;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.data-table .nowrap {
  white-space: nowrap;
}

.data-table .plus {
  color: var(--color-ok);
  font-weight: 700;
}

.data-table .minus {
  color: var(--color-danger);
  font-weight: 700;
}

.data-table .sub {
  font-size: 0.86em;
  color: var(--color-text-2);
  margin-top: 0.15em;
}

.data-table code {
  font-size: 0.95em;
  font-weight: 700;
}

.data-table .pill {
  margin-left: 0.3em;
}

.actions-cell {
  white-space: nowrap;
}

.actions-cell .btn + .btn {
  margin-left: 0.35em;
}

.remark-cell {
  min-width: 9em;
  max-width: 18em;
  overflow-wrap: anywhere;
}

.filter-row {
  display: flex;
  align-items: flex-end;
  gap: 0.6em;
  flex-wrap: wrap;
}

.field-inline {
  display: flex;
  flex-direction: column;
  gap: 0.25em;
  font-size: 0.82em;
  font-weight: 700;
  color: var(--color-text-2);
}

.field-inline.grow {
  flex: 1 1 220px;
  min-width: 0;
}

.field-inline .select,
.field-inline .input {
  min-width: 0;
}

.dialog-body {
  display: flex;
  flex-direction: column;
  gap: 0.2em;
}

.dialog-meta {
  margin: 0 0 0.8em;
  padding: 0.6em 0.8em;
  border-radius: 10px;
  background: var(--color-surface-2);
  border: 1px solid var(--color-border);
  font-size: 0.85em;
  color: var(--color-text-2);
}

.dialog-body .field {
  margin-bottom: 0.7em;
}

@media (max-width: 700px) {
  .order-badges {
    align-items: flex-start;
  }

  .refresh-btn {
    margin-left: 0;
  }
}
</style>
