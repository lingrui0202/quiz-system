import axios from 'axios'

// 统一的 axios 实例。
// baseURL 用相对路径 /api：部署时由 Nginx 把 /api 反代到 Java 后端。
const request = axios.create({
  baseURL: '/api',
  timeout: 8000
})

const TOKEN_KEY = 'quiz_admin_token'

// 每个请求自动带上 token
request.interceptors.request.use(config => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

// 把 data 直接剥出来，页面里就不用每处都写 res.data.data
request.interceptors.response.use(
  response => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) {
        return body.data
      }
      const err = new Error(body.message || '接口返回失败')
      err.business = true
      return Promise.reject(err)
    }
    return body
  },
  error => {
    const data = error.response && error.response.data
    const status = error.response && error.response.status

    // 401：token 没了或过期，回登录页
    if (status === 401 && location.hash.indexOf('/login') === -1) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem('quiz_admin_user')
      location.hash = '#/login'
    }

    // 把 axios 的英文原文换成看得懂的话：老师看到的是"连不上后端"而不是 "status code 502"
    let message
    if (data && data.message) {
      message = data.message
    } else if (error.code === 'ECONNABORTED') {
      message = '请求超时，后端可能还没起完'
    } else if (!error.response) {
      message = '连不上后端，请确认服务已启动'
    } else if (status >= 500) {
      message = '后端返回 ' + status + '，可能还在启动中，稍等再试'
    } else {
      message = error.message || '网络请求失败'
    }
    const err = new Error(message)
    if (status >= 400 && status < 500 && data && data.code === 1) {
      err.business = true
    }
    return Promise.reject(err)
  }
)

export default request
