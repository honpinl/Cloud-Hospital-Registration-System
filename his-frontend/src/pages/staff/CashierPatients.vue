<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { createStaffPatient, searchStaffPatients } from '../../api/patient'
import { readIdCardDemo, type IdCardDemoVO } from '../../api/p1'
import { fuzzyFilter } from '../../utils/fuzzySearch'

const { t } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)
const filters = reactive({ keyword: '', documentType: '', documentNo: '' })
const filteredList = computed(() => fuzzyFilter(list.value, filters.keyword, (row) => row))

const dialogVisible = ref(false)
const saving = ref(false)
const idReading = ref(false)
const idDemoNotice = ref('')
const form = reactive({
  name: '', documentType: 'ID_CARD', documentNo: '', phone: '', gender: '', birthDate: ''
})

async function load() {
  loading.value = true
  try {
    const params: any = {}
    if (filters.documentType) params.documentType = filters.documentType
    if (filters.documentNo) params.documentNo = filters.documentNo
    const res: any = await searchStaffPatients(params)
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

function reset() {
  filters.keyword = ''
  filters.documentType = ''
  filters.documentNo = ''
  load()
}

function openCreate() {
  Object.assign(form, { name: '', documentType: 'ID_CARD', documentNo: '', phone: '', gender: '', birthDate: '' })
  idDemoNotice.value = ''
  dialogVisible.value = true
}

async function simulateIdCard() {
  if (idReading.value) return
  idReading.value = true
  try {
    const res: any = await readIdCardDemo()
    const data: IdCardDemoVO | undefined = res.list?.[0]
    if (!data?.success) {
      ElMessage.error(res.msg || t('demo.idCard.failed'))
      return
    }
    form.name = data.name
    form.documentType = data.documentType
    form.documentNo = data.documentNo
    form.phone = data.phone
    form.gender = data.gender
    form.birthDate = data.birthDate
    idDemoNotice.value = res.msg
    ElMessage.success(res.msg)
  } catch (e: any) {
    ElMessage.error(e.message || t('demo.idCard.failed'))
  } finally {
    idReading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    await createStaffPatient({
      name: form.name,
      documentType: form.documentType,
      documentNo: form.documentNo,
      phone: form.phone || null,
      gender: form.gender || null,
      birthDate: form.birthDate || null
    })
    ElMessage.success(t('staff.patient.created'))
    dialogVisible.value = false
    await load()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.patient.title') }}</h1>
    <div class="toolbar">
    <el-input v-model="filters.keyword" data-testid="cashier-patient-keyword" :placeholder="t('staff.patient.keyword')" clearable style="width: 220px" @keyup.enter="load" />
      <el-select v-model="filters.documentType" :placeholder="t('portal.patients.documentType')" clearable style="width: 140px">
        <el-option :label="t('portal.patients.documentType.ID_CARD')" value="ID_CARD" />
        <el-option :label="t('portal.patients.documentType.PASSPORT')" value="PASSPORT" />
        <el-option :label="t('portal.patients.documentType.OTHER')" value="OTHER" />
      </el-select>
      <el-input v-model="filters.documentNo" :placeholder="t('staff.patient.documentNo')" clearable style="width: 200px" @keyup.enter="load" />
      <el-button type="primary" @click="load">{{ t('staff.patient.search') }}</el-button>
      <el-button @click="reset">{{ t('common.reset') }}</el-button>
      <el-button type="success" @click="openCreate">{{ t('staff.patient.create') }}</el-button>
    </div>
    <p class="hint">{{ t('portal.patients.maskHint') }}</p>
    <p class="search-hint">{{ t('search.fuzzyHint') }}<template v-if="filters.keyword.trim()"> · {{ t('search.matched', { count: filteredList.length }) }}</template></p>
    <el-table :data="filteredList" v-loading="loading" stripe>
      <el-table-column :label="t('portal.reg.registrationNo')" width="140">
        <template #default="{ row }">{{ row.patientNo }}</template>
      </el-table-column>
      <el-table-column :label="t('common.name')" prop="name" min-width="100" />
      <el-table-column :label="t('portal.patients.documentType')" width="110">
        <template #default="{ row }">{{ t(`portal.patients.documentType.${row.documentType}`) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.patients.documentNo')" min-width="180">
        <template #default="{ row }">{{ row.documentNoMasked }}</template>
      </el-table-column>
      <el-table-column :label="t('common.phone')" min-width="130">
        <template #default="{ row }">{{ row.phoneMasked || '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.patients.gender')" width="80">
        <template #default="{ row }">{{ row.gender ? t(`portal.patients.gender.${row.gender}`) : '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.patients.birthDate')" width="110">
        <template #default="{ row }">{{ row.birthDate || '-' }}</template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="dialogVisible" :title="t('staff.patient.create')" width="520px">
    <div class="demo-id-reader" data-testid="id-card-demo">
      <el-button type="primary" plain :loading="idReading" @click="simulateIdCard">
        {{ t('demo.idCard.readButton') }}
      </el-button>
      <span class="hint">{{ t('demo.idCard.boundary') }}</span>
      <el-alert v-if="idDemoNotice" type="success" :closable="false" show-icon :title="idDemoNotice" />
    </div>
    <el-form label-position="top">
      <el-form-item :label="t('common.name')"><el-input v-model="form.name" /></el-form-item>
      <el-form-item :label="t('portal.patients.documentType')">
        <el-select v-model="form.documentType" style="width: 100%">
          <el-option :label="t('portal.patients.documentType.ID_CARD')" value="ID_CARD" />
          <el-option :label="t('portal.patients.documentType.PASSPORT')" value="PASSPORT" />
          <el-option :label="t('portal.patients.documentType.OTHER')" value="OTHER" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('portal.patients.documentNo')"><el-input v-model="form.documentNo" /></el-form-item>
      <el-form-item :label="t('common.phone')"><el-input v-model="form.phone" /></el-form-item>
      <el-form-item :label="t('portal.patients.gender')">
        <el-select v-model="form.gender" clearable style="width: 100%">
          <el-option :label="t('portal.patients.gender.MALE')" value="MALE" />
          <el-option :label="t('portal.patients.gender.FEMALE')" value="FEMALE" />
          <el-option :label="t('portal.patients.gender.OTHER')" value="OTHER" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('portal.patients.birthDate')">
        <el-date-picker v-model="form.birthDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" :loading="saving" @click="save">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.demo-id-reader { display: flex; flex-direction: column; align-items: flex-start; gap: 8px; margin-bottom: 14px; }
</style>
