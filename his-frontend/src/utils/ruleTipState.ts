import { shallowRef } from 'vue'

/**
 * 同一个页面只允许一个规则说明浮层处于打开状态。
 * 用组件自己的 Symbol 作为所有者标识，不依赖 kind/testId（同一 kind 可在页面出现多次）。
 */
export const activeRuleTip = shallowRef<symbol | null>(null)

export function toggleRuleTip(owner: symbol) {
  activeRuleTip.value = activeRuleTip.value === owner ? null : owner
}

export function closeRuleTip(owner?: symbol) {
  if (owner === undefined || activeRuleTip.value === owner) {
    activeRuleTip.value = null
  }
}
