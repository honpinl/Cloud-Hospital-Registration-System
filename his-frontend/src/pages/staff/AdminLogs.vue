<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { listBusinessLogs } from '../../api/admin'

const { t } = useI18n()
const list = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const filters = reactive({
  businessType: '', keyword: '', registrationId: undefined as number | undefined,
  page: 1, size: 20
})

const TYPES = ['REGISTRATION', 'SETTLEMENT', 'TECH_ORDER', 'PRESCRIPTION', 'RETURN_ORDER', 'STAFF_ACCOUNT', 'PATIENT_ACCOUNT', 'PATIENT']

async function load() {
  loading.value = true
  try {
    const params: any = { page: filters.page, size: filters.size }
    if (filters.businessType) params.businessType = filters.businessType
    if (filters.keyword) params.keyword = filters.keyword
    if (filters.registrationId) params.registrationId = filters.registrationId
    const res: any = await listBusinessLogs(params)
    list.value = res.list || []
    total.value = res.totalCount || 0
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

function search() {
  filters.page = 1
  load()
}

function reset() {
  filters.businessType = ''
  filters.keyword = ''
  filters.registrationId = undefined
  filters.page = 1
  load()
}

onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.admin.logs.title') }}</h1>
    <p class="page-subtitle">{{ t('staff.admin.logs.subtitle') }}</p>
    <div class="toolbar">
      <el-select v-model="filters.businessType" :placeholder="t('staff.admin.logs.businessType')" clearable style="width: 170px">
        <el-option v-for="tp in TYPES" :key="tp" :label="tp" :value="tp" />
      </el-select>
      <el-input v-model="filters.keyword" :placeholder="t('staff.admin.logs.keyword')" clearable style="width: 200px" @keyup.enter="search" />
      <el-input-number v-model="filters.registrationId" :placeholder="t('staff.admin.logs.registrationId')" :controls="false" style="width: 150px" />
      <el-button type="primary" @click="search">{{ t('common.query') }}</el-button>
      <el-button @click="reset">{{ t('common.reset') }}</el-button>
    </div>

    <el-table :data="list" v-loading="loading" stripe>
      <el-table-column :label="t('staff.admin.logs.occurredAt')" prop="occurredAt" width="170" />
      <el-table-column :label="t('staff.admin.logs.businessType')" prop="businessType" width="140" />
      <el-table-column label="ID" prop="businessId" width="80" />
      <el-table-column :label="t('staff.admin.logs.action')" prop="action" width="170" />
      <el-table-column :label="t('staff.admin.logs.fromStatus')" prop="fromStatus" width="130" />
      <el-table-column :label="t('staff.admin.logs.toStatus')" prop="toStatus" width="140" />
      <el-table-column :label="t('staff.admin.logs.operator')" min-width="130">
        <template #default="{ row }">{{ row.operatorName || '-' }}（{{ row.operatorType }}）</template>
      </el-table-column>
      <el-table-column :label="t('common.amount')" width="100">
        <template #default="{ row }">{{ row.amount != null ? `¥${Number(row.amount).toFixed(2)}` : '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('staff.admin.logs.registrationId')" prop="registrationId" width="110" />
      <el-table-column :label="t('staff.admin.logs.keyword')" min-width="200">
        <template #default="{ row }">{{ row.reason || row.remark || '-' }}</template>
      </el-table-column>
    </el-table>

    <div class="pagination-row">
      <el-pagination
        v-model:current-page="filters.page"
        v-model:page-size="filters.size"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="load"
      />
    </div>
  </section>
</template>

<style scoped>
.pagination-row { display: flex; justify-content: flex-end; margin-top: 14px; }
</style>
