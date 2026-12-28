<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getMySettlement, listMySettlements } from '../../api/settlement'

const { t } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)
const detailVisible = ref(false)
const detail = ref<any>(null)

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
      <el-table-column :label="t('common.actions')" width="120">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">{{ t('common.viewDetail') }}</el-button>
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
</template>

<style scoped>
.section-title { margin: 18px 0 8px; font-size: var(--font-size-body); }
</style>
