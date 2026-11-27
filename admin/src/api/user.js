import request from './request'

// 字段转换：后端是 username / userRole，页面用 name / role。密码只往上传，从不往下读。
function fromApi(u) {
  return {
    id: u.id,
    name: u.username,
    email: u.email || '',
    role: u.userRole == null ? 0 : u.userRole,
    date: (u.createdAt || '').slice(0, 10)
  }
}

function toApi(form) {
  return {
    username: form.name,
    password: form.password || '',
    email: form.email || null,
    userRole: form.role == null ? 0 : form.role
  }
}

/**
 * 分页 + 多条件查询。
 * 后端连不上就让错误往上抛——页面会提示“连不上后端”，
 * 不再用内存里的假数据顶着（那样会让人以为数据还在）。
 */
export function pageUsers({
  page = 1,
  pageSize = 5,
  username = '',
  email = '',
  role = '',
  dateFrom = '',
  dateTo = ''
} = {}) {
  const params = { page, pageSize }
  if (username) params.username = username
  if (email) params.email = email
  if (role === 0 || role === 1) params.role = role
  if (dateFrom) params.dateFrom = dateFrom
  if (dateTo) params.dateTo = dateTo

  return request.get('/users/page', { params }).then(data => ({
    total: data.total,
    list: data.list.map(fromApi)
  }))
}

/** 不分页的全量（备用） */
export function listUsers() {
  return request.get('/users').then(rows => rows.map(fromApi))
}

/**
 * 新增用户（管理端）。
 * 走 /users/admin：这个接口允许指定角色，用户端的注册接口一律落成普通用户。
 */
export function createUser(form) {
  return request.post('/users/admin', toApi(form)).then(fromApi)
}

/** 修改用户：密码留空表示不改 */
export function updateUser(id, form) {
  return request.put(`/users/${id}`, toApi(form)).then(fromApi)
}

/** 重置密码为 123456 */
export function resetPassword(id) {
  return request.post(`/users/${id}/reset-password`)
}

export function removeUser(id) {
  return request.delete(`/users/${id}`)
}
