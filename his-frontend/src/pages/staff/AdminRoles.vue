<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { listDepartments, listRoles, updateRoleMenus } from '../../api/admin'

const { t } = useI18n()

const MENU_CODES = [
  'admin.staff', 'admin.roles', 'admin.logs', 'admin.dashboard', 'admin.schedules', 'admin.tech-items',
  'cashier.schedules', 'cashier.patients', 'cashier.registration', 'cashier.settlements', 'cashier.refunds', 'cashier.receipts', 'cashier.replacements',
  'doctor.workbench', 'doctor.summaries', 'tech.workbench', 'pharmacy.workbench', 'pharmacist.review', 'reports.center'
]

const roles = ref<any[]>([])
const departments = ref<any[]>([])
const selected = ref<Record<number, string[]>>({})
const savingId = ref<number | null>(null)

async function load() {
  try {
    const [r, d]: any = await Promise.all([listRoles(), listDepartments()])
    roles.value = r.list || []
    departments.value = d.list || []
    const map: Record<number, string[]> = {}
    roles.value.forEach((role) => { map[role.id] = [...(role.menuCodes || [])] })
    selected.value = map
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  }
}

async function save(role: any) {
  savingId.value = role.id
  try {
    await updateRoleMenus(role.id, { menuCodes: selected.value[role.id] || [] })
    ElMessage.success(t('staff.admin.roles.saved'))
    await load()
  } catch (e: any) {
    ElMessage.error(e.message || t('common.failed'))
  } finally {
    savingId.value = null
  }
}

onMounted(load)
</script>

<template>
  <section class="page-card">
    <h1 class="page-title">{{ t('staff.admin.roles.title') }}</h1>
    <p class="page-subtitle">{{ t('staff.admin.roles.subtitle') }}</p>
    <el-alert type="info" :closable="false" show-icon :title="t('staff.admin.roles.menuScopeNotice')" style="margin-bottom: 12px" data-testid="role-menu-scope-notice" />

    <el-card v-for="role in roles" :key="role.id" class="role-card" shadow="never">
      <template #header>
        <div class="role-header">
          <span><strong>{{ role.nameZh }}</strong> / {{ role.nameEn }}（{{ role.roleCode }}）</span>
          <el-button type="primary" size="small" :loading="savingId === role.id" @click="save(role)">
            {{ t('staff.admin.roles.saveMenus') }}
          </el-button>
        </div>
      </template>
      <el-checkbox-group v-model="selected[role.id]">
        <el-checkbox v-for="code in MENU_CODES" :key="code" :value="code">{{ t(`staff.menu.${code}`) }}</el-checkbox>
      </el-checkbox-group>
    </el-card>

    <h2 class="section-title">{{ t('staff.admin.roles.departments') }}</h2>
    <el-table :data="departments" size="small" border>
      <el-table-column :label="t('staff.admin.roles.deptCode')" prop="deptCode" width="140" />
      <el-table-column :label="t('staff.admin.roles.deptType')" prop="deptType" width="140" />
      <el-table-column :label="t('staff.admin.staff.nameZh')" prop="nameZh" />
      <el-table-column :label="t('staff.admin.staff.nameEn')" prop="nameEn" />
    </el-table>
  </section>
</template>

<style scoped>
.role-card { margin-bottom: 14px; }
.role-header { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
.section-title { margin: 20px 0 10px; font-size: var(--font-size-body); }
</style>
