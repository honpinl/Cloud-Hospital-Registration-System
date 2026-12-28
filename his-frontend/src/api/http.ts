import axios from 'axios'

const http = axios.create({ baseURL: '/api', timeout: 30000 })

export interface RestBean<T = any> {
  list: T[]
  totalCount: number
  msg: string
  status: number
}

http.interceptors.request.use((config) => {
  const url = config.url || ''
  const isStaff = url.startsWith('/staff')
  const token = sessionStorage.getItem(isStaff ? 'his.staff.token' : 'his.public.token')
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = `Bearer ${token}`
  }
  config.headers = config.headers || {}
  config.headers['Accept-Language'] = localStorage.getItem('his.locale') || 'zh-CN'
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body.status === 'number' && body.status !== 200) {
      if (body.status === 401) {
        const url = response.config.url || ''
        if (url.startsWith('/staff')) {
          sessionStorage.removeItem('his.staff.token')
          sessionStorage.removeItem('his.staff.user')
        } else {
          sessionStorage.removeItem('his.public.token')
          sessionStorage.removeItem('his.public.account')
        }
      }
      return Promise.reject(new Error(body.msg || 'Error'))
    }
    return body
  },
  (error) => {
    const msg = error?.response?.data?.msg || error?.message || 'Network error'
    return Promise.reject(new Error(msg))
  }
)

export default http
