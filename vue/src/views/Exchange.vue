<template>
  <div class="assistant-sidebar">
    <!-- ================= 上半部分：紧凑云母实时汇率换算器（通过后端请求 Finexly 单价汇率，前端本地实时乘算金额） ================= -->
    <div class="exchange-panel">
      <div v-if="isRateRefreshing && !showRateSkeleton" class="sr-refresh-indicator"></div>
      <div class="panel-header">
        <div class="panel-title-wrap">
          <span class="panel-icon-badge">
            <el-icon><Coin /></el-icon>
          </span>
          <span class="panel-title">{{ t('exchange.rateTitle') }}</span>
        </div>
        <div class="panel-actions">
          <span v-if="showRateSkeleton" class="sr-rate-badge-skeleton" aria-hidden="true"></span>
          <span v-else-if="exchangeRate" class="rate-badge num-font">
            1 {{ data.form.base }} = {{ Number(exchangeRate).toFixed(4) }} {{ data.form.target }}
          </span>
          <el-tooltip :content="t('exchange.refreshRateTip')" placement="top">
            <button
                type="button"
                class="refresh-icon-btn"
                :disabled="data.loading"
                :title="t('exchange.refreshRateTip')"
                @click="fetchExchangeRate"
            >
              <el-icon :class="{ 'is-loading': data.loading }"><Refresh /></el-icon>
            </button>
          </el-tooltip>
        </div>
      </div>

      <!-- 币种选择与互换：仅在切换币种或点击刷新时向 API 查询单价汇率 -->
      <div class="currency-swap-row">
        <el-select v-model="data.form.base" size="default" @change="fetchExchangeRate" class="currency-select">
          <el-option
              v-for="c in data.currencies"
              :key="c.code"
              :label="`${t('exchange.currencies.' + c.code)} (${c.code})`"
              :value="c.code"
          />
        </el-select>

        <el-button circle size="small" class="swap-btn" @click="swapCurrencies" :title="t('exchange.swapTip')">
          <el-icon><Switch /></el-icon>
        </el-button>

        <el-select v-model="data.form.target" size="default" @change="fetchExchangeRate" class="currency-select">
          <el-option
              v-for="c in data.currencies"
              :key="c.code"
              :label="`${t('exchange.currencies.' + c.code)} (${c.code})`"
              :value="c.code"
          />
        </el-select>
      </div>

      <!-- 金额输入与本地实时乘算结果：修改金额不触发任何网络请求，直接在本地用 amount * exchangeRate 实时计算 -->
      <div class="amount-convert-grid">
        <div class="amount-box">
          <span class="box-label">{{ t('exchange.holdAmount', { code: data.form.base }) }}</span>
          <el-input
              v-model.number="data.form.amount"
              type="number"
              min="0"
              :placeholder="t('exchange.amountPh')"
              class="num-font"
          />
        </div>
        <div class="amount-box result-highlight">
          <span class="box-label">{{ t('exchange.convertedAmount', { code: data.form.target }) }}</span>
          <div v-if="showRateSkeleton" class="sr-converted-skeleton" aria-hidden="true"></div>
          <div v-else class="converted-val num-font">
            {{ convertedResult }}
          </div>
        </div>
      </div>

      <div class="exchange-foot">
        <span>{{ rateStatusText }}</span>
        <el-button link size="small" type="primary" @click="askRateAdvice">{{ t('exchange.askRateAdviceBtn') }}</el-button>
      </div>
    </div>

    <!-- ================= 下半部分：客服样式 DeepSeek 流式聊天窗口 ================= -->
    <div class="chat-widget">
      <!-- 客服窗口头部：模型名 + 小字版本号 + 连通性指示灯 -->
      <div class="chat-header">
        <div class="chat-title-group">
          <div class="ai-avatar-badge">
            <AiModelLogo :brand="activeModelDisplay.brandKey" :model-id="activeModelState.modelId" :size="22" tone="color" />
          </div>
          <div class="model-info">
            <div class="model-name-row">
              <span class="model-main-name">{{ activeModelDisplay.displayName }}</span>
              <span v-if="activeModelDisplay.badge" class="model-sub-ver num-font">{{ activeModelDisplay.badge }}</span>
            </div>
            <div class="model-status-row" @click="checkConnectivity" :title="t('exchange.statusTitleClick')">
              <span class="status-dot" :class="connStatus.state"></span>
              <span class="status-text">
                {{ isTyping ? t('exchange.typingLabel') : connStatusText }}
              </span>
            </div>
          </div>
        </div>

        <div class="chat-header-tools">
          <el-tooltip :content="t('exchange.checkStatusTip')" placement="top">
            <el-button circle size="small" text @click="checkConnectivity" :loading="connStatus.checking">
              <el-icon><Refresh /></el-icon>
            </el-button>
          </el-tooltip>
          <el-tooltip :content="t('exchange.clearChatTip')" placement="top">
            <el-button circle size="small" text @click="clearChat">
              <el-icon><Delete /></el-icon>
            </el-button>
          </el-tooltip>
        </div>
      </div>

      <!-- 消息气泡列表区 -->
      <div ref="chatScrollRef" class="chat-messages" @scroll="handleChatScroll">
        <div
            v-for="(msg, index) in messages"
            :key="index"
            class="msg-row"
            :class="msg.role === 'user' ? 'msg-user' : 'msg-assistant'"
        >
          <div v-if="msg.role === 'assistant'" class="msg-avatar">
            <AiModelLogo :brand="activeModelDisplay.brandKey" :model-id="activeModelState.modelId" :size="16" tone="color" />
          </div>

          <div class="msg-bubble-wrap">
            <!-- 等待首个流式 Token 期间展示类 Telegram 的对方输入中动画 -->
            <div v-if="msg.role === 'assistant' && msg.waitingFirstToken" class="tg-typing-bubble">
              <div class="tg-dots">
                <span></span>
                <span></span>
                <span></span>
              </div>
              <span class="tg-typing-label">{{ t('exchange.brandTyping', { brand: activeModelDisplay.brandName }) }}</span>
            </div>

            <!-- 正常/流式输出中的气泡 -->
            <div
                v-else
                class="msg-bubble"
                :class="{ 'streaming-cursor': msg.streaming }"
            >
              <div
                  v-if="msg.role === 'assistant'"
                  class="markdown-chat"
                  @click="handleSidebarMarkdownClick($event)"
                  v-html="renderMarkdown(msg.content)"
              ></div>
              <div v-else class="user-text">{{ msg.content }}</div>

              <!-- 侧边栏 AI 回复底部小工具栏：仅在流式输出结束后出现，包含复制、生成完成时间与免责提示语 -->
              <div v-if="msg.role === 'assistant' && !msg.waitingFirstToken && !msg.streaming" class="sidebar-ai-footer">
                <div class="sidebar-footer-left">
                  <button type="button" class="sidebar-copy-btn" @click="copyMessageText(msg.content)">
                    <el-icon><CopyDocument /></el-icon>
                    <span>{{ t('exchange.copyBtn') }}</span>
                  </button>
                  <span class="sidebar-footer-time num-font">{{ msg.time }}</span>
                </div>
                <span class="sidebar-footer-disclaimer">{{ t('exchange.aiDisclaimer') }}</span>
              </div>
            </div>
            <div v-if="msg.role === 'user'" class="msg-time num-font">{{ msg.time }}</div>
          </div>
        </div>
      </div>

      <!-- 快捷提问胶囊 -->
      <div class="quick-prompts">
        <span class="prompt-chip" @click="sendQuickPrompt(t('exchange.quickPrompt1Text'))">
          <el-icon><TrendCharts /></el-icon> {{ t('exchange.quickPrompt1Chip') }}
        </span>
        <span class="prompt-chip" @click="sendQuickPrompt(t('exchange.quickPrompt2Text'))">
          <el-icon><PieChart /></el-icon> {{ t('exchange.quickPrompt2Chip') }}
        </span>
        <span class="prompt-chip" @click="sendQuickPrompt(t('exchange.quickPrompt3Text'))">
          <el-icon><Aim /></el-icon> {{ t('exchange.quickPrompt3Chip') }}
        </span>
      </div>

      <!-- 底部客服消息发送栏 -->
      <div class="chat-input-bar">
        <div class="chat-composer-box" :class="{ 'has-content': chatInput.trim().length > 0, 'is-banned': aiBanned }">
          <el-input
              v-model="chatInput"
              type="textarea"
              :autosize="{ minRows: 2, maxRows: 3 }"
              :placeholder="aiBanned ? t('exchange.inputBannedPh') : t('exchange.inputPh')"
              :disabled="isTyping || aiBanned"
              resize="none"
              class="chat-inline-textarea"
              @keydown.enter.exact.prevent="sendMessage"
          />
          <div class="composer-right-actions">
            <el-dropdown
                trigger="click"
                placement="top-end"
                :disabled="isTyping || aiBanned"
                @command="handleReasoningEffortSelect"
            >
              <button
                  type="button"
                  class="exchange-effort-pill"
                  :disabled="isTyping || aiBanned"
                  :title="t('exchange.effortTooltip', { label: t(`personal.effortOptions.${activeReasoningOption.value}.label`), desc: t(`personal.effortOptions.${activeReasoningOption.value}.desc`) })"
              >
                <span>{{ t('exchange.effortShortPrefix', { short: t(`personal.effortOptions.${activeReasoningOption.value}.label`) }) }}</span>
                <el-icon :size="11"><AiArrowDownIcon /></el-icon>
              </button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                      v-for="opt in REASONING_EFFORT_OPTIONS"
                      :key="opt.value"
                      :command="opt.value"
                  >
                    <div class="exchange-effort-row" :class="{ 'is-selected': activeModelState.reasoningEffort === opt.value }">
                      <div class="exchange-effort-text">
                        <span class="exchange-effort-title">{{ t(`personal.effortOptions.${opt.value}.label`) }}</span>
                        <span class="exchange-effort-desc">{{ t(`personal.effortOptions.${opt.value}.desc`) }}</span>
                      </div>
                      <el-icon v-if="activeModelState.reasoningEffort === opt.value" :size="13"><AiCheckIcon /></el-icon>
                    </div>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>

            <Transition name="btn-slide-pop">
              <button
                  v-if="isTyping"
                  type="button"
                  class="embedded-send-circle-btn is-stop"
                  :title="t('exchange.stopBtnTip')"
                  :aria-label="t('exchange.stopBtnTip')"
                  @click="stopExchangeStream"
              >
                <span class="stop-stream-square"></span>
              </button>
              <button
                  v-else-if="chatInput.trim().length > 0"
                  type="button"
                  class="embedded-send-circle-btn"
                  :disabled="!chatInput.trim() || aiBanned"
                  :title="aiBanned ? t('exchange.sendDisabledTip') : t('exchange.sendBtnTip')"
                  :aria-label="t('exchange.sendAria')"
                  @click="sendMessage"
              >
                <el-icon><Promotion /></el-icon>
              </button>
            </Transition>
          </div>
        </div>
      </div>
      <div class="sidebar-ephemeral-notice">
        {{ t('exchange.ephemeralNotice') }}
      </div>
    </div>

    <LegalAgreementDialog
        v-model="legalDialogVisible"
        v-model:activeTab="legalActiveTab"
        @agree="legalDialogVisible = false"
    />
  </div>
</template>

<script setup>
import { reactive, ref, computed, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import {
  Refresh,
  Delete,
  Coin,
  Switch,
  TrendCharts,
  PieChart,
  Aim,
  CopyDocument,
  Promotion,
  Loading
} from '@element-plus/icons-vue'
import { ArrowDown as AiArrowDownIcon, Check as AiCheckIcon } from '@element-plus/icons-vue'
import MarkdownIt from 'markdown-it'
import request from '@/utils/request.js'
import { buildApiUrl } from '@/utils/apiBase.js'
import LegalAgreementDialog from '@/components/LegalAgreementDialog.vue'
import AiModelLogo from '@/components/AiModelLogo.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'
import { inspectUserPromptLocally } from '@/utils/aiGuardrail.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import { currentLocaleRef } from '@/i18n/index.js'
import {
  DEFAULT_AI_MODEL_ID,
  DEFAULT_REASONING_EFFORT,
  REASONING_EFFORT_OPTIONS,
  formatRateSyncTime,
  formatShortTime,
  getReasoningEffortOption,
  normalizeReasoningEffort,
  resolveModelDisplayFromPayload,
  setSiteModelMappings
} from '@/utils/aiModel.js'

const { t } = useI18n()
const legalDialogVisible = ref(false)
const legalActiveTab = ref('agreement')

const handleSidebarMarkdownClick = (event) => {
  const linkEl = event.target?.closest?.('a')
  if (!linkEl) return
  const href = linkEl.getAttribute('href') || ''
  if (href === '#xingjie-agreement') {
    event.preventDefault()
    legalActiveTab.value = 'agreement'
    legalDialogVisible.value = true
  } else if (href === '#xingjie-feedback') {
    event.preventDefault()
    ElMessage.info(t('exchange.appealInfo'))
  }
}

const md = new MarkdownIt({ html: false, linkify: true, breaks: true })
const renderMarkdown = (text) => md.render(text || '')

// ==================== 上半部分：Finexly 汇率获取 + 本地金额实时乘算 ====================
const data = reactive({
  user: getStoredLoginUser(),
  form: {
    base: 'USD',
    target: 'CNY',
    amount: 100
  },
  currencies: [
    { name: '美元', code: 'USD' },
    { name: '人民币', code: 'CNY' },
    { name: '欧元', code: 'EUR' },
    { name: '日元', code: 'JPY' },
    { name: '港币', code: 'HKD' },
    { name: '英镑', code: 'GBP' },
    { name: '澳元', code: 'AUD' },
    { name: '加元', code: 'CAD' },
    { name: '新台币', code: 'TWD' },
    { name: '韩元', code: 'KRW' }
  ],
  loading: false
})

// 从后端 /exchange/rate (Finexly API) 拿到的单价汇率
const exchangeRate = ref(0)
const updateTime = ref('')
const rateErrorMsg = ref('')

// 纯本地计算折合结果：修改金额时无需请求 API，立即响应
const convertedResult = computed(() => {
  const amt = Number(data.form.amount)
  const rate = Number(exchangeRate.value)
  if (Number.isNaN(amt) || amt < 0 || !rate) {
    return '0.00'
  }
  return (amt * rate).toFixed(4)
})

const rateStatusText = computed(() => {
  if (rateErrorMsg.value) return rateErrorMsg.value
  if (updateTime.value) return t('exchange.rateUpdated', { time: updateTime.value })
  return t('exchange.rateIdle')
})

const {
  showSkeleton: showRateSkeleton,
  isRefreshing: isRateRefreshing,
  beginLoad: beginRateLoad,
  endLoad: endRateLoad,
} = useSkeletonBuffer()

const fetchExchangeRate = async () => {
  const { base, target } = data.form
  rateErrorMsg.value = ''
  const loadSeq = beginRateLoad()

  if (base === target) {
    exchangeRate.value = 1
    updateTime.value = formatRateSyncTime()
    endRateLoad(loadSeq)
    return
  }

  data.loading = true
  try {
    const res = await request.get('/exchange/rate', {
      params: { from: base, to: target }
    })
    if (res.code === 200 && res.data?.rate) {
      exchangeRate.value = Number(res.data.rate)
      updateTime.value = formatRateSyncTime(res.data.updateTime)
    } else {
      exchangeRate.value = 0
      rateErrorMsg.value = res.msg || t('exchange.rateServiceMissing')
    }
  } catch (err) {
    rateErrorMsg.value = t('exchange.rateServiceUnavailable')
  } finally {
    data.loading = false
    endRateLoad(loadSeq)
  }
}

const swapCurrencies = () => {
  const temp = data.form.base
  data.form.base = data.form.target
  data.form.target = temp
  fetchExchangeRate()
}

// ==================== 下半部分：DeepSeek 连通性与流式客服聊天 ====================
const aiBanned = ref(false)
const connStatus = reactive({
  checking: false,
  connected: false,
  state: 'checking',
  messageKey: 'exchange.statusChecking',
  rawMessage: '',
  latencySuffix: ''
})

const connStatusText = computed(() => {
  if (connStatus.messageKey) {
    const base = t(connStatus.messageKey)
    return connStatus.latencySuffix ? `${base} · ${connStatus.latencySuffix}` : base
  }
  return connStatus.rawMessage || t('exchange.statusDefaultOnline')
})

const defaultModelMeta = resolveModelDisplayFromPayload({ modelId: DEFAULT_AI_MODEL_ID })
const activeModelState = reactive({
  modelId: DEFAULT_AI_MODEL_ID,
  displayName: defaultModelMeta.displayName,
  badge: defaultModelMeta.badge,
  brandName: defaultModelMeta.brandName,
  brandKey: defaultModelMeta.brandKey,
  reasoningEffort: DEFAULT_REASONING_EFFORT
})
const hasSessionEffortOverride = ref(false)

const activeModelDisplay = computed(() => ({
  id: activeModelState.modelId,
  displayName: activeModelState.displayName,
  badge: activeModelState.badge,
  brandName: activeModelState.brandName,
  brandKey: activeModelState.brandKey,
  fullLabel: activeModelState.badge
    ? `${activeModelState.displayName} ${activeModelState.badge}`
    : activeModelState.displayName
}))

const activeReasoningOption = computed(() =>
  getReasoningEffortOption(activeModelState.reasoningEffort)
)

const buildGreetingContent = (brandName) =>
  t('exchange.greeting', { brand: brandName })

const applyAiRuntimeMeta = (payload = {}, { forceEffort = false } = {}) => {
  const resolved = resolveModelDisplayFromPayload(payload)
  activeModelState.modelId = resolved.id
  activeModelState.displayName = resolved.displayName
  activeModelState.badge = resolved.badge
  activeModelState.brandName = resolved.brandName
  activeModelState.brandKey = resolved.brandKey
  if (payload.reasoningEffort && (forceEffort || !hasSessionEffortOverride.value)) {
    activeModelState.reasoningEffort = normalizeReasoningEffort(payload.reasoningEffort)
  }
  if (messages.value.length > 0 && messages.value[0].isGreeting) {
    messages.value[0].content = buildGreetingContent(resolved.brandName)
  }
}

const handleReasoningEffortSelect = (effort) => {
  activeModelState.reasoningEffort = normalizeReasoningEffort(effort)
  hasSessionEffortOverride.value = true
}

const syncPublicModelMappings = async () => {
  try {
    const mapRes = await request.get('/deepseek/model-mappings')
    if (mapRes.code === 200 && Array.isArray(mapRes.data?.mappings)) {
      setSiteModelMappings(mapRes.data.mappings)
    }
  } catch {
    // 忽略映射同步失败
  }
}

const handleAiConfigChange = async (event) => {
  const detail = event?.detail
  if (!detail) return
  if (detail.mappingsUpdated) {
    await syncPublicModelMappings()
    checkConnectivity()
    return
  }
  hasSessionEffortOverride.value = false
  applyAiRuntimeMeta(detail, { forceEffort: true })
  checkConnectivity()
}

const checkConnectivity = async () => {
  connStatus.checking = true
  connStatus.state = 'checking'
  connStatus.messageKey = 'exchange.statusChecking'
  connStatus.rawMessage = ''
  connStatus.latencySuffix = ''
  try {
    const res = await request.get('/deepseek/status')
    if (res.code === 200 && res.data) {
      applyAiRuntimeMeta(res.data)
      aiBanned.value = !!res.data.aiBanned
      connStatus.connected = !!res.data.connected
      connStatus.state = res.data.state || (res.data.connected ? 'online' : 'error')
      const serverMsg = String(res.data.message || '').trim()
      const onlineMatch = serverMsg.match(/^(?:已连接|在线)(?:\s*[·•|]\s*(.+))?$/)
      const offlineMatch = serverMsg.match(/^(?:未连接|未配置\s*API\s*Key)(?:\s*[·•|]\s*(.+))?$/i)
      if (!serverMsg || onlineMatch) {
        connStatus.messageKey = res.data.connected ? 'exchange.statusDefaultOnline' : 'exchange.statusOffline'
        connStatus.latencySuffix = onlineMatch?.[1] ? onlineMatch[1].trim() : ''
        connStatus.rawMessage = ''
      } else if (offlineMatch) {
        connStatus.messageKey = 'exchange.statusOffline'
        connStatus.latencySuffix = offlineMatch?.[1] ? offlineMatch[1].trim() : ''
        connStatus.rawMessage = ''
      } else {
        connStatus.messageKey = ''
        connStatus.latencySuffix = ''
        connStatus.rawMessage = serverMsg
      }
    } else {
      connStatus.connected = false
      connStatus.state = 'error'
      connStatus.messageKey = 'exchange.statusFailed'
      connStatus.rawMessage = ''
      connStatus.latencySuffix = ''
    }
  } catch (e) {
    connStatus.connected = false
    connStatus.state = 'error'
    connStatus.messageKey = 'exchange.statusUnreachable'
    connStatus.rawMessage = ''
    connStatus.latencySuffix = ''
  } finally {
    connStatus.checking = false
  }
}

const chatScrollRef = ref(null)
const chatInput = ref('')
const isTyping = ref(false)
const userScrolledUp = ref(false)

const handleChatScroll = () => {
  const el = chatScrollRef.value
  if (!el) return
  const dist = el.scrollHeight - el.scrollTop - el.clientHeight
  userScrolledUp.value = dist > 60
}

const nowTimeStr = () => formatShortTime(new Date())

const messages = ref([
  {
    role: 'assistant',
    isGreeting: true,
    content: buildGreetingContent(activeModelState.brandName),
    time: nowTimeStr(),
    waitingFirstToken: false,
    streaming: false
  }
])

const scrollToBottom = (force = false) => {
  if (force) userScrolledUp.value = false
  if (userScrolledUp.value && !force) return
  nextTick(() => {
    if (chatScrollRef.value) {
      chatScrollRef.value.scrollTop = chatScrollRef.value.scrollHeight
    }
  })
}

const clearChat = () => {
  messages.value = [
    {
      role: 'assistant',
      isGreeting: true,
      content: t('exchange.chatReset'),
      time: nowTimeStr(),
      waitingFirstToken: false,
      streaming: false
    }
  ]
}

watch(currentLocaleRef, () => {
  if (messages.value.length === 1 && messages.value[0].isGreeting) {
    messages.value[0].content = buildGreetingContent(activeModelState.brandName)
  }
})

const copyMessageText = async (text) => {
  try {
    await navigator.clipboard.writeText(text || '')
    ElMessage.success(t('exchange.copied'))
  } catch {
    ElMessage.warning(t('exchange.copyFailed'))
  }
}

const askRateAdvice = () => {
  const { base, target, amount } = data.form
  const rateInfo = exchangeRate.value
    ? t('exchange.adviceWithRate', { base, rate: Number(exchangeRate.value).toFixed(4), target, result: convertedResult.value })
    : t('exchange.adviceNoRate')
  sendQuickPrompt(t('exchange.askAdvicePrompt', { amount, base, target, rateInfo }))
}

const sendQuickPrompt = (text) => {
  if (isTyping.value) return
  chatInput.value = text
  sendMessage()
}

const sendMessage = async () => {
  if (aiBanned.value) {
    ElMessage.error(t('exchange.aiBannedSendError'))
    return
  }
  const text = chatInput.value.trim()
  if (!text || isTyping.value) return

  const userToken = getStoredLoginUser()?.token
  chatInput.value = ''
  messages.value.push({
    role: 'user',
    content: text,
    time: nowTimeStr()
  })

  // 优先检查当前用户是否已配置个人 DeepSeek API Key（未配置则直接提示，不触发敏感词判定）
  const currentUser = getStoredLoginUser()
  if (!currentUser.hasApiKey) {
    const noKeyReply = reactive({
      role: 'assistant',
      content: t('exchange.noApiKeyReply'),
      time: nowTimeStr(),
      waitingFirstToken: false,
      streaming: false
    })
    messages.value.push(noKeyReply)
    scrollToBottom(true)
    return
  }

  // 确认配置 Key 后，进行前端本地合规拦截
  const localGuard = inspectUserPromptLocally(text)
  if (localGuard.blocked) {
    const blockedReply = reactive({
      role: 'assistant',
      content: localGuard.reply,
      time: nowTimeStr(),
      waitingFirstToken: false,
      streaming: false
    })
    messages.value.push(blockedReply)
    scrollToBottom(true)
    try {
      const vioRes = await request.post('/deepseek/violations', {
        category: localGuard.category,
        snippet: localGuard.snippet,
        source: t('exchange.violationSource')
      })
      if (vioRes.code === 200 && vioRes.data) {
        if (vioRes.data.aiBanned === 1 || vioRes.data.aiBanned === true) {
          aiBanned.value = true
          connStatus.connected = false
          connStatus.state = 'error'
          connStatus.message = t('exchange.aiBannedStatus', { duration: vioRes.data.aiBanDuration || t('exchange.restrictedFallback') })
        }
      }
    } catch {
      // ignore
    }
    return
  }

  const aiMsg = reactive({
    role: 'assistant',
    content: '',
    time: nowTimeStr(),
    waitingFirstToken: true,
    streaming: false
  })
  messages.value.push(aiMsg)
  isTyping.value = true
  activeStreamController?.abort()
  activeStreamController = new AbortController()
  scrollToBottom(true)

  const historyPayload = [
    {
      role: 'system',
      content: `You are Star Realm built-in FX & personal finance assistant (${activeModelDisplay.value.fullLabel}). Current converter: ${data.form.amount} ${data.form.base} -> ${data.form.target} (rate: ${exchangeRate.value || 'unfetched'}, converted: ${convertedResult.value}). ${t('exchange.systemLangRule')}`
    },
    ...messages.value
      .slice(0, -1)
      .slice(-8)
      .map(m => ({ role: m.role, content: m.content }))
  ]

  try {
    const response = await fetch(buildApiUrl('/deepseek/chat/stream'), {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'token': userToken || '',
        'Accept-Language': currentLocaleRef.value || 'zh-CN'
      },
      signal: activeStreamController.signal,
      body: JSON.stringify({
        messages: historyPayload,
        modelId: activeModelState.modelId,
        reasoningEffort: activeModelState.reasoningEffort
      })
    })

    const contentType = response.headers.get('content-type') || ''
    if (!response.ok || contentType.includes('application/json')) {
      const errJson = await response.json().catch(() => null)
      throw new Error(errJson?.msg || t('exchange.reqErrorFallback', { status: response.status }))
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })

      const lines = buffer.split('\n')
      buffer = lines.pop() || ''

      for (const rawLine of lines) {
        const line = rawLine.trim()
        if (!line) continue
        const payloadStr = line.startsWith('data:') ? line.slice(5).trim() : line
        if (payloadStr === '[DONE]') continue

        try {
          const parsed = JSON.parse(payloadStr)
          const delta = parsed.choices?.[0]?.delta?.content
          if (delta) {
            if (aiMsg.waitingFirstToken) {
              aiMsg.waitingFirstToken = false
              aiMsg.streaming = true
            }
            aiMsg.content += delta
            scrollToBottom()
          }
        } catch {
          // 忽略非完整 JSON 片段
        }
      }
    }

    if (aiMsg.waitingFirstToken) {
      aiMsg.waitingFirstToken = false
      if (!aiMsg.content) {
        aiMsg.content = t('exchange.emptyReplyFallback')
      }
    }
    aiMsg.streaming = false
    aiMsg.time = nowTimeStr()
    connStatus.connected = true
    connStatus.state = 'online'
    connStatus.message = t('exchange.statusOnline')
  } catch (err) {
    aiMsg.waitingFirstToken = false
    aiMsg.streaming = false
    aiMsg.time = nowTimeStr()
    if (err?.name === 'AbortError') {
      aiMsg.content = aiMsg.content ? `${aiMsg.content}\n\n${t('exchange.stoppedTag')}` : t('exchange.stoppedTag')
    } else {
      aiMsg.content = t('exchange.connErrorPrefix', { msg: err.message || t('exchange.connErrorFallback') })
      connStatus.connected = false
      connStatus.state = 'error'
      connStatus.message = t('exchange.statusCheckKey')
    }
  } finally {
    activeStreamController = null
    isTyping.value = false
    scrollToBottom()
  }
}

let activeStreamController = null

const stopExchangeStream = () => {
  if (activeStreamController) {
    activeStreamController.abort()
    activeStreamController = null
  }
}

onMounted(async () => {
  fetchExchangeRate()
  await syncPublicModelMappings()
  checkConnectivity()
  window.addEventListener('ai-config-change', handleAiConfigChange)
})

onBeforeUnmount(() => {
  stopExchangeStream()
  window.removeEventListener('ai-config-change', handleAiConfigChange)
})
</script>

<style scoped>
.assistant-sidebar {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 12px;
  overflow: hidden;
}

/* ==================== 上半部分：紧凑汇率卡片 ==================== */
.exchange-panel {
  position: relative;
  overflow: hidden;
  flex-shrink: 0;
  padding: 14px 16px;
  border-radius: 14px;
  background: var(--mica-bg-light);
  border: 1px solid rgba(var(--theme-rgb), 0.18);
  box-shadow: 0 4px 20px -4px rgba(15, 23, 42, 0.05);
}

.sr-rate-badge-skeleton,
.sr-converted-skeleton {
  display: inline-block;
  border-radius: 6px;
  background: linear-gradient(
    90deg,
    rgba(var(--theme-rgb, 22, 119, 255), 0.09) 25%,
    rgba(var(--theme-rgb, 22, 119, 255), 0.2) 50%,
    rgba(var(--theme-rgb, 22, 119, 255), 0.09) 75%
  );
  background-size: 200% 100%;
  animation: srExchangeShimmer 1.35s ease-in-out infinite;
}

.sr-rate-badge-skeleton {
  width: 112px;
  height: 20px;
  border-radius: 999px;
}

.sr-converted-skeleton {
  width: 108px;
  height: 24px;
  margin: 4px 0;
}

@keyframes srExchangeShimmer {
  0% { background-position: 100% 0; }
  100% { background-position: -100% 0; }
}

html.dark .exchange-panel {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.panel-title-wrap {
  display: flex;
  align-items: center;
  gap: 7px;
}

.panel-icon-badge {
  width: 24px;
  height: 24px;
  border-radius: 7px;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.panel-title {
  font-size: 14px;
  font-weight: 700;
}

.panel-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
  white-space: nowrap;
}

.refresh-icon-btn {
  width: calc(26px * var(--app-font-scale, 1));
  height: calc(26px * var(--app-font-scale, 1));
  border-radius: 7px;
  border: 1px solid rgba(var(--theme-rgb), 0.25);
  background: rgba(var(--theme-rgb), 0.09);
  color: var(--el-color-primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  flex-shrink: 0;
  transition: all 0.2s ease;
  padding: 0;
}

.refresh-icon-btn:hover:not(:disabled) {
  background: var(--el-color-primary);
  color: #ffffff;
}

.refresh-icon-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.refresh-icon-btn .el-icon {
  font-size: calc(13px * var(--app-font-scale, 1));
}

.rate-badge {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  font-weight: 600;
}

.currency-swap-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.currency-select {
  flex: 1;
}

.swap-btn {
  flex-shrink: 0;
  color: var(--el-color-primary);
  border-color: rgba(var(--theme-rgb), 0.25);
  background: rgba(var(--theme-rgb), 0.08);
}

.swap-btn:hover {
  transform: rotate(180deg) !important;
}

.amount-convert-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.amount-box {
  padding: 8px 10px;
  border-radius: 10px;
  background: rgba(15, 23, 42, 0.03);
  border: 1px solid rgba(148, 163, 184, 0.18);
}

html.dark .amount-box {
  background: rgba(15, 23, 42, 0.45);
}

.result-highlight {
  background: linear-gradient(135deg, rgba(var(--theme-rgb), 0.1), rgba(6, 182, 212, 0.06));
  border-color: rgba(var(--theme-rgb), 0.28);
}

.box-label {
  display: block;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  margin-bottom: 4px;
}

.converted-val {
  font-size: 18px;
  font-weight: 700;
  color: var(--el-color-primary);
  line-height: 32px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.exchange-foot {
  margin-top: 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

/* ==================== 下半部分：客服样式聊天窗口 ==================== */
.chat-widget {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  border-radius: 16px;
  background: var(--mica-bg-light);
  border: 1px solid rgba(226, 232, 240, 0.85);
  box-shadow: 0 8px 28px -6px rgba(15, 23, 42, 0.06);
  overflow: hidden;
}

html.dark .chat-widget {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.chat-header {
  padding: 12px 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: linear-gradient(90deg, rgba(var(--theme-rgb), 0.1), rgba(var(--theme-rgb), 0.03));
  border-bottom: 1px solid rgba(148, 163, 184, 0.16);
}

.chat-title-group {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ai-avatar-badge {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid rgba(var(--theme-rgb), 0.24);
  color: #0f172a;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4px 12px rgba(15, 23, 42, 0.08);
}

html.dark .ai-avatar-badge {
  background: rgba(15, 23, 42, 0.88);
  border-color: rgba(148, 163, 184, 0.28);
  color: #f8fafc;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.35);
}

.model-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.model-name-row {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.model-main-name {
  font-size: 14px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.model-sub-ver {
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 7px;
  border-radius: 6px;
  background: rgba(var(--theme-rgb), 0.14);
  color: var(--el-color-primary);
  border: 1px solid rgba(var(--theme-rgb), 0.32);
  letter-spacing: 0.02em;
}

html.dark .model-sub-ver {
  background: rgba(var(--theme-rgb), 0.32);
  color: color-mix(in srgb, var(--el-color-primary) 26%, #ffffff);
  border-color: rgba(var(--theme-rgb), 0.62);
  box-shadow: 0 1px 6px rgba(var(--theme-rgb), 0.24);
}

.model-status-row {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
  transition: all 0.3s ease;
}

.status-dot.online {
  background-color: #10b981;
  box-shadow: 0 0 0 3px rgba(16, 185, 129, 0.2);
  animation: pulseGreen 2s infinite;
}

.status-dot.checking {
  background-color: var(--el-color-primary);
  animation: pulseBlue 1.2s infinite;
}

.status-dot.unconfigured {
  background-color: #f59e0b;
  box-shadow: 0 0 0 3px rgba(245, 158, 11, 0.2);
}

.status-dot.error {
  background-color: #ef4444;
  box-shadow: 0 0 0 3px rgba(239, 68, 68, 0.2);
}

@keyframes pulseGreen {
  0%, 100% { box-shadow: 0 0 0 2px rgba(16, 185, 129, 0.25); }
  50% { box-shadow: 0 0 0 5px rgba(16, 185, 129, 0.08); }
}

@keyframes pulseBlue {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.35; }
}

.status-text {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.chat-header-tools {
  display: flex;
  align-items: center;
  gap: 2px;
}

.chat-messages {
  flex: 1;
  overflow-y: auto;
  padding: 14px 12px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.msg-row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  max-width: 92%;
  animation: bubbleIn 0.25s cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes bubbleIn {
  from {
    opacity: 0;
    transform: translateY(8px) scale(0.98);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

.msg-user {
  align-self: flex-end;
  flex-direction: row-reverse;
}

.msg-assistant {
  align-self: flex-start;
}

.msg-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.msg-bubble-wrap {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.msg-user .msg-bubble-wrap {
  align-items: flex-end;
}

.msg-bubble {
  padding: 9px 13px;
  border-radius: 14px;
  font-size: 13px;
  line-height: 1.55;
  word-break: break-word;
}

.msg-assistant .msg-bubble {
  background: rgba(241, 245, 249, 0.9);
  color: var(--el-text-color-primary);
  border-top-left-radius: 4px;
  border: 1px solid rgba(226, 232, 240, 0.8);
}

html.dark .msg-assistant .msg-bubble {
  background: rgba(30, 41, 59, 0.88);
  border-color: rgba(255, 255, 255, 0.08);
}

.msg-user .msg-bubble {
  background: linear-gradient(135deg, rgba(var(--theme-rgb), 0.92), rgba(var(--theme-rgb), 0.78));
  color: #ffffff;
  border-top-right-radius: 4px;
  box-shadow: 0 4px 12px rgba(var(--theme-rgb), 0.22);
}

.streaming-cursor :deep(p:last-child)::after {
  content: '▍';
  display: inline-block;
  margin-left: 2px;
  color: var(--el-color-primary);
  animation: blinkCursor 0.8s infinite;
}

@keyframes blinkCursor {
  0%, 100% { opacity: 1; }
  50% { opacity: 0; }
}

.tg-typing-bubble {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border-radius: 14px;
  border-top-left-radius: 4px;
  background: rgba(var(--theme-rgb), 0.09);
  border: 1px solid rgba(var(--theme-rgb), 0.2);
}

.tg-dots {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.tg-dots span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background-color: var(--el-color-primary);
  animation: tgBounce 1.3s infinite ease-in-out;
}

.tg-dots span:nth-child(1) { animation-delay: 0s; }
.tg-dots span:nth-child(2) { animation-delay: 0.18s; }
.tg-dots span:nth-child(3) { animation-delay: 0.36s; }

@keyframes tgBounce {
  0%, 60%, 100% {
    transform: translateY(0) scale(0.85);
    opacity: 0.45;
  }
  30% {
    transform: translateY(-5px) scale(1.1);
    opacity: 1;
  }
}

.tg-typing-label {
  font-size: 12px;
  font-weight: 500;
  color: var(--el-color-primary);
}

.msg-time {
  font-size: 10px;
  color: var(--el-text-color-secondary);
  padding: 0 2px;
}

.sidebar-ai-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 8px;
  padding-top: 6px;
  border-top: 1px dashed rgba(148, 163, 184, 0.28);
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.sidebar-footer-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.sidebar-copy-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 1px 6px;
  border-radius: 5px;
  border: 1px solid rgba(var(--theme-rgb), 0.25);
  background: rgba(var(--theme-rgb), 0.1);
  color: var(--el-color-primary);
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.18s ease;
}

.sidebar-copy-btn:hover {
  background: var(--el-color-primary);
  color: #ffffff;
}

.sidebar-footer-time {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.sidebar-footer-disclaimer {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.markdown-chat :deep(p) {
  margin: 4px 0;
}
.markdown-chat :deep(p:first-child) {
  margin-top: 0;
}
.markdown-chat :deep(p:last-child) {
  margin-bottom: 0;
}
.markdown-chat :deep(ul), .markdown-chat :deep(ol) {
  margin: 4px 0;
  padding-left: 18px;
}
.markdown-chat :deep(code) {
  font-family: var(--font-mono);
  background: rgba(15, 23, 42, 0.08);
  padding: 1px 4px;
  border-radius: 4px;
  font-size: 12px;
}

.quick-prompts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 8px 12px;
  border-top: 1px solid rgba(148, 163, 184, 0.14);
}

.prompt-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(var(--theme-rgb), 0.07);
  border: 1px solid rgba(var(--theme-rgb), 0.18);
  color: var(--el-text-color-regular);
  cursor: pointer;
  transition: all 0.2s ease;
}

.prompt-chip:hover {
  background: var(--el-color-primary);
  color: #ffffff;
  border-color: var(--el-color-primary);
}

.chat-input-bar {
  padding: 8px 10px;
  border-top: 1px solid rgba(148, 163, 184, 0.16);
  background: rgba(255, 255, 255, 0.45);
  box-sizing: border-box;
}

html.dark .chat-input-bar {
  background: rgba(15, 23, 42, 0.45);
}

.chat-composer-box {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 6px;
  padding: 10px 12px 8px;
  border-radius: 14px;
  background: #ffffff;
  border: 1.5px solid rgba(100, 116, 139, 0.34);
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.05);
  box-sizing: border-box;
  transition: all 0.22s ease;
}

html.dark .chat-composer-box {
  background: rgba(15, 23, 42, 0.88);
  border-color: rgba(148, 163, 184, 0.34);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.04);
}

.chat-composer-box:focus-within {
  border-color: var(--el-color-primary);
  box-shadow: 0 0 0 3px rgba(var(--theme-rgb), 0.14);
}

.chat-composer-box.is-banned {
  opacity: 0.75;
  border-color: rgba(239, 68, 68, 0.35);
}

.chat-inline-textarea {
  width: 100%;
  min-width: 0;
}

.chat-inline-textarea :deep(.el-textarea__inner) {
  border: none !important;
  box-shadow: none !important;
  background: transparent !important;
  padding: 0 !important;
  line-height: 1.48 !important;
  resize: none !important;
  color: var(--el-text-color-primary);
  min-height: 40px !important;
  max-height: 76px !important;
  overflow-y: auto !important;
}

.chat-inline-textarea :deep(.el-textarea__inner)::placeholder {
  color: var(--el-text-color-placeholder, #94a3b8);
}

.composer-right-actions {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  flex-shrink: 0;
}

.exchange-effort-pill {
  height: 26px;
  padding: 0 8px;
  border-radius: 999px;
  border: 1px solid rgba(148, 163, 184, 0.28);
  background: rgba(148, 163, 184, 0.08);
  color: var(--el-text-color-regular);
  font-size: 11.5px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.18s ease;
}

.exchange-effort-pill:hover:not(:disabled) {
  border-color: rgba(var(--theme-rgb), 0.45);
  color: var(--el-color-primary);
  background: rgba(var(--theme-rgb), 0.08);
}

.exchange-effort-pill:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.exchange-effort-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-width: 148px;
}

.exchange-effort-row.is-selected {
  color: var(--el-color-primary);
}

.exchange-effort-text {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.exchange-effort-title {
  font-size: 12.5px;
  font-weight: 600;
}

.exchange-effort-desc {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.embedded-send-circle-btn {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  border: none;
  background: var(--el-color-primary);
  color: #ffffff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  cursor: pointer;
  margin-bottom: 2px;
  box-shadow: 0 2px 8px rgba(var(--theme-rgb), 0.32);
  transition: all 0.2s cubic-bezier(0.22, 1, 0.36, 1);
}

.embedded-send-circle-btn:hover:not(:disabled) {
  transform: scale(1.08);
  box-shadow: 0 4px 12px rgba(var(--theme-rgb), 0.45);
}

.embedded-send-circle-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
  box-shadow: none;
}

.embedded-send-circle-btn.is-stop {
  background: #ef4444;
  box-shadow: 0 2px 8px rgba(239, 68, 68, 0.35);
}

.stop-stream-square {
  width: 10px;
  height: 10px;
  border-radius: 2px;
  background: #ffffff;
  display: inline-block;
}

@media (max-width: 480px) {
  .exchange-panel {
    padding: 12px;
  }

  .panel-header {
    flex-wrap: wrap;
    gap: 6px;
  }

  .currency-swap-row {
    gap: 4px;
  }

  .swap-btn {
    width: 26px !important;
    height: 26px !important;
  }

  .currency-select {
    min-width: 0;
  }

  .currency-select :deep(.el-select__wrapper) {
    padding: 4px 6px !important;
    gap: 2px !important;
    min-height: 30px !important;
  }

  .currency-select :deep(.el-select__selected-item),
  .currency-select :deep(.el-select__placeholder) {
    font-size: calc(11.5px * var(--app-font-scale, 1)) !important;
    letter-spacing: -0.02em;
  }

  .currency-select :deep(.el-select__suffix) {
    margin-left: 0 !important;
  }

  .amount-convert-grid {
    gap: 8px;
  }

  .converted-val {
    font-size: 16px;
  }
}

.btn-slide-pop-enter-active,
.btn-slide-pop-leave-active {
  transition: all 0.2s cubic-bezier(0.34, 1.56, 0.64, 1);
}

.btn-slide-pop-enter-from,
.btn-slide-pop-leave-to {
  opacity: 0;
  transform: scale(0.6) translateX(8px);
}

.sidebar-ephemeral-notice {
  padding: 5px 12px 7px 12px;
  text-align: center;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  background: rgba(255, 255, 255, 0.45);
  border-top: 1px dashed rgba(148, 163, 184, 0.14);
}

html.dark .sidebar-ephemeral-notice {
  background: rgba(15, 23, 42, 0.45);
}
</style>
