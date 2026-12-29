<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getMySettlement, listMySettlements } from '../../api/settlement'
import { getMyRefundProgress, reportMyRefundException } from '../../api/p1'

const { t } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)
const detailVisible = ref(false)
const detail = ref<any>(null)
const progressVisible = ref(false)
const progressLoading = ref(false)
const progress = ref<any>(null)
const progressTarget = ref<any>(null)
const reportVisible = ref(false)
const reportReason = ref('')
const reporting = ref(false)

function methodLabel(method: string | null) {
  return method ? t(`enum.paymentMethod.${method}`) : '-'
}

function statusType(status: string) {
  if (status === 'PAID') return 'success'
  if (status === 'REFUNDED') return 'danger'
  if (status === 'CANCELLED') return 'info'
  return 'warning'
}

async function load() {
  loading.value = true
  try {
    const res: any = await listMySettlements()
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

async function openDetail(row: any) {
  try {
    const res: any = await getMySettlement(row.id)
    detail.value = res.list[0]
    detailVisible.value = true
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
}

function stageTagType(stage: string) {
  if (stage === 'ARRIVED_SIMULATED') return 'success'
  if (stage === 'EXCEPTION_REVIEW') return 'warning'
  return 'primary'
}

async function openProgress(row: any) {
  progressTarget.value = row
  progress.value = null
  progressVisible.value = true
  progressLoading.value = true
  try {
    const res: any = await getMyRefundProgress(row.id)
    progress.value = res.list[0]
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
    progressVisible.value = false
  } finally {
    progressLoading.value = false
  }
}

function openReport() {
  reportReason.value = ''
  reportVisible.value = true
}

async function submitReport() {
  const reason = reportReason.value.trim()
  if (!reason) {
    ElMessage.warning(t('refund.exception.reasonRequired'))
    return
  }
  reporting.value = true
  try {
    const res: any = await reportMyRefundException(progressTarget.value.id, reason)
    progress.value = res.list[0]
    reportVisible.value = false
    ElMessage.success(res.msg || t('refund.exception.reported'))
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    reporting.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('portal.settlement.title') }}</h1>
    <p class="page-subtitle">{{ t('portal.settlement.subtitle') }}</p>
    <div class="rule-box">{{ t('portal.settlement.methodHint') }}</div>
    <div v-if="!loading && list.length === 0" class="hint">{{ t('portal.settlement.empty') }}</div>
    <el-table :data="list" v-loading="loading" stripe style="width: 100%">
      <el-table-column :label="t('portal.settlement.settlementNo')" min-width="170">
        <template #default="{ row }">{{ row.settlementNo }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.source')" min-width="140">
        <template #default="{ row }">
          {{ t(`enum.sourceType.${row.sourceType}`) }}<template v-if="row.sourceNo"> · {{ row.sourceNo }}</template>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.patient')" width="100">
        <template #default="{ row }">{{ row.patientName }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.receivable')" width="110">
        <template #default="{ row }"><span class="amount">¥{{ Number(row.receivableAmount).toFixed(2) }}</span></template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.paid')" width="110">
        <template #default="{ row }"><span class="amount">¥{{ Number(row.paidAmount).toFixed(2) }}</span></template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.selectedMethod')" min-width="130">
        <template #default="{ row }">{{ methodLabel(row.selectedPaymentMethod) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.actualMethod')" min-width="130">
        <template #default="{ row }">{{ methodLabel(row.paymentMethod) }}</template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="110">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="plain">{{ t(`enum.settlementStatus.${row.status}`) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="200">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">{{ t('common.viewDetail') }}</el-button>
          <el-button v-if="row.status === 'REFUNDED'" link type="warning" @click="openProgress(row)">{{ t('refund.progress.action') }}</el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="detailVisible" :title="t('common.detail')" width="720px">
    <template v-if="detail">
      <el-descriptions :column="2" border>
        <el-descriptions-item :label="t('portal.settlement.settlementNo')">{{ detail.settlementNo }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.status')">{{ t(`enum.settlementStatus.${detail.status}`) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.source')">{{ t(`enum.sourceType.${detail.sourceType}`) }} · {{ detail.sourceNo }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.sourceStatus')">{{ detail.sourceStatus }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.selectedMethod')">{{ methodLabel(detail.selectedPaymentMethod) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.actualMethod')">{{ methodLabel(detail.paymentMethod) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.receivable')">¥{{ Number(detail.receivableAmount).toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.paid')">¥{{ Number(detail.paidAmount).toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.refunded')">¥{{ Number(detail.refundedAmount).toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.refundReason')">{{ detail.refundReason || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.paidAt')">{{ detail.paidAt || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.refundedAt')">{{ detail.refundedAt || '-' }}</el-descriptions-item>
      </el-descriptions>

      <h3 class="section-title">{{ t('portal.settlement.items') }}</h3>
      <el-table :data="detail.items" size="small" border>
        <el-table-column :label="t('portal.settlement.category')" width="120">
          <template #default="{ row }">{{ t(`enum.sourceType.${row.category}`) }}</template>
        </el-table-column>
        <el-table-column :label="t('portal.settlement.itemName')" prop="itemNameSnapshot" />
        <el-table-column :label="t('portal.settlement.unitPrice')" width="100">
          <template #default="{ row }">¥{{ Number(row.unitPriceSnapshot).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column :label="t('portal.settlement.quantity')" prop="quantity" width="70" />
        <el-table-column :label="t('portal.settlement.subtotal')" width="100">
          <template #default="{ row }">¥{{ Number(row.amount).toFixed(2) }}</template>
        </el-table-column>
      </el-table>

      <h3 class="section-title">{{ t('portal.settlement.receipts') }}</h3>
      <el-table :data="detail.receipts" size="small" border>
        <el-table-column :label="t('portal.settlement.receiptNo')" prop="receiptNo" />
        <el-table-column :label="t('portal.settlement.receipts')">
          <template #default="{ row }">{{ t(`portal.settlement.receiptType.${row.receiptType}`) }}</template>
        </el-table-column>
        <el-table-column :label="t('portal.settlement.recipient')">
          <template #default="{ row }">{{ row.recipientEmailMasked || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('common.status')">
          <template #default="{ row }">{{ t(`portal.settlement.sendStatus.${row.sendStatus}`) }}</template>
        </el-table-column>
      </el-table>
    </template>
  </el-dialog>

  <el-dialog v-model="progressVisible" :title="t('refund.progress.title')" width="760px">
    <div v-loading="progressLoading" data-testid="public-refund-progress">
      <template v-if="progress">
        <el-alert type="info" :closable="false" show-icon :title="t('refund.progress.demoNotice')" style="margin-bottom: 12px" />
        <el-descriptions :column="2" border>
          <el-descriptions-item :label="t('portal.settlement.settlementNo')">{{ progress.settlementNo }}</el-descriptions-item>
          <el-descriptions-item :label="t('common.status')">
            <el-tag :type="stageTagType(progress.stage)" effect="plain">{{ t(`refund.stage.${progress.stage}`) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item :label="t('refund.progress.refundedAmount')">¥{{ Number(progress.refundedAmount).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item :label="t('portal.settlement.actualMethod')">{{ methodLabel(progress.paymentMethod) }}</el-descriptions-item>
          <el-descriptions-item :label="t('refund.progress.acceptedAt')">{{ progress.refundedAt }}</el-descriptions-item>
          <el-descriptions-item :label="t('refund.progress.expectedAt')">{{ progress.expectedArrivalAt }}</el-descriptions-item>
        </el-descriptions>
        <el-alert
          v-if="progress.stage === 'PROCESSING_SIMULATED'"
          type="info"
          :closable="false"
          show-icon
          :title="t('refund.progress.within24Hours', { time: progress.expectedArrivalAt })"
          style="margin-top: 12px"
        />
        <el-alert
          v-if="progress.openException"
          type="warning"
          :closable="false"
          show-icon
          :title="t('refund.progress.exceptionOpen')"
          :description="progress.openException.reason"
          style="margin-top: 12px"
        />
        <h3 class="section-title">{{ t('refund.progress.timelineTitle') }}</h3>
        <el-timeline>
          <el-timeline-item
            v-for="step in progress.timeline"
            :key="step.code"
            :type="step.completed ? 'success' : 'info'"
            :hollow="!step.completed"
            :timestamp="step.occurredAt || (step.estimatedAt ? `${t('refund.progress.estimated')} ${step.estimatedAt}` : '')"
          >
            {{ t(`refund.step.${step.code}`) }}
          </el-timeline-item>
        </el-timeline>
        <p class="hint">{{ t('refund.progress.actualFundsFalse') }}</p>
      </template>
    </div>
    <template #footer>
      <el-button @click="progressVisible = false">{{ t('common.close') }}</el-button>
      <el-button
        v-if="progress?.stage === 'PROCESSING_SIMULATED'"
        type="warning"
        plain
        @click="openReport"
      >
        {{ t('refund.report.button') }}
      </el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="reportVisible" :title="t('refund.report.title')" width="540px">
    <el-alert type="info" :closable="false" show-icon :title="t('refund.report.help')" style="margin-bottom: 12px" />
    <el-form label-position="top">
      <el-form-item :label="t('refund.report.reason')">
        <el-input v-model="reportReason" type="textarea" :rows="3" maxlength="200" show-word-limit :placeholder="t('refund.report.placeholder')" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="reportVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" :loading="reporting" @click="submitReport">{{ t('refund.report.submit') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.section-title { margin: 18px 0 8px; font-size: var(--font-size-body); }
</style>
