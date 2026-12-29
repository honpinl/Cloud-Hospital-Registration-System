import http from './http'

export const listRoles = () => http.get('/staff/admin/roles')
export const updateRoleMenus = (id: number, data: any) => http.put(`/staff/admin/roles/${id}/menus`, data)
export const listDepartments = () => http.get('/staff/admin/departments')
export const listStaffAccounts = (params: any) => http.get('/staff/admin/staff-accounts', { params })
export const createStaffAccount = (data: any) => http.post('/staff/admin/staff-accounts', data)
export const updateStaffAccount = (id: number, data: any) => http.put(`/staff/admin/staff-accounts/${id}`, data)
export const resetStaffPassword = (id: number, data: any) => http.post(`/staff/admin/staff-accounts/${id}/reset-password`, data)
export const listBusinessLogs = (params: any) => http.get('/staff/admin/business-logs', { params })
export const listAdminSchedules = (params: any) => http.get('/staff/admin/schedules', { params })
export const createAdminSchedule = (data: any) => http.post('/staff/admin/schedules', data)
export const adjustAdminScheduleSlots = (id: number, data: any) => http.put(`/staff/admin/schedules/${id}/slots`, data)
export const changeAdminScheduleStatus = (id: number, data: any) => http.put(`/staff/admin/schedules/${id}/status`, data)
