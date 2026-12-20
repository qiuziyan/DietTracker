<template>
  <div class="page">
    <!-- 日期栏 -->
    <header class="topbar">
      <button class="nav-btn" aria-label="前一天" @click="shift(-1)">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 18l-6-6 6-6" /></svg>
      </button>
      <button class="date-box" @click="openPicker">
        <span class="date-main">{{ dateTitle }}</span>
        <span class="date-sub">{{ dateSub }}</span>
      </button>
      <button class="nav-btn" aria-label="后一天" @click="shift(1)">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6" /></svg>
      </button>
      <input ref="dateInput" class="date-hidden" type="date" v-model="date" @change="load" />
    </header>

    <!-- 营养汇总 -->
    <section class="card hero">
      <div class="card-head" style="margin-bottom:8px">
        <span class="card-title">今日营养</span>
        <span v-if="targetCal" class="muted num">目标 {{ Math.round(targetCal) }} kcal</span>
        <span v-else class="muted">未设目标</span>
      </div>
      <div class="hero-body">
        <div class="ring">
          <svg viewBox="0 0 120 120">
            <circle cx="60" cy="60" r="52" class="ring-bg" />
            <circle cx="60" cy="60" r="52" class="ring-val" :class="{ over: calPct > 100 }"
                    :stroke-dasharray="RING_C" :stroke-dashoffset="ringOffset" />
          </svg>
          <div class="ring-center">
            <div class="ring-num num">{{ Math.round(intakeCal) }}</div>
            <div class="ring-unit">kcal</div>
          </div>
        </div>
        <div class="macros">
          <div v-for="m in macroRows" :key="m.key" class="macro">
            <div class="macro-top">
              <span class="dot" :style="{ background: m.color }"></span>
              <span class="macro-name">{{ m.label }}</span>
              <span class="macro-val num">{{ m.intake }}<em>/ {{ m.target ?? '--' }}g</em></span>
            </div>
            <div class="pbar"><i :style="{ width: m.pct + '%', background: m.color }"></i></div>
          </div>
        </div>
      </div>
      <div class="hero-foot num">
        <template v-if="targetCal">
          <span v-if="remaining >= 0">还可摄入 <b>{{ Math.round(remaining) }}</b> kcal</span>
          <span v-else class="over">已超出 <b>{{ Math.round(-remaining) }}</b> kcal</span>
        </template>
        <span v-else class="muted">在「我的数据」里设置每日营养目标</span>
      </div>
    </section>

    <!-- 记录饮食 -->
    <section class="card">
      <div class="card-head"><span class="card-title">记录饮食</span><span class="muted">先选餐次</span></div>

      <!-- 餐次（必选） -->
      <div class="meal-seg">
        <button v-for="m in mealTypes" :key="m" class="meal-btn" :class="{ active: mealType === m }" @click="mealType = m">{{ m }}</button>
      </div>

      <!-- 方式 -->
      <div class="mode-seg">
        <button v-for="t in modes" :key="t.key" class="mode-btn" :class="{ active: mode === t.key }" @click="switchMode(t.key)">{{ t.label }}</button>
      </div>

      <!-- 文字 -->
      <div v-if="mode === 'text'">
        <div class="hist-wrap">
          <textarea class="input" rows="3" v-model="text" placeholder="例如：两个鸡蛋、一碗米饭、一份西兰花"
                    @focus="openHistory" @input="onTextInput" @blur="closeHistory"></textarea>
          <div v-if="historyOpen && historyList.length" class="hist-list">
            <div class="hist-head">{{ text.trim() ? '匹配的历史食物 · 点选加入' : '最近吃过的食物 · 点选加入' }}</div>
            <button v-for="h in historyList" :key="h.name" type="button" class="hist-item"
                    @mousedown.prevent @click="pickHistory(h)">
              <span class="hist-name">{{ h.name }}</span>
              <span class="hist-meta num">{{ h.amount }}{{ h.unit }} · {{ round(h.calories) }} kcal</span>
            </button>
          </div>
        </div>
        <button class="btn block" style="margin-top:10px" :disabled="!text.trim() || parsing" @click="parseText">{{ parsing ? '解析中…' : '解析' }}</button>
      </div>

      <!-- 语音 -->
      <div v-else-if="mode === 'voice'">
        <p class="muted" style="margin-bottom:10px">点开始后口述你吃了什么，说完自动转文字。</p>
        <div class="voice-row">
          <button class="btn" :disabled="listening" @click="startVoice">{{ listening ? '正在聆听…' : '开始口述' }}</button>
          <button class="btn ghost" :disabled="!listening" @click="stopVoice">停止</button>
        </div>
        <div v-if="voiceText" class="voice-text">{{ voiceText }}</div>
        <button v-if="voiceText" class="btn block" style="margin-top:10px" :disabled="parsing" @click="parseVoice">{{ parsing ? '解析中…' : '解析' }}</button>
      </div>

      <!-- 照片 -->
      <div v-else-if="mode === 'photo'">
        <p v-if="photoForLabel" class="muted" style="margin-bottom:10px">对准包装上的营养成分表拍一张，再点「读取营养成分表」，AI 会按每 100 克读取热量和营养素。</p>
        <p v-else class="muted" style="margin-bottom:10px">拍一张食物照片（或从相册选），可先补充备注，再点「分析」让 AI 识别。</p>
        <div class="photo-row">
          <label class="photo-tile">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <path d="M4 8.5A2.5 2.5 0 0 1 6.5 6h1.2l1-1.6h6.6l1 1.6h1.2A2.5 2.5 0 0 1 20 8.5v8A2.5 2.5 0 0 1 17.5 19h-11A2.5 2.5 0 0 1 4 16.5v-8Z" />
              <circle cx="12" cy="12.5" r="3.2" />
            </svg>
            <span>拍照</span>
            <input type="file" accept="image/*" capture="environment" hidden @change="onPhoto" />
          </label>
          <label class="photo-tile">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <rect x="3.5" y="4.5" width="17" height="15" rx="2.5" />
              <circle cx="8.5" cy="9.5" r="1.5" />
              <path d="M20 15.5l-4.5-4.5-6.5 6.5" />
            </svg>
            <span>从相册选择</span>
            <input type="file" accept="image/*" hidden @change="onPhoto" />
          </label>
        </div>
        <div v-if="photoPreview" class="photo-preview">
          <img :src="photoPreview" alt="食物照片" />
        </div>
        <template v-if="photoFile && !photoForLabel">
          <textarea class="input photo-note" rows="2" v-model="photoNote" :disabled="aiLoading"
                    placeholder="添加备注（可选）：做法、份量、吃了多少、加了什么酱料，例如：油炸的 / 我吃了大概一半 / 加了勺辣椒油"></textarea>
        </template>
        <button v-if="photoFile" class="btn block" style="margin-top:10px" :disabled="aiLoading" @click="analyzePhoto">
          {{ analyzeBtnText }}
        </button>
        <div v-if="learnNote" class="scan-meta"><span class="scan-chip">已记住</span><span class="muted">{{ learnNote }}</span></div>
      </div>

      <!-- 扫码 -->
      <div v-else-if="mode === 'scan'">
        <p class="muted" style="margin-bottom:10px">拍下包装上的条形码或二维码，自动查询商品信息与热量。</p>
        <div class="photo-row">
          <label class="photo-tile">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <path d="M4 8V6a2 2 0 0 1 2-2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1-2 2h-2M8 20H6a2 2 0 0 1-2-2v-2" />
              <path d="M7 8v8M10 8v8M13 8v8M17 8v8" />
            </svg>
            <span>拍条码 / 二维码</span>
            <input type="file" accept="image/*" capture="environment" hidden @change="onScanPhoto" />
          </label>
          <label class="photo-tile">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <rect x="3.5" y="4.5" width="17" height="15" rx="2.5" />
              <circle cx="8.5" cy="9.5" r="1.5" />
              <path d="M20 15.5l-4.5-4.5-6.5 6.5" />
            </svg>
            <span>从相册选择</span>
            <input type="file" accept="image/*" hidden @change="onScanPhoto" />
          </label>
        </div>
        <div v-if="scanPreview" class="photo-preview">
          <img :src="scanPreview" alt="扫码照片" />
        </div>
        <div v-if="scanLoading" class="loading-line">{{ scanStage || '识别中…' }}</div>
        <div v-if="scanMeta" class="scan-meta">
          <span class="scan-chip">{{ scanMeta.type === 'barcode' ? '条码' : '二维码' }} {{ scanMeta.code }}</span>
          <span class="muted">来源：{{ scanMeta.source }}</span>
        </div>
        <div v-if="scanNotice" class="scan-notice">
          <p>{{ scanNotice }}</p>
          <div class="scan-notice-code num">识别到的码：{{ pendingScan?.code }}</div>
          <div class="scan-notice-btns">
            <button class="btn sm" @click="goPhotoForScan">拍营养成分表</button>
            <button class="btn ghost sm" @click="cancelPendingScan">取消</button>
          </div>
        </div>
      </div>

      <!-- 识别结果：可调份量 + 单项问 AI -->
      <div v-if="preview.length" class="result">
        <div v-if="photoAnalysis" class="ai-analysis">
          <div class="ai-analysis-title">AI 分析</div>
          <p>{{ photoAnalysis }}</p>
          <div v-if="photoAnalyzedNote" class="ai-analysis-note">已结合备注：{{ photoAnalyzedNote }}</div>
          <div class="ai-analysis-tip muted">想修正？在上面修改备注后再点「重新分析」即可整张重算</div>
        </div>
        <div class="result-head">
          <span class="result-title">识别结果</span>
          <span class="chip">{{ mealType }}</span>
        </div>
        <div v-for="(f, i) in preview" :key="i" class="r-item">
          <div class="r-top">
            <div class="r-main">
              <div class="r-name">
                {{ f.name }}
                <span v-if="f.source === 'table'" class="src-badge table" :title="'按《中国食物成分表》中「' + (f.matchedName || f.name) + '」换算'">成分表</span>
                <span v-else-if="f.source === 'ai'" class="src-badge ai" title="AI 根据画面识别状态、份量与做法后直接估算热量和营养素">AI 估算</span>
                <span v-if="f.confidence === 'low'" class="src-badge low">建议核对</span>
              </div>
              <div class="r-ctrl">
                <button class="step" @click="bump(f, -1)">−</button>
                <input class="amt num" type="number" min="0" step="1" v-model.number="f.amount" @input="scaleItem(f)" @change="scaleItem(f)" />
                <button class="step" @click="bump(f, 1)">+</button>
                <span class="unit">{{ f.unit }}</span>
                <span class="kcal num">{{ round(f.calories) }} kcal</span>
              </div>
              <div class="r-macros num">
                <span>蛋白 {{ round(f.protein) }}g</span>
                <span>脂肪 {{ round(f.fat) }}g</span>
                <span>碳水 {{ round(f.carbs) }}g</span>
                <span>纤维 {{ round(f.fiber) }}g</span>
              </div>
            </div>
            <div class="r-side">
              <button class="ai-btn" :class="{ on: f.askOpen }" @click="f.askOpen = !f.askOpen">问 AI</button>
              <button class="x-btn" aria-label="移除" @click="removePreview(i)">✕</button>
            </div>
          </div>
          <div v-if="f.askOpen" class="ask">
            <textarea class="input" rows="2" v-model="f.askText"
                      placeholder="补充描述，例如：这是油炸的 / 其实只吃了一半 / 加了一勺辣椒油"></textarea>
            <button class="btn sm" :disabled="f.recalcLoading" @click="recalcItem(f)">{{ f.recalcLoading ? 'AI 重新计算中…' : '重新计算这一项' }}</button>
          </div>
        </div>
        <div class="result-foot">
          <div class="total"><span class="muted">合计</span><b class="num">{{ round(previewTotal) }}</b><span class="muted">kcal</span></div>
          <div class="foot-btns">
            <button class="btn ghost sm" @click="clearPreview">清空</button>
            <button class="btn" :disabled="saving || !preview.length" @click="savePreview">{{ saving ? '保存中…' : '全部记录' }}</button>
          </div>
        </div>
      </div>
    </section>

    <!-- 已记录（按餐次分组） -->
    <section class="card">
      <div class="card-head">
        <span class="card-title">{{ isToday ? '今日记录' : '当日记录' }}</span>
        <span v-if="itemCount" class="muted num">{{ itemCount }} 项 · {{ Math.round(intakeCal) }} kcal</span>
      </div>
      <div v-if="!groups.length" class="empty">
        这一天还没有记录<br /><span>在上面选好餐次，用文字、语音、照片或扫码记一笔</span>
      </div>
      <div v-for="g in groups" :key="g.type" class="group">
        <div class="group-head">
          <div class="group-name"><span class="dot" :style="{ background: mealColor(g.type) }"></span>{{ g.type }}</div>
          <span class="group-kcal num">{{ round(g.total) }} kcal</span>
        </div>
        <div v-for="f in g.items" :key="f.id ?? f.name + f.amount" class="log-item">
          <template v-if="editingId === f.id">
            <div class="log-main">
              <div class="log-name">{{ f.name }}</div>
              <div class="log-edit">
                <button class="step" aria-label="减少" @click="bumpEdit(f.unit, -1)">−</button>
                <input class="amt num" type="number" min="0" step="1" v-model.number="editAmount" />
                <button class="step" aria-label="增加" @click="bumpEdit(f.unit, 1)">+</button>
                <span class="unit">{{ f.unit }}</span>
                <span class="edit-preview num">≈ {{ round(editPreviewKcal(f)) }} kcal</span>
              </div>
              <div class="log-edit-btns">
                <button class="btn sm" :disabled="editSaving || !(Number(editAmount) > 0)" @click="saveEdit(f)">{{ editSaving ? '保存中…' : '保存' }}</button>
                <button class="btn ghost sm" :disabled="editSaving" @click="cancelEdit">取消</button>
              </div>
            </div>
          </template>
          <template v-else>
            <div class="log-main">
              <div class="log-name">{{ f.name }}</div>
              <div class="log-sub num">{{ f.amount }}{{ f.unit }} · 蛋白 {{ f.protein }}g · 脂肪 {{ f.fat }}g · 碳水 {{ f.carbs }}g</div>
            </div>
            <div class="log-kcal num">{{ round(f.calories) }}<em>kcal</em></div>
            <button v-if="f.id" class="edit-link" @click="startEdit(f)">改重量</button>
            <button v-if="f.id" class="x-btn" aria-label="删除" @click="delMeal(f)">✕</button>
          </template>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import api, { FoodItem, Summary } from '../api'

/** 预览区的一条食物：base* 保存原始估算值，改份量时按比例线性缩放 */
interface PreviewItem extends FoodItem {
  baseAmount: number
  baseCalories: number
  baseProtein: number
  baseFat: number
  baseCarbs: number
  baseFiber: number
  askOpen: boolean
  askText: string
  recalcLoading: boolean
}

const RING_C = 2 * Math.PI * 52

function fmtDate(d: Date) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
function todayStr() { return fmtDate(new Date()) }
function autoMeal() {
  const h = new Date().getHours()
  return h < 10 ? '早餐' : h < 15 ? '午餐' : h < 21 ? '晚餐' : '加餐'
}

const mealTypes = ['早餐', '午餐', '晚餐', '加餐']
const modes = [
  { key: 'text', label: '文字' },
  { key: 'voice', label: '语音' },
  { key: 'photo', label: '照片' },
  { key: 'scan', label: '扫码' }
]

const date = ref(todayStr())
const dateInput = ref<HTMLInputElement | null>(null)
const summary = ref<Summary | null>(null)
const mealType = ref(autoMeal())
const mode = ref<'text' | 'voice' | 'photo' | 'scan'>('text')
const text = ref('')
const voiceText = ref('')
const listening = ref(false)
const photoPreview = ref('')
const aiLoading = ref(false)
// 照片识别：先选图/拍照 → 可填备注 → 点「分析」才调 AI；同一张图可改备注反复重新分析
const photoFile = ref<File | null>(null)
const photoNote = ref('')
const photoAnalysis = ref('')
const photoAnalyzed = ref(false)
const photoAnalyzedNote = ref('')
const parsing = ref(false)
const saving = ref(false)
const preview = ref<PreviewItem[]>([])

// 扫码相关
const scanPreview = ref('')
const scanLoading = ref(false)
const scanStage = ref('')
const scanMeta = ref<{ code: string; type: string; source: string; name: string } | null>(null)
const scanNotice = ref('')
const pendingScan = ref<{ code: string; type: string } | null>(null)
const photoForLabel = ref(false)
const learnNote = ref('')

function switchMode(key: string) {
  mode.value = key as typeof mode.value
  pendingScan.value = null
  scanNotice.value = ''
  photoForLabel.value = false
}

const isToday = computed(() => date.value === todayStr())
const dateTitle = computed(() => {
  const d = new Date(date.value + 'T00:00:00')
  return `${d.getMonth() + 1}月${d.getDate()}日`
})
const dateSub = computed(() => {
  const d = new Date(date.value + 'T00:00:00')
  const w = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][d.getDay()]
  return isToday.value ? `今天 · ${w}` : w
})

const intakeCal = computed(() => Number(summary.value?.intake?.calories) || 0)
const targetCal = computed(() => {
  const t = summary.value?.target?.calories
  return t && t > 0 ? Number(t) : 0
})
const remaining = computed(() => targetCal.value - intakeCal.value)
const calPct = computed(() => targetCal.value > 0 ? intakeCal.value / targetCal.value * 100 : 0)
const ringOffset = computed(() => RING_C * (1 - Math.min(1, calPct.value / 100)))

const macroRows = computed(() => {
  const s = summary.value
  const mk = (key: 'protein' | 'fat' | 'carbs' | 'fiber', label: string, color: string) => {
    const intake = Number(s?.intake?.[key]) || 0
    const target = s?.target?.[key] ?? null
    const pct = target ? Math.min(100, intake / target * 100) : 0
    return { key, label, color, intake: round(intake), target, pct }
  }
  return [
    mk('protein', '蛋白质', '#f97316'),
    mk('fat', '脂肪', '#eab308'),
    mk('carbs', '碳水', '#3b82f6'),
    mk('fiber', '纤维', '#10b981')
  ]
})

const itemCount = computed(() => summary.value?.items?.length ?? 0)

/** 按餐次分组：早餐 → 午餐 → 晚餐 → 加餐 → 其它 */
const groups = computed(() => {
  const items = summary.value?.items || []
  const map = new Map<string, FoodItem[]>()
  for (const it of items) {
    const k = it.mealType || '其他'
    if (!map.has(k)) map.set(k, [])
    map.get(k)!.push(it)
  }
  const keys = [
    ...mealTypes.filter(k => map.has(k)),
    ...Array.from(map.keys()).filter(k => !mealTypes.includes(k))
  ]
  return keys.map(k => {
    const list = map.get(k)!
    return { type: k, items: list, total: list.reduce((s, f) => s + (Number(f.calories) || 0), 0) }
  })
})

const previewTotal = computed(() =>
  preview.value.reduce((sum, f) => sum + (Number(f.calories) || 0), 0)
)

const analyzeBtnText = computed(() => {
  if (aiLoading.value) {
    if (photoForLabel.value) return 'AI 正在读取营养成分表…'
    return photoAnalyzed.value ? 'AI 正在重新分析…' : 'AI 分析中…'
  }
  if (photoForLabel.value) return photoAnalyzed.value ? '重新读取' : '读取营养成分表'
  return photoAnalyzed.value ? '重新分析' : '分析'
})

function round(v: number) { return Math.round((Number(v) || 0) * 10) / 10 }

function mealColor(t: string) {
  return ({ 早餐: '#f59e0b', 午餐: '#10b981', 晚餐: '#6366f1', 加餐: '#ec4899' } as Record<string, string>)[t] || '#9ca3af'
}

function toPreview(items: FoodItem[]): PreviewItem[] {
  return items.map(it => {
    const amount = Number(it.amount) || 100
    const calories = Number(it.calories) || 0
    const protein = Number(it.protein) || 0
    const fat = Number(it.fat) || 0
    const carbs = Number(it.carbs) || 0
    const fiber = Number(it.fiber) || 0
    return {
      name: it.name, amount, unit: it.unit || '克', calories, protein, fat, carbs, fiber,
      source: it.source, matchedName: it.matchedName, confidence: it.confidence,
      baseAmount: amount, baseCalories: calories, baseProtein: protein, baseFat: fat, baseCarbs: carbs, baseFiber: fiber,
      askOpen: false, askText: '', recalcLoading: false
    }
  })
}

/** 修改份量后，按 新份量/原份量 的比例重算各项营养 */
function scaleItem(f: PreviewItem) {
  const amt = Number(f.amount)
  if (!amt || amt <= 0 || !f.baseAmount) return
  const k = amt / f.baseAmount
  f.calories = round(f.baseCalories * k)
  f.protein = round(f.baseProtein * k)
  f.fat = round(f.baseFat * k)
  f.carbs = round(f.baseCarbs * k)
  f.fiber = round(f.baseFiber * k)
}

/** 步进按钮：克/毫升类每次 ±10，个/碗/份类每次 ±1 */
function bump(f: PreviewItem, dir: number) {
  const gram = /克|g|G|毫升|ml|mL/.test(f.unit || '')
  const step = gram ? 10 : 1
  const cur = Number(f.amount) || 0
  f.amount = Math.max(gram ? 0 : 1, Math.round((cur + dir * step) * 10) / 10)
  scaleItem(f)
}

function removePreview(i: number) { preview.value.splice(i, 1) }

function clearPreview() {
  preview.value = []
  photoPreview.value = ''
  photoFile.value = null
  photoNote.value = ''
  photoAnalysis.value = ''
  photoAnalyzed.value = false
  photoAnalyzedNote.value = ''
  voiceText.value = ''
  scanPreview.value = ''
  scanMeta.value = null
  scanNotice.value = ''
  pendingScan.value = null
  learnNote.value = ''
  photoForLabel.value = false
}

async function load() {
  try {
    const r = await api.summary(date.value)
    summary.value = r.data
  } catch (e) { console.error(e) }
}

function shift(n: number) {
  const d = new Date(date.value + 'T00:00:00')
  d.setDate(d.getDate() + n)
  date.value = fmtDate(d)
  load()
}

function openPicker() {
  const el = dateInput.value
  if (!el) return
  try {
    if (typeof (el as any).showPicker === 'function') (el as any).showPicker()
    else el.click()
  } catch { el.click() }
}

async function parseText() {
  if (!text.value.trim()) return
  parsing.value = true
  try {
    const r = await api.parseText(text.value)
    if (r.data.length) {
      preview.value = toPreview(r.data)
      photoAnalysis.value = ''
      photoAnalyzedNote.value = ''
      text.value = ''
    } else {
      alert('未能解析出食物，请换个说法')
    }
  } catch (err: any) {
    alert(err?.response?.data?.error || '解析失败')
  } finally {
    parsing.value = false
  }
}

function startVoice() {
  const SR = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition
  if (!SR) { alert('当前浏览器不支持语音识别，请用 Chrome 或 Edge'); return }
  const rec = new SR()
  rec.lang = 'zh-CN'
  rec.interimResults = false
  rec.onresult = (e: any) => {
    voiceText.value = e.results[0][0].transcript
    listening.value = false
  }
  rec.onerror = () => { listening.value = false; alert('语音识别失败，请重试') }
  rec.start()
  listening.value = true
  ;(window as any).__rec = rec
}

function stopVoice() {
  const rec = (window as any).__rec
  if (rec) rec.stop()
  listening.value = false
}

async function parseVoice() {
  if (!voiceText.value.trim()) return
  parsing.value = true
  try {
    const r = await api.parseText(voiceText.value)
    if (r.data.length) {
      preview.value = toPreview(r.data)
      photoAnalysis.value = ''
      photoAnalyzedNote.value = ''
      voiceText.value = ''
    } else {
      alert('未能解析出食物，请换个说法')
    }
  } catch (err: any) {
    alert(err?.response?.data?.error || '解析失败')
  } finally {
    parsing.value = false
  }
}

/** 把手机大图等比压缩到长边 1600px 的 JPEG，避免上传过慢或超过大小限制；失败则用原图 */
async function compressImage(file: File): Promise<File> {
  if (file.size < 600 * 1024) return file
  try {
    const bmp = await createImageBitmap(file)
    const maxSide = 1600
    const scale = Math.min(1, maxSide / Math.max(bmp.width, bmp.height))
    const w = Math.round(bmp.width * scale), h = Math.round(bmp.height * scale)
    const canvas = document.createElement('canvas')
    canvas.width = w; canvas.height = h
    canvas.getContext('2d')!.drawImage(bmp, 0, 0, w, h)
    const blob: Blob | null = await new Promise(res => canvas.toBlob(res, 'image/jpeg', 0.85))
    if (!blob) return file
    return new File([blob], 'photo.jpg', { type: 'image/jpeg' })
  } catch {
    return file
  }
}

/** 选好照片后只做预览与压缩，不自动调 AI；等用户填好备注再点「分析」 */
async function onPhoto(e: Event) {
  const input = e.target as HTMLInputElement
  const original = input.files?.[0]
  input.value = '' // 允许再次选择同一张图片
  if (!original) return
  photoPreview.value = URL.createObjectURL(original)
  preview.value = []
  photoAnalysis.value = ''
  photoAnalyzed.value = false
  photoAnalyzedNote.value = ''
  photoNote.value = ''
  learnNote.value = ''
  photoFile.value = await compressImage(original)
}

/** 点「分析」：把照片 + 备注发给 AI；分析后改备注再次点击即整张重新分析 */
async function analyzePhoto() {
  if (!photoFile.value || aiLoading.value) return
  const labelMode = photoForLabel.value
  const noteUsed = labelMode ? '' : photoNote.value.trim()
  aiLoading.value = true
  try {
    const r = await api.recognizeImage(photoFile.value, labelMode ? 'label' : undefined, noteUsed || undefined)
    const data: any = r.data || {}
    const items: FoodItem[] = Array.isArray(data) ? data : (data.items || [])
    preview.value = toPreview(items)
    photoAnalysis.value = labelMode ? '' : (data.analysis || '')
    photoAnalyzedNote.value = labelMode ? '' : noteUsed
    photoAnalyzed.value = true
    if (!items.length) {
      alert(labelMode ? '没有读出营养成分表，请对准表格拍清楚一些' : '没有识别出食物，请换一张更清晰的照片或改用文字录入')
    } else if (labelMode && pendingScan.value) {
      await rememberScannedProduct(pendingScan.value.code, items)
    }
  } catch (err: any) {
    alert(err?.response?.data?.error || '分析失败')
  } finally {
    aiLoading.value = false
  }
}

/** 拍营养成分表识别成功后，把条码 → 商品营养（每 100 克）记住，下次扫码直接出结果 */
async function rememberScannedProduct(code: string, items: FoodItem[]) {
  try {
    const gramLike = (u?: string) => /克|g|G|毫升|ml|mL/.test(u || '')
    const f = items.find(it => gramLike(it.unit)) || items[0]
    if (f && gramLike(f.unit)) {
      const amt = Number(f.amount) || 100
      const k = 100 / amt
      const scaled = (v: any) => Math.round((Number(v) || 0) * k * 10) / 10
      await api.saveProductCache({
        code,
        name: f.name,
        calories: scaled(f.calories), protein: scaled(f.protein), fat: scaled(f.fat),
        carbs: scaled(f.carbs), fiber: scaled(f.fiber)
      })
      learnNote.value = `已记住条码 ${code} 的商品「${f.name}」，下次扫码可直接识别`
    }
  } catch {
    // 记住失败不影响本次记录
  }
  pendingScan.value = null
  photoForLabel.value = false
  // 营养成分表流程结束：收起备注/分析入口，保留识别结果供记录
  photoFile.value = null
  photoNote.value = ''
  photoAnalysis.value = ''
  photoAnalyzed.value = false
  photoAnalyzedNote.value = ''
}

/** 把照片画到画布并生成 4 个旋转角度的 JPEG dataURL，便于解码横向 / 倒置的码 */
async function makeScanDataUrls(file: File): Promise<string[]> {
  const url = URL.createObjectURL(file)
  try {
    const img = new Image()
    await new Promise<void>((resolve, reject) => {
      img.onload = () => resolve()
      img.onerror = () => reject(new Error('图片加载失败'))
      img.src = url
    })
    const maxSide = 1800
    const scale = Math.min(1, maxSide / Math.max(img.naturalWidth, img.naturalHeight))
    const w = Math.max(1, Math.round(img.naturalWidth * scale))
    const h = Math.max(1, Math.round(img.naturalHeight * scale))
    const base = document.createElement('canvas')
    base.width = w; base.height = h
    base.getContext('2d')!.drawImage(img, 0, 0, w, h)
    const urls = [base.toDataURL('image/jpeg', 0.92)]
    for (const deg of [90, 180, 270]) {
      const c = document.createElement('canvas')
      c.width = deg === 90 || deg === 270 ? h : w
      c.height = deg === 90 || deg === 270 ? w : h
      const ctx = c.getContext('2d')!
      ctx.translate(c.width / 2, c.height / 2)
      ctx.rotate(deg * Math.PI / 180)
      ctx.drawImage(base, -w / 2, -h / 2)
      urls.push(c.toDataURL('image/jpeg', 0.92))
    }
    return urls
  } finally {
    URL.revokeObjectURL(url)
  }
}

/** 从照片中解码条形码 / 二维码（ZXing，按需加载） */
async function decodeCodeFromImage(file: File): Promise<{ text: string; format: string } | null> {
  let urls: string[] = []
  try { urls = await makeScanDataUrls(file) } catch { return null }
  try {
    const [{ BrowserMultiFormatReader }, ZX] = await Promise.all([import('@zxing/browser'), import('@zxing/library')])
    const hints = new Map<any, any>()
    hints.set(ZX.DecodeHintType.TRY_HARDER, true)
    hints.set(ZX.DecodeHintType.POSSIBLE_FORMATS, [
      ZX.BarcodeFormat.QR_CODE,
      ZX.BarcodeFormat.EAN_13, ZX.BarcodeFormat.EAN_8,
      ZX.BarcodeFormat.UPC_A, ZX.BarcodeFormat.UPC_E,
      ZX.BarcodeFormat.CODE_128, ZX.BarcodeFormat.CODE_39,
      ZX.BarcodeFormat.ITF, ZX.BarcodeFormat.DATA_MATRIX
    ])
    const reader = new BrowserMultiFormatReader(hints)
    for (const u of urls) {
      try {
        const res = await reader.decodeFromImageUrl(u)
        return { text: res.getText(), format: ZX.BarcodeFormat[res.getBarcodeFormat()] || 'UNKNOWN' }
      } catch { /* 试下一个角度 */ }
    }
  } catch (err) {
    console.error(err)
  }
  return null
}

async function onScanPhoto(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  scanPreview.value = URL.createObjectURL(file)
  scanMeta.value = null
  scanNotice.value = ''
  pendingScan.value = null
  learnNote.value = ''
  preview.value = []
  photoAnalysis.value = ''
  photoAnalyzedNote.value = ''
  scanLoading.value = true
  scanStage.value = '正在识别条码 / 二维码…'
  try {
    const decoded = await decodeCodeFromImage(file)
    if (!decoded) {
      alert('没有识别到条码或二维码。请让码占满画面、光线充足后重拍，或从相册选一张更清晰的照片')
      return
    }
    const code = decoded.text.trim()
    scanStage.value = /^\d{8,14}$/.test(code) ? `已识别条码 ${code}，正在查询商品信息…` : '已识别二维码，正在解读内容…'
    const r = await api.scanCode(code)
    const d = r.data
    if (d.found && d.item) {
      preview.value = toPreview([d.item])
      scanMeta.value = { code: d.code, type: d.type, source: d.source || '', name: d.name || d.item.name }
    } else {
      scanNotice.value = d.message || '没有查到该商品的信息'
      pendingScan.value = { code: d.code, type: d.type }
    }
  } catch (err: any) {
    alert(err?.response?.data?.error || '扫码识别失败，请重试')
  } finally {
    scanLoading.value = false
    scanStage.value = ''
  }
}

/** 扫码未查到商品：切到照片模式拍营养成分表 */
function goPhotoForScan() {
  mode.value = 'photo'
  photoForLabel.value = true
  photoPreview.value = ''
  photoFile.value = null
  photoNote.value = ''
  photoAnalysis.value = ''
  photoAnalyzed.value = false
  photoAnalyzedNote.value = ''
  aiLoading.value = false
}

function cancelPendingScan() {
  pendingScan.value = null
  scanNotice.value = ''
  photoForLabel.value = false
}

/** 单项问 AI：带着补充描述重新估算这一项（AI 也可能调整份量） */
async function recalcItem(f: PreviewItem) {
  f.recalcLoading = true
  try {
    const r = await api.recalcItem({
      name: f.name, amount: Number(f.amount), unit: f.unit,
      calories: f.calories, protein: f.protein, fat: f.fat, carbs: f.carbs, fiber: f.fiber,
      hint: f.askText
    })
    const d = r.data
    const amount = Number(d.amount) || Number(f.amount)
    f.name = d.name || f.name
    f.unit = d.unit || f.unit
    f.amount = amount
    f.calories = Number(d.calories) || 0
    f.protein = Number(d.protein) || 0
    f.fat = Number(d.fat) || 0
    f.carbs = Number(d.carbs) || 0
    f.fiber = Number(d.fiber) || 0
    f.source = d.source
    f.matchedName = d.matchedName
    f.confidence = d.confidence
    // 新的结果作为缩放基准
    f.baseAmount = amount
    f.baseCalories = f.calories
    f.baseProtein = f.protein
    f.baseFat = f.fat
    f.baseCarbs = f.carbs
    f.baseFiber = f.fiber
    f.askOpen = false
    f.askText = ''
  } catch (err: any) {
    alert(err?.response?.data?.error || 'AI 重算失败')
  } finally {
    f.recalcLoading = false
  }
}

async function savePreview() {
  if (!preview.value.length) return
  saving.value = true
  try {
    const items: FoodItem[] = preview.value.map(f => ({
      name: f.name, amount: Number(f.amount), unit: f.unit,
      calories: Number(f.calories) || 0, protein: Number(f.protein) || 0, fat: Number(f.fat) || 0,
      carbs: Number(f.carbs) || 0, fiber: Number(f.fiber) || 0
    }))
    await api.addMeals(date.value, mealType.value, items)
    clearPreview()
    load()
  } catch (err: any) {
    alert(err?.response?.data?.error || err?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function delMeal(f: FoodItem) {
  if (!f.id) return
  if (!confirm(`删除「${f.name}」？`)) return
  try {
    await api.deleteMeal(f.id)
    load()
  } catch {
    alert('删除失败')
  }
}

// ---------- 录入时检索历史食物 ----------
const historyList = ref<FoodItem[]>([])
const historyOpen = ref(false)
let historyTimer: ReturnType<typeof setTimeout> | null = null
let historySeq = 0

async function fetchHistory() {
  const seq = ++historySeq
  try {
    const r = await api.searchHistory(text.value.trim())
    if (seq === historySeq) historyList.value = r.data || []
  } catch { /* 历史检索失败不影响手动录入 */ }
}

function openHistory() {
  historyOpen.value = true
  fetchHistory()
}

function onTextInput() {
  historyOpen.value = true
  if (historyTimer) clearTimeout(historyTimer)
  historyTimer = setTimeout(fetchHistory, 220)
}

function closeHistory() {
  if (historyTimer) clearTimeout(historyTimer)
  setTimeout(() => { historyOpen.value = false }, 150)
}

/** 点选历史项：直接加入「识别结果」，可再改重量后全部记录 */
function pickHistory(h: FoodItem) {
  preview.value.push(toPreview([h])[0])
  text.value = ''
  historyList.value = []
  historyOpen.value = false
  historySeq++
}

// ---------- 已记录项改重量 ----------
const editingId = ref<number | null>(null)
const editAmount = ref<number>(0)
const editSaving = ref(false)

function startEdit(f: FoodItem) {
  if (!f.id) return
  editingId.value = f.id
  editAmount.value = Number(f.amount) || 0
}

function cancelEdit() {
  editingId.value = null
  editSaving.value = false
}

function bumpEdit(unit: string, dir: number) {
  const gram = /克|g|G|毫升|ml|mL/.test(unit || '')
  const step = gram ? 10 : 1
  const cur = Number(editAmount.value) || 0
  editAmount.value = Math.max(gram ? 0 : 1, Math.round((cur + dir * step) * 10) / 10)
}

function editPreviewKcal(f: FoodItem): number {
  const old = Number(f.amount) || 0
  const amt = Number(editAmount.value) || 0
  if (old <= 0) return Number(f.calories) || 0
  return (Number(f.calories) || 0) * amt / old
}

async function saveEdit(f: FoodItem) {
  if (!f.id) return
  const amt = Number(editAmount.value)
  if (!amt || amt <= 0) { alert('重量需大于 0'); return }
  editSaving.value = true
  try {
    await api.updateMeal(f.id, amt)
    editingId.value = null
    await load()
  } catch (err: any) {
    alert(err?.response?.data?.error || err?.response?.data?.message || '保存失败')
  } finally {
    editSaving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
/* ---------- 日期栏 ---------- */
.topbar {
  display: flex; align-items: center; justify-content: center; gap: 14px;
  padding: 6px 0 16px;
}
.nav-btn {
  width: 40px; height: 40px; border-radius: 50%;
  border: none; background: #fff; color: var(--text-2);
  display: inline-flex; align-items: center; justify-content: center;
  box-shadow: var(--shadow); cursor: pointer;
  transition: transform .08s;
}
.nav-btn:active { transform: scale(0.94); }
.nav-btn svg { width: 20px; height: 20px; }
.date-box {
  display: flex; flex-direction: column; align-items: center;
  border: none; background: transparent; cursor: pointer;
  min-width: 120px; padding: 2px 6px;
}
.date-main { font-size: 21px; font-weight: 800; letter-spacing: 0.3px; color: var(--text); }
.date-sub { font-size: 12.5px; color: var(--text-3); margin-top: 1px; }
.date-hidden {
  position: absolute; left: 50%; top: 60px;
  width: 1px; height: 1px; opacity: 0; border: 0; padding: 0; pointer-events: none;
}

/* ---------- 营养环 ---------- */
.hero-body { display: flex; align-items: center; gap: 18px; }
.ring { position: relative; width: 118px; height: 118px; flex-shrink: 0; }
.ring svg { width: 100%; height: 100%; transform: rotate(-90deg); }
.ring-bg { fill: none; stroke: #eef1f4; stroke-width: 10; }
.ring-val {
  fill: none; stroke: var(--primary); stroke-width: 10; stroke-linecap: round;
  transition: stroke-dashoffset .5s ease;
}
.ring-val.over { stroke: var(--danger); }
.ring-center {
  position: absolute; inset: 0; display: flex; flex-direction: column;
  align-items: center; justify-content: center;
}
.ring-num { font-size: 26px; font-weight: 800; line-height: 1.1; color: var(--text); }
.ring-unit { font-size: 11.5px; color: var(--text-3); margin-top: 2px; }
.macros { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 10px; }
.macro-top { display: flex; align-items: center; gap: 6px; margin-bottom: 4px; }
.macro-name { font-size: 13px; color: var(--text-2); }
.macro-val { margin-left: auto; font-size: 13px; font-weight: 700; color: var(--text); }
.macro-val em { font-style: normal; font-weight: 400; color: var(--text-3); font-size: 12px; margin-left: 2px; }
.hero-foot {
  margin-top: 14px; padding-top: 12px; border-top: 1px solid var(--line);
  font-size: 13.5px; color: var(--text-2); text-align: center;
}
.hero-foot b { font-size: 16px; color: var(--primary-600); }
.hero-foot .over { color: var(--danger); }
.hero-foot .over b { color: var(--danger); }

/* ---------- 餐次 / 方式 ---------- */
.meal-seg {
  display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px;
  margin-bottom: 10px;
}
.meal-btn {
  border: none; border-radius: 12px; padding: 10px 0;
  background: var(--soft); color: var(--text-2);
  font-size: 14px; font-weight: 500; cursor: pointer;
  transition: background .15s, color .15s, box-shadow .15s;
}
.meal-btn.active {
  background: var(--primary); color: #fff; font-weight: 700;
  box-shadow: 0 4px 10px rgba(16, 185, 129, 0.28);
}
.mode-seg {
  display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px;
  padding: 4px; border-radius: 14px; background: var(--soft);
  margin-bottom: 12px;
}
.mode-btn {
  border: none; border-radius: 11px; padding: 8px 0;
  background: transparent; color: var(--text-2);
  font-size: 14px; font-weight: 500; cursor: pointer;
  transition: background .15s, color .15s, box-shadow .15s;
}
.mode-btn.active {
  background: #fff; color: var(--primary-600); font-weight: 700;
  box-shadow: 0 1px 3px rgba(16, 24, 40, 0.1);
}

/* ---------- 语音 / 照片 ---------- */
.voice-row { display: flex; gap: 10px; }
.voice-text {
  margin-top: 10px; padding: 12px 14px; border-radius: 12px;
  background: var(--primary-50); color: var(--text); font-size: 14.5px;
}
.photo-row { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.photo-tile {
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6px;
  padding: 18px 8px; border-radius: 14px; cursor: pointer;
  border: 1.5px dashed #c9d2dc; background: #fafbfc; color: var(--text-2);
  font-size: 13.5px; font-weight: 500;
  transition: border-color .15s, color .15s, background .15s;
}
.photo-tile:active { background: var(--primary-50); border-color: var(--primary); color: var(--primary-600); }
.photo-tile svg { width: 26px; height: 26px; color: var(--primary-600); }
.photo-preview { margin-top: 12px; }
.photo-preview img {
  width: 100%; max-height: 220px; object-fit: cover;
  border-radius: 14px; display: block;
}
.photo-note { margin-top: 10px; resize: vertical; }
.photo-note:disabled { opacity: .6; }
.loading-line { margin-top: 12px; color: var(--text-2); font-size: 13.5px; text-align: center; }

/* ---------- 扫码 ---------- */
.scan-meta {
  display: flex; align-items: center; gap: 8px; flex-wrap: wrap;
  margin-top: 10px; font-size: 12.5px;
}
.scan-chip {
  display: inline-block; max-width: 100%;
  padding: 3px 9px; border-radius: 99px;
  background: var(--primary-50); color: var(--primary-600);
  font-size: 12px; font-weight: 700; word-break: break-all;
  flex-shrink: 0;
}
.scan-notice {
  margin-top: 12px; padding: 12px 14px; border-radius: 14px;
  background: #fff8eb; border: 1px solid #fde7c2;
  font-size: 13.5px; color: var(--text-2);
}
.scan-notice p { margin: 0 0 8px; line-height: 1.55; }
.scan-notice-code { font-size: 12px; color: var(--text-3); word-break: break-all; margin-bottom: 10px; }
.scan-notice-btns { display: flex; gap: 8px; }

/* ---------- 识别结果 ---------- */
.result {
  margin-top: 16px; padding: 12px;
  background: #f2fbf7; border-radius: 16px;
}
.result-head {
  display: flex; align-items: center; justify-content: space-between;
  padding: 2px 4px 10px;
}
.result-title { font-size: 14px; font-weight: 700; color: var(--text); }
.ai-analysis {
  background: #fff; border-radius: 14px; padding: 12px 12px 10px;
  margin-bottom: 8px; box-shadow: 0 1px 2px rgba(16, 24, 40, 0.05);
  border-left: 3px solid var(--primary);
}
.ai-analysis-title { font-size: 12.5px; font-weight: 700; color: var(--primary-600); margin-bottom: 4px; }
.ai-analysis p { margin: 0; font-size: 13.5px; line-height: 1.6; color: var(--text-2); white-space: pre-wrap; }
.ai-analysis-note {
  margin-top: 6px; padding-top: 6px; border-top: 1px dashed var(--line);
  font-size: 12px; color: var(--text-2); word-break: break-word;
}
.ai-analysis-tip { margin-top: 6px; font-size: 11.5px; }
.r-item {
  background: #fff; border-radius: 14px; padding: 12px;
  margin-bottom: 8px; box-shadow: 0 1px 2px rgba(16, 24, 40, 0.05);
}
.r-top { display: flex; gap: 8px; align-items: flex-start; }
.r-main { flex: 1; min-width: 0; }
.r-name { font-size: 15px; font-weight: 700; display: flex; align-items: center; flex-wrap: wrap; gap: 5px; }
.src-badge {
  display: inline-block; padding: 1px 6px; border-radius: 99px;
  font-size: 10.5px; font-weight: 700; line-height: 1.6; letter-spacing: 0.2px;
}
.src-badge.table { background: var(--primary-50); color: var(--primary-600); }
.src-badge.ai { background: #fff4e5; color: #b45309; }
.src-badge.low { background: #fee2e2; color: #b91c1c; }
.r-ctrl { display: flex; align-items: center; gap: 6px; margin-top: 8px; flex-wrap: wrap; }
.step {
  width: 28px; height: 28px; border-radius: 50%;
  border: none; background: var(--soft); color: var(--text-2);
  font-size: 17px; line-height: 1; cursor: pointer;
  display: inline-flex; align-items: center; justify-content: center;
}
.step:active { background: var(--primary-100); }
.amt {
  width: 56px; height: 30px; text-align: center;
  border: 1.5px solid var(--line); border-radius: 9px;
  background: #fff; font-size: 14.5px; font-weight: 700; outline: none;
  -moz-appearance: textfield;
}
.amt::-webkit-outer-spin-button, .amt::-webkit-inner-spin-button { -webkit-appearance: none; margin: 0; }
.amt:focus { border-color: var(--primary); }
.unit { font-size: 12.5px; color: var(--text-3); }
.kcal { margin-left: auto; font-size: 14px; font-weight: 800; color: var(--primary-600); }
.r-macros {
  display: flex; flex-wrap: wrap; gap: 4px 10px;
  margin-top: 8px; font-size: 12px; color: var(--text-3);
}
.r-side { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; flex-shrink: 0; }
.ai-btn {
  border: none; border-radius: 99px; padding: 5px 10px;
  background: var(--primary-50); color: var(--primary-600);
  font-size: 12px; font-weight: 700; cursor: pointer; white-space: nowrap;
}
.ai-btn.on { background: var(--primary); color: #fff; }
.x-btn {
  border: none; background: transparent; color: #c0c7d0;
  width: 24px; height: 24px; border-radius: 50%; font-size: 12px;
  cursor: pointer; display: inline-flex; align-items: center; justify-content: center;
}
.x-btn:active { background: var(--soft); color: var(--danger); }
.ask {
  margin-top: 10px; padding: 10px; border-radius: 12px; background: var(--soft);
  display: flex; flex-direction: column; gap: 8px; align-items: flex-start;
}
.ask .input { background: #fff; font-size: 14px; }
.result-foot {
  display: flex; align-items: center; justify-content: space-between;
  padding: 8px 4px 2px; gap: 10px;
}
.total { display: flex; align-items: baseline; gap: 4px; }
.total b { font-size: 20px; font-weight: 800; color: var(--text); }
.foot-btns { display: flex; gap: 8px; }

/* ---------- 记录列表（按餐次分组） ---------- */
.group { margin-bottom: 14px; }
.group:last-child { margin-bottom: 0; }
.group-head {
  display: flex; align-items: center; justify-content: space-between;
  padding: 4px 2px 6px;
}
.group-name {
  display: flex; align-items: center; gap: 7px;
  font-size: 14px; font-weight: 700; color: var(--text);
}
.group-kcal { font-size: 12.5px; font-weight: 600; color: var(--text-2); }
.log-item {
  display: flex; align-items: center; gap: 8px;
  padding: 11px 12px; margin-bottom: 6px;
  border-radius: 13px; background: #fafbfc;
}
.log-main { flex: 1; min-width: 0; }
.log-name { font-size: 14.5px; font-weight: 600; }
.log-sub { font-size: 12px; color: var(--text-3); margin-top: 2px; }
.log-kcal { font-size: 14.5px; font-weight: 700; color: var(--text); white-space: nowrap; }
.log-kcal em { font-style: normal; font-size: 11px; font-weight: 500; color: var(--text-3); margin-left: 2px; }
.edit-link {
  border: none; background: transparent; color: var(--primary-600);
  font-size: 12px; font-weight: 600; cursor: pointer; padding: 4px 2px; white-space: nowrap;
}
.edit-link:active { opacity: .6; }
.log-edit { display: flex; align-items: center; gap: 6px; margin-top: 8px; flex-wrap: wrap; }
.edit-preview { font-size: 12.5px; font-weight: 700; color: var(--primary-600); }
.log-edit-btns { display: flex; gap: 8px; margin-top: 8px; }

/* ---------- 历史食物联想 ---------- */
.hist-wrap { position: relative; }
.hist-list {
  position: absolute; left: 0; right: 0; top: calc(100% + 4px); z-index: 30;
  background: #fff; border: 1px solid var(--line); border-radius: 12px;
  box-shadow: 0 8px 24px rgba(16, 24, 40, 0.12);
  max-height: 230px; overflow-y: auto; padding: 4px;
}
.hist-head { padding: 6px 10px 4px; font-size: 11.5px; color: var(--text-3); }
.hist-item {
  display: flex; align-items: center; justify-content: space-between; gap: 10px;
  width: 100%; border: none; background: transparent; text-align: left;
  padding: 9px 10px; border-radius: 9px; cursor: pointer; font-size: 13.5px; color: var(--text);
}
.hist-item:hover, .hist-item:active { background: var(--primary-50); }
.hist-name { font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.hist-meta { font-size: 12px; color: var(--text-3); white-space: nowrap; flex-shrink: 0; }
</style>
