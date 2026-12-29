import { defineStore } from 'pinia'
import { listPublicHospitals, type Hospital } from '../api/hospital'

const STORAGE_KEY = 'his.public.hospitalId'
let inflight: Promise<Hospital[]> | null = null

function readStoredId(): number | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    const id = raw ? Number(raw) : NaN
    return Number.isFinite(id) && id > 0 ? id : null
  } catch {
    return null
  }
}

function defaultHospital(list: Hospital[]): Hospital | null {
  if (!list.length) return null
  return list.reduce((best, item) => {
    if (item.displayOrder < best.displayOrder) return item
    if (item.displayOrder === best.displayOrder && item.id < best.id) return item
    return best
  }, list[0])
}

export const useHospitalStore = defineStore('hospital', {
  state: () => ({
    list: [] as Hospital[],
    loaded: false,
    loading: false,
    selectedId: readStoredId()
  }),
  getters: {
    /** 用户显式选择的院区；未选择时默认主院区（displayOrder 最小），保持旧流程与测试兼容。 */
    selected(state): Hospital | null {
      return state.list.find((h) => h.id === state.selectedId) || defaultHospital(state.list)
    },
    /** 仅用户显式选择过的院区 id（用于“当前院区”标记）。 */
    explicitSelectedId(state): number | null {
      return state.list.some((h) => h.id === state.selectedId) ? state.selectedId : null
    }
  },
  actions: {
    async ensureLoaded(force = false): Promise<Hospital[]> {
      if (this.loaded && !force) return this.list
      if (inflight && !force) return inflight
      this.loading = true
      const request = listPublicHospitals()
        .then((res: any) => {
          const list = (res?.list || []) as Hospital[]
          this.list = list
          this.loaded = true
          return list
        })
        .finally(() => {
          this.loading = false
          if (inflight === request) inflight = null
        })
      inflight = request
      return request
    },
    selectHospital(hospital: Hospital) {
      this.selectedId = hospital.id
      if (!this.list.some((h) => h.id === hospital.id)) {
        this.list = [...this.list, hospital]
      }
      try {
        localStorage.setItem(STORAGE_KEY, String(hospital.id))
      } catch {
        // 浏览器禁用本地存储时仍保留当前会话内的选择
      }
    },
    setList(list: Hospital[]) {
      this.list = list
      this.loaded = true
    }
  }
})
