<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { getDashboardOverview } from '../../api/dashboard'

const { locale } = useI18n()
const isEn = computed(() => locale.value === 'en-US')
const tx = (zh: string, en: string) => (isEn.value ? en : zh)

const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const data = ref<any>(null)
let autoTimer: number | undefined

async function load(silent = false) {
  if (silent) refreshing.value = true
  else if (!data.value) loading.value = true
  try {
    const res: any = await getDashboardOverview()
    data.value = res.list?.[0] || null
    error.value = ''
  } catch (e: any) {
    error.value = e?.message || tx('加载失败', 'Failed to load')
    if (!silent) ElMessage.error(error.value)
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

onMounted(() => {
  load()
  autoTimer = window.setInterval(() => load(true), 60000)
})
onBeforeUnmount(() => {
  if (autoTimer) window.clearInterval(autoTimer)
})

const kpi = computed<any>(() => data.value?.kpi || {})
const num = (v: any) => Number(v || 0).toLocaleString('zh-CN')
const money = (v: any) => '¥' + Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const percent = (part: any, total: any) => {
  const t = Number(total || 0)
  if (t <= 0) return 0
  return Math.min(100, Math.max(0, Math.round((Number(part || 0) / t) * 100)))
}

const kpiCards = computed(() => [
  {
    key: 'registrations', icon: '挂', tone: 'teal',
    label: tx('累计挂号', 'Registrations'), value: num(kpi.value.totalRegistrations),
    sub: tx(`今日 ${num(kpi.value.todayRegistrations)} · 有效 ${num(kpi.value.activeRegistrations)}`,
      `Today ${num(kpi.value.todayRegistrations)} · active ${num(kpi.value.activeRegistrations)}`),
  },
  {
    key: 'revenue', icon: '收', tone: 'green',
    label: tx('累计实收', 'Collected'), value: money(kpi.value.totalPaidAmount),
    sub: tx(`已退 ${money(kpi.value.totalRefundedAmount)}`, `Refunded ${money(kpi.value.totalRefundedAmount)}`),
  },
  {
    key: 'pending', icon: '办', tone: 'amber',
    label: tx('待收费单', 'Pending settlements'), value: num(kpi.value.pendingSettlementCount),
    sub: tx(`待执行医技 ${num(kpi.value.pendingTechOrders)}`, `Pending tech orders ${num(kpi.value.pendingTechOrders)}`),
  },
  {
    key: 'drugs', icon: '药', tone: 'blue',
    label: tx('药品品种', 'Drug kinds'), value: num(kpi.value.totalDrugKinds),
    sub: tx(`低库存 ${num(kpi.value.lowStockDrugCount)}`, `Low stock ${num(kpi.value.lowStockDrugCount)}`),
  },
  {
    key: 'credit', icon: '信', tone: 'purple',
    label: tx('爽约记录', 'No-show records'), value: num(kpi.value.noShowCount),
    sub: tx(`受限就诊人 ${num(kpi.value.restrictedPatientCount)}`, `Restricted patients ${num(kpi.value.restrictedPatientCount)}`),
  },
  {
    key: 'replacement', icon: '替', tone: 'rose',
    label: tx('待患者选择替诊', 'Offers awaiting patient'), value: num(kpi.value.pendingReplacementCount),
    sub: tx(`待人工跟进 ${num(kpi.value.openFollowUpReplacementCount)}`, `Manual follow-up ${num(kpi.value.openFollowUpReplacementCount)}`),
  },
  {
    key: 'people', icon: '人', tone: 'slate',
    label: tx('就诊人', 'Patients'), value: num(kpi.value.totalPatients),
    sub: tx(`启用员工 ${num(kpi.value.totalStaff)}`, `Active staff ${num(kpi.value.totalStaff)}`),
  },
  {
    key: 'supply', icon: '号', tone: 'cyan',
    label: tx('未来7天余号', 'Remaining slots (7d)'), value: num(kpi.value.upcomingRemainingSlots),
    sub: tx(`总号源 ${num(kpi.value.upcomingTotalSlots)}`, `Total slots ${num(kpi.value.upcomingTotalSlots)}`),
  },
])

// ---------------- 近 7 天挂号趋势 SVG ----------------
const trend = computed(() => {
  const pts = (data.value?.dailyRegistrations || []).map((p: any) => ({ date: String(p.date || ''), count: Number(p.count || 0) }))
  const W = 560
  const H = 228
  const padL = 42
  const padR = 18
  const padT = 20
  const padB = 34
  const plotW = W - padL - padR
  const plotH = H - padT - padB
  const rawMax = Math.max(1, ...pts.map((p: any) => p.count))
  const yMax = Math.max(4, Math.ceil(rawMax / 4) * 4)
  const baseY = H - padB
  const x = (i: number) => (pts.length <= 1 ? padL + plotW / 2 : padL + (i * plotW) / (pts.length - 1))
  const y = (v: number) => padT + plotH - (v / yMax) * plotH
  const points = pts.map((p: any, i: number) => ({ ...p, x: x(i), y: y(p.count) }))
  const line = points.map((p: any, i: number) => `${i === 0 ? 'M' : 'L'} ${p.x.toFixed(1)} ${p.y.toFixed(1)}`).join(' ')
  const area = points.length
    ? `${line} L ${points[points.length - 1].x.toFixed(1)} ${baseY.toFixed(1)} L ${points[0].x.toFixed(1)} ${baseY.toFixed(1)} Z`
    : ''
  const grid = Array.from({ length: 5 }, (_, i) => ({
    y: padT + (plotH * i) / 4,
    value: Math.round((yMax * (4 - i)) / 4),
  }))
  return { W, H, padL, padR, padT, padB, plotW, plotH, baseY, points, line, area, grid }
})

// ---------------- 未来 7 天号源供给 SVG 堆叠柱 ----------------
const supply = computed(() => {
  const pts = (data.value?.scheduleSupply || []).map((p: any) => ({
    date: String(p.date || ''),
    total: Number(p.totalSlots || 0),
    remaining: Math.max(0, Number(p.remainingSlots || 0)),
    used: Math.max(0, Number(p.usedSlots || 0)),
  }))
  const W = 560
  const H = 240
  const padL = 42
  const padR = 16
  const padT = 24
  const padB = 38
  const plotW = W - padL - padR
  const plotH = H - padT - padB
  const rawMax = Math.max(1, ...pts.map((p: any) => p.total))
  const yMax = Math.max(20, Math.ceil(rawMax / 40) * 40)
  const slotW = plotW / Math.max(1, pts.length)
  const barW = Math.min(40, slotW * 0.56)
  const baseY = H - padB
  const bars = pts.map((p: any, i: number) => {
    const cx = padL + slotW * i + slotW / 2
    const hTotal = (p.total / yMax) * plotH
    const hUsed = (p.used / yMax) * plotH
    const hRemain = (p.remaining / yMax) * plotH
    const yTotal = baseY - hTotal
    const yUsed = baseY - hUsed
    const yRemain = yUsed - hRemain
    return { ...p, cx, x: cx - barW / 2, barW, hTotal, hUsed, hRemain, yTotal, yUsed, yRemain }
  })
  const grid = Array.from({ length: 5 }, (_, i) => ({
    y: padT + (plotH * i) / 4,
    value: Math.round((yMax * (4 - i)) / 4),
  }))
  return { W, H, padL, padR, padT, padB, plotW, plotH, yMax, bars, grid, baseY }
})

// ---------------- 支付方式占比环形图 ----------------
const donut = computed(() => {
  const palette = ['#0d9488', '#f59e0b', '#6366f1', '#ec4899', '#14b8a6', '#94a3b8', '#8b5cf6']
  const raw = (data.value?.paymentDistribution || [])
    .map((x: any) => ({ method: String(x.method || 'UNKNOWN'), count: Number(x.count || 0), amount: Number(x.amount || 0) }))
    .filter((x: any) => x.amount > 0)
  const total = raw.reduce((sum: number, x: any) => sum + x.amount, 0)
  const radius = 66
  const circumference = 2 * Math.PI * radius
  let cumulative = 0
  const segments = raw.map((x: any, i: number) => {
    const fraction = total > 0 ? x.amount / total : 0
    const length = fraction * circumference
    const segment = {
      ...x, color: palette[i % palette.length], percent: Math.round(fraction * 100),
      dash: `${length.toFixed(2)} ${(circumference - length).toFixed(2)}`,
      offset: (-cumulative * circumference).toFixed(2),
    }
    cumulative += fraction
    return segment
  })
  return { raw, total, radius, circumference, segments }
})

const paymentLabel = (code: string) => ({
  SIMULATED_CASH: tx('模拟现金', 'Simulated cash'),
  SIMULATED_ONLINE: tx('模拟线上', 'Simulated online'),
  MEDICAL_INSURANCE_CARD_DEMO: tx('医保卡（演示）', 'Insurance card (demo)'),
}[code] || code)

const statusLabel = (code: string) => ({
  WAIT_PAY: tx('待缴费', 'Awaiting payment'),
  RESERVED: tx('已预约', 'Reserved'),
  WAIT_CONSULTATION: tx('待就诊', 'Awaiting consultation'),
  IN_CONSULTATION: tx('就诊中', 'In consultation'),
  COMPLETED: tx('已完成', 'Completed'),
  CANCELLED: tx('已退号', 'Cancelled'),
}[code] || code)

const deptMax = computed(() => Math.max(1, ...(data.value?.departmentSupplyTop || []).map((d: any) => Number(d.totalSlots || 0))))
const drugMax = computed(() => Math.max(1, ...(data.value?.drugStocks || []).map((d: any) => Number(d.stockQuantity || 0))))
const statusTotal = computed(() => (data.value?.registrationStatusDistribution || []).reduce((sum: number, x: any) => sum + Number(x.count || 0), 0))
const lowStockDrugs = computed(() => (data.value?.drugStocks || []).filter((d: any) => d.lowStock))

const alerts = computed(() => [
  {
    key: 'settlements', tone: 'amber', label: tx('待收费单', 'Pending settlements'),
    value: num(kpi.value.pendingSettlementCount), hint: tx('收费处待办理', 'Cashier queue'),
  },
  {
    key: 'tech', tone: 'blue', label: tx('待执行医技', 'Pending tech orders'),
    value: num(kpi.value.pendingTechOrders), hint: tx('医技工作台待执行', 'Tech workbench'),
  },
  {
    key: 'stock', tone: 'red', label: tx('低库存药品', 'Low-stock drugs'),
    value: num(kpi.value.lowStockDrugCount),
    hint: lowStockDrugs.value.length ? lowStockDrugs.value.map((d: any) => d.nameZh).join('、') : tx('库存充足', 'Stock healthy'),
  },
  {
    key: 'credit', tone: 'purple', label: tx('爽约 / 受限', 'No-show / restricted'),
    value: `${num(kpi.value.noShowCount)} / ${num(kpi.value.restrictedPatientCount)}`,
    hint: tx('爽约记录 / 受限就诊人', 'Records / restricted patients'),
  },
  {
    key: 'replacement', tone: 'rose', label: tx('替诊待办', 'Replacement to-dos'),
    value: `${num(kpi.value.pendingReplacementCount)} / ${num(kpi.value.openFollowUpReplacementCount)}`,
    hint: tx('待患者选择 / 待人工跟进', 'Awaiting patient / manual follow-up'),
  },
  {
    key: 'refund', tone: 'slate', label: tx('已退金额', 'Refunded amount'),
    value: money(kpi.value.totalRefundedAmount), hint: tx('累计模拟退费', 'Cumulative simulated refunds'),
  },
])
</script>

<template>
  <section class="dashboard-page" data-testid="dashboard-page">
    <header class="dash-header">
      <div>
        <span class="dash-eyebrow">{{ tx('ROOT · 运营总览', 'ROOT · Operations overview') }}</span>
        <h1 class="dash-title">{{ tx('数据可视化看板', 'Data Visualization Dashboard') }}</h1>
        <p class="dash-subtitle">{{ tx('汇总挂号、号源、收费、药品与 P1-B 教学过程数据，所有指标来自数据库实时聚合；仅系统管理员可见。', 'Live aggregated view of registrations, slot supply, payments, drugs and P1-B operations; visible to ROOT only.') }}</p>
      </div>
      <div class="dash-tools">
        <span v-if="data?.generatedAt" class="updated-at">{{ tx('数据更新', 'Updated') }} · {{ data.generatedAt }}</span>
        <el-button type="primary" :loading="refreshing || loading" data-testid="dashboard-refresh" @click="load()">{{ tx('刷新数据', 'Refresh') }}</el-button>
      </div>
    </header>

    <el-alert v-if="error" type="error" :closable="false" show-icon :title="error" class="dash-error">
      <el-button size="small" @click="load()">{{ tx('重试', 'Retry') }}</el-button>
    </el-alert>

    <div v-if="loading && !data" class="dash-skeleton" data-testid="dashboard-loading">
      <span class="spinner"></span>
      <span>{{ tx('正在加载看板数据…', 'Loading dashboard data…') }}</span>
    </div>

    <template v-else-if="data">
      <section class="kpi-grid" data-testid="dashboard-kpis">
        <article v-for="card in kpiCards" :key="card.key" class="kpi-card" :class="`tone-${card.tone}`" data-testid="dashboard-kpi">
          <div class="kpi-top">
            <span class="kpi-icon">{{ card.icon }}</span>
            <span class="kpi-label">{{ card.label }}</span>
          </div>
          <strong class="kpi-value">{{ card.value }}</strong>
          <span class="kpi-sub">{{ card.sub }}</span>
        </article>
      </section>

      <section class="chart-grid" data-testid="dashboard-charts">
        <article class="chart-card chart-trend" data-testid="chart-trend">
          <header class="chart-head">
            <div>
              <h2 class="chart-title">{{ tx('近 7 天挂号趋势', '7-day registration trend') }}</h2>
              <p class="chart-desc">{{ tx('按挂号创建日期统计（含今天）', 'By registration creation date (incl. today)') }}</p>
            </div>
            <span class="chart-total">{{ tx('近7日合计', '7-day total') }} <b>{{ num(trend.points.reduce((s: number, p: any) => s + p.count, 0)) }}</b></span>
          </header>
          <svg class="chart-svg" :viewBox="`0 0 ${trend.W} ${trend.H}`" preserveAspectRatio="xMidYMid meet" role="img" :aria-label="tx('近7天挂号趋势','7-day registration trend')">
            <defs>
              <linearGradient id="trendAreaFill" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stop-color="#0d9488" stop-opacity="0.34" />
                <stop offset="100%" stop-color="#0d9488" stop-opacity="0.02" />
              </linearGradient>
            </defs>
            <g v-for="g in trend.grid" :key="`grid-${g.value}`">
              <line :x1="trend.padL" :x2="trend.W - trend.padR" :y1="g.y" :y2="g.y" class="grid-line" />
              <text :x="trend.padL - 8" :y="g.y + 4" text-anchor="end" class="axis-label">{{ g.value }}</text>
            </g>
            <path v-if="trend.area" :d="trend.area" fill="url(#trendAreaFill)" />
            <path v-if="trend.line" :d="trend.line" class="trend-line" />
            <g v-for="p in trend.points" :key="p.date">
              <circle :cx="p.x" :cy="p.y" r="4.4" class="trend-dot">
                <title>{{ p.date }}：{{ p.count }} {{ tx('挂号', 'registrations') }}</title>
              </circle>
              <text v-if="p.count > 0" :x="p.x" :y="p.y - 10" text-anchor="middle" class="point-label">{{ p.count }}</text>
              <text :x="p.x" :y="trend.H - 11" text-anchor="middle" class="axis-label">{{ p.date.slice(5) }}</text>
            </g>
          </svg>
        </article>

        <article class="chart-card chart-donut" data-testid="chart-payment-donut">
          <header class="chart-head">
            <div>
              <h2 class="chart-title">{{ tx('支付方式实收占比', 'Collected amount by payment method') }}</h2>
              <p class="chart-desc">{{ tx('已收费/已退费收费单的实收金额构成', 'Paid amount across paid/refunded settlements') }}</p>
            </div>
          </header>
          <div class="donut-body">
            <svg class="donut-svg" viewBox="0 0 220 220" role="img" :aria-label="tx('支付方式占比','Payment method share')">
              <circle cx="110" cy="110" :r="donut.radius" class="donut-bg" fill="none" stroke-width="26" />
              <circle v-for="seg in donut.segments" :key="seg.method" cx="110" cy="110" :r="donut.radius" fill="none" stroke-width="26"
                      :stroke="seg.color" :stroke-dasharray="seg.dash" :stroke-dashoffset="seg.offset"
                      transform="rotate(-90 110 110)" class="donut-seg">
                <title>{{ paymentLabel(seg.method) }}：{{ money(seg.amount) }}（{{ seg.count }} {{ tx('笔', 'settlements') }}）</title>
              </circle>
              <text x="110" y="104" text-anchor="middle" class="donut-total">{{ money(donut.total) }}</text>
              <text x="110" y="126" text-anchor="middle" class="donut-caption">{{ tx('实收合计', 'Total collected') }}</text>
            </svg>
            <ul v-if="donut.segments.length" class="donut-legend">
              <li v-for="seg in donut.segments" :key="seg.method">
                <span class="legend-dot" :style="{ background: seg.color }"></span>
                <span class="legend-name">{{ paymentLabel(seg.method) }}</span>
                <b>{{ money(seg.amount) }}</b>
                <small>{{ seg.percent }}%</small>
              </li>
            </ul>
            <p v-else class="empty-hint">{{ tx('暂无收费数据', 'No payment data yet') }}</p>
          </div>
        </article>

        <article class="chart-card chart-supply" data-testid="chart-schedule-supply">
          <header class="chart-head">
            <div>
              <h2 class="chart-title">{{ tx('未来 7 天号源供给', 'Slot supply · next 7 days') }}</h2>
              <p class="chart-desc">{{ tx('按启用排班汇总：已用号源 / 剩余号源', 'Enabled schedules: used / remaining slots') }}</p>
            </div>
            <div class="chart-legend">
              <span><i class="swatch used"></i>{{ tx('已用', 'Used') }}</span>
              <span><i class="swatch remain"></i>{{ tx('剩余', 'Remaining') }}</span>
            </div>
          </header>
          <svg class="chart-svg" :viewBox="`0 0 ${supply.W} ${supply.H}`" preserveAspectRatio="xMidYMid meet" role="img" :aria-label="tx('未来7天号源供给','Slot supply next 7 days')">
            <g v-for="g in supply.grid" :key="`sgrid-${g.value}`">
              <line :x1="supply.padL" :x2="supply.W - supply.padR" :y1="g.y" :y2="g.y" class="grid-line" />
              <text :x="supply.padL - 8" :y="g.y + 4" text-anchor="end" class="axis-label">{{ g.value }}</text>
            </g>
            <g v-for="b in supply.bars" :key="b.date">
              <rect v-if="b.hTotal > 0" :x="b.x" :y="b.yTotal" :width="b.barW" :height="b.hTotal" rx="5" class="supply-bg" />
              <rect v-if="b.hRemain > 0" :x="b.x" :y="b.yRemain" :width="b.barW" :height="b.hRemain" rx="4" class="supply-remain" />
              <rect v-if="b.hUsed > 0" :x="b.x" :y="b.yUsed" :width="b.barW" :height="b.hUsed" rx="4" class="supply-used" />
              <title>{{ b.date }}：{{ tx('总号源', 'total') }} {{ b.total }} / {{ tx('剩余', 'remaining') }} {{ b.remaining }} / {{ tx('已用', 'used') }} {{ b.used }}</title>
              <text v-if="b.total > 0" :x="b.cx" :y="b.yTotal - 7" text-anchor="middle" class="point-label">{{ b.total }}</text>
              <text :x="b.cx" :y="supply.H - 11" text-anchor="middle" class="axis-label">{{ b.date.slice(5) }}</text>
            </g>
          </svg>
        </article>

        <article class="chart-card chart-dept" data-testid="chart-department-bars">
          <header class="chart-head">
            <div>
              <h2 class="chart-title">{{ tx('科室号源供给 Top 8', 'Top 8 departments by slot supply') }}</h2>
              <p class="chart-desc">{{ tx('今天及未来启用排班总号源 / 剩余号源', 'Enabled schedules from today: total / remaining') }}</p>
            </div>
            <div class="chart-legend">
              <span><i class="swatch used"></i>{{ tx('已用', 'Used') }}</span>
              <span><i class="swatch remain"></i>{{ tx('剩余', 'Remaining') }}</span>
            </div>
          </header>
          <div v-if="data.departmentSupplyTop?.length" class="bar-list">
            <div v-for="dept in data.departmentSupplyTop" :key="dept.departmentName" class="bar-row" :title="`${dept.departmentName}: ${dept.remainingSlots}/${dept.totalSlots}`">
              <span class="bar-label" :title="dept.departmentName">{{ dept.departmentName }}</span>
              <div class="bar-track">
                <div class="bar-stack" :style="{ width: Math.max(4, percent(dept.totalSlots, deptMax)) + '%' }">
                  <i class="seg remain" :style="{ width: percent(dept.remainingSlots, dept.totalSlots) + '%' }"></i>
                  <i class="seg used" :style="{ width: percent(dept.usedSlots, dept.totalSlots) + '%' }"></i>
                </div>
              </div>
              <span class="bar-value"><b>{{ dept.remainingSlots }}</b>/{{ dept.totalSlots }}</span>
            </div>
          </div>
          <p v-else class="empty-hint">{{ tx('暂无排班数据', 'No schedule data') }}</p>
        </article>

        <article class="chart-card chart-drug" data-testid="chart-drug-stock">
          <header class="chart-head">
            <div>
              <h2 class="chart-title">{{ tx('药品库存概览', 'Drug stock overview') }}</h2>
              <p class="chart-desc">{{ tx('当前库存数量（按库存升序，低库存高亮）', 'Current stock (ascending, low stock highlighted)') }}</p>
            </div>
            <span class="chart-total">{{ tx('低库存', 'Low stock') }} <b :class="{ danger: Number(kpi.lowStockDrugCount) > 0 }">{{ num(kpi.lowStockDrugCount) }}</b></span>
          </header>
          <div v-if="data.drugStocks?.length" class="bar-list">
            <div v-for="drug in data.drugStocks" :key="drug.drugCode" class="bar-row" :title="`${drug.drugCode} · ${drug.nameZh}: ${drug.stockQuantity} ${drug.unit}`">
              <span class="bar-label" :title="`${drug.nameZh} (${drug.drugCode})`">{{ drug.nameZh }}<small>{{ drug.drugCode }}</small></span>
              <div class="bar-track">
                <div class="bar-fill" :class="{ low: drug.lowStock, disabled: !drug.enabled }" :style="{ width: Math.max(3, percent(drug.stockQuantity, drugMax)) + '%' }"></div>
              </div>
              <span class="bar-value"><b>{{ drug.stockQuantity }}</b> {{ drug.unit }}<em v-if="drug.lowStock" class="low-tag">{{ tx('低库存', 'Low') }}</em></span>
            </div>
          </div>
          <p v-else class="empty-hint">{{ tx('暂无药品数据', 'No drug data') }}</p>
        </article>

        <article class="chart-card chart-alerts" data-testid="dashboard-alerts">
          <header class="chart-head">
            <div>
              <h2 class="chart-title">{{ tx('运营提醒', 'Operational alerts') }}</h2>
              <p class="chart-desc">{{ tx('需要关注的待办与风险指标', 'Pending work and risk indicators') }}</p>
            </div>
          </header>
          <ul class="alert-list">
            <li v-for="item in alerts" :key="item.key" class="alert-row" :class="`tone-${item.tone}`">
              <span class="alert-dot"></span>
              <div class="alert-main">
                <div class="alert-line">
                  <strong>{{ item.label }}</strong>
                  <b class="alert-value">{{ item.value }}</b>
                </div>
                <small>{{ item.hint }}</small>
              </div>
            </li>
          </ul>
          <div class="status-strip">
            <div class="status-strip-head">
              <strong>{{ tx('挂号状态分布', 'Registration status distribution') }}</strong>
              <span>{{ tx('共', 'Total') }} {{ num(statusTotal) }}</span>
            </div>
            <div class="status-bar">
              <i v-for="(st, idx) in data.registrationStatusDistribution" :key="st.status"
                 :class="`status-seg seg-${idx % 6}`"
                 :style="{ width: percent(st.count, statusTotal) + '%' }"
                 :title="`${statusLabel(st.status)}: ${st.count}`"></i>
            </div>
            <ul class="status-legend">
              <li v-for="(st, idx) in data.registrationStatusDistribution" :key="st.status">
                <i :class="`status-seg seg-${idx % 6}`"></i>{{ statusLabel(st.status) }} <b>{{ st.count }}</b>
              </li>
            </ul>
          </div>
        </article>
      </section>
    </template>
  </section>
</template>

<style scoped>
.dashboard-page { display: flex; flex-direction: column; gap: 18px; }
.dash-header { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.dash-eyebrow { display: inline-block; color: var(--color-brand-ink); font-size: .78rem; font-weight: 800; letter-spacing: .08em; text-transform: uppercase; margin-bottom: 4px; }
.dash-title { margin: 0; font-size: clamp(1.35rem, 2.2vw, 1.9rem); color: var(--color-text); letter-spacing: -.02em; }
.dash-subtitle { margin: 6px 0 0; color: var(--color-text-2); font-size: .9rem; max-width: 760px; line-height: 1.6; }
.dash-tools { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.updated-at { color: var(--color-text-2); font-size: .78rem; white-space: nowrap; }
.dash-error { border-radius: 14px; }
.dash-skeleton { display: flex; align-items: center; justify-content: center; gap: 10px; min-height: 260px; color: var(--color-text-2); background: var(--color-surface); border: 1px solid var(--color-border); border-radius: 18px; }
.spinner { width: 18px; height: 18px; border-radius: 50%; border: 2px solid var(--color-border); border-top-color: var(--color-brand); animation: spin 0.8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

.kpi-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 12px; }
.kpi-card { position: relative; overflow: hidden; display: flex; flex-direction: column; gap: 4px; padding: 14px 16px 15px; background: var(--color-surface); border: 1px solid var(--color-border); border-radius: 16px; box-shadow: 0 4px 16px rgba(23, 63, 73, 0.05); }
.kpi-card::before { content: ''; position: absolute; left: 0; top: 0; bottom: 0; width: 4px; background: var(--tone-bg, var(--color-brand)); }
.kpi-top { display: flex; align-items: center; gap: 8px; }
.kpi-icon { display: inline-flex; width: 26px; height: 26px; align-items: center; justify-content: center; border-radius: 9px; background: var(--tone-soft, var(--color-bg-soft)); color: var(--tone-bg, var(--color-brand)); font-size: .8rem; font-weight: 800; }
.kpi-label { color: var(--color-text-2); font-size: .8rem; font-weight: 700; }
.kpi-value { font-size: 1.55rem; line-height: 1.25; color: var(--color-text); font-variant-numeric: tabular-nums; letter-spacing: -.02em; }
.kpi-sub { color: var(--color-text-2); font-size: .74rem; line-height: 1.4; }
.tone-teal { --tone-bg: #0d9488; --tone-soft: rgba(13, 148, 136, 0.14); }
.tone-green { --tone-bg: #16a34a; --tone-soft: rgba(22, 163, 74, 0.14); }
.tone-amber { --tone-bg: #d97706; --tone-soft: rgba(217, 119, 6, 0.14); }
.tone-blue { --tone-bg: #2563eb; --tone-soft: rgba(37, 99, 235, 0.14); }
.tone-purple { --tone-bg: #7c3aed; --tone-soft: rgba(124, 58, 237, 0.14); }
.tone-rose { --tone-bg: #e11d48; --tone-soft: rgba(225, 29, 72, 0.14); }
.tone-slate { --tone-bg: #475569; --tone-soft: rgba(71, 85, 105, 0.16); }
.tone-cyan { --tone-bg: #0891b2; --tone-soft: rgba(8, 145, 178, 0.14); }
.tone-red { --tone-bg: #dc2626; --tone-soft: rgba(220, 38, 38, 0.14); }

.chart-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; }
.chart-card { background: var(--color-surface); border: 1px solid var(--color-border); border-radius: 18px; padding: 16px 18px 16px; box-shadow: 0 4px 16px rgba(23, 63, 73, 0.05); min-width: 0; }
.chart-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; flex-wrap: wrap; margin-bottom: 8px; }
.chart-title { margin: 0; font-size: 1rem; color: var(--color-text); }
.chart-desc { margin: 3px 0 0; color: var(--color-text-2); font-size: .77rem; line-height: 1.45; }
.chart-total { color: var(--color-text-2); font-size: .78rem; white-space: nowrap; }
.chart-total b { color: var(--color-brand-ink); font-size: 1.05rem; margin-left: 2px; font-variant-numeric: tabular-nums; }
.chart-total b.danger { color: var(--color-danger); }
.chart-legend { display: flex; align-items: center; gap: 10px; color: var(--color-text-2); font-size: .76rem; white-space: nowrap; }
.chart-legend span { display: inline-flex; align-items: center; gap: 4px; }
.swatch { display: inline-block; width: 9px; height: 9px; border-radius: 3px; }
.swatch.used { background: #f59e0b; }
.swatch.remain { background: #0d9488; }

.chart-svg { width: 100%; height: auto; display: block; overflow: visible; }
.grid-line { stroke: var(--color-border); stroke-width: 1; stroke-dasharray: 3 4; opacity: .85; }
.axis-label { fill: var(--color-text-2); font-size: 10.5px; font-weight: 600; }
.point-label { fill: var(--color-brand-ink); font-size: 11px; font-weight: 800; }
.trend-line { fill: none; stroke: #0d9488; stroke-width: 3; stroke-linecap: round; stroke-linejoin: round; }
.trend-dot { fill: var(--color-surface); stroke: #0d9488; stroke-width: 3; transition: r .15s ease; }
.trend-dot:hover { r: 6; }
.supply-bg { fill: var(--color-bg-soft); opacity: .75; }
.supply-used { fill: #f59e0b; }
.supply-remain { fill: #0d9488; }

.donut-body { display: flex; align-items: center; gap: 16px; min-height: 200px; }
.donut-svg { width: min(220px, 48%); height: auto; flex: none; }
.donut-bg { stroke: var(--color-bg-soft); }
.donut-seg { transition: opacity .15s ease; }
.donut-seg:hover { opacity: .82; }
.donut-total { fill: var(--color-text); font-size: 16px; font-weight: 800; }
.donut-caption { fill: var(--color-text-2); font-size: 10.5px; font-weight: 600; }
.donut-legend { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 8px; flex: 1; min-width: 0; }
.donut-legend li { display: flex; align-items: center; gap: 7px; font-size: .8rem; color: var(--color-text-2); }
.legend-dot { width: 10px; height: 10px; border-radius: 3px; flex: none; }
.legend-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.donut-legend b { color: var(--color-text); font-variant-numeric: tabular-nums; white-space: nowrap; }
.donut-legend small { width: 34px; text-align: right; color: var(--color-text-2); }

.bar-list { display: flex; flex-direction: column; gap: 10px; padding-top: 4px; }
.bar-row { display: grid; grid-template-columns: 132px minmax(0, 1fr) 76px; align-items: center; gap: 10px; font-size: .8rem; }
.bar-label { color: var(--color-text); font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.bar-label small { display: block; color: var(--color-text-2); font-weight: 500; font-size: .68rem; margin-top: 1px; }
.bar-track { height: 14px; background: var(--color-bg-soft); border-radius: 999px; overflow: hidden; }
.bar-stack { height: 100%; display: flex; border-radius: 999px; overflow: hidden; min-width: 6px; }
.bar-stack .seg { height: 100%; display: block; }
.bar-stack .seg.remain, .bar-track .bar-fill { background: linear-gradient(90deg, #0d9488, #2dd4bf); }
.bar-stack .seg.used { background: linear-gradient(90deg, #f59e0b, #fbbf24); }
.bar-fill { height: 100%; border-radius: 999px; transition: width .5s ease; }
.bar-fill.low { background: linear-gradient(90deg, #dc2626, #f97316); }
.bar-fill.disabled { background: var(--color-text-2); opacity: .55; }
.bar-value { color: var(--color-text-2); text-align: right; font-variant-numeric: tabular-nums; white-space: nowrap; }
.bar-value b { color: var(--color-text); }
.low-tag { display: inline-block; margin-left: 4px; padding: 1px 5px; border-radius: 999px; background: var(--color-danger-soft); color: var(--color-danger); font-style: normal; font-size: .65rem; font-weight: 700; }
.empty-hint { color: var(--color-text-2); font-size: .82rem; padding: 24px 0; text-align: center; }

.chart-alerts .alert-list { list-style: none; margin: 0; padding: 0; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 9px; }
.alert-row { display: flex; align-items: flex-start; gap: 8px; padding: 9px 10px; border-radius: 12px; background: var(--color-surface-2); border: 1px solid var(--color-border); min-width: 0; }
.alert-dot { width: 8px; height: 8px; border-radius: 50%; background: var(--tone-bg, var(--color-brand)); margin-top: 5px; flex: none; box-shadow: 0 0 0 3px var(--tone-soft, var(--color-bg-soft)); }
.alert-main { min-width: 0; flex: 1; }
.alert-line { display: flex; align-items: baseline; justify-content: space-between; gap: 6px; }
.alert-line strong { font-size: .78rem; color: var(--color-text); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.alert-value { color: var(--tone-bg, var(--color-brand)); font-size: .95rem; font-variant-numeric: tabular-nums; white-space: nowrap; }
.alert-main small { display: block; margin-top: 2px; color: var(--color-text-2); font-size: .68rem; line-height: 1.35; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.status-strip { margin-top: 14px; padding-top: 12px; border-top: 1px dashed var(--color-border); }
.status-strip-head { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; font-size: .8rem; color: var(--color-text); margin-bottom: 7px; }
.status-strip-head span { color: var(--color-text-2); font-size: .74rem; }
.status-bar { display: flex; height: 11px; border-radius: 999px; overflow: hidden; background: var(--color-bg-soft); }
.status-seg { display: inline-block; height: 100%; }
.status-seg.seg-0 { background: #0d9488; }
.status-seg.seg-1 { background: #f59e0b; }
.status-seg.seg-2 { background: #6366f1; }
.status-seg.seg-3 { background: #ec4899; }
.status-seg.seg-4 { background: #14b8a6; }
.status-seg.seg-5 { background: #94a3b8; }
.status-legend { list-style: none; display: flex; flex-wrap: wrap; gap: 6px 14px; margin: 8px 0 0; padding: 0; font-size: .72rem; color: var(--color-text-2); }
.status-legend li { display: inline-flex; align-items: center; gap: 4px; }
.status-legend .status-seg { width: 8px; height: 8px; border-radius: 3px; }
.status-legend b { color: var(--color-text); }

@media (max-width: 1050px) {
  .chart-grid { grid-template-columns: minmax(0, 1fr); }
}
@media (max-width: 640px) {
  .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 9px; }
  .kpi-card { padding: 11px 12px; border-radius: 13px; }
  .kpi-value { font-size: 1.25rem; }
  .chart-card { padding: 13px 12px; border-radius: 14px; }
  .bar-row { grid-template-columns: 92px minmax(0, 1fr) 64px; gap: 6px; font-size: .73rem; }
  .chart-alerts .alert-list { grid-template-columns: minmax(0, 1fr); }
  .donut-body { flex-direction: column; align-items: stretch; }
  .donut-svg { width: 170px; margin: 0 auto; }
}
</style>
