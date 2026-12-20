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
      <div class="target-hint">
        <template v-if="targetDate && targetDate !== today">沿用 {{ targetDate.slice(5) }} 设置的目标 · 每天自动继承，无需重复填写</template>
        <template v-else-if="targetDate">今日目标已生效 · 之后每天自动继承</template>
        <template v-else>设置一次即可，之后每天自动沿用上一日目标</template>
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

      <div class="trend">
        <div class="trend-head">
          <span class="trend-title">变化曲线</span>
          <span v-if="chartStats" class="muted num">共 {{ chartStats.count }} 次记录</span>
        </div>
        <div class="metric-tabs">
          <button v-for="m in metricDefs" :key="m.key" class="metric-tab" :class="{ active: activeMetric === m.key }" @click="activeMetric = m.key">{{ m.label }}</button>
        </div>
        <div v-if="!chartGeom" class="trend-empty muted">暂无{{ activeMetricDef.label }}记录</div>
        <template v-else>
          <div class="trend-stat">
            <span class="trend-val num">{{ chartStats!.latest }}<em>{{ activeMetricDef.unit }}</em></span>
            <span v-if="chartStats!.change != null" class="trend-delta num">较首次 {{ chartStats!.change > 0 ? '+' : '' }}{{ chartStats!.change }} {{ activeMetricDef.unit }}</span>
          </div>
          <svg class="trend-svg" :viewBox="`0 0 ${CH_W} ${CH_H}`" role="img" :aria-label="`${activeMetricDef.label}变化曲线`">
            <defs>
              <linearGradient id="trendFill" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stop-color="#10b981" stop-opacity="0.3" />
                <stop offset="100%" stop-color="#10b981" stop-opacity="0.02" />
              </linearGradient>
            </defs>
            <line v-for="(t, i) in chartGeom.ticks" :key="'g' + i" :x1="PAD_L" :x2="CH_W - PAD_R" :y1="t.y" :y2="t.y" class="grid-line" />
            <text v-for="(t, i) in chartGeom.ticks" :key="'ty' + i" :x="PAD_L - 6" :y="t.y + 3.5" text-anchor="end" class="tick-text">{{ t.v }}</text>
            <path :d="chartGeom.area" fill="url(#trendFill)" />
            <path :d="chartGeom.line" class="trend-line" />
            <circle v-for="(c, i) in chartGeom.coords" :key="'p' + i" :cx="c.x" :cy="c.y" :r="i === chartGeom.coords.length - 1 ? 4.2 : 2.8" class="trend-dot" :class="{ last: i === chartGeom.coords.length - 1 }" />
            <text v-for="(l, i) in chartGeom.xLabels" :key="'tx' + i" :x="l.x" :y="CH_H - 6" text-anchor="middle" class="tick-text">{{ l.text }}</text>
          </svg>
        </template>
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
      <span class="ai-dot" :class="{ on: aiEnabled || visionEnabled }"></span>
      <div>
        <div class="ai-title">{{ aiTitle }}</div>
        <div class="muted">{{ aiDesc }}</div>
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
const targetDate = ref('') // 当前生效目标来自哪一天（当天未单独设置时即继承来源日）
const meta = ref<{ bmr: number; tdee: number } | null>(null)
const aiEnabled = ref(false)
const visionEnabled = ref(false)
const aiTitle = ref('AI 识别')
const aiDesc = ref('正在检测…')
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
    targetDate.value = t?.date || ''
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
  try {
    history.value = (await api.bodyRange('2020-01-01', today)).data
  } catch (e) { console.error(e) }
}
function loadBodyDate() { loadBody() }

// ---------- 身体数据变化曲线 ----------
const metricDefs = [
  { key: 'weight', label: '体重', unit: 'kg' },
  { key: 'waist', label: '腰围', unit: 'cm' },
  { key: 'chest', label: '胸围', unit: 'cm' },
  { key: 'hip', label: '臀围', unit: 'cm' },
  { key: 'arm', label: '臂围', unit: 'cm' },
  { key: 'thigh', label: '大腿围', unit: 'cm' },
  { key: 'calf', label: '小腿围', unit: 'cm' }
] as const
type MetricKey = (typeof metricDefs)[number]['key']
const activeMetric = ref<MetricKey>('weight')
const activeMetricDef = computed(() => metricDefs.find(m => m.key === activeMetric.value) || metricDefs[0])

const CH_W = 340
const CH_H = 190
const PAD_L = 42
const PAD_R = 16
const PAD_T = 16
const PAD_B = 26

const chartPoints = computed(() => {
  const key = activeMetric.value
  return history.value
    .filter(m => (m as any)[key] !== null && (m as any)[key] !== undefined)
    .map(m => ({ date: m.date, value: Number((m as any)[key]) }))
})

const chartStats = computed(() => {
  const pts = chartPoints.value
  if (!pts.length) return null
  const first = pts[0].value
  const latest = pts[pts.length - 1].value
  return {
    latest,
    count: pts.length,
    change: pts.length > 1 ? Math.round((latest - first) * 10) / 10 : null
  }
})

const chartGeom = computed(() => {
  const pts = chartPoints.value
  if (!pts.length) return null
  const vals = pts.map(p => p.value)
  let min = Math.min(...vals)
  let max = Math.max(...vals)
  if (min === max) { min -= 1; max += 1 }
  const extra = (max - min) * 0.12
  min -= extra; max += extra
  const w = CH_W - PAD_L - PAD_R
  const h = CH_H - PAD_T - PAD_B
  const t0 = new Date(pts[0].date + 'T00:00:00').getTime()
  const t1 = new Date(pts[pts.length - 1].date + 'T00:00:00').getTime()
  const span = t1 - t0
  const xOf = (i: number) => span <= 0
    ? PAD_L + w / 2
    : PAD_L + (new Date(pts[i].date + 'T00:00:00').getTime() - t0) / span * w
  const yOf = (v: number) => PAD_T + (1 - (v - min) / (max - min)) * h
  const coords = pts.map((p, i) => ({ ...p, x: xOf(i), y: yOf(p.value) }))
  const line = coords.map((c, i) => `${i ? 'L' : 'M'}${c.x.toFixed(1)},${c.y.toFixed(1)}`).join(' ')
  const baseY = (PAD_T + h).toFixed(1)
  const area = `${line} L${coords[coords.length - 1].x.toFixed(1)},${baseY} L${coords[0].x.toFixed(1)},${baseY} Z`
  const ticks = [max, (min + max) / 2, min].map(v => ({ v: Math.round(v * 10) / 10, y: yOf(v) }))
  const xLabels: { x: number; text: string }[] = [{ x: coords[0].x, text: pts[0].date.slice(5) }]
  if (coords.length > 1) xLabels.push({ x: coords[coords.length - 1].x, text: pts[pts.length - 1].date.slice(5) })
  if (coords.length > 2) {
    const mid = coords[Math.floor((coords.length - 1) / 2)]
    if (mid.x - xLabels[0].x > 46 && xLabels[1].x - mid.x > 46) xLabels.push({ x: mid.x, text: mid.date.slice(5) })
  }
  return { coords, line, area, ticks, xLabels }
})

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
    targetDate.value = today
    alert('目标已保存，之后每天自动继承')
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
  const st = (await api.aiStatus()).data
    aiEnabled.value = st.aiEnabled
    visionEnabled.value = !!st.visionEnabled
    aiTitle.value = `AI 识别 · ${st.visionProvider || '视觉模型'} ${st.visionModel || ''} + ${st.provider || 'DeepSeek'}`.trim()
    if (visionEnabled.value) aiDesc.value = '已连接，照片识别（成分表换算）与文字 / 语音解析可用'
    else if (aiEnabled.value) aiDesc.value = '视觉模型未配置，照片识别暂用 DeepSeek 降级；文字 / 语音解析可用'
    else aiDesc.value = '未配置 API Key，照片识别不可用（文字 / 语音走内置规则）'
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
.target-hint { margin: -8px 0 12px; font-size: 12.5px; color: var(--text-3); }

.trend { margin-top: 18px; padding-top: 14px; border-top: 1px solid var(--line); }
.trend-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.trend-title { font-size: 14px; font-weight: 700; color: var(--text-2); }
.metric-tabs { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 12px; }
.metric-tab {
  border: 1px solid var(--line); background: #fff; color: var(--text-2);
  font-size: 12px; font-weight: 600; padding: 5px 11px; border-radius: 99px; cursor: pointer;
  transition: background .15s, color .15s, border-color .15s;
}
.metric-tab.active { background: var(--primary-50); color: var(--primary-600); border-color: var(--primary-100); }
.trend-empty { padding: 22px 0; text-align: center; }
.trend-stat { display: flex; align-items: baseline; gap: 10px; margin-bottom: 4px; }
.trend-val { font-size: 24px; font-weight: 800; color: var(--text); }
.trend-val em { font-style: normal; font-size: 12.5px; font-weight: 600; color: var(--text-3); margin-left: 3px; }
.trend-delta { font-size: 12px; color: var(--text-3); font-weight: 600; }
.trend-svg { width: 100%; height: auto; display: block; overflow: visible; }
.grid-line { stroke: #eef0f4; stroke-width: 1; }
.tick-text { font-size: 10px; fill: var(--text-3); }
.trend-line { fill: none; stroke: var(--primary); stroke-width: 2.4; stroke-linecap: round; stroke-linejoin: round; }
.trend-dot { fill: #fff; stroke: var(--primary); stroke-width: 2; }
.trend-dot.last { fill: var(--primary); }

.pwd-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-top: 16px; }
.btn.ghost { background: #fff; color: #b91c1c; border: 1px solid #fecaca; }
.ai-card { display: flex; align-items: center; gap: 10px; padding: 14px 18px; }
.ai-dot {
  width: 10px; height: 10px; border-radius: 50%; background: #cbd5e1; flex-shrink: 0;
}
.ai-dot.on { background: var(--primary); box-shadow: 0 0 0 4px rgba(16, 185, 129, 0.18); }
.ai-title { font-size: 14px; font-weight: 700; margin-bottom: 1px; }
</style>