<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getStaffSchedules } from '../../api/schedule'
import { fuzzyFilter } from '../../utils/fuzzySearch'

const { t } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)
const filters = reactive({ workDate: '', period: '' })
const searchQuery = ref('')
const filteredList = computed(() => fuzzyFilter(list.value, searchQuery.value, (row) => [
  row.departmentNameZh, row.departmentNameEn, row.doctorNameZh, row.doctorNameEn, row.workDate,
  row.period === 'AM' ? '上午 AM' : '下午 PM',
]))

async function load() {
  loading.value = true
  try {
    const params: any = {}
    if (filters.workDate) params.workDate = filters.workDate
    if (filters.period) params.period = filters.period
    const res: any = await getStaffSchedules(params)
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.schedule.title') }}</h1>
    <p class="page-subtitle">{{ t('staff.schedule.subtitle') }}</p>
    <div class="toolbar">
      <el-input v-model="searchQuery" clearable data-testid="cashier-schedule-search" :placeholder="t('search.fuzzyPlaceholder')" style="width: 300px" />
      <el-date-picker v-model="filters.workDate" type="date" value-format="YYYY-MM-DD" :placeholder="t('portal.home.date')" style="width: 170px" />
      <el-select v-model="filters.period" :placeholder="t('portal.home.allPeriods')" clearable style="width: 150px">
        <el-option :label="t('period.AM')" value="AM" />
        <el-option :label="t('period.PM')" value="PM" />
      </el-select>
      <el-button type="primary" @click="load">{{ t('common.query') }}</el-button>
      <el-button @click="searchQuery = ''; filters.workDate = ''; filters.period = ''; load()">{{ t('common.reset') }}</el-button>
    </div>
    <p class="search-hint">{{ t('search.fuzzyHint') }}<template v-if="searchQuery.trim()"> · {{ t('search.matched', { count: filteredList.length }) }}</template></p>
    <el-table :data="filteredList" v-loading="loading" stripe>
      <el-table-column :label="t('portal.home.date')" prop="workDate" width="120" />
      <el-table-column :label="t('portal.home.period')" width="90">
        <template #default="{ row }">{{ t(`period.${row.period}`) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.home.department')" min-width="140">
        <template #default="{ row }">{{ row.departmentNameZh }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.reg.doctor')" min-width="120">
        <template #default="{ row }">{{ row.doctorNameZh }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.home.remaining')" width="110">
        <template #default="{ row }">{{ row.remainingSlots }} / {{ row.totalSlots }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.home.fee')" width="110">
        <template #default="{ row }"><span class="amount">¥{{ Number(row.registrationFee).toFixed(2) }}</span></template>
      </el-table-column>
    </el-table>
  </section>
</template>
