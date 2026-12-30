import http from './http'

export const staffLogin = (data: { loginName: string; password: string }) => http.post('/staff/auth/login', data)
export const staffForgotPassword = (data: { loginName: string; newPassword: string }) => http.post('/staff/auth/forgot-password', data)
export const staffMe = () => http.get('/staff/auth/me')
export const staffLogout = () => http.post('/staff/auth/logout')

export const publicRegister = (data: any) => http.post('/public/auth/register', data)
export const publicLogin = (data: { loginName: string; password: string }) => http.post('/public/auth/login', data)
export const publicForgotPassword = (data: { loginName: string; newPassword: string }) => http.post('/public/auth/forgot-password', data)
export const publicLogout = () => http.post('/public/auth/logout')

export const getProfile = () => http.get('/public/me/profile')
export const updateProfile = (data: any) => http.put('/public/me/profile', data)
export const changePassword = (data: any) => http.put('/public/me/password', data)
export const getPreferences = () => http.get('/public/me/preferences')
export const updatePreferences = (data: any) => http.put('/public/me/preferences', data)
