import request from './request'

// 字段转换：后端是 content / optionA~D，页面用 title / options[]。
// 转换只放在这里，视图不用关心接口长什么样。
function fromApi(q) {
  return {
    id: q.id,
    category: q.category || '',
    title: q.content,
    options: [q.optionA, q.optionB, q.optionC, q.optionD],
    answer: q.answer
  }
}

function toApi(form) {
  const options = form.options || []
  return {
    id: form.id || undefined,
    category: form.category || 'UNCATEGORIZED',
    content: form.title,
    optionA: options[0],
    optionB: options[1],
    optionC: options[2],
    optionD: options[3],
    answer: form.answer
  }
}

const LABELS = ['A', 'B', 'C', 'D']

export function labels() {
  return LABELS.slice()
}

/** 分页 + 多条件查询：题号 / 关键词 / 分类 */
export function pageQuestions({ page = 1, pageSize = 5, id = '', keyword = '', category = '' } = {}) {
  const params = { page, pageSize }
  if (id) params.id = id
  if (keyword) params.keyword = keyword
  if (category) params.category = category

  return request.get('/questions/page', { params }).then(data => ({
    total: data.total,
    list: data.list.map(fromApi)
  }))
}

export function listQuestions(params = {}) {
  return request.get('/questions', { params }).then(rows => rows.map(fromApi))
}

export function createQuestion(form) {
  return request.post('/questions', toApi(form)).then(fromApi)
}

export function updateQuestion(id, form) {
  return request.put(`/questions/${id}`, toApi(form)).then(fromApi)
}

export function removeQuestion(id) {
  return request.delete(`/questions/${id}`)
}
