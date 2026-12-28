import { defineStore } from 'pinia'
import { getPreferences, updatePreferences } from '../api/auth'
import { useAuthStore } from './auth'

export const PREFERENCE_STORAGE_KEY = 'his.portal.preferences.v1'

export interface DisplayPreference {
  language: string
  theme: string
  fontSize: string
  elderlyMode: boolean
}

const defaults: DisplayPreference = {
  language: 'zh-CN',
  theme: 'light',
  fontSize: 'standard',
  elderlyMode: false
}

export const usePreferenceStore = defineStore('preference', {
  state: (): DisplayPreference & { synced: boolean } => ({ ...defaults, synced: false }),
  actions: {
    applyDom() {
      const root = document.documentElement
      root.setAttribute('data-theme', this.theme)
      root.setAttribute('data-font-size', this.fontSize)
      root.setAttribute('lang', this.language)
      root.classList.toggle('elder-mode', this.elderlyMode)
      localStorage.setItem('his.locale', this.language)
    },
    assignPreference(pref: Partial<DisplayPreference> | null | undefined) {
      if (!pref) return
      this.language = pref.language === 'en-US' ? 'en-US' : 'zh-CN'
      this.theme = pref.theme === 'dark' ? 'dark' : 'light'
      this.fontSize = ['standard', 'large', 'extra_large'].includes(pref.fontSize || '') ? (pref.fontSize as string) : 'standard'
      this.elderlyMode = !!pref.elderlyMode
      this.applyDom()
    },
    persistLocal() {
      localStorage.setItem(PREFERENCE_STORAGE_KEY, JSON.stringify({
        language: this.language,
        theme: this.theme,
        fontSize: this.fontSize,
        elderlyMode: this.elderlyMode
      }))
    },
    loadLocal() {
      const token = localStorage.getItem('his.locale')
      const raw = localStorage.getItem(PREFERENCE_STORAGE_KEY)
      if (raw) {
        try {
          this.assignPreference(JSON.parse(raw))
          return
        } catch {
          // ignore corrupted local preference
        }
      }
      if (token === 'en-US') {
        this.language = 'en-US'
      }
      this.applyDom()
    },
    applyAccountPreference(pref: Partial<DisplayPreference> | null | undefined) {
      this.assignPreference(pref)
      this.persistLocal()
      this.synced = true
    },
    async loadFromServer() {
      const auth = useAuthStore()
      if (!auth.isPublic) return
      const res: any = await getPreferences()
      if (res.list && res.list.length) {
        this.applyAccountPreference(res.list[0])
      }
    },
    async save() {
      this.applyDom()
      const auth = useAuthStore()
      if (auth.isPublic) {
        const res: any = await updatePreferences({
          language: this.language,
          theme: this.theme,
          fontSize: this.fontSize,
          elderlyMode: this.elderlyMode
        })
        if (res.list && res.list.length) {
          this.assignPreference(res.list[0])
        }
        this.persistLocal()
        this.synced = true
        return 'server'
      }
      this.persistLocal()
      return 'local'
    }
  }
})
