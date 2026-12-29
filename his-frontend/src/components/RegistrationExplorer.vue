<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { fuzzyScore, highlightParts } from '../utils/fuzzySearch'

interface CategoryNode {
  id: number
  parentId: number | null
  categoryCode: string
  nameZh: string
  nameEn: string
  levelNo: number
  sortNo: number
  children: CategoryNode[]
  department: any | null
}

const props = defineProps<{
  departments: any[]
  schedules: any[]
  categories: any[]
  loading: boolean
}>()
const emit = defineEmits<{ (event: 'book', schedule: any): void; (event: 'refresh'): void }>()
const { locale } = useI18n()
const isEn = computed(() => locale.value === 'en-US')
const tx = (zh: string, en: string) => (isEn.value ? en : zh)

const WEEKDAYS_ZH = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
const WEEKDAYS_EN = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']
const LEVEL_NAMES = [
  { zh: '一级分类', en: 'Level 1 category' },
  { zh: '二级专业', en: 'Level 2 specialty' },
  { zh: '三级专科', en: 'Level 3 subspecialty' },
  { zh: '四级专病', en: 'Level 4 focused clinic' },
]

// 分类树来自真实数据库API，前端只按parentId组树并从实际科室/排班汇总，不写死任何医生或号源。
const nodeMap = computed(() => {
  const map = new Map<number, CategoryNode>()
  for (const category of props.categories) {
    map.set(Number(category.id), { ...category, id: Number(category.id), parentId: category.parentId == null ? null : Number(category.parentId), children: [], department: null })
  }
  for (const node of map.values()) {
    if (node.parentId != null) map.get(node.parentId)?.children.push(node)
  }
  for (const node of map.values()) {
    node.department = props.departments.find((dept) => dept.enabled !== false && Number(dept.specialtyId) === node.id) || null
    node.children.sort((a, b) => Number(a.sortNo) - Number(b.sortNo) || a.id - b.id)
  }
  return map
})
const roots = computed(() => [...nodeMap.value.values()].filter((node) => node.parentId == null).sort((a, b) => Number(a.sortNo) - Number(b.sortNo) || a.id - b.id))
const navPath = ref<number[]>([])
const selectedLeafId = ref<number | null>(null)
const weekOffset = ref(0)
const selectedDate = ref('')
const expandedDoctorId = ref<number | null>(null)
const explorerEl = ref<HTMLElement | null>(null)
const lockedMinHeight = ref(0)
const searchQuery = ref('')
let initialized = false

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
const navNodes = computed(() => navPath.value.map((id) => nodeMap.value.get(id)).filter(Boolean) as CategoryNode[])
const currentNode = computed<CategoryNode | null>(() => navNodes.value[navNodes.value.length - 1] || null)
const activeRoot = computed<CategoryNode | null>(() => navNodes.value[0] || null)
const selectedLeaf = computed<CategoryNode | null>(() => selectedLeafId.value == null ? null : nodeMap.value.get(selectedLeafId.value) || null)
const selectedDepartment = computed<any | null>(() => selectedLeaf.value?.department || null)
const selectedDepartmentId = computed<number | null>(() => selectedDepartment.value?.id == null ? null : Number(selectedDepartment.value.id))
const currentOptions = computed<CategoryNode[]>(() => {
  const current = currentNode.value
  if (!current) return []
  if (current.children.length) return current.children
  return current.parentId == null ? [] : nodeMap.value.get(current.parentId)?.children || []
})
const leafNodes = computed(() => [...nodeMap.value.values()].filter((node) => node.department && !node.children.length))
type SearchKind = 'clinic' | 'doctor' | 'path' | 'code'
interface SearchField {
  value: string
  kind: SearchKind
  labelZh: string
  labelEn: string
  direct: boolean
}
interface SearchHit extends SearchField {
  node: CategoryNode
  score: number
  approximate: boolean
}
function searchFields(node: CategoryNode): SearchField[] {
  const fields: SearchField[] = [
    { value: node.nameZh, kind: 'clinic', labelZh: '门诊名称', labelEn: 'Clinic name', direct: true },
    { value: node.nameEn, kind: 'clinic', labelZh: '门诊英文名', labelEn: 'Clinic English name', direct: true },
  ]
  if (node.department?.deptCode) {
    fields.push({ value: node.department.deptCode, kind: 'code', labelZh: '门诊编码', labelEn: 'Clinic code', direct: true })
  }
  // 该专科真实排班中出现过的医生（去重），不是全系统医生模糊罗列。
  const seenDoctors = new Set<string>()
  for (const row of props.schedules.filter((item) => item.departmentId === node.department?.id)) {
    const key = `${row.doctorId}`
    if (seenDoctors.has(key)) continue
    seenDoctors.add(key)
    fields.push({ value: row.doctorNameZh, kind: 'doctor', labelZh: '医生姓名', labelEn: 'Doctor name', direct: true })
    fields.push({ value: row.doctorNameEn, kind: 'doctor', labelZh: '医生英文名', labelEn: 'Doctor English name', direct: true })
  }
  // 所属上级路径只作为辅助命中：完整显示具体是哪个父节点含查询字，不把“中心”的“心”冒充心内科。
  for (const ancestor of pathTo(node).slice(0, -1)) {
    fields.push({ value: ancestor.nameZh, kind: 'path', labelZh: '所属科室路径', labelEn: 'Department path', direct: false })
    fields.push({ value: ancestor.nameEn, kind: 'path', labelZh: '所属科室英文路径', labelEn: 'English department path', direct: false })
  }
  return fields
}
function bestSearchHit(node: CategoryNode, query: string): SearchHit | null {
  let best: SearchHit | null = null
  for (const field of searchFields(node)) {
    const score = fuzzyScore(query, field.value)
    if (score <= 0) continue
    // 同等相关度下优先直接命中的名称/医生，避免路径解释压过真正名称命中。
    const weighted = score + (field.direct ? 25 : 0)
    if (!best || weighted > best.score) best = { ...field, node, score: weighted, approximate: score < 500 }
  }
  return best
}
const directSearchHits = computed<SearchHit[]>(() => {
  if (!searchQuery.value.trim()) return []
  return leafNodes.value.map((node) => bestSearchHit(node, searchQuery.value)).filter((hit): hit is SearchHit => Boolean(hit?.direct))
    .sort((a, b) => b.score - a.score || a.node.id - b.node.id).slice(0, 10)
})
const pathSearchHits = computed<SearchHit[]>(() => {
  if (!searchQuery.value.trim()) return []
  return leafNodes.value.map((node) => bestSearchHit(node, searchQuery.value)).filter((hit): hit is SearchHit => Boolean(hit && !hit.direct))
    .sort((a, b) => b.score - a.score || a.node.id - b.node.id).slice(0, 8)
})
const searchResultCount = computed(() => directSearchHits.value.length + pathSearchHits.value.length)

function nodeName(node: CategoryNode): string { return isEn.value ? node.nameEn : node.nameZh }
function departmentOffice(dept: any): string { return isEn.value ? dept.nameEn : dept.nameZh }
function levelName(node: CategoryNode): string {
  const item = LEVEL_NAMES[Math.max(0, Math.min(3, Number(node.levelNo) - 1))]
  return isEn.value ? item.en : item.zh
}
function availableCount(dept: any): number {
  return props.schedules
    .filter((item) => item.departmentId === dept.id && item.enabled !== false && item.remainingSlots > 0)
    .reduce((sum, item) => sum + Number(item.remainingSlots || 0), 0)
}
function pathTo(node: CategoryNode): CategoryNode[] {
  const path: CategoryNode[] = []
  let cursor: CategoryNode | undefined = node
  const seen = new Set<number>()
  while (cursor && !seen.has(cursor.id)) {
    seen.add(cursor.id)
    path.unshift(cursor)
    cursor = cursor.parentId == null ? undefined : nodeMap.value.get(cursor.parentId)
  }
  return path
}
function daySummary(item: { date: string }): { rows: any[]; remaining: number; total: number; am: any | null; pm: any | null } {
  const rows = selectedDepartmentId.value == null ? [] : props.schedules.filter((s) =>
    s.departmentId === selectedDepartmentId.value && s.workDate === item.date && s.enabled !== false)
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
const doctorName = (doctor: DoctorSlotRow) => (isEn.value ? doctor.doctorNameEn : doctor.doctorNameZh)
const weekday = (item: { weekday: number }) => (isEn.value ? WEEKDAYS_EN[item.weekday] : WEEKDAYS_ZH[item.weekday])

function syncDateForContext(): void {
  expandedDoctorId.value = null
  if (!selectedDepartmentId.value) {
    selectedDate.value = ''
    return
  }
  if (!displayedDates.value.some((item) => item.date === selectedDate.value) || daySummary({ date: selectedDate.value }).remaining <= 0) {
    selectedDate.value = dateCells.value.find((item) => item.remaining > 0)?.date || displayedDates.value[0].date
  }
}
function selectLeaf(node: CategoryNode): void {
  if (!node.department || node.children.length) return
  navPath.value = pathTo(node).map((item) => item.id)
  selectedLeafId.value = node.id
  weekOffset.value = 0
  selectedDate.value = ''
  syncDateForContext()
}
function openGroup(node: CategoryNode): void {
  selectedLeafId.value = null
  selectedDate.value = ''
  weekOffset.value = 0
  expandedDoctorId.value = null
  navPath.value = pathTo(node).map((item) => item.id)
}
function chooseRoot(root: CategoryNode): void {
  void preserveViewport(() => {
    selectedLeafId.value = null
    selectedDate.value = ''
    weekOffset.value = 0
    expandedDoctorId.value = null
    navPath.value = [root.id]
    // 只对一级分类下“直接可挂号”的首页自动进入，深层分支留给用户逐级展开，避免默认藏在某个小分支里。
    const directLeaf = root.children.find((child) => child.department && !child.children.length)
    if (directLeaf) selectLeaf(directLeaf)
  })
}
function chooseOption(node: CategoryNode): void {
  void preserveViewport(() => {
    if (node.children.length) { openGroup(node); return }
    if (node.department) selectLeaf(node)
  })
}
function goCrumb(node: CategoryNode): void {
  void preserveViewport(() => {
    if (node.children.length) openGroup(node)
    else selectLeaf(node)
  })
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
function chooseSearchResult(node: CategoryNode): void {
  void preserveViewport(() => { selectLeaf(node); searchQuery.value = '' })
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
function firstAvailableLeaf(node: CategoryNode): CategoryNode | null {
  if (node.department && !node.children.length && availableCount(node.department) > 0) return node
  for (const child of node.children) {
    const found = firstAvailableLeaf(child)
    if (found) return found
  }
  return null
}
function initDefault(): void {
  if (!roots.value.length) return
  const root = roots.value.find((item) => firstAvailableLeaf(item) != null) || roots.value[0]
  navPath.value = [root.id]
  selectedLeafId.value = null
  // 首选保持经典的“内科→内科门诊”可见；若数据变化则进入第一个真实有号的叶子。
  const directLeaf = root.children.find((child) => child.department && availableCount(child.department) > 0)
  const preferred = directLeaf || firstAvailableLeaf(root) || root.children.find((child) => child.department)
  if (preferred) { selectLeaf(preferred); initialized = true }
}
watch([nodeMap, () => props.schedules], () => {
  if (!initialized) initDefault()
  else if (selectedLeafId.value != null && !nodeMap.value.has(selectedLeafId.value)) initDefault()
  else syncDateForContext()
}, { deep: true })
</script>

<template>
  <section ref="explorerEl" class="page-card reg-explorer" :style="lockedMinHeight ? { minHeight: `${lockedMinHeight}px` } : undefined" data-testid="registration-explorer">
    <header class="explorer-head">
      <div>
        <span class="explorer-eyebrow">{{ tx('门诊挂号 · 按科室找号', 'Outpatient registration · find slots by department') }}</span>
        <h1 class="page-title">{{ tx('先选科室，再看近两周的号源', 'Choose a department, then explore slots over the next two weeks') }}</h1>
        <p class="page-subtitle">{{ tx('按一级分类逐级找到专科门诊（最多4级），日期、医生、上午/下午总号源和余号均实时来自实际排班并与窗口共享。', 'Drill down through up to four teaching-directory levels to a real clinic. Dates, doctors, morning/afternoon capacity and availability come from live shared schedules.') }}</p>
      </div>
      <el-button :loading="loading" data-testid="refresh-registration-slots" @click="emit('refresh')">{{ tx('刷新号源', 'Refresh slots') }}</el-button>
    </header>

    <template v-if="!loading">
    <div class="specialty-search">
      <el-input v-model="searchQuery" size="large" clearable :placeholder="tx('搜门诊名称、所属科室路径或医生姓名（支持部分字/错字）', 'Search clinic names, department paths or doctor names (partials/typos accepted)')" data-testid="specialty-search-input" />
      <div class="search-scope" data-testid="specialty-search-scope">
        <b>{{ tx('搜索范围：', 'Searches:') }}</b>
        <span>{{ tx('门诊名称', 'Clinic name') }}</span><span>{{ tx('所属科室路径', 'Department path') }}</span><span>{{ tx('医生姓名', 'Doctor name') }}</span><span>{{ tx('门诊编码', 'Clinic code') }}</span>
        <em>{{ tx('不搜索症状、疾病或药品', 'Not symptoms, diseases or medicines') }}</em>
      </div>
      <div v-if="searchQuery.trim()" class="search-results" data-testid="specialty-search-results">
        <section v-if="directSearchHits.length" class="search-group" data-testid="specialty-search-direct">
          <h4>{{ tx('直接命中：门诊名称、医生姓名或门诊编码', 'Direct match: clinic name, doctor name or clinic code') }}</h4>
          <button v-for="hit in directSearchHits" :key="hit.node.id" type="button" class="search-result" :data-category-id="hit.node.id" :data-match-kind="hit.kind" :data-match-field="hit.value" @click="chooseSearchResult(hit.node)">
            <span class="search-result-main">
              <strong><template v-for="(part, index) in highlightParts(nodeName(hit.node), searchQuery)" :key="index"><mark v-if="part.matched" class="search-mark">{{ part.text }}</mark><template v-else>{{ part.text }}</template></template></strong>
              <span class="search-match-line">
                <em class="search-match-type">{{ tx(hit.labelZh, hit.labelEn) }}</em>
                <span>{{ hit.approximate ? tx('近似命中：', 'Approx. match: ') : tx('命中：', 'Matched: ') }}</span>
                <b><template v-for="(part, index) in highlightParts(hit.value, searchQuery)" :key="index"><mark v-if="part.matched" class="search-mark">{{ part.text }}</mark><template v-else>{{ part.text }}</template></template></b>
              </span>
              <small>{{ pathTo(hit.node).map(nodeName).join(' › ') }}</small>
            </span>
            <span class="search-status" :class="{ available: availableCount(hit.node.department) > 0 }">{{ availableCount(hit.node.department) > 0 ? tx('有号', 'Available') : tx('无号', 'No slots') }}</span>
          </button>
        </section>
        <section v-if="pathSearchHits.length" class="search-group search-path-group" data-testid="specialty-search-path-hits">
          <h4>{{ tx('仅在所属科室路径中找到（辅助结果）', 'Found only in an ancestor department path (secondary)') }}</h4>
          <p class="search-group-note">{{ tx('这些结果的末级门诊名和医生名都没有命中，是上级目录名称包含输入字。例如搜“心”会命中“糖尿病管理中心”里的“心”（中心），不代表糖尿病属于心内科。', 'The final clinic and doctor names do not match. An ancestor directory name contains the query. For example “心” occurs inside “糖尿病管理中心” (center), not because diabetes is a cardiology condition.') }}</p>
          <button v-for="hit in pathSearchHits" :key="hit.node.id" type="button" class="search-result" :data-category-id="hit.node.id" data-match-kind="path" :data-match-field="hit.value" @click="chooseSearchResult(hit.node)">
            <span class="search-result-main">
              <strong>{{ nodeName(hit.node) }}</strong>
              <span class="search-match-line">
                <em class="search-match-type">{{ tx(hit.labelZh, hit.labelEn) }}</em>
                <span>{{ hit.approximate ? tx('近似命中：', 'Approx. match: ') : tx('命中：', 'Matched: ') }}</span>
                <b><template v-for="(part, index) in highlightParts(hit.value, searchQuery)" :key="index"><mark v-if="part.matched" class="search-mark">{{ part.text }}</mark><template v-else>{{ part.text }}</template></template></b>
              </span>
              <small>{{ pathTo(hit.node).map(nodeName).join(' › ') }}</small>
            </span>
            <span class="search-status" :class="{ available: availableCount(hit.node.department) > 0 }">{{ availableCount(hit.node.department) > 0 ? tx('有号', 'Available') : tx('无号', 'No slots') }}</span>
          </button>
        </section>
        <div v-if="searchResultCount === 0" class="search-empty" data-testid="specialty-search-empty">{{ tx('没有找到相近的门诊，可以少输入几个字或只输入科室名中的一个字。', 'No similar clinic found. Try fewer characters or part of the clinic name.') }}</div>
        <div v-if="searchResultCount" class="search-foot">{{ tx(`直接命中${directSearchHits.length}个；仅在所属路径辅助命中${pathSearchHits.length}个。点击进入具体门诊后，在③日期栏查看它的真实余号。`, `${directSearchHits.length} direct matches; ${pathSearchHits.length} secondary path-only matches. Open a clinic to see its actual availability in step 3.`) }}</div>
      </div>
    </div>

    <div class="step-label"><b>01</b><span>{{ tx('选择一级科室分类', 'Choose a top-level category') }}</span></div>
    <div class="category-strip" role="tablist" :aria-label="tx('一级科室分类', 'Top-level categories')" data-testid="specialty-roots">
      <button v-for="root in roots" :key="root.id" type="button" class="category-chip" :class="{ active: activeRoot?.id === root.id }" role="tab" :aria-selected="activeRoot?.id === root.id" :data-category-id="root.id" :data-level="root.levelNo" @click="chooseRoot(root)">
        <strong>{{ nodeName(root) }}</strong>
      </button>
    </div>
    <p class="source-hint">{{ tx('教学模拟目录：一级框架参考国家卫健委《医疗机构诊疗科目名录》，部分分支细分至4级；三、四级及空节点只用于展示层级，实际能否挂号以真实排班为准。', 'Teaching demo directory: top-level categories follow the national catalogue; some branches reach four levels. Levels 3–4 and empty nodes are shown for exploration only; real schedules decide what can be booked.') }}</p>

    <div class="directory-head">
      <div class="step-label"><b>02</b><span>{{ tx('逐级选择门诊', 'Drill down to a clinic') }}</span></div>
      <nav class="breadcrumb" :aria-label="tx('当前科室层级', 'Current category path')" data-testid="specialty-breadcrumb">
        <template v-for="(node, index) in navNodes" :key="node.id">
          <span v-if="index" class="crumb-sep" aria-hidden="true">›</span>
          <button type="button" :class="{ current: index === navNodes.length - 1 }" :data-depth="node.levelNo" @click="goCrumb(node)">{{ nodeName(node) }}</button>
        </template>
      </nav>
    </div>
    <div v-if="currentNode && !selectedDepartment" class="directory-hint" data-testid="specialty-directory-hint">
      {{ tx(`当前在「${nodeName(currentNode)}」分类，请继续选择下级门诊。`, `You are browsing "${nodeName(currentNode)}". Pick a clinic below or continue drilling down.`) }}
    </div>
    <div v-if="currentOptions.length" class="department-grid directory-options" data-testid="registration-departments">
      <button v-for="node in currentOptions" :key="node.id" type="button" class="department-card" :class="{ active: selectedLeafId === node.id, group: node.children.length > 0, empty: !node.children.length && !node.department, 'no-slots': !node.children.length && node.department && availableCount(node.department) <= 0 }" :disabled="!node.children.length && !node.department" :aria-pressed="selectedLeafId === node.id" :data-category-id="node.id" :data-depth="node.levelNo" :data-kind="node.children.length ? 'group' : node.department ? 'clinic' : 'planned'" @click="chooseOption(node)">
        <span class="dept-icon" aria-hidden="true">{{ node.children.length ? '▸' : node.department ? '＋' : '·' }}</span>
        <span class="dept-copy">
          <strong>{{ nodeName(node) }}</strong>
          <small>{{ levelName(node) }} · {{ node.children.length ? tx('专科分类', 'Specialty group') : node.department ? node.department.deptCode : tx('目录预留，暂未开放', 'Planned, not open') }}</small>
        </span>
        <span v-if="node.children.length" class="drill-arrow" aria-hidden="true">›</span>
        <span v-else class="dept-availability" :class="{ available: node.department && availableCount(node.department) > 0 }">
          {{ node.department ? (availableCount(node.department) > 0 ? tx('有号', 'Slots available') : tx('无号', 'No slots')) : tx('暂未开放', 'Not open yet') }}
        </span>
      </button>
    </div>

    <div v-if="selectedDepartment && selectedDay" class="schedule-stage" data-testid="schedule-stage">
      <div class="context-line">
        <span>{{ tx('当前选择', 'Selected') }}：<b>{{ departmentOffice(selectedDepartment) }}</b></span>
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
      <p class="selected-date-hint">{{ selectedDate }} {{ weekday(selectedDay) }} · {{ departmentOffice(selectedDepartment) }} · {{ tx('合计总号源', 'Total slots') }} {{ selectedDay.total }} · {{ tx('剩余', 'Remaining') }} {{ selectedDay.remaining }}</p>
      <div v-if="!loading && doctorRows.length === 0" class="empty-panel" data-testid="registration-no-doctors">
        {{ tx('该日期暂无开放排班，请选择其他日期或切换科室。', 'No open schedules on this date. Choose another date or department.') }}
      </div>
      <div v-else class="doctor-list" data-testid="registration-doctors">
        <article v-for="doctor in doctorRows" :key="doctor.doctorId" class="doctor-card" :class="{ expanded: expandedDoctorId === doctor.doctorId, disabled: doctor.remaining <= 0 }">
          <button type="button" class="doctor-card-head" :disabled="doctor.remaining <= 0" :aria-expanded="expandedDoctorId === doctor.doctorId" @click="toggleDoctor(doctor)">
            <span class="doctor-avatar" aria-hidden="true">{{ doctorName(doctor).slice(0, 1) }}</span>
            <span class="doctor-main">
              <span class="doctor-name"><strong>{{ doctorName(doctor) }}</strong><em>{{ tx('医师', 'Physician') }}</em></span>
              <small>{{ departmentOffice(selectedDepartment) }} · {{ tx('上午', 'AM') }} {{ doctor.am ? `总${doctor.am.totalSlots}/余${doctor.am.remainingSlots}` : tx('未排班', 'No schedule') }} · {{ tx('下午', 'PM') }} {{ doctor.pm ? `总${doctor.pm.totalSlots}/余${doctor.pm.remainingSlots}` : tx('未排班', 'No schedule') }}</small>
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
    <div v-else-if="!loading && currentNode" class="schedule-stage schedule-placeholder" data-testid="schedule-placeholder">
      <span class="placeholder-icon" aria-hidden="true">⌕</span>
      <strong>{{ tx(`正在浏览「${nodeName(currentNode)}」分类，请选择一个具体门诊`, `Browsing "${nodeName(currentNode)}" — choose a clinic to continue`) }}</strong>
      <p>{{ tx('选中实际门诊后，这里会显示它的近两周日期、上午/下午总号源和余号；分类层不展示汇总号数。', 'Select an actual clinic to see its dates and morning/afternoon capacity and availability. Group categories do not show aggregate counts.') }}</p>
    </div>
    </template>
    <div v-if="loading" class="explorer-loading">{{ tx('正在读取真实号源…', 'Loading live slot data…') }}</div>
  </section>
</template>

<style scoped>
.reg-explorer { position: relative; overflow: hidden; }
.explorer-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; flex-wrap: wrap; }
.explorer-eyebrow { display: inline-block; color: var(--color-brand-ink); font-size: .78em; font-weight: 800; letter-spacing: .12em; margin-bottom: 6px; }
.step-label { display: flex; align-items: center; gap: 8px; margin: 18px 0 10px; font-weight: 800; color: var(--color-text); }
.step-label b { display: inline-grid; place-items: center; width: 2em; height: 2em; border-radius: 50%; background: var(--color-brand); color: #fff; font-size: .74em; letter-spacing: .03em; }
.category-strip { display: flex; flex-wrap: wrap; gap: 9px; }
.category-chip { display: flex; flex-direction: column; align-items: flex-start; gap: 2px; padding: 10px 16px; min-width: 124px; border-radius: 14px; border: 1px solid var(--color-border); background: var(--color-surface-2); color: var(--color-text); cursor: pointer; transition: .16s ease; }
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
.search-scope { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; margin-top: 8px; color: var(--color-text-2); font-size: .78em; line-height: 1.6; }
.search-scope b { color: var(--color-text); }
.search-scope span { padding: 1px 8px; border: 1px solid var(--color-border); border-radius: 6px; background: var(--color-surface-2); color: var(--color-text); }
.search-scope em { margin-left: 4px; font-style: normal; }
.search-group h4 { margin: 0; padding: 9px 14px; background: var(--color-bg-soft); color: var(--color-text); font-size: .8em; font-weight: 800; }
.search-group + .search-group { border-top: 1px solid var(--color-border); }
.search-group-note { margin: 0; padding: 8px 14px; color: var(--color-text-2); font-size: .78em; line-height: 1.65; background: var(--color-surface-2); }
.search-path-group h4 { background: var(--color-surface-2); color: var(--color-text-2); }
.search-path-group .search-match-type { background: var(--color-warning-soft); color: var(--color-warn); }
.search-match-line { display: flex; align-items: center; flex-wrap: wrap; gap: 5px; font-size: .8em; line-height: 1.55; color: var(--color-text); }
.search-match-type { padding: 1px 6px; border-radius: 5px; background: var(--color-primary-soft); color: var(--color-brand-ink); font-style: normal; font-weight: 800; }
.search-match-line b { font-weight: 700; }
.search-mark { padding: 0 .08em; border-radius: 3px; background: var(--color-warning-soft); color: var(--color-text); box-shadow: inset 0 -2px 0 var(--color-warn); }
.search-status { margin-left: auto; flex: 0 0 auto; border-radius: 8px; padding: 4px 10px; font-size: .78em; font-weight: 800; background: var(--color-warning-soft); color: var(--color-warn); }
.search-status.available { background: var(--color-brand); color: #fff; }
.search-empty { padding: 15px; color: var(--color-text-2); font-size: .88em; }
.search-foot { padding: 8px 14px; color: var(--color-text-2); font-size: .74em; background: var(--color-surface-2); line-height: 1.55; }
.directory-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; margin-top: 18px; }
.directory-head .step-label { margin: 0; }
.breadcrumb { display: flex; align-items: center; gap: 5px; flex-wrap: wrap; padding: 5px 8px; border: 1px solid var(--color-border); border-radius: 12px; background: var(--color-surface-2); max-width: 100%; }
.breadcrumb button { border: 0; border-radius: 8px; background: transparent; color: var(--color-brand-ink); padding: 5px 9px; font-size: .84em; font-weight: 700; cursor: pointer; }
.breadcrumb button:hover { background: var(--color-primary-soft); }
.breadcrumb button.current { color: var(--color-text); background: var(--color-bg-soft); cursor: default; }
.crumb-sep { color: var(--color-text-2); font-size: 1.1em; }
.directory-hint { margin: 0 0 10px; padding: 9px 13px; border-left: 3px solid var(--color-brand); border-radius: 8px; background: var(--color-bg-soft); color: var(--color-text); font-size: .86em; }
.department-grid { display: grid; grid-template-columns: repeat(auto-fit,minmax(250px,1fr)); gap: 12px; }
.department-card { display: flex; align-items: center; gap: 11px; text-align: left; padding: 15px; border-radius: 16px; border: 1.5px solid var(--color-border); background: var(--color-surface-2); color: var(--color-text); cursor: pointer; transition: .16s ease; }
.department-card:hover { border-color: var(--color-brand-2); }
.department-card.active { border-color: var(--color-brand); background: var(--color-bg-soft); box-shadow: 0 0 0 2px color-mix(in srgb,var(--color-brand) 22%,transparent); }
.department-card.group .dept-icon { font-size: 26px; font-weight: 800; }
.department-card.empty, .department-card:disabled { opacity: .66; cursor: default; box-shadow: none; }
.department-card.empty .dept-availability, .department-card.no-slots .dept-availability { color: var(--color-warn); }
.department-card.empty:hover, .department-card:disabled:hover { border-color: var(--color-border); }
.directory-options .dept-availability { text-align: right; line-height: 1.4; max-width: 48%; overflow-wrap: anywhere; }
.drill-arrow { margin-left: auto; flex: 0 0 auto; color: var(--color-brand-ink); font-size: 1.65em; line-height: 1; padding-right: 4px; }
.dept-icon { flex: 0 0 auto; display: grid; place-items: center; width: 38px; height: 38px; border-radius: 12px; background: var(--color-primary-soft); color: var(--color-brand-ink); font-size: 23px; line-height: 1; }
.dept-copy { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.dept-copy strong { font-size: 1em; }
.dept-copy small { color: var(--color-text-2); font-size: .78em; }
.dept-availability { margin-left: auto; flex: 0 0 auto; font-size: .77em; font-weight: 700; color: var(--color-text-2); }
.dept-availability.available { color: var(--color-ok); }
.context-line { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 10px; margin-top: 18px; padding: 10px 14px; border: 1px dashed var(--color-border); border-radius: 12px; background: var(--color-bg-soft); color: var(--color-text); }
.summary-dot { color: var(--color-text-2); font-size: .84em; }
.schedule-stage { }
.schedule-placeholder { display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; gap: 9px; min-height: 22em; margin-top: 18px; padding: 26px; border: 1px dashed var(--color-border); border-radius: 16px; background: var(--color-surface-2); color: var(--color-text); }
.schedule-placeholder .placeholder-icon { display: grid; place-items: center; width: 48px; height: 48px; border-radius: 50%; background: var(--color-primary-soft); color: var(--color-brand-ink); font-size: 25px; }
.schedule-placeholder strong { font-size: 1.03em; }
.schedule-placeholder p { max-width: 38em; margin: 0; color: var(--color-text-2); font-size: .86em; line-height: 1.75; }
.date-heading { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
.week-tabs { display: inline-flex; padding: 3px; background: var(--color-surface-2); border-radius: 11px; gap: 3px; margin-top: 12px; }
.week-tabs button { border: 0; background: transparent; color: var(--color-text-2); padding: 7px 14px; border-radius: 9px; font-weight: 700; cursor: pointer; }
.week-tabs button.active { background: var(--color-primary-soft); color: var(--color-brand-ink); }
.date-grid { display: grid; grid-template-columns: repeat(7,minmax(0,1fr)); gap: 8px; }
.date-card { display: flex; flex-direction: column; align-items: center; gap: 5px; padding: 13px 4px 10px; border-radius: 15px; border: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text); cursor: pointer; min-width: 0; transition: .15s ease; }
.date-card:hover { border-color: var(--color-brand-2); }
.date-card .weekday { display: flex; align-items: center; gap: 4px; color: var(--color-warn); font-size: .8em; font-weight: 700; }
.date-card .weekday em { font-style: normal; color: var(--color-brand-ink); font-size: .82em; }
.date-card .date-number { font-size: 1.08em; font-weight: 800; white-space: nowrap; }
.date-card .day-status { font-size: .81em; font-weight: 800; color: var(--color-ok); }
.date-card.soldout .day-status { color: var(--color-warn); }
.date-card.soldout .weekday { color: var(--color-text-2); }
.date-card .period-notes { display: flex; flex-direction: column; gap: 1px; margin-top: 2px; font-size: .68em; line-height: 1.45; color: var(--color-text-2); }
.date-card .period-notes em { font-style: normal; white-space: nowrap; opacity: .68; }
.date-card .period-notes em.on { opacity: 1; color: var(--color-brand-ink); font-weight: 700; }
.date-card.active { background: var(--color-brand); border-color: var(--color-brand); color: #fff; box-shadow: 0 10px 20px rgba(12,124,118,.24); }
.date-card.active .weekday, .date-card.active .weekday em, .date-card.active .day-status, .date-card.active .period-notes, .date-card.active .period-notes em.on { color: #fff; opacity: 1; }
.doctor-step { margin-top: 20px; }
.selected-date-hint { margin: -3px 0 10px; color: var(--color-text-2); font-size: .86em; font-weight: 650; }
.doctor-list { display: grid; gap: 11px; }
.doctor-card { border: 1.5px solid var(--color-border); border-radius: 17px; background: var(--color-surface); overflow: hidden; transition: .16s ease; }
.doctor-card.expanded { border-color: var(--color-brand); box-shadow: 0 8px 22px rgba(12,124,118,.12); }
.doctor-card.disabled { opacity: .68; }
.doctor-card-head { display: flex; align-items: center; gap: 12px; width: 100%; border: 0; background: transparent; color: var(--color-text); padding: 14px 16px; text-align: left; cursor: pointer; }
.doctor-card-head:disabled { cursor: not-allowed; }
.doctor-avatar { flex: 0 0 auto; width: 46px; height: 46px; display: grid; place-items: center; border-radius: 50%; color: var(--color-brand-ink); background: linear-gradient(145deg,var(--color-primary-soft),var(--color-bg-soft)); font-weight: 800; font-size: 1.15em; }
.doctor-main { display: flex; flex-direction: column; gap: 3px; min-width: 0; }
.doctor-name { display: flex; align-items: baseline; gap: 8px; }
.doctor-name strong { font-size: 1.05em; }
.doctor-name em { font-style: normal; font-size: .78em; color: var(--color-text-2); }
.doctor-main small { color: var(--color-text-2); font-size: .78em; line-height: 1.6; overflow-wrap: anywhere; }
.doctor-side { margin-left: auto; display: flex; flex-direction: column; align-items: flex-end; gap: 6px; flex: 0 0 auto; }
.doctor-side small { color: var(--color-brand-ink); font-size: .76em; font-weight: 700; }
.availability-badge { padding: 4px 12px; border-radius: 8px; background: var(--color-warning-soft); color: var(--color-warn); font-weight: 800; font-size: .8em; }
.availability-badge.available { background: var(--color-brand); color: #fff; }
.doctor-slots { border-top: 1px solid var(--color-border); padding: 4px 14px 12px; display: grid; gap: 7px; background: var(--color-surface-2); }
.slot-row { display: grid; grid-template-columns: minmax(150px,1.5fr) repeat(3,minmax(66px,.7fr)) minmax(95px,auto); align-items: center; gap: 10px; padding: 10px 8px; border-bottom: 1px solid var(--color-border); }
.slot-row:last-child { border-bottom: 0; }
.slot-period { display: flex; align-items: center; gap: 9px; }
.slot-period > span:last-child { display: flex; flex-direction: column; }
.slot-period strong { font-size: .95em; }
.slot-period small { color: var(--color-ok); font-size: .74em; font-weight: 700; }
.slot-icon { display: grid; place-items: center; width: 34px; height: 34px; border-radius: 10px; background: var(--color-primary-soft); color: var(--color-brand-ink); font-size: 1.05em; }
.slot-metric, .slot-fee { display: flex; flex-direction: column; gap: 1px; }
.slot-metric span, .slot-fee span { color: var(--color-text-2); font-size: .72em; }
.slot-metric b { font-size: 1.08em; font-variant-numeric: tabular-nums; }
.slot-metric.remaining b { color: var(--color-ok); }
.slot-fee b { font-size: .83em; white-space: nowrap; }
.slot-row.unavailable .slot-period small, .slot-row.unavailable .slot-metric.remaining b { color: var(--color-warn); }
.slot-disabled { text-align: center; color: var(--color-text-2); font-size: .78em; }
.empty-panel { border: 1px dashed var(--color-border); border-radius: 14px; padding: 18px; color: var(--color-text-2); text-align: center; background: var(--color-surface-2); }
.explorer-loading { margin-top: 10px; color: var(--color-text-2); font-size: .86em; }
@media (max-width: 900px) {
  .date-grid { grid-template-columns: repeat(7,minmax(86px,1fr)); overflow-x: auto; padding-bottom: 6px; }
  .slot-row { grid-template-columns: minmax(120px,1.5fr) repeat(2,minmax(55px,.7fr)); }
  .slot-fee { grid-column: 2 / 4; }
  .slot-row .el-button, .slot-disabled { grid-column: 4; grid-row: 1; align-self: center; }
}
@media (max-width: 580px) {
  .category-strip { flex-wrap: nowrap; overflow-x: auto; padding-bottom: 4px; }
  .category-chip { min-width: 110px; }
  .department-grid { grid-template-columns: 1fr; }
  .directory-head { align-items: flex-start; flex-direction: column; }
  .breadcrumb { width: 100%; }
  .directory-options .dept-availability { max-width: 42%; font-size: .72em; }
  .search-result { flex-wrap: wrap; }
  .search-status { margin-left: 0; }
  .search-scope em { flex-basis: 100%; margin-left: 0; }
  .schedule-placeholder { min-height: 18em; padding: 20px 14px; }
  .doctor-side small { display: none; }
  .slot-row { grid-template-columns: repeat(3,minmax(0,1fr)); gap: 8px; }
  .slot-period { grid-column: 1 / -1; }
  .slot-fee { grid-column: auto; }
  .slot-row .el-button, .slot-disabled { grid-column: 1 / -1; grid-row: auto; width: 100%; }
}
</style>
