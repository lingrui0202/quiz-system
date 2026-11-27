// 用户端公共逻辑：token 存取 + 带鉴权的 fetch
// 管理端走后端 /api，部署时由 Nginx 把 /api 反代到 Java 服务

const TOKEN_KEY = 'quiz_token'
const USER_KEY = 'quiz_user'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function getUser() {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw)
  } catch (e) {
    return null
  }
}

export function saveLogin(data) {
  if (data.token) localStorage.setItem(TOKEN_KEY, data.token)
  localStorage.setItem(USER_KEY, JSON.stringify({ id: data.id, username: data.username, role: data.role }))
}

export function logout() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  location.href = 'login.html'
}

/** 统一请求：自动带 Bearer，401 就回登录页 */
export async function api(path, options = {}) {
  const token = getToken()
  const headers = Object.assign({ 'Content-Type': 'application/json' }, options.headers || {})
  if (token) headers.Authorization = 'Bearer ' + token

  const res = await fetch('/api' + path, Object.assign({}, options, { headers }))

  if (res.status === 401) {
    logout()
    throw new Error('登录已过期，请重新登录')
  }

  let body = null
  try {
    body = await res.json()
  } catch (e) {
    throw new Error('服务端返回格式不对')
  }

  if (body.code !== 0) {
    throw new Error(body.message || '请求失败')
  }
  return body.data
}

/** 没登录就跳走，页面开头调用 */
export function requireLogin() {
  if (!getToken()) {
    location.href = 'login.html'
    return false
  }
  return true
}

/** 顶栏：显示当前用户 + 退出按钮 */
export function renderUserBar(mountId) {
  const el = document.getElementById(mountId)
  if (!el) return
  const u = getUser()
  el.innerHTML = u
    ? '<span class="who">' + escapeHtml(u.username) + '</span><a href="#" id="btn-logout">退出</a>'
    : '<a href="login.html">登录</a>'
  const btn = document.getElementById('btn-logout')
  if (btn) {
    btn.addEventListener('click', function (e) {
      e.preventDefault()
      logout()
    })
  }
}

export function escapeHtml(s) {
  return String(s == null ? '' : s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}
