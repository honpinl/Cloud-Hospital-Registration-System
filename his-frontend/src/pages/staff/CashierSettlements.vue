<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getStaffSettlement, listStaffSettlements, paySettlement } from '../../api/settlement'

const { t } = useI18n()
const route = useRoute()

const filters = reactive({ status: 'WAIT_PAY', sourceType: '', keyword: '', registrationId: undefined as number | undefined })
const list = ref<any[]>([])
const loading = ref(false)

const detailVisible = ref(false)
const detail = ref<any>(null)
const detailLoading = ref(false)

const payVisible = ref(false)
const payForm = reactive({ paymentMethod: '', changeReason: '', patientConfirmedChange: false })
const paying = ref(false)

function methodLabel(method: string | null) {
  return method ? t(`enum.paymentMethod.${method}`) : '-'
}

function statusType(status: string) {
  if (status === 'PAID') return 'success'
  if (status === 'REFUNDED') return 'danger'
  if (status === 'CANCELLED') return 'info'
  return 'warning'
}

const selectedDiffers = computed(() => {
  return detail.value?.selectedPaymentMethod && payForm.paymentMethod && detail.value.selectedPaymentMethod !== payForm.paymentMethod
})

async function load() {
  loading.value = true
  try {
    const params: any = {}
    if (filters.status) params.status = filters.status
    if (filters.sourceType) params.sourceType = filters.sourceType
    if (filters.keyword) params.keyword = filters.keyword
    if (filters.registrationId) params.registrationId = filters.registrationId
    const res: any = await listStaffSettlements(params)
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

function reset() {
  filters.status = 'WAIT_PAY'
  filters.sourceType = ''
  filters.keyword = ''
  filters.registrationId = undefined
  load()
}

async function openDetail(row: any) {
  detailLoading.value = true
  try {
    const res: any = await getStaffSettlement(row.id)
    detail.value = res.list[0]
    detailVisible.value = true
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    detailLoading.value = false
  }
}

function openPay() {
  if (!detail.value) return
  payForm.paymentMethod = detail.value.selectedPaymentMethod || 'SIMULATED_CASH'
  payForm.changeReason = ''
  payForm.patientConfirmedChange = false
  payVisible.value = true
}

async function confirmPay() {
  if (!payForm.paymentMethod) {
    ElMessage.warning(t('settlement.paymentMethod.required'))
    return
  }
  if (selectedDiffers.value) {
    if (!payForm.patientConfirmedChange || !payForm.changeReason) {
      ElMessage.warning(t('settlement.paymentMethod.cannotChangeSilently'))
      return
    }
  }
  paying.value = true
  try {
    const res: any = await paySettlement(detail.value.id, {
      paymentMethod: payForm.paymentMethod,
      changeReason: selectedDiffers.value ? payForm.changeReason : null,
      patientConfirmedChange: selectedDiffers.value ? payForm.patientConfirmedChange : null
    })
    detail.value = res.list[0]
    payVisible.value = false
    ElMessage.success(t('staff.settlement.paySuccess'))
    await load()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    paying.value = false
  }
}

onMounted(async () => {
  const regId = route.query.registrationId
  if (regId) {
    filters.registrationId = Number(regId)
    filters.status = ''
  }
  await load()
  if (route.query.autoOpen && list.value.length) {
    const target = list.value.find((s) => s.status === 'WAIT_PAY') || list.value[0]
    if (target) await openDetail(target)
  }
})
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.settlement.title') }}</h1>
    <p class="page-subtitle">{{ t('staff.settlement.listTitle') }}</p>
    <div class="toolbar">
      <el-select v-model="filters.status" :placeholder="t('common.status')" clearable style="width: 160px">
        <el-option :label="t('enum.settlementStatus.WAIT_PAY')" value="WAIT_PAY" />
        <el-option :label="t('enum.settlementStatus.PAID')" value="PAID" />
        <el-option :label="t('enum.settlementStatus.REFUNDED')" value="REFUNDED" />
        <el-option :label="t('enum.settlementStatus.CANCELLED')" value="CANCELLED" />
      </el-select>
      <el-select v-model="filters.sourceType" :placeholder="t('portal.settlement.source')" clearable style="width: 160px">
        <el-option :label="t('enum.sourceType.REGISTRATION_FEE')" value="REGISTRATION_FEE" />
        <el-option :label="t('enum.sourceType.TECH_ORDER')" value="TECH_ORDER" />
        <el-option :label="t('enum.sourceType.PRESCRIPTION')" value="PRESCRIPTION" />
      </el-select>
      <el-input v-model="filters.keyword" :placeholder="t('staff.settlement.searchPlaceholder')" clearable style="width: 260px" @keyup.enter="load" />
      <el-button type="primary" @click="load">{{ t('common.query') }}</el-button>
      <el-button @click="reset">{{ t('common.reset') }}</el-button>
    </div>

    <el-table :data="list" v-loading="loading" stripe>
      <el-table-column :label="t('portal.settlement.settlementNo')" min-width="170">
        <template #default="{ row }">{{ row.settlementNo }}</template>
      </el-table-column>
      <el-table-column :label="t('common.patient')" min-width="100" prop="patientName" />
      <el-table-column :label="t('portal.settlement.source')" min-width="160">
        <template #default="{ row }">{{ t(`enum.sourceType.${row.sourceType}`) }} · {{ row.sourceNo }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.receivable')" width="110">
        <template #default="{ row }"><span class="amount">¥{{ Number(row.receivableAmount).toFixed(2) }}</span></template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="110">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="plain">{{ t(`enum.settlementStatus.${row.status}`) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('staff.settlement.selectedMethod')" min-width="130">
        <template #default="{ row }">{{ methodLabel(row.selectedPaymentMethod) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.actualMethod')" min-width="130">
        <template #default="{ row }">{{ methodLabel(row.paymentMethod) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.settlement.receiptNo')" min-width="170">
        <template #default="{ row }">{{ row.receiptNo || '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="180">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">{{ t('common.viewDetail') }}</el-button>
          <el-button v-if="row.status === 'WAIT_PAY'" type="primary" size="small" @click="openDetail(row)">
            {{ t('staff.settlement.pay') }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="detailVisible" :title="t('common.detail')" width="780px">
    <template v-if="detail">
      <el-descriptions :column="2" border>
        <el-descriptions-item :label="t('portal.settlement.settlementNo')">{{ detail.settlementNo }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.status')">{{ t(`enum.settlementStatus.${detail.status}`) }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.patient')">{{ detail.patientName }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.source')">{{ t(`enum.sourceType.${detail.sourceType}`) }} · {{ detail.sourceNo }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.sourceStatus')">{{ detail.sourceStatus }}</el-descriptions-item>
        <el-descriptions-item :label="t('staff.settlement.selectedMethod')">{{ methodLabel(detail.selectedPaymentMethod) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.actualMethod')">{{ methodLabel(detail.paymentMethod) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.receivable')"><span class="amount">¥{{ Number(detail.receivableAmount).toFixed(2) }}</span></el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.paid')">¥{{ Number(detail.paidAmount).toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.receiptNo')">{{ detail.receiptNo || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.paidAt')">{{ detail.paidAt || '-' }}</el-descriptions-item>
        <el-descriptions-item :label="t('portal.settlement.refunded')">¥{{ Number(detail.refundedAmount).toFixed(2) }}</el-descriptions-item>
      </el-descriptions>

      <h3 class="section-title">{{ t('staff.settlement.items') }}</h3>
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
      <div class="total-row">
        {{ t('staff.settlement.amountSummary') }}：<span class="amount">¥{{ Number(detail.receivableAmount).toFixed(2) }}</span>
      </div>

      <template v-if="detail.receipts && detail.receipts.length">
        <h3 class="section-title">{{ t('staff.receipt.records') }}</h3>
        <el-table :data="detail.receipts" size="small" border>
          <el-table-column :label="t('portal.settlement.receiptNo')" prop="receiptNo" />
          <el-table-column :label="t('portal.settlement.category')">
            <template #default="{ row }">{{ t(`portal.settlement.receiptType.${row.receiptType}`) }}</template>
          </el-table-column>
          <el-table-column :label="t('common.status')">
            <template #default="{ row }">{{ t(`portal.settlement.sendStatus.${row.sendStatus}`) }}</template>
          </el-table-column>
        </el-table>
      </template>

      <div v-if="detail.refundBlockedReason && detail.status === 'PAID'" class="rule-box">
        {{ t('staff.refund.blocked') }}：{{ detail.refundBlockedReason }}
      </div>
      <div v-if="detail.status === 'CANCELLED'" class="rule-box">
        {{ t('enum.settlementStatus.CANCELLED') }}<template v-if="detail.cancelReason">：{{ detail.cancelReason }}</template>
        <template v-if="detail.cancelledAt">（{{ detail.cancelledAt }}）</template>
      </div>
    </template>
    <template #footer>
      <el-button @click="detailVisible = false">{{ t('common.close') }}</el-button>
      <el-button v-if="detail?.canPay" type="primary" @click="openPay">{{ t('staff.settlement.pay') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="payVisible" :title="t('staff.settlement.payTitle')" width="580px">
    <template v-if="detail">
      <div class="rule-box">
        <div>{{ detail.settlementNo }} · {{ detail.patientName }} · {{ t(`enum.sourceType.${detail.sourceType}`) }} · {{ detail.sourceNo }}</div>
        <div>{{ t('staff.settlement.amountSummary') }}：<span class="amount">¥{{ Number(detail.receivableAmount).toFixed(2) }}</span></div>
        <div>{{ t('staff.settlement.selectedMethod') }}：{{ methodLabel(detail.selectedPaymentMethod) }}</div>
      </div>
      <el-alert v-if="!detail.selectedPaymentMethod" type="warning" :closable="false" :title="t('staff.settlement.selectedRequired')" style="margin-bottom: 12px" />
      <el-form label-position="top">
        <el-form-item :label="t('staff.settlement.payMethod')">
          <el-radio-group v-model="payForm.paymentMethod">
            <el-radio-button value="SIMULATED_CASH">{{ t('enum.paymentMethod.SIMULATED_CASH') }}</el-radio-button>
            <el-radio-button value="SIMULATED_ONLINE">{{ t('enum.paymentMethod.SIMULATED_ONLINE') }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <template v-if="selectedDiffers">
          <el-alert type="warning" :closable="false" :title="t('staff.settlement.changeHint')" style="margin-bottom: 12px" />
          <el-form-item :label="t('staff.settlement.changeReason')">
            <el-input v-model="payForm.changeReason" type="textarea" :rows="2" />
          </el-form-item>
          <el-checkbox v-model="payForm.patientConfirmedChange" style="margin-bottom: 10px">{{ t('staff.settlement.confirmedChange') }}</el-checkbox>
        </template>
      </el-form>
      <p class="hint">{{ t('staff.settlement.paperReceipt') }}</p>
    </template>
    <template #footer>
      <el-button @click="payVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" :loading="paying" @click="confirmPay">{{ t('common.confirm') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.section-title { margin: 18px 0 8px; font-size: var(--font-size-body); }
.total-row { text-align: right; margin-top: 10px; }
</style>
