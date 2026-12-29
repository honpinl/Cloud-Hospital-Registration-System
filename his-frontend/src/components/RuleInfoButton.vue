<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { p1bPolicy, p1bRuleLines, p1bRuleTitle, type P1bRuleKind } from '../utils/p1bRules'
import { activeRuleTip, closeRuleTip, toggleRuleTip } from '../utils/ruleTipState'

const props = withDefaults(defineProps<{ kind: P1bRuleKind; label?: string; testId?: string }>(), { label: '规则说明', testId: undefined })
const owner = Symbol('rule-tip')
const root = ref<HTMLElement | null>(null)
const open = computed(() => activeRuleTip.value === owner)
const lines = computed(() => p1bRuleLines(props.kind, p1bPolicy.value))
const title = computed(() => p1bRuleTitle(props.kind))

function onPointerDown(event: PointerEvent) {
  if (!open.value) return
  const target = event.target
  if (target instanceof Node && root.value?.contains(target)) return
  closeRuleTip(owner)
}

function onKeydown(event: KeyboardEvent) {
  if (event.key !== 'Escape' || !open.value) return
  closeRuleTip(owner)
  const trigger = root.value?.querySelector<HTMLButtonElement>('.rule-tip-btn')
  trigger?.focus()
}

function detachGlobalListeners() {
  document.removeEventListener('pointerdown', onPointerDown, true)
  document.removeEventListener('keydown', onKeydown, true)
}

watch(open, (isOpen) => {
  detachGlobalListeners()
  if (isOpen) {
    document.addEventListener('pointerdown', onPointerDown, true)
    document.addEventListener('keydown', onKeydown, true)
  }
})

onBeforeUnmount(() => {
  detachGlobalListeners()
  closeRuleTip(owner)
})
</script>

<template>
  <span ref="root" class="rule-tip">
    <button type="button" class="rule-tip-btn" aria-haspopup="dialog" :aria-expanded="open" :aria-controls="`rule-${kind}-${testId || 'info'}`" :title="title" :data-testid="testId || `rule-tip-${kind}`" @click="toggleRuleTip(owner)">ⓘ {{ label }}</button>
    <div v-if="open" :id="`rule-${kind}-${testId || 'info'}`" class="rule-tip-panel" role="dialog" aria-modal="false" :aria-label="title" :data-testid="`${testId || `rule-tip-${kind}`}-panel`">
      <div class="rule-tip-head"><strong>{{ title }}</strong><button type="button" aria-label="关闭规则说明" @click="closeRuleTip(owner)">×</button></div>
      <ul><li v-for="(line, i) in lines" :key="i">{{ line }}</li></ul>
      <div class="rule-tip-pill">教学候选 · 规则来自当前后端生效配置</div>
    </div>
  </span>
</template>

<style scoped>
.rule-tip { position: relative; display: inline-block; vertical-align: middle; }
.rule-tip-btn { border: 1px solid var(--color-border); border-radius: 999px; background: var(--color-surface-2); color: var(--color-brand-ink); padding: 3px 10px; font-size: .78em; line-height: 1.6; font-weight: 700; cursor: pointer; white-space: nowrap; }
.rule-tip-btn:hover, .rule-tip-btn[aria-expanded="true"] { border-color: var(--color-brand); color: var(--color-brand); }
.rule-tip-panel { position: absolute; z-index: 80; top: calc(100% + 6px); left: 0; width: min(430px, calc(100vw - 44px)); padding: 14px 16px; border: 1px solid var(--color-border); border-radius: 12px; background: var(--color-surface); color: var(--color-text); box-shadow: 0 12px 34px rgba(0,0,0,.22); text-align: left; font-size: .86rem; line-height: 1.7; white-space: normal; }
.rule-tip-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 6px; }
.rule-tip-head strong { color: var(--color-text); font-size: 1em; }
.rule-tip-head button { border: 0; background: transparent; color: var(--color-text-2); font-size: 1.3em; line-height: 1; cursor: pointer; padding: 2px 5px; }
.rule-tip-panel ul { margin: 0; padding-left: 1.2em; }
.rule-tip-panel li { margin: 4px 0; }
.rule-tip-pill { margin-top: 8px; padding-top: 7px; border-top: 1px dashed var(--color-border); color: var(--color-text-2); font-size: .82em; }
@media (max-width: 640px) {
  /* 窄屏改用单张底部说明卡，避免贴近右侧的按钮把浮层顶出屏幕。 */
  .rule-tip-panel { position: fixed; left: 12px; right: 12px; bottom: 12px; top: auto; width: auto; max-height: min(70vh, 480px); overflow-y: auto; overscroll-behavior: contain; }
}
</style>
