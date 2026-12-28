import { createI18n } from 'vue-i18n'
import zhCN from './zh-CN'
import enUS from './en-US'

const storedLocale = localStorage.getItem('his.locale')
const locale = storedLocale === 'en-US' ? 'en-US' : 'zh-CN'

export const i18n = createI18n({
  legacy: false,
  locale,
  fallbackLocale: 'zh-CN',
  messages: {
    'zh-CN': zhCN,
    'en-US': enUS
  }
})

export function setLocale(lang: string) {
  i18n.global.locale.value = lang === 'en-US' ? 'en-US' : 'zh-CN'
  localStorage.setItem('his.locale', lang === 'en-US' ? 'en-US' : 'zh-CN')
}
