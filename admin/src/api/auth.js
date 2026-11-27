import request from './request'

// 管理端登录态：token + 当前用户信息都放 localStorage。
// 页面刷新后靠它恢复；后端每个请求都会校验这个 token。
const TOKEN_KEY = 'quiz_admin_token'
const USER_KEY = 'quiz_admin_user'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function getUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch (e) {
    return null
  }
}

export function saveLogin(data) {
  localStorage.setItem(TOKEN_KEY, data.token)
  localStorage.setItem(USER_KEY, JSON.stringify({
    id: data.id,
    username: data.username,
    role: data.role
  }))
}

export function clearLogin() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export function isAdmin() {
  const u = getUser()
  return !!u && u.role === 1
}

/**
 * 登录。
 * 后端对普通用户也会返回 200，只是 role=0——所以"只有管理员能进管理端"
 * 这一条要在这里判断：不是管理员就立刻清掉登录态并报错。
 */
export async function login(username, password) {
  // scope=admin：让后端也把一道关（普通用户会收到 invalid account）
  const data = await request.post('/auth/login', {
    username: username.trim(),
    password
  }, { params: { scope: 'admin' } })
  if (data.role !== 1) {
    clearLogin()
    const err = new Error('这个账号不是管理员，不能登录管理端')
    err.business = true
    throw err
  }
  saveLogin(data)
  return data
}

export async function logout() {
  clearLogin()
}
