<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { listStaffSettlements } from '../api/settlement'
import {
  getStaffRefundProgress,
  listStaffRefundExceptions,
  resolveStaffRefundException,
  simulateStaffRefundArrival
} from '../api/p1'

const props = defineProps<{ refreshKey?: number }>()
const { t } = useI18n()
const refunded = ref<any[]>([])
const progressBySettlement = ref<Record<number, any>>({})
const exceptions = ref<any[]>([])
const loading = ref(false)
const arrivalsBusy = ref<number | null>(null)
const reviewVisible = ref(false)
const reviewTarget = ref<any>(null)
const reviewResult = ref<'CONFIRMED_ARRIVED' | 'KEEP_PROCESSING'>('CONFIRMED_ARRIVED')
const reviewNote = ref('')
const reviewSaving = ref(false)

const progressRows = computed(() => refunded.value.map((row) => ({ ...row, progress: progressBySettlement.value[row.id] })))
const openCount = computed(() => exceptions.value.filter((item) => item.status === 'OPEN').length)

function stageTagType(stage: string) {
  if (stage === 'ARRIVED_SIMULATED') return 'success'
  if (stage === 'EXCEPTION_REVIEW') return 'warning'
  return 'primary'
}

async function load() {
  loading.value = true
  try {
    const [settlementsRes, exceptionsRes]: any[] = await Promise.all([
      listStaffSettlements({ status: 'REFUNDED' }),
      listStaffRefundExceptions()
    ])
    refunded.value = settlementsRes.list || []
    exceptions.value = exceptionsRes.list || []
    const entries: Array<[number, any]> = await Promise.all(
      refunded.value.map(async (row: any) => {
        const res: any = await getStaffRefundProgress(row.id)
        return [row.id, res.list[0]] as [number, any]
      })
    )
    progressBySettlement.value = Object.fromEntries(entries)
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

async function simulateArrival(row: any) {
  arrivalsBusy.value = row.id
  try {
    const res: any = await simulateStaffRefundArrival(row.id)
    progressBySettlement.value = { ...progressBySettlement.value, [row.id]: res.list[0] }
    ElMessage.success(res.msg || t('refund.arrival.simulated'))
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
    await load()
  } finally {
    arrivalsBusy.value = null
  }
}

function openReview(item: any, result: 'CONFIRMED_ARRIVED' | 'KEEP_PROCESSING') {
  reviewTarget.value = item
  reviewResult.value = result
  reviewNote.value = ''
  reviewVisible.value = true
}

async function submitReview() {
  const note = reviewNote.value.trim()
  if (!note) {
    ElMessage.warning(t('refund.review.noteRequired'))
    return
  }
  reviewSaving.value = true
  try {
    const res: any = await resolveStaffRefundException(reviewTarget.value.id, {
      reviewResult: reviewResult.value,
      reviewNote: note
    })
    reviewVisible.value = false
    ElMessage.success(res.msg || t('refund.review.resolved'))
    await load()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
    await load()
  } finally {
    reviewSaving.value = false
  }
}

watch(() => props.refreshKey, () => { void load() })
defineExpose({ load })
onMounted(load)
</script>

<template>
  <section class="page-card refund-followup" data-testid="staff-refund-followup">
    <div class="followup-head">
      <div>
        <h2 class="page-title">{{ t('staff.refundProgress.title') }}</h2>
        <p class="page-subtitle">{{ t('staff.refundProgress.subtitle') }}</p>
      </div>
      <el-button :loading="loading" @click="load">{{ t('common.refresh') }}</el-button>
    </div>
    <el-alert type="info" :closable="false" show-icon :title="t('refund.progress.demoNotice')" style="margin-bottom: 12px" />

    <h3>{{ t('staff.refundProgress.refundedTitle') }}</h3>
    <div v-if="!loading && progressRows.length === 0" class="hint">{{ t('staff.refundProgress.empty') }}</div>
    <el-table :data="progressRows" v-loading="loading" stripe>
      <el-table-column :label="t('portal.settlement.settlementNo')" min-width="170">
        <template #default="{ row }">{{ row.settlementNo }}</template>
      </el-table-column>
      <el-table-column :label="t('common.patient')" prop="patientName" min-width="95" />
      <el-table-column :label="t('portal.settlement.refunded')" width="100">
        <template #default="{ row }">¥{{ Number(row.refundedAmount).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.actualMethod')" min-width="130">
        <template #default="{ row }">{{ row.paymentMethod ? t(`enum.paymentMethod.${row.paymentMethod}`) : '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('refund.progress.column')" min-width="170">
        <template #default="{ row }">
          <el-tag v-if="row.progress" :type="stageTagType(row.progress.stage)" effect="plain">{{ t(`refund.stage.${row.progress.stage}`) }}</el-tag>
          <div v-if="row.progress?.stage === 'PROCESSING_SIMULATED'" class="cell-note">{{ t('refund.progress.expectedShort', { time: row.progress.expectedArrivalAt }) }}</div>
          <div v-if="row.progress?.openException" class="cell-note warning-text">{{ row.progress.openException.reason }}</div>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="175">
        <template #default="{ row }">
          <el-button
            v-if="row.progress?.stage === 'PROCESSING_SIMULATED'"
            type="success"
            plain
            size="small"
            :loading="arrivalsBusy === row.id"
            @click="simulateArrival(row)"
          >
            {{ t('staff.refundProgress.simulateArrival') }}
          </el-button>
          <span v-else class="hint">-</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="review-heading">
      <h3>{{ t('staff.refundReview.title') }} <el-tag v-if="openCount" type="warning">{{ t('staff.refundReview.openCount', { count: openCount }) }}</el-tag></h3>
      <p class="hint">{{ t('staff.refundReview.subtitle') }}</p>
    </div>
    <div v-if="!loading && exceptions.length === 0" class="hint">{{ t('staff.refundReview.empty') }}</div>
    <el-table :data="exceptions" v-loading="loading" stripe>
      <el-table-column :label="t('staff.refundReview.exceptionNo')" prop="exceptionNo" min-width="170" />
      <el-table-column :label="t('portal.settlement.settlementNo')" prop="settlementNo" min-width="155" />
      <el-table-column :label="t('common.patient')" prop="patientName" min-width="90" />
      <el-table-column :label="t('staff.refundReview.reason')" prop="reason" min-width="170" />
      <el-table-column :label="t('common.status')" width="115">
        <template #default="{ row }">
          <el-tag :type="row.status === 'OPEN' ? 'warning' : 'success'" effect="plain">{{ t(`staff.refundReview.status.${row.status}`) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('staff.refundReview.result')" min-width="150">
        <template #default="{ row }">
          <template v-if="row.reviewResult">{{ t(`staff.refundReview.resultName.${row.reviewResult}`) }}<div class="cell-note">{{ row.reviewNote }}</div></template>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" min-width="230">
        <template #default="{ row }">
          <template v-if="row.status === 'OPEN'">
            <el-button type="success" plain size="small" @click="openReview(row, 'CONFIRMED_ARRIVED')">{{ t('staff.refundReview.confirmArrival') }}</el-button>
            <el-button plain size="small" @click="openReview(row, 'KEEP_PROCESSING')">{{ t('staff.refundReview.keepProcessing') }}</el-button>
          </template>
          <span v-else class="hint">{{ row.reviewedAt || '-' }}</span>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="reviewVisible" :title="reviewResult === 'CONFIRMED_ARRIVED' ? t('staff.refundReview.confirmArrival') : t('staff.refundReview.keepProcessing')" width="540px">
    <template v-if="reviewTarget">
      <div class="rule-box">
        <div>{{ reviewTarget.exceptionNo }} · {{ reviewTarget.settlementNo }} · {{ reviewTarget.patientName }}</div>
        <div>{{ t('staff.refundReview.reason') }}：{{ reviewTarget.reason }}</div>
      </div>
      <el-alert type="info" :closable="false" show-icon :title="t('staff.refundReview.dialogHint')" style="margin-bottom: 12px" />
      <el-form label-position="top">
        <el-form-item :label="t('staff.refundReview.note')">
          <el-input v-model="reviewNote" type="textarea" :rows="3" maxlength="200" show-word-limit :placeholder="t('staff.refundReview.notePlaceholder')" />
        </el-form-item>
      </el-form>
    </template>
    <template #footer>
      <el-button @click="reviewVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" :loading="reviewSaving" @click="submitReview">{{ t('staff.refundReview.submit') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.followup-head, .review-heading h3 { display: flex; justify-content: space-between; gap: 12px; align-items: center; flex-wrap: wrap; }
.refund-followup h3 { margin: 18px 0 8px; font-size: var(--font-size-body); }
.cell-note { font-size: 0.8em; color: var(--color-text-2); line-height: 1.5; margin-top: 3px; }
.warning-text { color: var(--color-warn); }
</style>
