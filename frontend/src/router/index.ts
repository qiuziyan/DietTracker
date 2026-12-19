import { createRouter, createWebHistory } from 'vue-router'
import { auth } from '../api'

const router = createRouter({
  history: createWebHistory('/diet/'),
  routes: [
    { path: '/', redirect: '/diary' },
    { path: '/diary', name: 'diary', component: () => import('../views/DiaryView.vue') },
    { path: '/me', name: 'me', component: () => import('../views/MeView.vue') },
    { path: '/login', name: 'login', component: () => import('../views/LoginView.vue'), meta: { public: true } },
    // 旧路由兼容
    { path: '/body', redirect: '/me' },
    { path: '/profile', redirect: '/me' },
    { path: '/:pathMatch(.*)*', redirect: '/diary' }
  ]
})

// 未登录一律进入登录页（令牌失效由接口 401 拦截兜底）
router.beforeEach((to) => {
  if (to.meta.public) {
    if (to.name === 'login' && auth.getToken()) return '/diary'
    return true
  }
  if (!auth.getToken()) return { name: 'login' }
  return true
})

export default router
