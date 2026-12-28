import { defineStore } from 'pinia'

function readJson(key: string) {
  try {
    const raw = sessionStorage.getItem(key)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    publicToken: sessionStorage.getItem('his.public.token') || '',
    publicAccount: readJson('his.public.account'),
    staffToken: sessionStorage.getItem('his.staff.token') || '',
    staffUser: readJson('his.staff.user')
  }),
  getters: {
    isPublic: (state) => !!state.publicToken && !!state.publicAccount,
    isStaff: (state) => !!state.staffToken && !!state.staffUser,
    roleCode: (state) => state.staffUser?.roleCode || '',
    menus: (state): string[] => state.staffUser?.menus || []
  },
  actions: {
    setPublicLogin(token: string, account: any) {
      this.publicToken = token
      this.publicAccount = account
      sessionStorage.setItem('his.public.token', token)
      sessionStorage.setItem('his.public.account', JSON.stringify(account))
    },
    setPublicAccount(account: any) {
      this.publicAccount = account
      sessionStorage.setItem('his.public.account', JSON.stringify(account))
    },
    clearPublic() {
      this.publicToken = ''
      this.publicAccount = null
      sessionStorage.removeItem('his.public.token')
      sessionStorage.removeItem('his.public.account')
    },
    setStaffLogin(token: string, user: any) {
      this.staffToken = token
      this.staffUser = user
      sessionStorage.setItem('his.staff.token', token)
      sessionStorage.setItem('his.staff.user', JSON.stringify(user))
    },
    clearStaff() {
      this.staffToken = ''
      this.staffUser = null
      sessionStorage.removeItem('his.staff.token')
      sessionStorage.removeItem('his.staff.user')
    }
  }
})

export function defaultStaffPath(menus: string[]): string {
  if (menus.includes('cashier.schedules')) return '/staff/cashier/schedules'
  if (menus.includes('admin.staff')) return '/staff/admin/staff'
  if (menus.includes('tech.workbench')) return '/staff/tech/workbench'
  if (menus.includes('doctor.workbench')) return '/staff/doctor/workbench'
  if (menus.includes('pharmacy.workbench')) return '/staff/pharmacy/workbench'
  return '/staff/placeholder'
}
