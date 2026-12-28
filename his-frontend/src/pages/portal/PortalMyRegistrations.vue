<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { cancelMyRegistration, listMyRegistrations } from '../../api/registration'

const { t, locale } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)
const statusFilter = ref('')
const showRule = ref(false)

const cancelVisible = ref(false)
const cancelTarget = ref<any>(null)
const cancelReason = ref('')
const cancelling = ref(false)

function statusType(status: string) {
  switch (status) {
    case 'RESERVED': return 'info'
    case 'WAIT_PAY': return 'warning'
    case 'WAIT_CONSULTATION': return 'success'
    case 'IN_CONSULTATION': return 'primary'
    case 'COMPLETED': return 'success'
    case 'CANCELLED': return 'danger'
    default: return 'info'
  }
}

async function load() {
  loading.value = true
  try {
    const params: any = {}
    if (statusFilter.value) params.status = statusFilter.value
    const res: any = await listMyRegistrations(params)
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

function openCancel(row: any) {
  cancelTarget.value = row
  cancelReason.value = ''
  cancelVisible.value = true
}

async function confirmCancel() {
  cancelling.value = true
  try {
    const res: any = await cancelMyRegistration(cancelTarget.value.id, { reason: cancelReason.value })
    ElMessage.success(t('portal.reg.cancelSuccess'))
    cancelVisible.value = false
    await load()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    cancelling.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('portal.reg.title') }}</h1>
    <div class="toolbar">
      <el-select v-model="statusFilter" :placeholder="t('common.all')" clearable style="width: 200px" @change="load">
        <el-option v-for="s in ['RESERVED', 'WAIT_PAY', 'WAIT_CONSULTATION', 'IN_CONSULTATION', 'COMPLETED', 'CANCELLED']" :key="s" :label="t(`enum.registrationStatus.${s}`)" :value="s" />
      </el-select>
      <el-button @click="load">{{ t('common.refresh') }}</el-button>
      <el-button link type="primary" @click="showRule = !showRule">{{ t('portal.reg.showRule') }}</el-button>
    </div>
    <div v-if="showRule" class="rule-box">{{ t('portal.reg.cancelRule') }}</div>

    <div v-if="!loading && list.length === 0" class="hint">{{ t('portal.reg.empty') }}</div>

    <el-table :data="list" v-loading="loading" stripe style="width: 100%">
      <el-table-column :label="t('portal.reg.registrationNo')" min-width="170">
        <template #default="{ row }">{{ row.registrationNo }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.dept')" min-width="130">
        <template #default="{ row }">{{ locale === 'en-US' ? row.departmentNameEn : row.departmentNameZh }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.doctor')" min-width="110">
        <template #default="{ row }">{{ locale === 'en-US' ? row.doctorNameEn : row.doctorNameZh }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.visitTime')" min-width="150">
        <template #default="{ row }">{{ row.workDate }} {{ t(`period.${row.period}`) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.queueNo')" width="90">
        <template #default="{ row }">
          <span :style="row.queueVoided ? 'text-decoration: line-through; color: var(--color-text-secondary)' : ''">{{ row.queueNo }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="170">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="plain">{{ t(`enum.registrationStatus.${row.status}`) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.fee')" width="110">
        <template #default="{ row }">
          <span class="amount">{{ Number(row.registrationFee) > 0 ? `¥${Number(row.registrationFee).toFixed(2)}` : t('portal.home.free') }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.cancel')" min-width="220">
        <template #default="{ row }">
          <div v-if="row.canCancel" class="cancel-cell">
            <span class="hint">{{ t('portal.reg.canCancel', { time: row.cancellableUntil }) }}</span>
            <el-button type="danger" plain size="small" @click="openCancel(row)">{{ t('portal.reg.cancel') }}</el-button>
          </div>
          <div v-else-if="row.status === 'RESERVED' && Number(row.registrationFee) > 0" class="hint">
            {{ t('portal.reg.payAtWindow') }}
          </div>
          <span v-else class="hint">{{ t('portal.reg.cannotCancel') }}</span>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="cancelVisible" :title="t('portal.reg.cancelTitle')" width="520px">
    <div v-if="cancelTarget" class="rule-box">
      <div>{{ cancelTarget.registrationNo }} · {{ cancelTarget.departmentNameZh }} · {{ cancelTarget.doctorNameZh }}</div>
      <div>{{ cancelTarget.workDate }} {{ t(`period.${cancelTarget.period}`) }}</div>
    </div>
    <div class="rule-box">{{ t('portal.reg.cancelRule') }}</div>
    <el-form label-position="top">
      <el-form-item :label="t('portal.reg.cancelReason')">
        <el-input v-model="cancelReason" type="textarea" :rows="2" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="cancelVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="danger" :loading="cancelling" @click="confirmCancel">{{ t('common.confirm') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.cancel-cell { display: flex; flex-direction: column; gap: 6px; align-items: flex-start; }
</style>
