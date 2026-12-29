<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import {
  createStaffAccount,
  listDepartments,
  listRoles,
  listStaffAccounts,
  resetStaffPassword,
  updateStaffAccount
} from '../../api/admin'
import { fuzzyFilter } from '../../utils/fuzzySearch'

const { t } = useI18n()
const list = ref<any[]>([])
const roles = ref<any[]>([])
const departments = ref<any[]>([])
const loading = ref(false)
const filters = reactive({ keyword: '', roleCode: '' })
const filteredList = computed(() => fuzzyFilter(list.value, filters.keyword, (row) => row))

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({
  loginName: '', staffNo: '', nameZh: '', nameEn: '', roleId: undefined as number | undefined,
  departmentId: undefined as number | undefined, password: '', enabled: true
})

const pwdVisible = ref(false)
const pwdTarget = ref<any>(null)
const newPassword = ref('')
const resetting = ref(false)

const isRootRole = computed(() => {
  const role = roles.value.find((r) => r.id === form.roleId)
  return role?.roleCode === 'ROOT'
})

async function load() {
  loading.value = true
  try {
    const params: any = {}
    if (filters.roleCode) params.roleCode = filters.roleCode
    const res: any = await listStaffAccounts(params)
    list.value = res.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    loading.value = false
  }
}

async function loadMeta() {
  try {
    const [r, d]: any = await Promise.all([listRoles(), listDepartments()])
    roles.value = r.list || []
    departments.value = d.list || []
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
}

function resetFilters() {
  filters.keyword = ''
  filters.roleCode = ''
  load()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { loginName: '', staffNo: '', nameZh: '', nameEn: '', roleId: 2, departmentId: 8, password: '', enabled: true })
  dialogVisible.value = true
}

function openEdit(row: any) {
  editingId.value = row.id
  Object.assign(form, {
    loginName: row.loginName, staffNo: row.staffNo, nameZh: row.nameZh, nameEn: row.nameEn,
    roleId: row.roleId, departmentId: row.departmentId ?? undefined, password: '', enabled: row.enabled
  })
  dialogVisible.value = true
}

async function save() {
  saving.value = true
  try {
    const payload: any = {
      loginName: form.loginName,
      staffNo: form.staffNo || null,
      nameZh: form.nameZh,
      nameEn: form.nameEn,
      roleId: form.roleId,
      departmentId: isRootRole.value ? null : form.departmentId,
      enabled: form.enabled
    }
    if (editingId.value) {
      await updateStaffAccount(editingId.value, payload)
    } else {
      payload.password = form.password
      await createStaffAccount(payload)
    }
    ElMessage.success(t('staff.admin.staff.saved'))
    dialogVisible.value = false
    await load()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    saving.value = false
  }
}

function openReset(row: any) {
  pwdTarget.value = row
  newPassword.value = ''
  pwdVisible.value = true
}

async function confirmReset() {
  resetting.value = true
  try {
    await resetStaffPassword(pwdTarget.value.id, { newPassword: newPassword.value })
    ElMessage.success(t('staff.admin.staff.resetSuccess'))
    pwdVisible.value = false
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    resetting.value = false
  }
}

onMounted(async () => {
  await loadMeta()
  await load()
})
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.admin.staff.title') }}</h1>
    <p class="page-subtitle">{{ t('staff.admin.staff.subtitle') }}</p>
    <div class="toolbar">
    <el-input v-model="filters.keyword" data-testid="admin-staff-keyword" :placeholder="t('staff.patient.keyword')" clearable style="width: 220px" @keyup.enter="load" />
      <el-select v-model="filters.roleCode" :placeholder="t('staff.admin.staff.role')" clearable style="width: 180px">
        <el-option v-for="r in roles" :key="r.roleCode" :label="t(`staff.admin.staff.role.${r.roleCode}`)" :value="r.roleCode" />
      </el-select>
      <el-button type="primary" @click="load">{{ t('common.query') }}</el-button>
      <el-button @click="resetFilters">{{ t('common.reset') }}</el-button>
      <el-button type="success" @click="openCreate">{{ t('staff.admin.staff.create') }}</el-button>
    </div>

    <p class="search-hint">{{ t('search.fuzzyHint') }}<template v-if="filters.keyword.trim()"> · {{ t('search.matched', { count: filteredList.length }) }}</template></p>
    <el-table :data="filteredList" v-loading="loading" stripe>
      <el-table-column :label="t('staff.admin.staff.staffNo')" prop="staffNo" width="150" />
      <el-table-column :label="t('staff.admin.staff.loginName')" prop="loginName" min-width="110" />
      <el-table-column :label="t('staff.admin.staff.nameZh')" prop="nameZh" min-width="100" />
      <el-table-column :label="t('staff.admin.staff.nameEn')" prop="nameEn" min-width="120" />
      <el-table-column :label="t('staff.admin.staff.role')" min-width="130">
        <template #default="{ row }">{{ t(`staff.admin.staff.role.${row.roleCode}`) }}</template>
      </el-table-column>
      <el-table-column :label="t('staff.admin.staff.department')" min-width="130">
        <template #default="{ row }">{{ row.departmentNameZh || '-' }}</template>
      </el-table-column>
      <el-table-column :label="t('staff.admin.staff.enabled')" width="100">
        <template #default="{ row }">
          <el-tag :type="row.enabled ? 'success' : 'danger'" effect="plain">{{ row.enabled ? t('common.yes') : t('common.no') }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.actions')" width="190">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">{{ t('common.edit') }}</el-button>
          <el-button link type="warning" @click="openReset(row)">{{ t('staff.admin.staff.resetPassword') }}</el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="dialogVisible" :title="editingId ? t('staff.admin.staff.edit') : t('staff.admin.staff.create')" width="560px">
    <el-form label-position="top">
      <el-form-item :label="t('staff.admin.staff.loginName')"><el-input v-model="form.loginName" /></el-form-item>
      <el-form-item v-if="!editingId" :label="t('staff.admin.staff.staffNo')"><el-input v-model="form.staffNo" /></el-form-item>
      <el-form-item :label="t('staff.admin.staff.nameZh')"><el-input v-model="form.nameZh" /></el-form-item>
      <el-form-item :label="t('staff.admin.staff.nameEn')"><el-input v-model="form.nameEn" /></el-form-item>
      <el-form-item :label="t('staff.admin.staff.role')">
        <el-select v-model="form.roleId" style="width: 100%">
          <el-option v-for="r in roles" :key="r.id" :label="t(`staff.admin.staff.role.${r.roleCode}`)" :value="r.id" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('staff.admin.staff.department')">
        <el-select v-model="form.departmentId" :disabled="isRootRole" clearable style="width: 100%" :placeholder="isRootRole ? t('staff.admin.staff.noDepartment') : ''">
          <el-option v-for="d in departments" :key="d.id" :label="`${d.nameZh} / ${d.nameEn}`" :value="d.id" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="!editingId" :label="t('staff.admin.staff.password')">
        <el-input v-model="form.password" type="password" show-password />
      </el-form-item>
      <el-form-item :label="t('staff.admin.staff.enabled')">
        <el-switch v-model="form.enabled" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" :loading="saving" @click="save">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="pwdVisible" :title="t('staff.admin.staff.resetPassword')" width="440px">
    <p class="hint">{{ pwdTarget?.loginName }} · {{ pwdTarget?.nameZh }}</p>
    <el-form label-position="top">
      <el-form-item :label="t('staff.admin.staff.newPassword')">
        <el-input v-model="newPassword" type="password" show-password />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="pwdVisible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" :loading="resetting" @click="confirmReset">{{ t('common.confirm') }}</el-button>
    </template>
  </el-dialog>
</template>
