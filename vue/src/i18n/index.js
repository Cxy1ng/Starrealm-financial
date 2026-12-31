import { ref } from 'vue'
import { createI18n } from 'vue-i18n'
import zhCnEl from 'element-plus/es/locale/lang/zh-cn'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import {
  LOCALE_OPTIONS,
  getLocalePrefs,
  normalizeLocaleCode,
  saveLocalePrefsToServer,
  setLocalePrefs,
  subscribeLocalePrefs,
  syncLocalePrefsFromServer
} from '@/utils/localePrefs.js'

const loadedMessages = new Set()

const ELEMENT_LOCALE_LOADERS = {
  'zh-CN': () => Promise.resolve(zhCnEl),
  'en-US': () => import('element-plus/es/locale/lang/en').then((m) => m.default || m),
  'ja-JP': () => import('element-plus/es/locale/lang/ja').then((m) => m.default || m),
  'de-DE': () => import('element-plus/es/locale/lang/de').then((m) => m.default || m)
}

const MESSAGE_LOADERS = {
  'zh-CN': () => import('./locales/zh-CN.js').then((m) => m.default || m),
  'en-US': () => import('./locales/en-US.js').then((m) => m.default || m),
  'ja-JP': () => import('./locales/ja-JP.js').then((m) => m.default || m),
  'de-DE': () => import('./locales/de-DE.js').then((m) => m.default || m)
}

const DAYJS_LOCALE_LOADERS = {
  'zh-CN': () => Promise.resolve('zh-cn'),
  'en-US': () => import('dayjs/locale/en').then(() => 'en'),
  'ja-JP': () => import('dayjs/locale/ja').then(() => 'ja'),
  'de-DE': () => import('dayjs/locale/de').then(() => 'de')
}

export const elementLocaleRef = ref(zhCnEl)
export const currentLocaleRef = ref(getLocalePrefs().locale)
export const localePrefsRef = ref(getLocalePrefs())

subscribeLocalePrefs((next) => {
  localePrefsRef.value = next
  currentLocaleRef.value = next.locale
})

export const i18n = createI18n({
  legacy: false,
  globalInjection: true,
  locale: currentLocaleRef.value,
  fallbackLocale: 'zh-CN',
  messages: {}
})

async function ensureLocaleAssets(localeCode) {
  const code = normalizeLocaleCode(localeCode)

  if (!loadedMessages.has(code)) {
    const loader = MESSAGE_LOADERS[code] || MESSAGE_LOADERS['zh-CN']
    const msgs = await loader()
    i18n.global.setLocaleMessage(code, msgs)
    loadedMessages.add(code)
  }

  // 始终确保 zh-CN 回退词典存在，避免冷启动外文环境极端缺键时出现原始 key
  if (code !== 'zh-CN' && !loadedMessages.has('zh-CN')) {
    const zhMsgs = await MESSAGE_LOADERS['zh-CN']()
    i18n.global.setLocaleMessage('zh-CN', zhMsgs)
    loadedMessages.add('zh-CN')
  }

  const [elLoc, dayjsKey] = await Promise.all([
    (ELEMENT_LOCALE_LOADERS[code] || ELEMENT_LOCALE_LOADERS['zh-CN'])(),
    (DAYJS_LOCALE_LOADERS[code] || DAYJS_LOCALE_LOADERS['zh-CN'])()
  ])
  elementLocaleRef.value = elLoc
  dayjs.locale(dayjsKey)
}

function applyHtmlLang(localeCode) {
  if (typeof document !== 'undefined' && document.documentElement) {
    document.documentElement.lang = localeCode
  }
}

/**
 * 异步载入并切换全站当前显示语言，同步更新 Element Plus 与 dayjs 区域包
 * @param {string} targetLocale
 * @param {{ persistLocal?: boolean, requestClient?: any }} [options]
 */
export async function setAppLocale(targetLocale, options = {}) {
  const code = normalizeLocaleCode(targetLocale)
  await ensureLocaleAssets(code)
  i18n.global.locale.value = code
  currentLocaleRef.value = code
  applyHtmlLang(code)

  if (options.persistLocal !== false) {
    setLocalePrefs({ locale: code })
  }
  if (options.requestClient) {
    await saveLocalePrefsToServer(options.requestClient, { locale: code })
  }
  return code
}

/**
 * 应用启动初始化：载入当前本地语言包，确保首帧挂载即渲染对应语言
 */
export async function initI18n() {
  const prefs = getLocalePrefs()
  await setAppLocale(prefs.locale, { persistLocal: false })
}

/**
 * 登录后从服务端同步个人语言、日期与主货币偏好
 */
export async function hydrateLocalePrefsAfterLogin(requestClient) {
  const synced = await syncLocalePrefsFromServer(requestClient)
  if (synced && synced.locale) {
    await setAppLocale(synced.locale, { persistLocal: false })
  }
  return synced
}

export function getLocaleOptionMeta(localeCode) {
  const code = normalizeLocaleCode(localeCode)
  return LOCALE_OPTIONS.find((item) => item.key === code) || LOCALE_OPTIONS[0]
}
