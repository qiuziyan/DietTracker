<template>
  <div class="page">
    <header class="page-head">
      <h1>我的数据</h1>
      <p class="muted">个人档案 · 营养目标 · 身体围度</p>
    </header>

    <!-- 个人档案 -->
    <section class="card">
      <div class="card-head">
        <span class="card-title">个人档案</span>
        <span v-if="bmi" class="chip num">BMI {{ bmi }} · {{ bmiLabel }}</span>
      </div>
      <div class="grid-2">
        <div class="field">
          <label class="label">性别</label>
          <select class="input" v-model="profile.gender"><option value="男">男</option><option value="女">女</option></select>
        </div>
        <div class="field">
          <label class="label">出生日期</label>
          <input class="input num" type="date" v-model="profile.birthDate" />
        </div>
        <div class="field">
          <label class="label">身高 (cm)</label>
          <input class="input num" type="number" step="0.5" v-model="profile.heightCm" />
        </div>
        <div class="field">
          <label class="label">当前体重 (kg)</label>
          <input class="input num" type="number" step="0.1" v-model="profile.weightKg" />
        </div>
      </div>
      <div class="field" style="margin-top:12px">
        <label class="label">活动水平</label>
        <select class="input" v-model="profile.activityLevel">
          <option value="sedentary">久坐少动（办公室 / 几乎不运动）</option>
          <option value="light">轻度活动（每周运动 1–3 次）</option>
          <option value="moderate">中度活动（每周运动 3–5 次）</option>
          <option value="active">高度活动（每周运动 6–7 次）</option>
        </select>
      </div>
      <button class="btn block" style="margin-top:16px" @click="saveProfile">保存档案</button>
    </section>

    <!-- 每日营养目标 -->
    <section class="card">
      <div class="card-head">
        <span class="card-title">每日营养目标</span>
        <button class="link-btn" @click="autoTarget">根据档案自动计算</button>
      </div>

      <div class="kcal-box">
        <div>
          <div class="kcal-label">每日总热量</div>
          <div class="kcal-val num">{{ computedCalories }}<span> kcal</span></div>
        </div>
        <div class="kcal-tip">由三大营养素自动换算<br />蛋白×4 + 碳水×4 + 脂肪×9</div>
      </div>
      <div v-if="meta" class="meta-line muted num">基础代谢 {{ meta.bmr }} kcal · 每日总消耗 {{ meta.tdee }} kcal</div>

      <div class="grid-2">
        <div class="field">
          <label class="label"><span class="dot" style="background: var(--protein)"></span>蛋白质 (g)</label>
          <input class="input num" type="number" step="0.1" v-model="target.protein" />
        </div>
        <div class="field">
          <label class="label"><span class="dot" style="background: var(--fat)"></span>脂肪 (g)</label>
          <input class="input num" type="number" step="0.1" v-model="target.fat" />
        </div>
        <div class="field">
          <label class="label"><span class="dot" style="background: var(--carbs)"></span>碳水 (g)</label>
          <input class="input num" type="number" step="0.1" v-model="target.carbs" />
        </div>
        <div class="field">
          <label class="label"><span class="dot" style="background: var(--fiber)"></span>膳食纤维 (g)</label>
          <input class="input num" type="number" step="0.1" v-model="target.fiber" />
        </div>
      </div>
      <button class="btn block" style="margin-top:16px" @click="saveTarget">保存目标</button>
    </section>

    <!-- 身体记录 -->
    <section class="card">
      <div class="card-head">
        <span class="card-title">身体记录</span>
        <input class="input date-mini num" type="date" v-model="form.date" @change="loadBodyDate" />
      </div>
      <div class="grid-2">
        <div class="field"><label class="label">体重 (kg)</label><input class="input num" type="number" step="0.1" v-model="form.weight" /></div>
        <div class="field"><label class="label">腰围 (cm)</label><input class="input num" type="number" step="0.1" v-model="form.waist" /></div>
        <div class="field"><label class="label">胸围 (cm)</label><input class="input num" type="number" step="0.1" v-model="form.chest" /></div>
        <div class="field"><label class="label">臀围 (cm)</label><input class="input num" type="number" step="0.1" v-model="form.hip" /></div>
        <div class="field"><label class="label">臂围 (cm)</label><input class="input num" type="number" step="0.1" v-model="form.arm" /></div>
        <div class="field"><label class="label">大腿围 (cm)</label><input class="input num" type="number" step="0.1" v-model="form.thigh" /></div>
        <div class="field"><label class="label">小腿围 (cm)</label><input class="input num" type="number" step="0.1" v-model="form.calf" /></div>
      </div>
      <button class="btn block" style="margin-top:16px" @click="saveBody">保存身体数据</button>

      <div class="history">
        <div class="history-title muted">近 30 天</div>
        <div v-if="!history.length" class="muted" style="padding:6px 0">暂无记录</div>
        <div v-for="m in history" :key="m.date" class="h-item">
          <div class="h-top">
            <span class="h-date num">{{ m.date.slice(5) }}</span>
            <span class="h-weight num">{{ m.weight != null ? m.weight + ' kg' : '--' }}</span>
          </div>
          <div class="h-sub num">
            腰 {{ m.waist ?? '--' }} · 胸 {{ m.chest ?? '--' }} · 臀 {{ m.hip ?? '--' }}
            <template v-if="m.arm != null || m.thigh != null || m.calf != null">
              · 臂 {{ m.arm ?? '--' }} · 腿 {{ m.thigh ?? '--' }} · 小腿 {{ m.calf ?? '--' }}
            </template>
          </div>
        </div>
      </div>
    </section>

    <!-- 账号 -->
    <section class="card">
      <div class="card-head">
        <span class="card-title">账号</span>
        <span class="muted num">{{ username }}</span>
      </div>
      <div class="field">
        <label class="label">原密码</label>
        <input class="input" type="password" v-model="pwd.old" autocomplete="current-password" placeholder="输入当前密码" />
      </div>
      <div class="grid-2" style="margin-top:12px">
        <div class="field"><label class="label">新密码</label><input class="input" type="password" v-model="pwd.n1" autocomplete="new-password" placeholder="至少 6 位" /></div>
        <div class="field"><label class="label">确认新密码</label><input class="input" type="password" v-model="pwd.n2" autocomplete="new-password" placeholder="再输入一次" /></div>
      </div>
      <div class="pwd-actions">
        <button class="btn block" @click="changePassword">修改密码</button>
        <button class="btn ghost block" @click="logout">退出登录</button>
      </div>
    </section>

    <!-- AI 状态 -->
    <section class="card ai-card">
      <span class="ai-dot" :class="{ on: aiEnabled }"></span>
      <div>
        <div class="ai-title">AI 识别 · DeepSeek</div>
        <div class="muted">{{ aiEnabled ? '已连接，照片识别与文字 / 语音解析可用' : '未配置 API Key，照片识别不可用（文字 / 语音走内置规则）' }}</div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import api, { auth, BodyMetric, Target } from '../api'

function fmtDate(d: Date) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
const today = fmtDate(new Date())

const profile = reactive<any>({
  gender: '男', birthDate: '1996-01-01', heightCm: 180, weightKg: 76, activityLevel: 'light'
})
const target = reactive<any>({ calories: null, protein: null, fat: null, carbs: null, fiber: null })
const meta = ref<{ bmr: number; tdee: number } | null>(null)
const aiEnabled = ref(false)
const history = ref<BodyMetric[]>([])
const form = reactive<any>({
  date: today, weight: null, waist: null, chest: null, hip: null, arm: null, thigh: null, calf: null
})

function numOrNull(v: any): number | null {
  if (v === '' || v === null || v === undefined) return null
  const n = Number(v)
  return isNaN(n) ? null : n
}

/** 每日总热量 = 蛋白×4 + 碳水×4 + 脂肪×9（自动换算，不可手填） */
const computedCalories = computed(() => {
  const p = Number(target.protein) || 0
  const c = Number(target.carbs) || 0
  const f = Number(target.fat) || 0
  const kcal = p * 4 + c * 4 + f * 9
  return kcal > 0 ? Math.round(kcal) : 0
})

const bmi = computed(() => {
  const h = Number(profile.heightCm), w = Number(profile.weightKg)
  if (!h || !w) return null
  return Math.round(w / Math.pow(h / 100, 2) * 10) / 10
})
const bmiLabel = computed(() => {
  const b = bmi.value
  if (b == null) return ''
  if (b < 18.5) return '偏瘦'
  if (b < 24) return '正常'
  if (b < 28) return '偏胖'
  return '肥胖'
})

async function loadProfile() {
  try {
    const p = (await api.getProfile()).data
    if (p) Object.assign(profile, {
      gender: p.gender ?? profile.gender,
      birthDate: p.birthDate ?? profile.birthDate,
      heightCm: p.heightCm ?? profile.heightCm,
      weightKg: p.weightKg ?? profile.weightKg,
      activityLevel: p.activityLevel ?? profile.activityLevel
    })
  } catch (e) { console.error(e) }
}
async function loadTarget() {
  try {
    const t = (await api.getTarget(today)).data
    if (t) Object.assign(target, {
      calories: t.calories, protein: t.protein, fat: t.fat, carbs: t.carbs, fiber: t.fiber
    })
  } catch (e) { console.error(e) }
}
async function loadBody() {
  try {
    const r = await api.getBody(form.date)
    if (r.data) Object.assign(form, {
      date: r.data.date ?? form.date,
      weight: r.data.weight, waist: r.data.waist, chest: r.data.chest, hip: r.data.hip,
      arm: r.data.arm, thigh: r.data.thigh, calf: r.data.calf
    })
  } catch (e) { console.error(e) }
  const end = new Date()
  const start = new Date(Date.now() - 30 * 86400000)
  try {
    history.value = (await api.bodyRange(fmtDate(start), fmtDate(end))).data
  } catch (e) { console.error(e) }
}
function loadBodyDate() { loadBody() }

async function saveProfile() {
  try {
    await api.saveProfile({
      gender: profile.gender,
      birthDate: profile.birthDate,
      heightCm: numOrNull(profile.heightCm),
      weightKg: numOrNull(profile.weightKg),
      activityLevel: profile.activityLevel
    })
    alert('档案已保存')
  } catch (e: any) {
    alert(e?.response?.data?.message || '保存失败')
  }
}

async function autoTarget() {
  try {
    const r = await api.defaultTarget()
    if (r.data.error) { alert(r.data.error); return }
    meta.value = { bmr: r.data.bmr, tdee: r.data.tdee }
    const t = r.data.target
    const r1 = (v: any) => v == null ? null : Math.round(Number(v) * 10) / 10
    target.protein = r1(t.protein)
    target.fat = r1(t.fat)
    target.carbs = r1(t.carbs)
    target.fiber = r1(t.fiber)
    target.calories = computedCalories.value
  } catch (e: any) {
    alert('自动计算失败，请先保存档案')
  }
}

async function saveTarget() {
  try {
    await api.saveTarget(today, {
      calories: computedCalories.value,
      protein: numOrNull(target.protein),
      fat: numOrNull(target.fat),
      carbs: numOrNull(target.carbs),
      fiber: numOrNull(target.fiber)
    })
    target.calories = computedCalories.value
    alert('目标已保存')
  } catch (e: any) {
    alert(e?.response?.data?.message || '保存失败')
  }
}

async function saveBody() {
  try {
    await api.saveBody({
      date: form.date,
      weight: numOrNull(form.weight), waist: numOrNull(form.waist), chest: numOrNull(form.chest),
      hip: numOrNull(form.hip), arm: numOrNull(form.arm), thigh: numOrNull(form.thigh), calf: numOrNull(form.calf)
    })
    await loadBody()
    alert('已保存')
  } catch (e: any) {
    alert(e?.response?.data?.message || '保存失败')
  }
}

onMounted(async () => {
  await Promise.all([loadProfile(), loadTarget(), loadBody()])
  try { aiEnabled.value = (await api.aiStatus()).data.aiEnabled } catch (e) {}
  try {
    const s = (await api.authStatus()).data
    username.value = s.username || ''
  } catch (e) {}
})

// 账号
const username = ref('')
const pwd = reactive({ old: '', n1: '', n2: '' })
async function changePassword() {
  if (!pwd.old || !pwd.n1) { alert('请填写原密码和新密码'); return }
  if (pwd.n1.length < 6) { alert('新密码至少 6 位'); return }
  if (pwd.n1 !== pwd.n2) { alert('两次输入的新密码不一致'); return }
  try {
    await api.changePassword(pwd.old, pwd.n1)
    alert('密码已修改，请重新登录')
    auth.clear()
    location.href = '/diet/login'
  } catch (e: any) {
    alert(e?.response?.data?.error || '修改失败')
  }
}
async function logout() {
  if (!confirm('确定退出登录？')) return
  try { await api.logout() } catch (e) {}
  auth.clear()
  location.href = '/diet/login'
}
</script>

<style scoped>
.page-head { padding: 10px 4px 16px; }
.page-head h1 { font-size: 24px; font-weight: 800; letter-spacing: 0.3px; }
.page-head p { margin-top: 4px; font-size: 13px; }

.kcal-box {
  display: flex; align-items: center; justify-content: space-between; gap: 12px;
  padding: 14px 16px; border-radius: 14px; margin-bottom: 12px;
  background: linear-gradient(135deg, #ecfdf5 0%, #f0fdfa 100%);
}
.kcal-label { font-size: 12.5px; color: var(--text-2); font-weight: 500; }
.kcal-val { font-size: 30px; font-weight: 800; color: var(--primary-600); line-height: 1.25; margin-top: 2px; }
.kcal-val span { font-size: 13px; font-weight: 600; color: var(--text-2); margin-left: 2px; }
.kcal-tip { font-size: 11.5px; color: var(--text-3); text-align: right; line-height: 1.6; }
.meta-line { margin: -4px 0 14px 2px; font-size: 12.5px; }

.date-mini { width: 140px; padding: 7px 10px; font-size: 13px; border-radius: 10px; }

.history { margin-top: 18px; padding-top: 14px; border-top: 1px solid var(--line); }
.history-title { margin-bottom: 8px; font-weight: 600; }
.h-item {
  padding: 10px 12px; border-radius: 12px; background: #fafbfc; margin-bottom: 6px;
}
.h-top { display: flex; align-items: baseline; justify-content: space-between; }
.h-date { font-size: 13px; color: var(--text-3); font-weight: 600; }
.h-weight { font-size: 15px; font-weight: 700; color: var(--text); }
.h-sub { margin-top: 3px; font-size: 12px; color: var(--text-3); }

.pwd-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-top: 16px; }
.btn.ghost { background: #fff; color: #b91c1c; border: 1px solid #fecaca; }
.ai-card { display: flex; align-items: center; gap: 10px; padding: 14px 18px; }
.ai-dot {
  width: 10px; height: 10px; border-radius: 50%; background: #cbd5e1; flex-shrink: 0;
}
.ai-dot.on { background: var(--primary); box-shadow: 0 0 0 4px rgba(16, 185, 129, 0.18); }
.ai-title { font-size: 14px; font-weight: 700; margin-bottom: 1px; }
</style>
