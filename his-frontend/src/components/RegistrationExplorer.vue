<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { fuzzyScore, highlightParts } from '../utils/fuzzySearch'

const props = defineProps<{
  hospitalId: number | null
  hospitalName?: string
  departments: any[]
  schedules: any[]
  loading: boolean
  preferredRealDepartmentId?: number | null
}>()
const emit = defineEmits<{ (event: 'book', schedule: any): void; (event: 'refresh'): void }>()
const { locale } = useI18n()
const isEn = computed(() => locale.value === 'en-US')
const tx = (zh: string, en: string) => (isEn.value ? en : zh)

const WEEKDAYS_ZH = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
const WEEKDAYS_EN = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']
const CATEGORY_ORDER = ['内科', '外科', '妇产科', '儿科', '专科', '中医', '其他']
const CATEGORY_EN: Record<string, string> = {
  内科: 'Internal Medicine',
  外科: 'Surgery',
  妇产科: 'Obstetrics & Gynecology',
  儿科: 'Pediatrics',
  专科: 'Specialty',
  中医: 'Traditional Chinese Medicine',
  其他: 'Other',
}

const activeCategory = ref('ALL')
const selectedDepartmentId = ref<number | null>(null)
const selectedDate = ref('')
const weekOffset = ref(0)
const expandedDoctorId = ref<number | null>(null)
const searchQuery = ref('')
const explorerEl = ref<HTMLElement | null>(null)
const lockedMinHeight = ref(0)

function dateKey(date: Date): string {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}
const now = new Date()
const today = new Date(now.getFullYear(), now.getMonth(), now.getDate())
const todayKey = dateKey(today)
const dates = Array.from({ length: 14 }, (_, index) => {
  const date = new Date(today.getFullYear(), today.getMonth(), today.getDate() + index)
  return { index, date: dateKey(date), weekday: date.getDay(), monthDay: `${String(date.getMonth() + 1).padStart(2, '0')}.${String(date.getDate()).padStart(2, '0')}` }
})
const displayedDates = computed(() => dates.slice(weekOffset.value * 7, weekOffset.value * 7 + 7))

function deptName(dept: any): string {
  return isEn.value ? (dept.nameEn || dept.nameZh) : (dept.nameZh || dept.nameEn)
}
function categoryKey(dept: any): string {
  return dept.categoryZh || '其他'
}
function categoryLabel(dept: any): string {
  const key = categoryKey(dept)
  return isEn.value ? (dept.categoryEn || CATEGORY_EN[key] || key) : key
}
function weekday(item: { weekday: number }): string {
  return isEn.value ? WEEKDAYS_EN[item.weekday] : WEEKDAYS_ZH[item.weekday]
}
function availableCount(dept: any): number {
  return props.schedules
    .filter((item) => Number(item.departmentId) === Number(dept.id) && item.enabled !== false && item.remainingSlots > 0)
    .reduce((sum, item) => sum + Number(item.remainingSlots || 0), 0)
}

const categories = computed(() => {
  const map = new Map<string, { key: string; zh: string; en: string; count: number }>()
  for (const dept of props.departments) {
    const key = categoryKey(dept)
    const item = map.get(key)
    if (item) item.count += 1
    else map.set(key, { key, zh: key, en: dept.categoryEn || CATEGORY_EN[key] || key, count: 1 })
  }
  return [...map.values()].sort((a, b) => {
    const ai = CATEGORY_ORDER.indexOf(a.key)
    const bi = CATEGORY_ORDER.indexOf(b.key)
    return (ai < 0 ? 99 : ai) - (bi < 0 ? 99 : bi)
  })
})
const filteredDepartments = computed(() => {
  if (activeCategory.value === 'ALL') return props.departments
  return props.departments.filter((dept) => categoryKey(dept) === activeCategory.value)
})
const selectedDepartment = computed<any | null>(() =>
  props.departments.find((dept) => Number(dept.id) === Number(selectedDepartmentId.value)) || null
)

interface SearchHit {
  dept: any
  field: string
  score: number
  available: number
}
const searchHits = computed<SearchHit[]>(() => {
  const query = searchQuery.value.trim()
  if (!query) return []
  const hits: SearchHit[] = []
  for (const dept of props.departments) {
    const fields: string[] = [dept.nameZh, dept.nameEn, dept.deptCode, categoryKey(dept), categoryLabel(dept)].filter(Boolean)
    const doctors = new Set<string>()
    for (const row of props.schedules) {
      if (Number(row.departmentId) !== Number(dept.id)) continue
      const name = isEn.value ? (row.doctorNameEn || row.doctorNameZh) : (row.doctorNameZh || row.doctorNameEn)
      if (name) doctors.add(name)
    }
    fields.push(...doctors)
    let best = { score: 0, field: '' }
    for (const text of fields) {
      const score = fuzzyScore(query, text)
      if (score > best.score) best = { score, field: text }
    }
    if (best.score > 0) hits.push({ dept, field: best.field, score: best.score, available: availableCount(dept) })
  }
  return hits.sort((a, b) => b.score - a.score || Number(a.dept.id) - Number(b.dept.id)).slice(0, 10)
})

function daySummary(item: { date: string }): { rows: any[]; remaining: number; total: number; am: any | null; pm: any | null } {
  const rows = selectedDepartmentId.value == null ? [] : props.schedules.filter((s) =>
    Number(s.departmentId) === Number(selectedDepartmentId.value) && s.workDate === item.date && s.enabled !== false)
  return {
    rows,
    remaining: rows.reduce((sum, s) => sum + Number(s.remainingSlots || 0), 0),
    total: rows.reduce((sum, s) => sum + Number(s.totalSlots || 0), 0),
    am: rows.find((s) => s.period === 'AM') || null,
    pm: rows.find((s) => s.period === 'PM') || null,
  }
}
const dateCells = computed(() => displayedDates.value.map((item) => ({ ...item, ...daySummary(item) })))
const selectedDay = computed(() => dates.map((item) => ({ ...item, ...daySummary(item) })).find((item) => item.date === selectedDate.value) || null)

interface DoctorSlotRow {
  doctorId: number
  doctorNameZh: string
  doctorNameEn: string
  am: any | null
  pm: any | null
  remaining: number
  total: number
}
const doctorRows = computed<DoctorSlotRow[]>(() => {
  if (!selectedDay.value) return []
  const groups = new Map<number, DoctorSlotRow>()
  for (const row of selectedDay.value.rows) {
    if (!groups.has(row.doctorId)) {
      groups.set(row.doctorId, { doctorId: row.doctorId, doctorNameZh: row.doctorNameZh, doctorNameEn: row.doctorNameEn, am: null, pm: null, remaining: 0, total: 0 })
    }
    const group = groups.get(row.doctorId)!
    if (row.period === 'AM') group.am = row
    if (row.period === 'PM') group.pm = row
    group.remaining += Number(row.remainingSlots || 0)
    group.total += Number(row.totalSlots || 0)
  }
  return [...groups.values()].sort((a, b) => Number(b.remaining > 0) - Number(a.remaining > 0) || a.doctorId - b.doctorId)
})
const doctorName = (doctor: DoctorSlotRow) => (isEn.value ? (doctor.doctorNameEn || doctor.doctorNameZh) : doctor.doctorNameZh)

function syncDateForContext(): void {
  expandedDoctorId.value = null
  if (!selectedDepartmentId.value) {
    selectedDate.value = ''
    return
  }
  const cells = dateCells.value
  if (cells.some((item) => item.date === selectedDate.value) && daySummary({ date: selectedDate.value }).remaining > 0) return
  selectedDate.value = cells.find((item) => item.remaining > 0)?.date || cells[0]?.date || ''
}
function applyDepartment(dept: any | null): void {
  selectedDepartmentId.value = dept ? Number(dept.id) : null
  selectedDate.value = ''
  weekOffset.value = 0
  expandedDoctorId.value = null
  syncDateForContext()
}
function resetAndInit(): void {
  activeCategory.value = 'ALL'
  searchQuery.value = ''
  weekOffset.value = 0
  const preferredById = props.preferredRealDepartmentId != null
    ? props.departments.find((dept) => Number(dept.realDepartmentId) === Number(props.preferredRealDepartmentId))
    : null
  const defaultDept = preferredById || props.departments.find((dept) => availableCount(dept) > 0) || props.departments[0] || null
  applyDepartment(defaultDept)
}
watch(
  () => [props.loading, props.departments, props.schedules, props.hospitalId, props.preferredRealDepartmentId] as const,
  () => {
    if (props.loading) return
    if (!props.departments.length) {
      selectedDepartmentId.value = null
      selectedDate.value = ''
      return
    }
    if (!selectedDepartment.value) {
      resetAndInit()
      return
    }
    if (!selectedDate.value || daySummary({ date: selectedDate.value }).remaining <= 0) syncDateForContext()
  },
  { immediate: true }
)
watch(() => props.preferredRealDepartmentId, (id) => {
  if (props.loading || id == null) return
  const dept = props.departments.find((item) => Number(item.realDepartmentId) === Number(id))
  if (dept) {
    activeCategory.value = 'ALL'
    searchQuery.value = ''
    applyDepartment(dept)
  }
})

function selectDepartment(dept: any): void {
  void preserveViewport(() => {
    applyDepartment(dept)
  })
}
function setCategory(key: string): void {
  activeCategory.value = key
  searchQuery.value = ''
}
function chooseSearchResult(dept: any): void {
  activeCategory.value = 'ALL'
  searchQuery.value = ''
  void preserveViewport(() => applyDepartment(dept))
}
function chooseDate(item: any): void {
  void preserveViewport(() => {
    selectedDate.value = item.date
    expandedDoctorId.value = null
  })
}
function chooseWeek(offset: number): void {
  void preserveViewport(() => {
    weekOffset.value = offset
    selectedDate.value = ''
    syncDateForContext()
  })
}
function toggleDoctor(doctor: DoctorSlotRow): void {
  if (doctor.remaining <= 0) return
  void preserveViewport(() => { expandedDoctorId.value = expandedDoctorId.value === doctor.doctorId ? null : doctor.doctorId })
}
async function preserveViewport(action: () => void): Promise<void> {
  const anchorY = window.scrollY
  if (explorerEl.value) lockedMinHeight.value = Math.max(lockedMinHeight.value, explorerEl.value.offsetHeight)
  action()
  await nextTick()
  if (explorerEl.value) lockedMinHeight.value = Math.max(lockedMinHeight.value, explorerEl.value.offsetHeight)
  await nextTick()
  window.scrollTo(0, anchorY)
}
</script>

<template>
  <section ref="explorerEl" class="page-card reg-explorer" :style="lockedMinHeight ? { minHeight: `${lockedMinHeight}px` } : undefined" data-testid="registration-explorer">
    <header class="explorer-head">
      <div>
        <span class="explorer-eyebrow">{{ tx('教学模拟预约挂号 · 按龙泉驿区真实医院科室找号', 'Simulated teaching booking · by Longquanyi hospital department') }}</span>
        <h1 class="page-title">{{ tx('先选科室，再看近两周的教学模拟号源', 'Choose a department, then explore simulated slots over the next two weeks') }}</h1>
        <p class="page-subtitle">{{ tx('科室名称来自所选医院官网公开科室；医生、排班、上午/下午总号源和余号均为教学模拟虚构数据，不代表医院真实出诊信息。', 'Department names come from the selected hospital’s official public directory; doctors, schedules, morning/afternoon capacity and availability are fictional teaching data, not the hospital’s real outpatient schedule.') }}</p>
      </div>
      <el-button :loading="loading" data-testid="refresh-registration-slots" @click="emit('refresh')">{{ tx('刷新号源', 'Refresh slots') }}</el-button>
    </header>

    <div class="hospital-context" data-testid="hospital-booking-context">
      <span class="context-badge">{{ tx('当前预约医院', 'Hospital') }}</span>
      <strong data-testid="explorer-hospital-name">{{ hospitalName || tx('未选择医院', 'No hospital selected') }}</strong>
      <span class="context-note">{{ tx('教学模拟号源 · 非医院真实出诊', 'Simulated teaching slots · not the hospital’s real schedule') }}</span>
    </div>

    <template v-if="!loading">
      <div v-if="!departments.length" class="empty-panel" data-testid="explorer-no-departments">
        {{ tx('该医院暂无可预约的教学模拟科室，请切换医院或稍后重试。', 'No bookable simulated departments for this hospital; switch hospital or try again later.') }}
      </div>
      <template v-else>
        <div class="specialty-search">
          <el-input v-model="searchQuery" size="large" clearable :placeholder="tx('搜索科室名称、类别或医生姓名（支持部分字/错字）', 'Search department name, category or doctor name (partials/typos accepted)')" data-testid="specialty-search-input" />
          <div v-if="searchQuery.trim()" class="search-results" data-testid="specialty-search-results">
            <button v-for="hit in searchHits" :key="hit.dept.id" type="button" class="search-result" :data-dept-id="hit.dept.id" @click="chooseSearchResult(hit.dept)">
              <span class="search-result-main">
                <strong><template v-for="(part, index) in highlightParts(deptName(hit.dept), searchQuery)" :key="index"><mark v-if="part.matched" class="search-mark">{{ part.text }}</mark><template v-else>{{ part.text }}</template></template></strong>
                <small>{{ categoryLabel(hit.dept) }} · {{ tx('命中', 'Matched') }}：{{ hit.field }}</small>
              </span>
              <span class="search-status" :class="{ available: hit.available > 0 }">{{ hit.available > 0 ? tx('有号', 'Available') : tx('无号', 'No slots') }}</span>
            </button>
            <div v-if="!searchHits.length" class="search-empty" data-testid="specialty-search-empty">{{ tx('没有找到相近的科室，可以少输入几个字或只输入科室名中的一个字。', 'No similar department found. Try fewer characters or part of the name.') }}</div>
          </div>
        </div>

        <div class="step-label"><b>01</b><span>{{ tx('按类别筛选科室', 'Filter departments by category') }}</span></div>
        <div class="category-strip" role="tablist" :aria-label="tx('科室类别', 'Department categories')" data-testid="department-category-chips">
          <button type="button" class="category-chip" :class="{ active: activeCategory === 'ALL' }" role="tab" :aria-selected="activeCategory === 'ALL'" data-testid="dept-category-ALL" @click="setCategory('ALL')">
            <strong>{{ tx('全部', 'All') }}</strong><small>{{ departments.length }}</small>
          </button>
          <button v-for="c in categories" :key="c.key" type="button" class="category-chip" :class="{ active: activeCategory === c.key }" role="tab" :aria-selected="activeCategory === c.key" :data-testid="`dept-category-${c.key}`" @click="setCategory(c.key)">
            <strong>{{ isEn ? c.en : c.zh }}</strong><small>{{ c.count }}</small>
          </button>
        </div>
        <p class="source-hint">{{ tx('科室与院内位置来自医院官网公开信息（详见「真实医院参考」）；医生、排班和号源为教学模拟。', 'Department names and in-hospital locations come from official public hospital information (see “Real hospital reference”); doctors, schedules and slots are simulated teaching data.') }}</p>

        <div class="directory-head">
          <div class="step-label"><b>02</b><span>{{ tx('选择具体科室', 'Choose a clinic') }}</span></div>
          <span class="dept-count" data-testid="explorer-dept-count">{{ tx(`当前共 ${filteredDepartments.length} 个科室`, `${filteredDepartments.length} departments`) }}</span>
        </div>
        <div v-if="filteredDepartments.length" class="department-grid directory-options" data-testid="registration-departments">
          <button v-for="dept in filteredDepartments" :key="dept.id" type="button" class="department-card" :class="{ active: selectedDepartmentId === Number(dept.id), 'no-slots': availableCount(dept) <= 0 }" :aria-pressed="selectedDepartmentId === Number(dept.id)" :data-dept-id="dept.id" :data-real-dept-id="dept.realDepartmentId" data-kind="clinic" @click="selectDepartment(dept)">
            <span class="dept-icon" aria-hidden="true">＋</span>
            <span class="dept-copy">
              <strong>{{ deptName(dept) }}</strong>
              <small>{{ categoryLabel(dept) }} · {{ dept.deptCode }}</small>
            </span>
            <span class="dept-availability" :class="{ available: availableCount(dept) > 0 }">{{ availableCount(dept) > 0 ? tx('有号', 'Slots available') : tx('无号', 'No slots') }}</span>
          </button>
        </div>
        <div v-else class="empty-panel" data-testid="dept-filter-empty">{{ tx('该类别下暂无科室。', 'No departments in this category.') }}</div>

        <div v-if="selectedDepartment && selectedDay" class="schedule-stage" data-testid="schedule-stage">
          <div class="context-line">
            <span>{{ tx('当前选择', 'Selected') }}：<b>{{ deptName(selectedDepartment) }}</b>（{{ categoryLabel(selectedDepartment) }}）</span>
            <span class="summary-dot">{{ tx('具体余号见下方日期栏', 'See date cards below for actual availability') }}</span>
          </div>
          <div class="date-heading">
            <div class="step-label"><b>03</b><span>{{ tx('选择就诊日期', 'Choose a visit date') }}</span></div>
            <div class="week-tabs" role="tablist">
              <button type="button" :class="{ active: weekOffset === 0 }" role="tab" :aria-selected="weekOffset === 0" @click="chooseWeek(0)">{{ tx('近1周', 'Week 1') }}</button>
              <button type="button" :class="{ active: weekOffset === 1 }" role="tab" :aria-selected="weekOffset === 1" @click="chooseWeek(1)">{{ tx('第2周', 'Week 2') }}</button>
            </div>
          </div>
          <div class="date-grid" role="tablist" :aria-label="tx('未来日期号源', 'Upcoming date availability')" data-testid="registration-date-strip">
            <button v-for="item in dateCells" :key="item.date" type="button" class="date-card" :class="{ active: selectedDate === item.date, soldout: item.remaining <= 0, today: item.date === todayKey }" role="tab" :aria-selected="selectedDate === item.date" :data-date="item.date" @click="chooseDate(item)">
              <span class="weekday">{{ weekday(item) }}<em v-if="item.date === todayKey">{{ tx('今天', 'Today') }}</em></span>
              <strong class="date-number">{{ item.monthDay }}</strong>
              <span class="day-status">{{ item.remaining > 0 ? tx('有号', 'Available') : tx('无号', 'No slots') }}</span>
              <span class="period-notes">
                <em :class="{ on: item.am && item.am.remainingSlots > 0 }">{{ tx('上午', 'AM') }} {{ item.am && item.am.remainingSlots > 0 ? `余${item.am.remainingSlots}` : tx('无号', '—') }}</em>
                <em :class="{ on: item.pm && item.pm.remainingSlots > 0 }">{{ tx('下午', 'PM') }} {{ item.pm && item.pm.remainingSlots > 0 ? `余${item.pm.remainingSlots}` : tx('无号', '—') }}</em>
              </span>
            </button>
          </div>

          <div class="step-label doctor-step"><b>04</b><span>{{ tx('选择医生，查看上午/下午号源', 'Choose a doctor to see morning/afternoon slots') }}</span></div>
          <p class="selected-date-hint">{{ selectedDate }} {{ weekday(selectedDay) }} · {{ deptName(selectedDepartment) }} · {{ tx('合计总号源', 'Total slots') }} {{ selectedDay.total }} · {{ tx('剩余', 'Remaining') }} {{ selectedDay.remaining }}</p>
          <div v-if="!loading && doctorRows.length === 0" class="empty-panel" data-testid="registration-no-doctors">
            {{ tx('该日期暂无开放排班，请选择其他日期或切换科室。', 'No open schedules on this date. Choose another date or department.') }}
          </div>
          <div v-else class="doctor-list" data-testid="registration-doctors">
            <article v-for="doctor in doctorRows" :key="doctor.doctorId" class="doctor-card" :class="{ expanded: expandedDoctorId === doctor.doctorId, disabled: doctor.remaining <= 0 }">
              <button type="button" class="doctor-card-head" :disabled="doctor.remaining <= 0" :aria-expanded="expandedDoctorId === doctor.doctorId" @click="toggleDoctor(doctor)">
                <span class="doctor-avatar" aria-hidden="true">{{ doctorName(doctor).slice(0, 1) }}</span>
                <span class="doctor-main">
                  <span class="doctor-name"><strong>{{ doctorName(doctor) }}</strong><em>{{ tx('教学模拟医师', 'Simulated teaching physician') }}</em></span>
                  <small>{{ deptName(selectedDepartment) }} · {{ tx('上午', 'AM') }} {{ doctor.am ? `总${doctor.am.totalSlots}/余${doctor.am.remainingSlots}` : tx('未排班', 'No schedule') }} · {{ tx('下午', 'PM') }} {{ doctor.pm ? `总${doctor.pm.totalSlots}/余${doctor.pm.remainingSlots}` : tx('未排班', 'No schedule') }}</small>
                </span>
                <span class="doctor-side">
                  <span class="availability-badge" :class="{ available: doctor.remaining > 0 }">{{ doctor.remaining > 0 ? tx('有号', 'Available') : tx('已满/无排班', 'Full / none') }}</span>
                  <small v-if="doctor.remaining > 0">{{ expandedDoctorId === doctor.doctorId ? tx('收起号源 ▲', 'Hide slots ▲') : tx('查看号源 ▼', 'View slots ▼') }}</small>
                </span>
              </button>
              <div v-if="expandedDoctorId === doctor.doctorId" class="doctor-slots" data-testid="doctor-slot-details">
                <div v-for="period in [{ code: 'AM', zh: '上午', en: 'Morning', row: doctor.am }, { code: 'PM', zh: '下午', en: 'Afternoon', row: doctor.pm }]" :key="period.code" class="slot-row" :class="{ unavailable: !period.row || period.row.remainingSlots <= 0 }">
                  <div class="slot-period"><span class="slot-icon">{{ period.code === 'AM' ? '☀' : '◐' }}</span><span><strong>{{ tx(period.zh, period.en) }}</strong><small>{{ period.row ? (period.row.remainingSlots > 0 ? tx('可预约', 'Available') : tx('已约满', 'Full')) : tx('未排班', 'Not scheduled') }}</small></span></div>
                  <div class="slot-metric"><span>{{ tx('总号源', 'Total') }}</span><b>{{ period.row ? period.row.totalSlots : 0 }}</b></div>
                  <div class="slot-metric remaining"><span>{{ tx('剩余', 'Remaining') }}</span><b>{{ period.row ? period.row.remainingSlots : 0 }}</b></div>
                  <div class="slot-fee"><span>{{ tx('挂号费', 'Fee') }}</span><b>{{ period.row ? (Number(period.row.registrationFee) > 0 ? `¥${Number(period.row.registrationFee).toFixed(2)}` : tx('免费号', 'Free')) : '—' }}</b></div>
                  <el-button v-if="period.row && period.row.remainingSlots > 0" type="primary" :data-testid="`book-${period.row.id}`" @click="$emit('book', period.row)">{{ tx('预约', 'Book') }}</el-button>
                  <span v-else class="slot-disabled">{{ tx('暂不可约', 'Unavailable') }}</span>
                </div>
              </div>
            </article>
          </div>
        </div>
        <div v-else class="schedule-stage schedule-placeholder" data-testid="schedule-placeholder">
          <span class="placeholder-icon" aria-hidden="true">⌕</span>
          <strong>{{ tx('请选择一个具体科室查看教学模拟号源', 'Choose a clinic to view simulated teaching slots') }}</strong>
          <p>{{ tx('选中科室后，这里会显示它的近两周日期、上午/下午总号源和余号；医生与号源均为教学模拟虚构数据。', 'After selecting a clinic, its dates and morning/afternoon capacity for the next two weeks appear here; doctors and slots are fictional teaching data.') }}</p>
        </div>
      </template>
    </template>
    <div v-if="loading" class="explorer-loading">{{ tx('正在读取所选医院的教学模拟号源…', 'Loading simulated teaching slots for the selected hospital…') }}</div>
  </section>
</template>

<style scoped>
.reg-explorer { position: relative; overflow: hidden; }
.explorer-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; flex-wrap: wrap; }
.explorer-eyebrow { display: inline-block; color: var(--color-brand-ink); font-size: .78em; font-weight: 800; letter-spacing: .08em; margin-bottom: 6px; }
.hospital-context { display: flex; align-items: center; flex-wrap: wrap; gap: 8px 12px; margin-top: 14px; padding: 10px 14px; border-radius: 12px; border: 1px solid rgba(13,148,136,.28); background: var(--color-bg-soft); color: var(--color-text); font-size: .86em; }
.context-badge { padding: 2px 9px; border-radius: 999px; background: var(--color-brand); color: #fff; font-size: .78em; font-weight: 800; }
.hospital-context strong { font-size: 1em; }
.context-note { margin-left: auto; padding: 2px 9px; border-radius: 999px; background: rgba(217,119,6,.14); color: #92400e; font-size: .82em; font-weight: 700; }
.step-label { display: flex; align-items: center; gap: 8px; margin: 18px 0 10px; font-weight: 800; color: var(--color-text); }
.step-label b { display: inline-grid; place-items: center; width: 2em; height: 2em; border-radius: 50%; background: var(--color-brand); color: #fff; font-size: .74em; letter-spacing: .03em; }
.category-strip { display: flex; flex-wrap: wrap; gap: 9px; }
.category-chip { display: flex; flex-direction: column; align-items: flex-start; gap: 2px; padding: 10px 16px; min-width: 104px; border-radius: 14px; border: 1px solid var(--color-border); background: var(--color-surface-2); color: var(--color-text); cursor: pointer; transition: .16s ease; }
.category-chip strong { font-size: .93em; }
.category-chip small { color: var(--color-text-2); font-size: .73em; }
.category-chip:hover { border-color: var(--color-brand-2); transform: translateY(-1px); }
.category-chip.active { background: var(--color-brand); border-color: var(--color-brand); color: #fff; box-shadow: 0 8px 18px rgba(12,124,118,.2); }
.category-chip.active small { color: rgba(255,255,255,.84); }
.source-hint { margin: 8px 0 0; color: var(--color-text-2); font-size: .78em; }
.specialty-search { margin-top: 16px; max-width: 860px; position: relative; }
.search-results { margin-top: 8px; border: 1px solid var(--color-border); border-radius: 15px; background: var(--color-surface); overflow: hidden; box-shadow: 0 10px 26px rgba(0,0,0,.12); }
.search-result { display: flex; align-items: center; gap: 12px; width: 100%; padding: 11px 14px; border: 0; border-bottom: 1px solid var(--color-border); background: transparent; color: var(--color-text); text-align: left; cursor: pointer; }
.search-result:hover { background: var(--color-bg-soft); }
.search-result-main { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.search-result-main strong { font-size: .95em; }
.search-result-main small { color: var(--color-text-2); font-size: .76em; line-height: 1.5; overflow-wrap: anywhere; }
.search-mark { padding: 0 .08em; border-radius: 3px; background: var(--color-warning-soft); color: var(--color-text); box-shadow: inset 0 -2px 0 var(--color-warn); }
.search-status { margin-left: auto; flex: 0 0 auto; border-radius: 8px; padding: 4px 10px; font-size: .78em; font-weight: 800; background: var(--color-warning-soft); color: var(--color-warn); }
.search-status.available { background: var(--color-brand); color: #fff; }
.search-empty { padding: 15px; color: var(--color-text-2); font-size: .88em; }
.directory-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.directory-head .step-label { margin: 16px 0 10px; }
.dept-count { color: var(--color-text-2); font-size: .8em; font-weight: 700; }
.department-grid { display: grid; grid-template-columns: repeat(auto-fit,minmax(250px,1fr)); gap: 12px; }
.department-card { display: flex; align-items: center; gap: 11px; text-align: left; padding: 14px; border-radius: 16px; border: 1.5px solid var(--color-border); background: var(--color-surface-2); color: var(--color-text); cursor: pointer; transition: .16s ease; }
.department-card:hover { border-color: var(--color-brand-2); }
.department-card.active { border-color: var(--color-brand); background: var(--color-bg-soft); box-shadow: 0 0 0 2px color-mix(in srgb,var(--color-brand) 22%,transparent); }
.department-card.no-slots .dept-availability { color: var(--color-warn); }
.dept-icon { flex: 0 0 auto; display: grid; place-items: center; width: 38px; height: 38px; border-radius: 12px; background: var(--color-primary-soft); color: var(--color-brand-ink); font-size: 23px; line-height: 1; }
.dept-copy { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.dept-copy strong { font-size: 1em; }
.dept-copy small { color: var(--color-text-2); font-size: .78em; }
.dept-availability { margin-left: auto; flex: 0 0 auto; font-size: .77em; font-weight: 700; color: var(--color-text-2); }
.dept-availability.available { color: var(--color-ok); }
.context-line { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 10px; margin-top: 18px; padding: 10px 14px; border: 1px dashed var(--color-border); border-radius: 12px; background: var(--color-bg-soft); color: var(--color-text); }
.summary-dot { color: var(--color-text-2); font-size: .84em; }
.date-heading { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 10px; }
.week-tabs { display: flex; gap: 6px; }
.week-tabs button { border: 1px solid var(--color-border); border-radius: 9px; background: var(--color-surface); color: var(--color-text-2); padding: 5px 12px; font-family: inherit; font-size: .8em; font-weight: 700; cursor: pointer; }
.week-tabs button.active { background: var(--color-brand); border-color: var(--color-brand); color: #fff; }
.date-grid { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 8px; }
.date-card { display: flex; flex-direction: column; align-items: center; gap: 3px; padding: 10px 6px; border: 1.5px solid var(--color-border); border-radius: 14px; background: var(--color-surface-2); color: var(--color-text); cursor: pointer; transition: .15s ease; }
.date-card:hover { border-color: var(--color-brand-2); }
.date-card.active { border-color: var(--color-brand); background: var(--color-bg-soft); box-shadow: 0 0 0 2px color-mix(in srgb,var(--color-brand) 20%,transparent); }
.date-card.soldout { opacity: .72; }
.weekday { color: var(--color-text-2); font-size: .76em; font-weight: 700; display: inline-flex; align-items: center; gap: 4px; }
.weekday em { font-style: normal; font-size: .86em; padding: 0 5px; border-radius: 999px; background: var(--color-brand); color: #fff; }
.date-number { font-size: 1.05em; }
.day-status { font-size: .76em; font-weight: 800; color: var(--color-ok); }
.date-card.soldout .day-status { color: var(--color-text-2); }
.period-notes { display: flex; flex-direction: column; align-items: center; gap: 1px; font-size: .7em; color: var(--color-text-2); line-height: 1.4; }
.period-notes em { font-style: normal; }
.period-notes em.on { color: var(--color-brand-ink); font-weight: 800; }
.doctor-step { margin-top: 20px; }
.selected-date-hint { margin: 0 0 10px; color: var(--color-text-2); font-size: .84em; }
.doctor-list { display: flex; flex-direction: column; gap: 9px; }
.doctor-card { border: 1px solid var(--color-border); border-radius: 14px; background: var(--color-surface-2); overflow: hidden; }
.doctor-card.expanded { border-color: var(--color-brand); }
.doctor-card.disabled { opacity: .72; }
.doctor-card-head { display: flex; align-items: center; gap: 11px; width: 100%; padding: 12px 14px; border: 0; background: transparent; color: var(--color-text); text-align: left; cursor: pointer; font-family: inherit; }
.doctor-card-head:disabled { cursor: default; }
.doctor-avatar { flex: 0 0 auto; width: 38px; height: 38px; display: grid; place-items: center; border-radius: 50%; background: var(--color-primary-soft); color: var(--color-brand-ink); font-weight: 800; }
.doctor-main { display: flex; flex-direction: column; gap: 3px; min-width: 0; }
.doctor-name { display: flex; align-items: center; gap: 7px; flex-wrap: wrap; }
.doctor-name em { font-style: normal; font-size: .7em; font-weight: 700; padding: 1px 6px; border-radius: 5px; background: var(--color-bg-soft); color: var(--color-text-2); }
.doctor-main small { color: var(--color-text-2); font-size: .78em; line-height: 1.5; }
.doctor-side { margin-left: auto; display: flex; flex-direction: column; align-items: flex-end; gap: 3px; flex: 0 0 auto; }
.doctor-side small { color: var(--color-text-2); font-size: .72em; }
.availability-badge { border-radius: 999px; padding: 2px 9px; background: var(--color-warning-soft); color: var(--color-warn); font-size: .76em; font-weight: 800; }
.availability-badge.available { background: var(--color-primary-soft); color: var(--color-brand-ink); }
.doctor-slots { border-top: 1px dashed var(--color-border); padding: 10px 14px 12px; display: flex; flex-direction: column; gap: 8px; }
.slot-row { display: flex; align-items: center; flex-wrap: wrap; gap: 10px 16px; padding: 9px 11px; border-radius: 11px; background: var(--color-surface); border: 1px solid var(--color-border); }
.slot-row.unavailable { opacity: .7; }
.slot-period { display: flex; align-items: center; gap: 8px; min-width: 120px; }
.slot-period > span:last-child { display: flex; flex-direction: column; }
.slot-period small { color: var(--color-text-2); font-size: .74em; }
.slot-icon { font-size: 1.1em; color: var(--color-brand-ink); }
.slot-metric { display: flex; flex-direction: column; align-items: center; min-width: 46px; font-size: .74em; color: var(--color-text-2); }
.slot-metric b { font-size: 1.25em; color: var(--color-text); }
.slot-metric.remaining b { color: var(--color-brand-ink); }
.slot-fee { display: flex; flex-direction: column; align-items: center; min-width: 64px; font-size: .74em; color: var(--color-text-2); }
.slot-fee b { font-size: .95em; color: var(--color-text); }
.slot-disabled { color: var(--color-text-2); font-size: .78em; font-weight: 700; }
.schedule-placeholder, .empty-panel { display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; gap: 9px; min-height: 14em; margin-top: 18px; padding: 24px; border: 1px dashed var(--color-border); border-radius: 16px; background: var(--color-surface-2); color: var(--color-text); }
.empty-panel { font-size: .9em; color: var(--color-text-2); }
.schedule-placeholder .placeholder-icon { display: grid; place-items: center; width: 48px; height: 48px; border-radius: 50%; background: var(--color-primary-soft); color: var(--color-brand-ink); font-size: 25px; }
.schedule-placeholder strong { font-size: 1.03em; }
.schedule-placeholder p { margin: 0; max-width: 44em; color: var(--color-text-2); font-size: .86em; line-height: 1.7; }
.explorer-loading { padding: 28px 10px; text-align: center; color: var(--color-text-2); font-size: .9em; }
@media (max-width: 760px) {
  .date-grid { grid-template-columns: repeat(4, minmax(0, 1fr)); }
  .context-note { margin-left: 0; }
  .doctor-side { display: none; }
}
</style>
