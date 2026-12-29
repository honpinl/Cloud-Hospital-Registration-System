<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getStaffSettlement, listStaffSettlements, sendReceiptEmail } from '../../api/settlement'
import { fuzzyFilter } from '../../utils/fuzzySearch'

const { t } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)
const filters = reactive({ status: '', sourceType: '', keyword: '' })
const filteredList = computed(() => fuzzyFilter(list.value, filters.keyword, (row) => row))

const dialogVisible = ref(false)
const detail = ref<any>(null)
const email = ref('')
const sending = ref(false)

function methodLabel(method: string | null) {
  return method ? t(`enum.paymentMethod.${method}`) : '-'
}

async function load() {
  loading.value = true
  try {
    const params: any = {}
    if (filters.status) params.status = filters.status
    if (filters.sourceType) params.sourceType = filters.sourceType
    const res: any = await listStaffSettlements(params)
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

function reset() {
  filters.status = ''
  filters.sourceType = ''
  filters.keyword = ''
  load()
}

async function openDetail(row: any) {
  try {
    const res: any = await getStaffSettlement(row.id)
    detail.value = res.list[0]
    email.value = ''
    dialogVisible.value = true
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
}

async function sendEmail() {
  sending.value = true
  try {
    await sendReceiptEmail(detail.value.id, { email: email.value || null })
    ElMessage.success(t('staff.receipt.sendSuccess'))
    const res: any = await getStaffSettlement(detail.value.id)
    detail.value = res.list[0]
    email.value = ''
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    sending.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.receipt.title') }}</h1>
    <p class="page-subtitle">{{ t('staff.receipt.subtitle') }}</p>
    <div class="toolbar">
      <el-select v-model="filters.status" :placeholder="t('common.status')" clearable style="width: 150px">
        <el-option :label="t('enum.settlementStatus.PAID')" value="PAID" />
        <el-option :label="t('enum.settlementStatus.REFUNDED')" value="REFUNDED" />
      </el-select>
      <el-select v-model="filters.sourceType" :placeholder="t('portal.settlement.source')" clearable style="width: 160px">
        <el-option :label="t('enum.sourceType.REGISTRATION_FEE')" value="REGISTRATION_FEE" />
        <el-option :label="t('enum.sourceType.TECH_ORDER')" value="TECH_ORDER" />
        <el-option :label="t('enum.sourceType.PRESCRIPTION')" value="PRESCRIPTION" />
      </el-select>
    <el-input v-model="filters.keyword" data-testid="cashier-receipt-keyword" :placeholder="t('staff.settlement.searchPlaceholder')" clearable style="width: 260px" @keyup.enter="load" />
      <el-button type="primary" @click="load">{{ t('common.query') }}</el-button>
      <el-button @click="reset">{{ t('common.reset') }}</el-button>
    </div>

    <p class="search-hint">{{ t('search.fuzzyHint') }}<template v-if="filters.keyword.trim()"> · {{ t('search.matched', { count: filteredList.length }) }}</template></p>
    <el-table :data="filteredList" v-loading="loading" stripe>
      <el-table-column :label="t('portal.settlement.settlementNo')" min-width="170">
        <template #default="{ row }">{{ row.settlementNo }}</template>
      </el-table-column>
      <el-table-column :label="t('common.patient')" min-width="100" prop="patientName" />
      <el-table-column :label="t('portal.settlement.source')" min-width="160">
        <template #default="{ row }">{{ t(`enum.sourceType.${row.sourceType}`) }} · {{ row.sourceNo }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.selectedMethod')" min-width="130">
        <template #default="{ row }">{{ methodLabel(row.selectedPaymentMethod) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.actualMethod')" min-width="130">
        <template #default="{ row }">{{ methodLabel(row.paymentMethod) }}</template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="100">
        <template #default="{ row }">{{ t(`enum.settlementStatus.${row.status}`) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.receiptNo')" min-width="170">
        <template #default="{ row }">{{ row.receiptNo || '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="120">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">{{ t('common.viewDetail') }}</el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="dialogVisible" :title="t('common.detail')" width="760px">
    <template v-if="detail">
      <el-descriptions :column="2" border>
        <el-descriptions-item :label="t('portal.settlement.settlementNo')">{{ detail.settlementNo }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.status')">{{ t(`enum.settlementStatus.${detail.status}`) }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.patient')">{{ detail.patientName }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.source')">{{ t(`enum.sourceType.${detail.sourceType}`) }} · {{ detail.sourceNo }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.selectedMethod')">{{ methodLabel(detail.selectedPaymentMethod) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.actualMethod')">{{ methodLabel(detail.paymentMethod) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.receivable')">¥{{ Number(detail.receivableAmount).toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.paid')">¥{{ Number(detail.paidAmount).toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.refunded')">¥{{ Number(detail.refundedAmount).toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.receiptNo')">{{ detail.receiptNo || '-' }}</el-descriptions-item>
      </el-descriptions>

      <h3 class="section-title">{{ t('staff.settlement.items') }}</h3>
      <el-table :data="detail.items" size="small" border>
        <el-table-column :label="t('portal.settlement.itemName')" prop="itemNameSnapshot" />
        <el-table-column :label="t('portal.settlement.unitPrice')" width="100">
          <template #default="{ row }">¥{{ Number(row.unitPriceSnapshot).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column :label="t('portal.settlement.quantity')" prop="quantity" width="70" />
        <el-table-column :label="t('portal.settlement.subtotal')" width="100">
          <template #default="{ row }">¥{{ Number(row.amount).toFixed(2) }}</template>
        </el-table-column>
      </el-table>

      <h3 class="section-title">{{ t('staff.receipt.records') }}</h3>
      <el-table :data="detail.receipts" size="small" border>
        <el-table-column :label="t('portal.settlement.receiptNo')" prop="receiptNo" />
        <el-table-column :label="t('portal.settlement.category')">
          <template #default="{ row }">{{ t(`portal.settlement.receiptType.${row.receiptType}`) }}</template>
        </el-table-column>
        <el-table-column :label="t('portal.settlement.recipient')">
          <template #default="{ row }">{{ row.recipientEmailMasked || '-' }}</template>
        </el-table-column>
        <el-table-column :label="t('common.status')">
          <template #default="{ row }">{{ t(`portal.settlement.sendStatus.${row.sendStatus}`) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.time')">
          <template #default="{ row }">{{ row.sentAt || '-' }}</template>
        </el-table-column>
      </el-table>

      <template v-if="detail.status === 'PAID' || detail.status === 'REFUNDED'">
        <h3 class="section-title">{{ t('staff.receipt.sendEmail') }}</h3>
        <p class="hint">{{ t('staff.receipt.emailHint') }}</p>
        <div class="toolbar">
          <el-input v-model="email" :placeholder="t('staff.receipt.emailLabel')" style="width: 320px" />
          <el-button type="primary" :loading="sending" @click="sendEmail">{{ t('staff.receipt.sendEmail') }}</el-button>
        </div>
      </template>
    </template>
    <template #footer>
      <el-button @click="dialogVisible = false">{{ t('common.close') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.section-title { margin: 18px 0 8px; font-size: var(--font-size-body); }
</style>
