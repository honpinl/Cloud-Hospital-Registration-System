<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import {
  getStaffSettlement,
  listStaffSettlements,
  refundReturnOrder,
  refundSettlement
} from '../../api/settlement'
import StaffRefundFollowup from '../../components/StaffRefundFollowup.vue'

const { t } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)
const keyword = ref('')

const dialogVisible = ref(false)
const detail = ref<any>(null)
const refunding = ref(false)
const refundForm = reactive({ reason: '', noticeConfirmed: false })
const refundRefreshKey = ref(0)

function methodLabel(method: string | null) {
  return method ? t(`enum.paymentMethod.${method}`) : '-'
}

async function load() {
  loading.value = true
  try {
    const params: any = { status: 'PAID' }
    if (keyword.value) params.keyword = keyword.value
    const res: any = await listStaffSettlements(params)
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

async function openRefund(row: any) {
  try {
    const res: any = await getStaffSettlement(row.id)
    detail.value = res.list[0]
    refundForm.reason = ''
    refundForm.noticeConfirmed = false
    dialogVisible.value = true
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
}

async function submitRefund() {
  if (!detail.value) return
  if (detail.value.sourceType === 'TECH_ORDER' && !refundForm.noticeConfirmed) {
    ElMessage.warning(t('staff.refund.noticeRequired'))
    return
  }
  refunding.value = true
  try {
    let res: any
    if (detail.value.sourceType === 'PRESCRIPTION' && detail.value.returnOrderId) {
      res = await refundReturnOrder(detail.value.returnOrderId, { reason: refundForm.reason })
    } else {
      res = await refundSettlement(detail.value.id, {
        reason: refundForm.reason,
        noticeConfirmed: detail.value.sourceType === 'TECH_ORDER' ? refundForm.noticeConfirmed : null
      })
    }
    detail.value = res.list[0]
    ElMessage.success(t('staff.refund.success'))
    refundRefreshKey.value += 1
    await load()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    refunding.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.refund.title') }}</h1>
    <p class="page-subtitle">{{ t('staff.refund.subtitle') }}</p>
    <div class="toolbar">
      <el-input v-model="keyword" :placeholder="t('staff.settlement.searchPlaceholder')" clearable style="width: 280px" @keyup.enter="load" />
      <el-button type="primary" @click="load">{{ t('common.query') }}</el-button>
      <el-button @click="keyword = ''; load()">{{ t('common.reset') }}</el-button>
    </div>
    <div v-if="!loading && list.length === 0" class="hint">{{ t('staff.refund.empty') }}</div>
    <el-table :data="list" v-loading="loading" stripe>
      <el-table-column :label="t('portal.settlement.settlementNo')" min-width="170">
        <template #default="{ row }">{{ row.settlementNo }}</template>
      </el-table-column>
      <el-table-column :label="t('common.patient')" min-width="100" prop="patientName" />
      <el-table-column :label="t('portal.settlement.source')" min-width="160">
        <template #default="{ row }">{{ t(`enum.sourceType.${row.sourceType}`) }} · {{ row.sourceNo }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.paid')" width="110">
        <template #default="{ row }"><span class="amount">¥{{ Number(row.paidAmount).toFixed(2) }}</span></template>
      </el-table-column>
      <el-table-column :label="t('staff.settlement.selectedMethod')" min-width="130">
        <template #default="{ row }">{{ methodLabel(row.selectedPaymentMethod) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.actualMethod')" min-width="130">
        <template #default="{ row }">{{ methodLabel(row.paymentMethod) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.paidAt')" min-width="170">
        <template #default="{ row }">{{ row.paidAt || '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="140">
        <template #default="{ row }">
          <el-button type="primary" size="small" @click="openRefund(row)">{{ t('staff.refund.refund') }}</el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="dialogVisible" :title="t('staff.refund.refundTitle')" width="700px">
    <template v-if="detail">
      <el-descriptions :column="2" border>
        <el-descriptions-item :label="t('portal.settlement.settlementNo')">{{ detail.settlementNo }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.status')">{{ t(`enum.settlementStatus.${detail.status}`) }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.patient')">{{ detail.patientName }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.source')">{{ t(`enum.sourceType.${detail.sourceType}`) }} · {{ detail.sourceNo }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.sourceStatus')">{{ detail.sourceStatus }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.actualMethod')">{{ methodLabel(detail.paymentMethod) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.paid')"><span class="amount">¥{{ Number(detail.paidAmount).toFixed(2) }}</span></el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.refunded')">¥{{ Number(detail.refundedAmount).toFixed(2) }}</el-descriptions-item>
      </el-descriptions>

      <template v-if="detail.status === 'PAID' && detail.canRefund">
        <template v-if="detail.sourceType === 'TECH_ORDER'">
          <div class="rule-box">
            <div><strong>{{ t('staff.refund.noticeTitle') }}</strong></div>
            <div>{{ t('staff.refund.noticeText') }}</div>
          </div>
          <el-checkbox v-model="refundForm.noticeConfirmed">{{ t('staff.refund.noticeConfirm') }}</el-checkbox>
        </template>
        <div v-if="detail.sourceType === 'PRESCRIPTION' && detail.returnOrderId" class="rule-box">
          {{ t('staff.refund.returnOrderHint') }}
        </div>
        <el-form label-position="top" style="margin-top: 12px">
          <el-form-item :label="t('staff.refund.reason')">
            <el-input v-model="refundForm.reason" type="textarea" :rows="2" />
          </el-form-item>
        </el-form>
      </template>

      <div v-else-if="detail.status === 'PAID'" class="rule-box">
        {{ t('staff.refund.blocked') }}：{{ detail.refundBlockedReason }}
      </div>
      <div v-else-if="detail.status === 'REFUNDED'" class="success-box">
        <div>{{ t('enum.settlementStatus.REFUNDED') }} · {{ detail.refundReason }}</div>
        <div>{{ t('portal.settlement.refundedAt') }}：{{ detail.refundedAt }}</div>
      </div>
    </template>
    <template #footer>
      <el-button @click="dialogVisible = false">{{ t('common.close') }}</el-button>
      <el-button
        v-if="detail?.status === 'PAID' && detail?.canRefund"
        type="danger"
        :loading="refunding"
        @click="submitRefund"
      >
        {{ detail.sourceType === 'PRESCRIPTION' && detail.returnOrderId ? t('staff.refund.returnOrderRefund') : t('staff.refund.refund') }}
      </el-button>
    </template>
  </el-dialog>
  <StaffRefundFollowup :refresh-key="refundRefreshKey" />
</template>
