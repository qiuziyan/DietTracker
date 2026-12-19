<template>
  <div class="login-wrap">
    <div class="login-card">
      <div class="brand">
        <div class="logo">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
            <path d="M12 21c0-6 3-11 8-13-1 7-4 11-8 13Z" />
            <path d="M12 21C12 14 8 9 4 7c0 7 3 12 8 14Z" />
          </svg>
        </div>
        <h1>DietTracker</h1>
        <p class="muted">{{ mode === 'register' ? '创建你的专属账号，开始记录饮食与身体数据' : '欢迎回来，登录继续记录' }}</p>
      </div>

      <form @submit.prevent="submit">
        <div class="field">
          <label class="label">用户名</label>
          <input class="input" v-model.trim="username" autocomplete="username" placeholder="2–32 个字符" />
        </div>
        <div class="field" style="margin-top:12px">
          <label class="label">密码</label>
          <input class="input" type="password" v-model="password" :autocomplete="mode === 'register' ? 'new-password' : 'current-password'" placeholder="至少 6 位" />
        </div>
        <div v-if="mode === 'register'" class="field" style="margin-top:12px">
          <label class="label">确认密码</label>
          <input class="input" type="password" v-model="password2" autocomplete="new-password" placeholder="再输入一次密码" />
        </div>

        <div v-if="error" class="err">{{ error }}</div>

        <button class="btn block" type="submit" :disabled="loading" style="margin-top:18px">
          {{ loading ? '请稍候…' : mode === 'register' ? '注册并进入' : '登 录' }}
        </button>
      </form>

      <p v-if="mode === 'register'" class="tip muted">单用户系统：仅可注册一个账号，注册后注册入口自动关闭</p>
      <p v-else class="tip muted">忘记密码？可在服务器上重置，或联系管理员处理</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import api, { auth } from '../api'

const router = useRouter()
const mode = ref<'login' | 'register'>('login')
const username = ref('')
const password = ref('')
const password2 = ref('')
const error = ref('')
const loading = ref(false)
const checking = ref(true)

onMounted(async () => {
  try {
    const s = (await api.authStatus()).data
    mode.value = s.registered ? 'login' : 'register'
  } catch (e) {
    mode.value = 'login'
  }
  checking.value = false
})

async function submit() {
  error.value = ''
  if (!username.value || !password.value) { error.value = '请输入用户名和密码'; return }
  if (mode.value === 'register') {
    if (username.value.length < 2 || username.value.length > 32) { error.value = '用户名长度需为 2–32 个字符'; return }
    if (password.value.length < 6) { error.value = '密码至少 6 位'; return }
    if (password.value !== password2.value) { error.value = '两次输入的密码不一致'; return }
  }
  loading.value = true
  try {
    const r = mode.value === 'register'
      ? await api.register(username.value, password.value)
      : await api.login(username.value, password.value)
    auth.setToken(r.data.token)
    router.replace('/diary')
  } catch (e: any) {
    error.value = e?.response?.data?.error || e?.response?.data?.message || '操作失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap {
  min-height: 100vh; display: flex; align-items: center; justify-content: center;
  padding: 24px 18px;
  background:
    radial-gradient(circle at 15% 10%, rgba(16, 185, 129, 0.18), transparent 42%),
    radial-gradient(circle at 90% 90%, rgba(59, 130, 246, 0.10), transparent 45%),
    var(--bg);
}
.login-card {
  width: 100%; max-width: 380px; background: var(--card); border-radius: 22px;
  padding: 30px 24px 22px; box-shadow: 0 12px 40px rgba(15, 23, 42, 0.08);
  border: 1px solid var(--line);
}
.brand { text-align: center; margin-bottom: 22px; }
.logo {
  width: 54px; height: 54px; margin: 0 auto 12px; border-radius: 16px;
  display: flex; align-items: center; justify-content: center;
  color: #fff; background: linear-gradient(135deg, #10b981, #059669);
  box-shadow: 0 8px 18px rgba(16, 185, 129, 0.32);
}
.logo svg { width: 28px; height: 28px; }
.brand h1 { font-size: 23px; font-weight: 800; letter-spacing: 0.3px; }
.brand p { margin-top: 6px; font-size: 13px; }
.btn { padding: 13px 16px; font-size: 15px; font-weight: 700; border-radius: 13px; }
.err {
  margin-top: 14px; padding: 9px 12px; border-radius: 10px; font-size: 13px;
  color: #b91c1c; background: #fef2f2; border: 1px solid #fecaca;
}
.tip { margin-top: 16px; font-size: 12px; text-align: center; line-height: 1.6; }
</style>
