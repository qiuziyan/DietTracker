import axios from 'axios'

const TOKEN_KEY = 'diet_token'
export const auth = {
  getToken: () => localStorage.getItem(TOKEN_KEY) || '',
  setToken: (t: string) => localStorage.setItem(TOKEN_KEY, t),
  clear: () => localStorage.removeItem(TOKEN_KEY)
}

const api = axios.create({ baseURL: '/diet/api', timeout: 60000 })

// 请求携带登录令牌
api.interceptors.request.use((config) => {
  const t = auth.getToken()
  if (t) config.headers.Authorization = `Bearer ${t}`
  return config
})

// 登录失效（401）时回到登录页
api.interceptors.response.use(
  (r) => r,
  (err) => {
    const url: string = err?.config?.url || ''
    if (err?.response?.status === 401 && !url.startsWith('/auth/')) {
      auth.clear()
      if (!location.pathname.endsWith('/login')) location.href = '/diet/login'
    }
    return Promise.reject(err)
  }
)

export interface FoodItem {
  id?: number
  mealType?: string
  name: string
  amount: number
  unit: string
  calories: number
  protein: number
  fat: number
  carbs: number
  fiber: number
  /** 营养来源：table=标准食物成分表换算；ai=AI 估算；rule=内置规则 */
  source?: string
  matchedName?: string
  confidence?: string
}

export interface Target {
  calories: number | null
  protein: number | null
  fat: number | null
  carbs: number | null
  fiber: number | null
}

export interface Summary {
  date: string
  target: Target
  items: FoodItem[]
  intake: Target
  remaining: Target
  percent: Target
}

export interface MealLog {
  id?: number
  date?: string
  mealType?: string
  foodName: string
  amount: number
  unit: string
  calories: number
  protein: number
  fat: number
  carbs: number
  fiber: number
}

export interface BodyMetric {
  date: string
  weight: number | null
  waist: number | null
  chest: number | null
  hip: number | null
  arm: number | null
  thigh: number | null
  calf: number | null
  note?: string
}

export interface RecognizeResult {
  items: FoodItem[]
  /** AI 给出的文字分析说明（识别到了什么、怎么估算、如何采纳备注等） */
  analysis?: string
}

export interface ScanResult {
  found: boolean
  code: string
  type: string
  source?: string
  name?: string
  item?: FoodItem
  message?: string
}

export default {
  // 饮食
  summary(date: string) { return api.get<Summary>('/meals', { params: { date } }) },
  addMeal(log: MealLog) { return api.post('/meals', log) },
  addMeals(date: string, mealType: string, items: FoodItem[]) {
    return api.post('/meals/batch', { date, mealType, items })
  },
  deleteMeal(id: number) { return api.delete(`/meals/${id}`) },
  /** 修改已记录项的重量（营养按比例重算） */
  updateMeal(id: number, amount: number) { return api.put<MealLog>(`/meals/${id}`, { amount }) },
  /** 录入时检索历史吃过的食物（q 为空返回最近记录） */
  searchHistory(q: string) { return api.get<FoodItem[]>('/meals/history', { params: { q } }) },

  // 目标
  getTarget(date: string) { return api.get('/target', { params: { date } }) },
  saveTarget(date: string, t: Target) { return api.post('/target', t, { params: { date } }) },

  // 档案
  getProfile() { return api.get('/profile') },
  saveProfile(p: any) { return api.post('/profile', p) },
  defaultTarget() { return api.get('/profile/default-target') },

  // 身体
  getBody(date: string) { return api.get('/body', { params: { date } }) },
  saveBody(m: BodyMetric) { return api.post('/body', m) },
  bodyRange(start: string, end: string) { return api.get('/body/range', { params: { start, end } }) },

  // AI
  parseText(text: string) { return api.post('/ai/parse-text', { text }) },
  /** 单项食物：带补充描述让 AI 重新估算 */
  recalcItem(p: { name: string; amount: number; unit: string; calories: number; protein: number; fat: number; carbs: number; fiber: number; hint: string }) {
    return api.post<FoodItem>('/ai/recalc-item', p)
  },
  recognizeImage(file: File, mode?: 'label', note?: string) {
    const fd = new FormData()
    fd.append('file', file)
    if (mode) fd.append('mode', mode)
    if (note && note.trim()) fd.append('note', note.trim())
    // 视觉模型耗时可能较长，单独放宽超时
    return api.post<RecognizeResult>('/ai/recognize-image', fd, { timeout: 130000 })
  },
  /** 扫码（条码 / 二维码）查商品营养信息 */
  scanCode(code: string) { return api.post<ScanResult>('/ai/scan-code', { code }) },
  /** 拍营养成分表识别成功后，记住该条码对应的商品营养（每 100 克） */
  saveProductCache(p: { code: string; name: string; calories: number; protein: number; fat: number; carbs: number; fiber: number }) {
    return api.post('/ai/product-cache', p)
  },
  aiStatus() { return api.get('/ai/status') },

  // 登录
  authStatus() { return api.get('/auth/status') },
  register(username: string, password: string) { return api.post('/auth/register', { username, password }) },
  login(username: string, password: string) { return api.post('/auth/login', { username, password }) },
  logout() { return api.post('/auth/logout') },
  changePassword(oldPassword: string, newPassword: string) {
    return api.post('/auth/change-password', { oldPassword, newPassword })
  }
}
