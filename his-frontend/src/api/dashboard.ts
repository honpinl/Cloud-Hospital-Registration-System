import http from './http'

export const getDashboardOverview = () => http.get('/staff/admin/dashboard/overview')
