/**
 * 前端 AI 模型展示名解析、品牌 SVG 识别、全站映射注入、思考强度档位与时间格式化工具
 */

export const DEFAULT_AI_MODEL_ID = 'deepseek-chat'
export const DEFAULT_AI_BASE_URL = 'https://api.deepseek.com'
export const DEFAULT_REASONING_EFFORT = 'medium'
export const LATEST_DEEPSEEK_FLASH_BUILD = '1214'

export const REASONING_EFFORT_OPTIONS = [
  { value: 'off', label: '关闭', shortLabel: '关', desc: '关闭深度思考，快速直接响应' },
  { value: 'low', label: '低', shortLabel: '低', desc: '轻量推理，兼顾速度与条理' },
  { value: 'medium', label: '中', shortLabel: '中', desc: '均衡思考强度（默认）' },
  { value: 'high', label: '高', shortLabel: '高', desc: '深度推理分析，耗时较长' }
]

export const DEFAULT_SITE_MODEL_MAPPINGS = [
  {
    pattern: 'deepseek-chat',
    matchType: 'exact',
    displayName: 'DeepSeek V4.1 Flash',
    badge: LATEST_DEEPSEEK_FLASH_BUILD,
    dashedLabel: `DeepSeek-V4.1-Flash-${LATEST_DEEPSEEK_FLASH_BUILD}`,
    brandKey: 'deepseek'
  },
  {
    pattern: 'deepseek-flash',
    matchType: 'exact',
    displayName: 'DeepSeek V4.1 Flash',
    badge: LATEST_DEEPSEEK_FLASH_BUILD,
    dashedLabel: `DeepSeek-V4.1-Flash-${LATEST_DEEPSEEK_FLASH_BUILD}`,
    brandKey: 'deepseek'
  },
  {
    pattern: 'deepseek-reasoner',
    matchType: 'exact',
    displayName: 'DeepSeek V4.1 R1',
    badge: LATEST_DEEPSEEK_FLASH_BUILD,
    dashedLabel: `DeepSeek-V4.1-R1-${LATEST_DEEPSEEK_FLASH_BUILD}`,
    brandKey: 'deepseek'
  },
  {
    pattern: 'deepseek-v4-pro',
    matchType: 'exact',
    displayName: 'DeepSeek V4',
    badge: 'Pro',
    dashedLabel: 'DeepSeek-V4-Pro',
    brandKey: 'deepseek'
  },
  {
    pattern: 'dsv4pro',
    matchType: 'exact',
    displayName: 'DeepSeek V4',
    badge: 'Pro',
    dashedLabel: 'DeepSeek-V4-Pro',
    brandKey: 'deepseek'
  }
]

let runtimeSiteMappings = [...DEFAULT_SITE_MODEL_MAPPINGS]

/**
 * 注入全站自定义模型映射表（从后端 /deepseek/model-mappings 或管理员保存后同步）
 * @param {Array} rules 映射规则数组
 */
export function setSiteModelMappings(rules) {
  if (Array.isArray(rules) && rules.length > 0) {
    runtimeSiteMappings = rules
      .filter((r) => r && String(r.pattern || '').trim())
      .map((r) => ({
        pattern: String(r.pattern).trim(),
        matchType: r.matchType === 'prefix' ? 'prefix' : 'exact',
        displayName: String(r.displayName || '').trim(),
        badge: String(r.badge || '').trim(),
        dashedLabel: String(r.dashedLabel || '').trim(),
        brandKey: String(r.brandKey || '').trim()
      }))
  } else {
    runtimeSiteMappings = [...DEFAULT_SITE_MODEL_MAPPINGS]
  }
}

export function getSiteModelMappings() {
  return runtimeSiteMappings
}

const VALID_EFFORTS = new Set(['off', 'low', 'medium', 'high'])
const NOISE_TOKENS = new Set(['latest', 'instruct', 'preview', 'exp', 'stable', 'beta', 'model', 'models'])
const TIER_WORDS = new Set(['pro', 'ultra', 'max', 'plus', 'mini', 'lite', 'turbo', 'nano', 'speciale'])
const VERSION_TOKEN_RE = /^v?\d+(?:\.\d+)*[a-z]?$/i
const DATE_8_RE = /^20\d{6}$/
const BUILD_4_RE = /^\d{4}$/
const DS_SHORT_RE = /^ds[-_.]?(?:v?\d|r1|chat|reasoner|flash|coder|pro|max|plus|lite|mini)/i

/**
 * 规范化思考强度枚举值
 * @param {string} effort 原始思考强度字符串
 * @returns {'off' | 'low' | 'medium' | 'high'} 规范化档位
 */
export function normalizeReasoningEffort(effort) {
  if (!effort || typeof effort !== 'string') {
    return DEFAULT_REASONING_EFFORT
  }
  const lower = effort.trim().toLowerCase()
  if (lower === 'none' || lower === 'close' || lower === 'disabled') {
    return 'off'
  }
  return VALID_EFFORTS.has(lower) ? lower : DEFAULT_REASONING_EFFORT
}

/**
 * 获取思考强度档位元信息
 * @param {string} effort 思考强度枚举
 */
export function getReasoningEffortOption(effort) {
  const normalized = normalizeReasoningEffort(effort)
  return REASONING_EFFORT_OPTIONS.find((item) => item.value === normalized) || REASONING_EFFORT_OPTIONS[2]
}

const stripVendorPrefix = (id) => {
  const clean = String(id || '').trim().replace(/^models\//, '')
  return clean.includes('/') ? clean.slice(clean.lastIndexOf('/') + 1) : clean
}

const isDeepSeekIdentifier = (lower) => lower.includes('deepseek') || DS_SHORT_RE.test(lower)

/**
 * 根据模型 ID 推断品牌图标键（对齐 16 大官方矢量品牌池）
 * @param {string} rawModelId 原始模型 ID
 * @returns {string}
 */
export function resolveBrandKey(rawModelId) {
  const rawLower = String(rawModelId || DEFAULT_AI_MODEL_ID).trim().toLowerCase()
  const core = stripVendorPrefix(rawLower)
  if (isDeepSeekIdentifier(core)) return 'deepseek'
  if (core.includes('gemini') || core.includes('gemma')) return 'gemini'
  if (core.includes('claude') || core.includes('anthropic')) return 'claude'
  if (core.includes('gpt') || /^o[134](?:-.+)?$/.test(core) || core.includes('openai') || rawLower.startsWith('openai/')) return 'gpt'
  if (core.includes('grok') || rawLower.includes('xai/')) return 'grok'
  if (core.includes('glm') || core.includes('chatglm') || core.includes('zhipu')) return 'glm'
  if (core.includes('qwen') || core.startsWith('qwq')) return 'qwen'
  if (core.includes('hunyuan')) return 'hunyuan'
  if (core.includes('kimi') || core.includes('moonshot')) return 'kimi'
  if (core.includes('doubao') || core.includes('skylark')) return 'doubao'
  if (core.includes('minimax') || core.startsWith('abab')) return 'minimax'
  if (core.includes('llama') || core.includes('meta')) return 'meta'
  if (core.includes('mistral') || core.includes('mixtral') || core.includes('codestral') || core.includes('pixtral')) return 'mistral'
  if (core.includes('perplexity') || core.includes('sonar')) return 'perplexity'
  if (core.includes('wenxin') || core.includes('ernie')) return 'wenxin'
  if (core.includes('stepfun') || /^step[-_]?\d/.test(core)) return 'stepfun'
  return 'generic'
}

const BRAND_DISPLAY_NAMES = {
  deepseek: 'DeepSeek',
  gemini: 'Gemini',
  gpt: 'GPT',
  openai: 'GPT',
  claude: 'Claude',
  grok: 'Grok',
  glm: 'GLM',
  qwen: 'Qwen',
  hunyuan: 'Hunyuan',
  kimi: 'Kimi',
  doubao: 'Doubao',
  minimax: 'MiniMax',
  meta: 'Llama',
  mistral: 'Mistral',
  perplexity: 'Perplexity',
  wenxin: 'ERNIE',
  stepfun: 'StepFun'
}

/**
 * 解析品牌简短主名称（如 DeepSeek / Gemini / GPT / Claude / GLM / Qwen）
 * @param {string} brandKey 品牌键
 * @param {string} fallbackDisplayName 回退完整显示名
 */
export function resolveBrandDisplayName(brandKey, fallbackDisplayName = '') {
  const key = String(brandKey || '').trim().toLowerCase()
  if (BRAND_DISPLAY_NAMES[key]) {
    return BRAND_DISPLAY_NAMES[key]
  }
  const clean = String(fallbackDisplayName || '').trim()
  return clean ? clean.split(/\s+/)[0] : 'AI'
}

/**
 * 拼装设置页连字符标准名称（例如 DeepSeek-V4.1-Flash-1214 / DeepSeek-V4-Pro）
 */
export function buildDashedLabel(displayName, badge, fallbackId = DEFAULT_AI_MODEL_ID) {
  const name = String(displayName || '').trim()
  const tag = String(badge || '').trim()
  if (!name) return fallbackId || DEFAULT_AI_MODEL_ID
  return (tag ? `${name} ${tag}` : name).replace(/\s+/g, '-')
}

const capitalizeToken = (token) => {
  if (!token) return ''
  const lower = token.toLowerCase()
  switch (lower) {
    case 'gpt': return 'GPT'
    case 'glm': return 'GLM'
    case 'ai': return 'AI'
    case 'deepseek': return 'DeepSeek'
    case 'qwen': return 'Qwen'
    case 'qwq': return 'QwQ'
    case '4o': return '4o'
    case 'pro': return 'Pro'
    default: return token.charAt(0).toUpperCase() + token.slice(1)
  }
}

const formatVersionNumber = (token) => (/^v\d/i.test(token) ? `V${token.slice(1)}` : token)

const formatVariantToken = (token) => {
  if (/^\d+(?:\.\d+)*$/.test(token)) return token
  if (/^\d+[bkmt]$/i.test(token)) return token.toUpperCase()
  return capitalizeToken(token)
}

const splitNonEmpty = (text) => String(text || '').split(/[-_]+/).filter(Boolean)

const parseVersionedBrand = (originalId, core, brandLower, brandLabel, colonTag, brandKey) => {
  const tokens = splitNonEmpty(core).filter((tok) => {
    const low = tok.toLowerCase()
    return low !== brandLower && !DATE_8_RE.test(low) && !NOISE_TOKENS.has(low)
  })
  if (tokens.length === 0) {
    return { id: originalId, displayName: brandLabel, badge: colonTag, brandKey }
  }
  if (tokens.length === 1) {
    return { id: originalId, displayName: brandLabel, badge: formatVariantToken(tokens[0]), brandKey }
  }
  const [first, second] = tokens
  if (VERSION_TOKEN_RE.test(first)) {
    return {
      id: originalId,
      displayName: `${brandLabel} ${formatVersionNumber(first)}`,
      badge: formatVariantToken(second),
      brandKey
    }
  }
  return {
    id: originalId,
    displayName: `${brandLabel} ${formatVariantToken(first)}`,
    badge: colonTag || formatVariantToken(tokens[tokens.length - 1]),
    brandKey
  }
}

const parseGeneric = (originalId, core, colonTag, brandKey) => {
  const tokens = splitNonEmpty(core).filter((tok) => {
    const low = tok.toLowerCase()
    return !DATE_8_RE.test(low) && !NOISE_TOKENS.has(low)
  })
  if (tokens.length === 0) {
    return { id: originalId, displayName: originalId, badge: colonTag, brandKey }
  }
  if (tokens.length === 1) {
    return { id: originalId, displayName: capitalizeToken(tokens[0]), badge: colonTag, brandKey }
  }
  const head = tokens.slice(0, -1).map(capitalizeToken).join(' ')
  const badge = colonTag || formatVariantToken(tokens[tokens.length - 1])
  return { id: originalId, displayName: head, badge, brandKey }
}

const parseDeepSeek = (originalId, core, lower, colonTag) => {
  if (lower === 'deepseek-chat' || lower === 'deepseek-v4.1-flash' || lower === 'deepseek-flash') {
    return { id: originalId, displayName: 'DeepSeek V4.1 Flash', badge: LATEST_DEEPSEEK_FLASH_BUILD, brandKey: 'deepseek' }
  }
  if (lower === 'deepseek-reasoner') {
    return { id: originalId, displayName: 'DeepSeek V4.1 R1', badge: LATEST_DEEPSEEK_FLASH_BUILD, brandKey: 'deepseek' }
  }

  // 拆解连写写法：DSV4Pro -> ds-v4-pro、v4.1flash1214 -> v4.1-flash-1214（保留小数点版本号）
  const expanded = lower
    .replace(/^deepseek[-_.]?/, 'deepseek-')
    .replace(/^ds(?=v?\d|r1|chat|reasoner|flash|coder|pro|max|plus|lite|mini)/, 'ds-')
    .replace(/(v?\d+(?:\.\d+)?)(?=[a-z])/g, '$1-')
    .replace(/(pro|ultra|max|plus|mini|lite|turbo|flash|coder|r1)(?=\d{4}\b)/g, '$1-')

  const parts = expanded.split(/[-_\s]+/).filter(Boolean)
  let build = ''
  let version = ''
  let tier = ''
  const isReasoner = lower.includes('reasoner') || parts.includes('r1')
  const isCoder = lower.includes('coder')
  const isFlash = lower.includes('flash')

  for (const p of parts) {
    if (p === 'deepseek' || p === 'ds' || DATE_8_RE.test(p) || NOISE_TOKENS.has(p)) continue
    if (BUILD_4_RE.test(p)) {
      build = p
    } else if (/^v?\d+(?:\.\d+)*$/.test(p)) {
      version = p.startsWith('v') ? `V${p.slice(1)}` : `V${p}`
    } else if (TIER_WORDS.has(p)) {
      tier = capitalizeToken(p)
    }
  }

  if (isReasoner) {
    const main = `DeepSeek ${version ? `${version} ` : ''}R1`.trim()
    return { id: originalId, displayName: main, badge: build || tier || colonTag || LATEST_DEEPSEEK_FLASH_BUILD, brandKey: 'deepseek' }
  }
  if (isFlash) {
    const ver = version || 'V4.1'
    return { id: originalId, displayName: `DeepSeek ${ver} Flash`, badge: build || tier || LATEST_DEEPSEEK_FLASH_BUILD, brandKey: 'deepseek' }
  }
  if (isCoder) {
    const main = version ? `DeepSeek ${version} Coder` : 'DeepSeek Coder'
    return { id: originalId, displayName: main, badge: build || tier || colonTag, brandKey: 'deepseek' }
  }
  if (version && tier) {
    if (build) {
      return { id: originalId, displayName: `DeepSeek ${version} ${tier}`, badge: build, brandKey: 'deepseek' }
    }
    return { id: originalId, displayName: `DeepSeek ${version}`, badge: tier, brandKey: 'deepseek' }
  }
  if (version && build) {
    return { id: originalId, displayName: `DeepSeek ${version}`, badge: build, brandKey: 'deepseek' }
  }
  if (tier) {
    return { id: originalId, displayName: 'DeepSeek', badge: build ? `${tier} ${build}` : tier, brandKey: 'deepseek' }
  }
  if (build) {
    return { id: originalId, displayName: 'DeepSeek V4.1 Flash', badge: build, brandKey: 'deepseek' }
  }
  if (version) {
    return { id: originalId, displayName: 'DeepSeek', badge: version, brandKey: 'deepseek' }
  }
  return parseGeneric(originalId, core, colonTag, 'deepseek')
}

const parseClaude = (originalId, core, colonTag) => {
  const cleaned = core.replace(/[-_]?20\d{6}$/i, '').replace(/[-_]latest$/i, '')
  const tierMatch = /\b(sonnet|opus|haiku)\b/i.exec(cleaned.replace(/_/g, '-'))
  const tier = tierMatch ? capitalizeToken(tierMatch[1]) : ''

  const withoutBrand = cleaned
    .replace(/^claude[-_]*/i, '')
    .replace(/[-_]*(sonnet|opus|haiku)[-_]*/gi, '-')
  const verNums = splitNonEmpty(withoutBrand).filter((tok) => /^\d+(?:\.\d+)?$/.test(tok))
  let version = ''
  if (verNums.length === 2 && !verNums[0].includes('.') && !verNums[1].includes('.')) {
    version = `${verNums[0]}.${verNums[1]}`
  } else if (verNums.length > 0) {
    version = verNums[0]
  }

  if (version && tier) {
    return { id: originalId, displayName: `Claude ${version}`, badge: tier, brandKey: 'claude' }
  }
  if (tier) {
    return { id: originalId, displayName: 'Claude', badge: tier, brandKey: 'claude' }
  }
  if (version) {
    return { id: originalId, displayName: 'Claude', badge: version, brandKey: 'claude' }
  }
  return parseGeneric(originalId, core, colonTag, 'claude')
}

const findMatchingRule = (modelId, core, rules) => {
  if (!Array.isArray(rules) || rules.length === 0) return null
  const fullLower = modelId.toLowerCase()
  const coreLower = core.toLowerCase()

  for (const rule of rules) {
    if (!rule || !rule.pattern || rule.matchType === 'prefix') continue
    const pFull = String(rule.pattern).trim().toLowerCase()
    const pCore = stripVendorPrefix(pFull).toLowerCase()
    if (fullLower === pFull || coreLower === pCore) return rule
  }

  let best = null
  let bestLen = -1
  for (const rule of rules) {
    if (!rule || !rule.pattern || rule.matchType !== 'prefix') continue
    const pFull = String(rule.pattern).trim().toLowerCase()
    const pCore = stripVendorPrefix(pFull).toLowerCase()
    if ((fullLower.startsWith(pFull) || coreLower.startsWith(pCore)) && pCore.length > bestLen) {
      best = rule
      bestLen = pCore.length
    }
  }
  return best
}

/**
 * 将模型 ID 格式化为「主名称 + 小徽章 + 设置页连字符全称 + 品牌图标键」
 * @param {string} rawModelId 原始模型 ID
 * @param {Array} customRules 可选自定义规则表（默认使用注入的全局全站映射）
 * @returns {{ id: string, displayName: string, badge: string, dashedLabel: string, brandKey: string, fullLabel: string }}
 */
export function formatAiModelDisplay(rawModelId, customRules = runtimeSiteMappings) {
  const modelId = rawModelId && String(rawModelId).trim() ? String(rawModelId).trim() : DEFAULT_AI_MODEL_ID
  let core = stripVendorPrefix(modelId)
  let colonTag = ''
  const colonIdx = core.indexOf(':')
  if (colonIdx > 0 && colonIdx < core.length - 1) {
    colonTag = capitalizeToken(core.slice(colonIdx + 1))
    core = core.slice(0, colonIdx)
  }

  const matched = findMatchingRule(modelId, core, customRules)
  if (matched && matched.displayName) {
    const badge = matched.badge || colonTag || ''
    const displayName = matched.displayName
    const dashedLabel = matched.dashedLabel || buildDashedLabel(displayName, badge, modelId)
    const brandKey = matched.brandKey || resolveBrandKey(modelId)
    return {
      id: modelId,
      displayName,
      badge,
      dashedLabel,
      brandKey,
      brandName: resolveBrandDisplayName(brandKey, displayName),
      fullLabel: badge ? `${displayName} [${badge}]` : displayName
    }
  }

  const lower = core.toLowerCase()
  const fallbackBrand = resolveBrandKey(modelId)
  let parsed
  if (isDeepSeekIdentifier(lower)) {
    parsed = parseDeepSeek(modelId, core, lower, colonTag)
  } else if (lower.includes('gemini')) {
    parsed = parseVersionedBrand(modelId, core, 'gemini', 'Gemini', colonTag, 'gemini')
  } else if (lower.includes('gpt') || /^o[134](?:-.+)?$/.test(lower)) {
    if (/^o[134](?:-.+)?$/.test(lower)) {
      const tokens = splitNonEmpty(core)
      parsed = {
        id: modelId,
        displayName: `OpenAI ${tokens[0].toLowerCase()}`,
        badge: tokens.length > 1 ? capitalizeToken(tokens[1]) : colonTag,
        brandKey: 'gpt'
      }
    } else {
      parsed = parseVersionedBrand(modelId, core, 'gpt', 'GPT', colonTag, 'gpt')
    }
  } else if (lower.includes('claude')) {
    parsed = parseClaude(modelId, core, colonTag)
  } else if (lower.includes('glm')) {
    parsed = parseVersionedBrand(modelId, core, 'glm', 'GLM', colonTag, 'glm')
  } else if (lower.includes('qwen') || lower.startsWith('qwq')) {
    if (lower.startsWith('qwq')) {
      parsed = parseVersionedBrand(modelId, core, 'qwq', 'QwQ', colonTag, 'qwen')
    } else {
      const normalized = core.replace(/^qwen(\d)/i, 'qwen-$1')
      parsed = parseVersionedBrand(modelId, normalized, 'qwen', 'Qwen', colonTag, 'qwen')
    }
  } else {
    parsed = parseGeneric(modelId, core, colonTag, fallbackBrand)
  }

  const resolvedBrandKey = parsed.brandKey || fallbackBrand
  const dashedLabel = buildDashedLabel(parsed.displayName, parsed.badge, modelId)
  return {
    ...parsed,
    brandKey: resolvedBrandKey,
    brandName: resolveBrandDisplayName(resolvedBrandKey, parsed.displayName),
    dashedLabel,
    fullLabel: parsed.badge ? `${parsed.displayName} [${parsed.badge}]` : parsed.displayName
  }
}

/**
 * 结合后端返回的状态/偏好对象解析统一模型展示
 * @param {object} payload 后端接口返回的数据载荷
 */
export function resolveModelDisplayFromPayload(payload = {}) {
  if (payload && payload.model) {
    const badge = payload.build !== undefined && payload.build !== null ? String(payload.build) : ''
    const id = payload.modelId || DEFAULT_AI_MODEL_ID
    const brandKey = payload.brandKey || resolveBrandKey(id)
    const dashedLabel = payload.dashedLabel || buildDashedLabel(payload.model, badge, id)
    return {
      id,
      displayName: payload.model,
      badge,
      dashedLabel,
      brandKey,
      brandName: resolveBrandDisplayName(brandKey, payload.model),
      fullLabel: badge ? `${payload.model} [${badge}]` : payload.model
    }
  }
  return formatAiModelDisplay(payload?.modelId || DEFAULT_AI_MODEL_ID)
}

const pad2 = (n) => String(n).padStart(2, '0')

/**
 * 格式化完整消息时间 YYYY-MM-DD HH:mm:ss（兼容旧历史字符串）
 * @param {Date | number | string} input 可选日期对象、时间戳或已有时间串
 */
export function formatMessageDateTime(input = new Date()) {
  if (typeof input === 'string') {
    const trimmed = input.trim()
    if (!trimmed) return formatMessageDateTime(new Date())
    if (/^\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}$/.test(trimmed)) {
      return trimmed
    }
    if (/^\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}$/.test(trimmed)) {
      return trimmed
    }
    if (/^\d{2}:\d{2}(:\d{2})?$/.test(trimmed)) {
      return trimmed.slice(0, 5)
    }
  }
  const d = input instanceof Date ? input : new Date(input)
  const target = Number.isNaN(d.getTime()) ? new Date() : d
  return `${target.getFullYear()}-${pad2(target.getMonth() + 1)}-${pad2(target.getDate())} ${pad2(target.getHours())}:${pad2(target.getMinutes())}:${pad2(target.getSeconds())}`
}

/**
 * 格式化侧边栏临时对话短时间 HH:mm
 * @param {Date | number | string} input 可选日期对象或时间戳
 */
export function formatShortTime(input = new Date()) {
  const d = input instanceof Date ? input : new Date(input)
  const target = Number.isNaN(d.getTime()) ? new Date() : d
  return `${pad2(target.getHours())}:${pad2(target.getMinutes())}`
}

/**
 * 格式化 Finexly 汇率更新时间（将 10 位秒级或 13 位毫秒级时间戳转为 YYYY-MM-DD HH:mm:ss）
 * @param {string | number} raw 后端返回的 updateTime 字段
 */
export function formatRateSyncTime(raw) {
  if (raw === null || raw === undefined || String(raw).trim() === '') {
    const now = new Date()
    return `${now.getFullYear()}-${pad2(now.getMonth() + 1)}-${pad2(now.getDate())} ${pad2(now.getHours())}:${pad2(now.getMinutes())}:${pad2(now.getSeconds())}`
  }
  const str = String(raw).trim()
  let d = null
  if (/^\d{10}$/.test(str)) {
    d = new Date(Number(str) * 1000)
  } else if (/^\d{13}$/.test(str)) {
    d = new Date(Number(str))
  } else if (/^\d{4}-\d{2}-\d{2}T/.test(str)) {
    d = new Date(str)
  }
  if (d && !Number.isNaN(d.getTime())) {
    return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}:${pad2(d.getSeconds())}`
  }
  return str
}

/**
 * 广播用户 AI 配置或全站映射表更新事件
 * @param {object} prefs 最新配置载荷
 */
export function notifyAiConfigChanged(prefs = {}) {
  if (typeof window === 'undefined' || typeof window.dispatchEvent !== 'function') return
  window.dispatchEvent(new CustomEvent('ai-config-change', { detail: prefs }))
}
