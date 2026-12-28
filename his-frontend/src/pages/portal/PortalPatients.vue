<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { createMyPatient, listMyPatients, updateMyPatient } from '../../api/patient'

const { t } = useI18n()
const list = ref<any[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)

const form = reactive({
  name: '',
  documentType: 'ID_CARD',
  documentNo: '',
  phone: '',
  gender: '',
  birthDate: ''
})

async function load() {
  loading.value = true
  try {
    const res: any = await listMyPatients()
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { name: '', documentType: 'ID_CARD', documentNo: '', phone: '', gender: '', birthDate: '' })
  dialogVisible.value = true
}

function openEdit(row: any) {
  editingId.value = row.id
  Object.assign(form, {
    name: row.name,
    documentType: row.documentType,
    documentNo: '',
    phone: '',
    gender: row.gender || '',
    birthDate: row.birthDate || ''
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.name || !form.documentType || !form.documentNo) {
    ElMessage.warning(t('patient.requiredFields'))
    return
  }
  saving.value = true
  try {
    const payload = {
      name: form.name,
      documentType: form.documentType,
      documentNo: form.documentNo,
      phone: form.phone || null,
      gender: form.gender || null,
      birthDate: form.birthDate || null
    }
    if (editingId.value) {
      await updateMyPatient(editingId.value, payload)
    } else {
      await createMyPatient(payload)
    }
    ElMessage.success(t('portal.patients.saved'))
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
    <div class="title-row">
      <h1 class="page-title">{{ t('portal.patients.title') }}</h1>
      <el-button type="primary" @click="openCreate">{{ t('portal.patients.add') }}</el-button>
    </div>
    <p class="hint">{{ t('portal.patients.maskHint') }}</p>
    <div v-if="!loading && list.length === 0" class="hint">{{ t('portal.patients.empty') }}</div>
    <el-table :data="list" v-loading="loading" stripe style="width: 100%">
      <el-table-column :label="t('common.name')" prop="name" min-width="100" />
      <el-table-column :label="t('portal.patients.documentType')" width="120">
        <template #default="{ row }">{{ t(`portal.patients.documentType.${row.documentType}`) }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.patients.documentNo')" min-width="180">
        <template #default="{ row }">{{ row.documentNoMasked }}</template>
      </el-table-column>
      <el-table-column :label="t('common.phone')" min-width="140">
        <template #default="{ row }">{{ row.phoneMasked || '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.patients.gender')" width="90">
        <template #default="{ row }">{{ row.gender ? t(`portal.patients.gender.${row.gender}`) : '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('portal.patients.birthDate')" width="120">
        <template #default="{ row }">{{ row.birthDate || '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="110">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">{{ t('common.edit') }}</el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="dialogVisible" :title="editingId ? t('portal.patients.edit') : t('portal.patients.add')" width="520px">
    <el-form label-position="top">
      <el-form-item :label="t('common.name')">
        <el-input v-model="form.name" />
      </el-form-item>
      <el-form-item :label="t('portal.patients.documentType')">
        <el-select v-model="form.documentType" style="width: 100%">
          <el-option :label="t('portal.patients.documentType.ID_CARD')" value="ID_CARD" />
          <el-option :label="t('portal.patients.documentType.PASSPORT')" value="PASSPORT" />
          <el-option :label="t('portal.patients.documentType.OTHER')" value="OTHER" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('portal.patients.documentNo')">
        <el-input v-model="form.documentNo" />
      </el-form-item>
      <p v-if="editingId" class="hint">{{ t('portal.patients.maskHint') }}</p>
      <el-form-item :label="t('common.phone')">
        <el-input v-model="form.phone" />
      </el-form-item>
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
.title-row { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
</style>
