import Vue from 'vue'
import VueRouter from 'vue-router'
import { getToken, isAdmin } from '@/api/auth'

Vue.use(VueRouter)

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    redirect: '/user'
  },
  {
    path: '/question',
    name: 'question',
    component: () => import('../views/QuestionView.vue')
  },
  {
    path: '/user',
    name: 'user',
    component: () => import('../views/UserView.vue')
  }
]

const router = new VueRouter({
  routes
})

// 全局守卫：没登录跳登录页；登录了但不是管理员也踢回去
router.beforeEach((to, from, next) => {
  if (to.meta.public) {
    return next()
  }
  if (!getToken()) {
    return next({ path: '/login', query: { redirect: to.fullPath } })
  }
  if (!isAdmin()) {
    return next({ path: '/login' })
  }
  next()
})

export default router
