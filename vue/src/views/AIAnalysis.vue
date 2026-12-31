<template>
  <div class="ai-analysis-stage">
    <div v-if="showSkeleton" class="ai-skeleton-wrap">
      <PageSkeleton variant="chat" />
    </div>
    <!-- ================= 主舞台容器 ================= -->
    <div v-else class="stage-main-layer">
      <!-- 顶部云母模型状态栏 -->
      <header class="stage-header stagger-1">
        <div class="header-brand">
          <div class="ds-glow-badge">
            <AiModelLogo :brand="activeModelDisplay.brandKey" :model-id="activeModelState.modelId" :size="24" tone="color" />
          </div>
          <div class="model-meta">
            <div class="model-title-row">
              <span class="model-name">{{ activeModelDisplay.displayName }}</span>
              <span v-if="activeModelDisplay.badge" class="model-build num-font">{{ activeModelDisplay.badge }}</span>
            </div>
            <div class="conn-status-pill" @click="checkConnectivity" :title="t('ai.statusClickTitle')">
              <span class="status-dot" :class="connStatus.state"></span>
              <span class="status-label">
                {{ statusPillText }}
              </span>
            </div>
          </div>
        </div>

        <div class="header-actions">
          <el-tooltip :content="t('ai.checkStatusTip')" placement="bottom">
            <el-button circle class="header-icon-btn" @click="checkConnectivity" :loading="connStatus.checking">
              <el-icon v-if="!connStatus.checking"><Refresh /></el-icon>
            </el-button>
          </el-tooltip>
          <el-tooltip v-if="hasStartedChat" :content="t('ai.newChatTip')" placement="bottom">
            <el-button
                circle
                type="primary"
                class="header-icon-btn header-icon-primary"
                @click="startNewSession"
            >
              <el-icon><Plus /></el-icon>
            </el-button>
          </el-tooltip>
          <el-tooltip :content="t('ai.historyTip', { count: chatHistoryList.length })" placement="bottom">
            <el-button
                circle
                type="success"
                plain
                class="header-icon-btn header-history-btn"
                @click="openHistoryDrawer"
            >
              <el-icon><Collection /></el-icon>
              <span v-if="chatHistoryList.length > 0" class="header-count-badge num-font">
                {{ chatHistoryList.length > 99 ? '99+' : chatHistoryList.length }}
              </span>
            </el-button>
          </el-tooltip>
          <el-tooltip :content="t('ai.apiSettingsTip')" placement="bottom">
            <el-button
                circle
                type="primary"
                plain
                class="header-icon-btn"
                @click="router.push('/main/stats')"
            >
              <el-icon><Key /></el-icon>
            </el-button>
          </el-tooltip>
        </div>
      </header>

      <!-- 中央可滚动内容区：未开始对话时展示快捷提问引导，开始对话后展示流式对话流 -->
      <div ref="chatViewportRef" class="stage-viewport" @scroll="handleViewportScroll">
        <div v-show="!hasStartedChat" class="initial-hero-stage stagger-2">
          <div class="hero-intro">
            <h3 class="hero-heading">
              <span>{{ t('ai.heroTitle') }}</span>
            </h3>
            <p class="hero-sub">
              {{ t('ai.heroSub') }}
            </p>
          </div>

          <!-- 快捷提问引导卡片（采用矢量图标） -->
          <div class="starter-prompts">
            <div
                v-for="item in quickStarters"
                :key="item.title"
                class="starter-card"
                @click="useQuickStarter(item.prompt)"
            >
              <div class="starter-icon-box">
                <el-icon :size="20"><component :is="item.iconComp" /></el-icon>
              </div>
              <div class="starter-text">
                <div class="starter-title">{{ item.title }}</div>
                <div class="starter-desc">{{ item.desc }}</div>
              </div>
            </div>
          </div>
        </div>

        <!-- 开始聊天后：流式分析对话列表 -->
        <Transition name="chat-stream-fade">
          <div v-if="hasStartedChat" class="analysis-chat-stream">
            <div
                v-for="(msg, idx) in chatList"
                :key="idx"
                class="stream-item"
                :class="msg.role === 'user' ? 'is-user' : 'is-ai'"
            >
              <!-- AI 消息：上方头像 + 右侧跑马灯流光渐变状态词 -->
              <template v-if="msg.role === 'assistant'">
                <div class="ai-message-block">
                  <div class="ai-head-row">
                    <div class="ai-badge-icon" :class="{ 'is-active-glow': msg.waitingFirstToken || msg.streaming }">
                      <AiModelLogo
                          :brand="activeModelDisplay.brandKey"
                          :model-id="activeModelState.modelId"
                          :size="20"
                          :tone="(msg.waitingFirstToken || msg.streaming) ? 'light' : 'color'"
                      />
                    </div>
                    <div class="ai-head-info">
                      <span class="ai-sender-name">{{ activeModelDisplay.displayName }}</span>
                      <!-- 思考与生成过程中的从左至右跑马灯式主题色明暗渐变状态词 -->
                      <span v-if="msg.waitingFirstToken || msg.streaming" class="shimmer-status-pill">
                        <span class="shimmer-dot"></span>
                        <span class="shimmer-marquee-text">
                          {{ msg.waitingFirstToken ? t('ai.deepThinking') : t('ai.generating') }}
                        </span>
                      </span>
                      <span v-else class="ai-done-tag">{{ t('ai.doneTag', { time: formatMsgDisplayTime(msg.time) }) }}</span>
                    </div>
                  </div>

                  <div class="stream-bubble-col">
                    <!-- 等待首个流式 Token 时的类 Telegram 对方正在输入动画 -->
                    <div v-if="msg.waitingFirstToken" class="tg-typing-box">
                      <div class="tg-dots">
                        <span></span>
                        <span></span>
                        <span></span>
                      </div>
                      <span class="tg-text shimmer-marquee-text">{{ t('ai.typingHint') }}</span>
                    </div>

                    <!-- 正常消息或流式输出中的 Markdown 报告卡片 -->
                    <div
                        v-else
                        class="stream-card"
                    >
                      <div class="report-meta-bar">
                        <span class="meta-left">
                          <el-icon><DataLine /></el-icon>
                          <span>{{ t('ai.reportSourceTag') }}</span>
                        </span>
                        <span class="num-font">{{ formatMsgDisplayTime(msg.time) }}</span>
                      </div>
                      <div
                          class="markdown-body"
                          @click="handleMarkdownBlockCopy($event)"
                          v-html="renderMessageHtml(msg, currentLocaleRef)"
                      ></div>
                      <!-- 每条 AI 消息底部独立小工具栏：仅在流式生成完全结束后才显示，包含复制、完成时间与免责提示语 -->
                      <div v-if="!msg.waitingFirstToken && !msg.streaming" class="ai-msg-footer-bar">
                        <div class="ai-footer-left">
                          <button type="button" class="ai-msg-action-btn" @click="copyFullMessage(msg.content)">
                            <el-icon><CopyDocument /></el-icon>
                            <span>{{ t('ai.copyBtn') }}</span>
                          </button>
                          <span class="ai-footer-divider"></span>
                          <span class="ai-footer-time num-font">
                            <el-icon style="vertical-align: -2px; margin-right: 3px"><Clock /></el-icon>{{ t('ai.generatedAt', { time: formatMsgDisplayTime(msg.time) }) }}
                          </span>
                        </div>
                        <div class="ai-footer-right">
                          <span class="ai-disclaimer-badge">
                            <el-icon style="vertical-align: -2px; margin-right: 3px"><InfoFilled /></el-icon>{{ t('ai.disclaimer') }}
                          </span>
                        </div>
                      </div>
                    </div>
                  </div>
                </div>
              </template>

              <!-- 用户提问气泡 -->
              <template v-else>
                <div class="stream-bubble-col">
                  <div class="stream-card">
                    <div class="user-query-text">{{ msg.content }}</div>
                  </div>
                </div>
              </template>
            </div>
          </div>
        </Transition>
      </div>
    </div>

    <!-- ================= 历史对话存档抽屉 ================= -->
    <el-drawer
        v-model="showHistoryDrawer"
        :title="t('ai.drawerTitle')"
        direction="rtl"
        :size="isMobileAnalysis ? '100%' : '400px'"
        destroy-on-close
    >
      <div class="history-drawer-body">
        <div v-if="chatHistoryList.length === 0" class="history-empty">
          <el-icon :size="36" style="color: var(--el-text-color-secondary)"><Collection /></el-icon>
          <p>{{ t('ai.drawerEmpty') }}</p>
          <span class="history-empty-sub">{{ t('ai.drawerEmptySub') }}</span>
        </div>
        <div v-else class="history-list">
          <div
              v-for="hist in chatHistoryList"
              :key="hist.id"
              class="history-item-card"
              @click="loadHistorySession(hist)"
          >
            <div class="hist-card-head">
              <span class="hist-title">{{ hist.title }}</span>
              <el-button type="danger" link size="small" @click="deleteHistorySession(hist.id, $event)">
                <el-icon><Delete /></el-icon>
              </el-button>
            </div>
            <div class="hist-time num-font">{{ t('ai.archiveTime', { time: formatMsgDisplayTime(hist.time) }) }}</div>
          </div>
        </div>
      </div>
    </el-drawer>

    <!-- ================= 子页面底部正中央悬浮云母输入坞 (Floating Dock) ================= -->
    <div v-if="!showSkeleton" class="floating-dock-wrapper">
      <!-- 当用户的 AI 对话功能被封禁时，在输入框正上方展示不可关闭的输入框同款等宽云母气泡（含小标题、Icon、封禁用语、封禁原因、封禁时间、封禁时长与联系我们按钮） -->
      <Transition name="ban-banner-pop">
        <div v-if="aiBanState.banned" class="mica-ban-notice-bar">
          <div class="ban-notice-main">
            <div class="ban-shield-icon">
              <el-icon :size="20"><Lock /></el-icon>
            </div>
            <div class="ban-notice-text">
              <div class="ban-headline-row">
                <span class="ban-headline">{{ t('ai.banHeadline') }}</span>
                <span class="ban-level-pill num-font">
                  {{ t('ai.banDurationPill', { duration: localizedBanDuration }) }}
                </span>
              </div>
              <div class="ban-statement">
                {{ t('ai.banStatementPrefix') }}
                <button type="button" class="legal-inline-link" @click="openLegalDoc('agreement')">{{ t('ai.banStatementAgreement') }}</button>
                {{ t('ai.banStatementSuffix') }}
              </div>
              <div class="ban-sub-reason">
                {{ t('ai.banReasonLabel', { reason: aiBanState.banReason || t('ai.banDefaultReason') }) }}
              </div>
              <div class="ban-meta-row num-font">
                <span><el-icon style="vertical-align: -2px; margin-right: 3px"><Clock /></el-icon>{{ t('ai.banTimeLabel', { time: aiBanState.banTime ? formatMsgDisplayTime(aiBanState.banTime) : t('ai.banTimeJustNow') }) }}</span>
                <span class="meta-divider">|</span>
                <span>{{ t('ai.banDurationLabel') }}<strong>{{ localizedBanDuration }}</strong></span>
                <span class="meta-divider" v-if="aiBanState.banExpireTime">|</span>
                <span v-if="aiBanState.banExpireTime">{{ t('ai.banExpireLabel', { time: formatMsgDisplayTime(aiBanState.banExpireTime) }) }}</span>
              </div>
            </div>
          </div>

          <div class="ban-notice-right">
            <ContactSupportPopover
                variant="banner"
                placement="top-end"
                :button-text="t('ai.contactBtn')"
            />
          </div>
        </div>
      </Transition>

      <div class="mica-composer-dock" :class="{ 'is-focused': inputFocused, 'is-disabled-dock': aiBanState.banned }">
        <!-- 自适应多行输入框 -->
        <el-input
            v-model="data.input"
            type="textarea"
            :disabled="aiBanState.banned"
            :autosize="{ minRows: 2, maxRows: 5 }"
            :placeholder="aiBanState.banned ? t('ai.bannedInputPh') : t('ai.normalInputPh')"
            class="dock-textarea"
            @focus="inputFocused = true"
            @blur="inputFocused = false"
            @keydown.enter.exact.prevent="analyze"
        />

        <!-- 输入框底部内嵌工具栏：提示文案 + 右下角思考强度与发送按钮 -->
        <div class="dock-inner-toolbar">
          <div class="dock-bottom-left">
            <span class="dock-hint">
              <el-icon><InfoFilled /></el-icon>
              <span>{{ aiBanState.banned ? t('ai.bannedHint') : t('ai.normalHint') }}</span>
            </span>
          </div>

          <div class="dock-bottom-right">
            <el-dropdown
                trigger="click"
                placement="top-end"
                :disabled="isStreaming || aiBanState.banned"
                @command="handleReasoningEffortSelect"
            >
              <button
                  type="button"
                  class="effort-switch-pill"
                  :disabled="isStreaming || aiBanState.banned"
                  :title="t('ai.effortTitle', { label: t(`aiModel.effort.${activeReasoningOption.value}.label`), desc: t(`aiModel.effort.${activeReasoningOption.value}.desc`) })"
              >
                <span class="effort-pill-label">{{ t('ai.effortPill', { short: t(`aiModel.effort.${activeReasoningOption.value}.shortLabel`) }) }}</span>
                <el-icon :size="12"><AiArrowDownIcon /></el-icon>
              </button>
              <template #dropdown>
                <el-dropdown-menu class="effort-dropdown-menu">
                  <el-dropdown-item
                      v-for="opt in REASONING_EFFORT_OPTIONS"
                      :key="opt.value"
                      :command="opt.value"
                  >
                    <div class="effort-menu-row" :class="{ 'is-selected': activeModelState.reasoningEffort === opt.value }">
                      <div class="effort-menu-text">
                        <span class="effort-menu-title">{{ t(`aiModel.effort.${opt.value}.label`) }}</span>
                        <span class="effort-menu-desc">{{ t(`aiModel.effort.${opt.value}.desc`) }}</span>
                      </div>
                      <el-icon v-if="activeModelState.reasoningEffort === opt.value" :size="14"><AiCheckIcon /></el-icon>
                    </div>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>

            <el-tooltip :content="sendButtonTooltip" placement="top">
              <el-button
                  v-if="isStreaming"
                  type="danger"
                  class="embedded-send-btn is-stop-btn"
                  :aria-label="t('ai.sendTipStop')"
                  @click="stopAnalysisStream"
              >
                <span class="stop-stream-square"></span>
              </el-button>
              <el-button
                  v-else
                  type="primary"
                  class="embedded-send-btn"
                  :aria-label="sendButtonTooltip"
                  :disabled="aiBanState.banned || !data.input.trim()"
                  @click="analyze"
              >
                <el-icon><Promotion /></el-icon>
              </el-button>
            </el-tooltip>
          </div>
        </div>
      </div>
    </div>

    <!-- 与登录/注册页同款的《星界用户服务协议》与《隐私保护政策》悬浮窗 -->
    <LegalAgreementDialog
        v-model="legalDialogVisible"
        v-model:activeTab="legalActiveTab"
        @agree="legalDialogVisible = false"
    />

    <!-- 误判反馈 / 联系我们弹窗（当点击拦截提示中的“提交反馈”链接时呼出） -->
    <el-dialog
        v-model="feedbackDialogVisible"
        :title="t('ai.feedbackTitle')"
        width="min(calc(420px * var(--app-font-scale, 1)), 92vw)"
        append-to-body
        destroy-on-close
    >
      <div class="feedback-dialog-body">
        <p class="feedback-tip">
          {{ t('ai.feedbackTip') }}
        </p>
        <div class="feedback-info-box">
          <div class="feedback-row">
            <span class="fb-label">{{ t('ai.feedbackEmail') }}</span>
            <span class="fb-val num-font">starrealm@contact-us.com</span>
          </div>
          <div class="feedback-row">
            <span class="fb-label">{{ t('ai.feedbackFax') }}</span>
            <span class="fb-val num-font">+86 (021) 5089-6657 / FAX-6657</span>
          </div>
          <div class="feedback-row">
            <span class="fb-label">{{ t('ai.feedbackHours') }}</span>
            <span class="fb-val num-font">09:00 - 12:00 ， 14:00 - 18:00</span>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button type="primary" @click="feedbackDialogVisible = false">{{ t('ai.feedbackAck') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, watch, nextTick, markRaw } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import request from '@/utils/request'
import { buildApiUrl } from '@/utils/apiBase.js'
import { currentLocaleRef, localePrefsRef } from '@/i18n/index.js'
import { translateBanDuration } from '@/i18n/enums.js'
import { formatLocalizedDate } from '@/utils/localePrefs.js'
import { ElMessage } from 'element-plus'
import {
  Refresh,
  Delete,
  Key,
  Close,
  Promotion,
  DataLine,
  InfoFilled,
  Search,
  Aim,
  TrendCharts,
  CopyDocument,
  Clock,
  Collection,
  Plus,
  Lock
} from '@element-plus/icons-vue'
import { ArrowDown as AiArrowDownIcon, Check as AiCheckIcon } from '@element-plus/icons-vue'
import MarkdownIt from 'markdown-it'
import ContactSupportPopover from '@/components/ContactSupportPopover.vue'
import LegalAgreementDialog from '@/components/LegalAgreementDialog.vue'
import AiModelLogo from '@/components/AiModelLogo.vue'
import PageSkeleton from '@/components/PageSkeleton.vue'
import { useSkeletonBuffer } from '@/composables/useSkeletonBuffer.js'
import { inspectUserPromptLocally } from '@/utils/aiGuardrail.js'
import { getStoredLoginUser } from '@/utils/auth.js'
import {
  DEFAULT_AI_MODEL_ID,
  DEFAULT_REASONING_EFFORT,
  REASONING_EFFORT_OPTIONS,
  formatMessageDateTime,
  getReasoningEffortOption,
  normalizeReasoningEffort,
  resolveModelDisplayFromPayload,
  setSiteModelMappings
} from '@/utils/aiModel.js'

const router = useRouter()
const { t } = useI18n()
const legalDialogVisible = ref(false)
const legalActiveTab = ref('agreement')
const feedbackDialogVisible = ref(false)

const formatMsgDisplayTime = (timeVal) => {
  if (!timeVal) return ''
  const str = String(timeVal).trim()
  if (/^\d{2}:\d{2}(:\d{2})?$/.test(str)) return str
  return formatLocalizedDate(str, { ...localePrefsRef.value, withTime: true })
}

const openLegalDoc = (tab = 'agreement') => {
  legalActiveTab.value = tab
  legalDialogVisible.value = true
}
const md = new MarkdownIt({ html: false, linkify: true, typographer: true, breaks: true })

const escapeHtml = (str = '') =>
  str
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')

// 自定义代码块渲染：独立顶栏 + 语言标识 + 一键复制按钮与复制成功气泡
md.renderer.rules.fence = (tokens, idx) => {
  const token = tokens[idx]
  const lang = (token.info || '').trim().split(/\s+/)[0] || 'text'
  const rawCode = token.content || ''
  return `<div class="md-block-card md-code-card">` +
    `<div class="md-block-toolbar">` +
      `<span class="md-block-tag"><span class="md-tag-dot"></span>${escapeHtml(lang.toUpperCase())}</span>` +
      `<button type="button" class="md-copy-btn" data-copy-kind="code">` +
        `<span class="md-copy-label">${escapeHtml(t('ai.copyCodeBtn'))}</span>` +
        `<span class="md-copied-popover">${escapeHtml(t('ai.copiedTooltip'))}</span>` +
      `</button>` +
    `</div>` +
    `<pre class="md-pre"><code>${escapeHtml(rawCode)}</code></pre>` +
  `</div>`
}

// 自定义表格渲染：独立外框容器 + 表格顶栏 + 一键复制表格按钮与复制成功气泡
md.renderer.rules.table_open = () => {
  return `<div class="md-block-card md-table-card">` +
    `<div class="md-block-toolbar">` +
      `<span class="md-block-tag"><span class="md-tag-dot"></span>${escapeHtml(t('ai.pivotTableTag'))}</span>` +
      `<button type="button" class="md-copy-btn" data-copy-kind="table">` +
        `<span class="md-copy-label">${escapeHtml(t('ai.copyTableBtn'))}</span>` +
        `<span class="md-copied-popover">${escapeHtml(t('ai.tableCopiedTooltip'))}</span>` +
      `</button>` +
    `</div>` +
    `<div class="md-table-scroll"><table class="md-styled-table">`
}

md.renderer.rules.table_close = () => {
  return `</table></div></div>`
}

const renderMarkdown = (txt) => md.render(txt || '')

// 处理代码块与表格的一键复制交互，以及拦截提示中的《星界用户服务协议》和「提交反馈」内嵌链接点击
const handleMarkdownBlockCopy = async (event) => {
  const linkEl = event.target?.closest?.('a')
  if (linkEl) {
    const href = linkEl.getAttribute('href') || ''
    if (href === '#xingjie-agreement') {
      event.preventDefault()
      openLegalDoc('agreement')
      return
    }
    if (href === '#xingjie-feedback') {
      event.preventDefault()
      feedbackDialogVisible.value = true
      return
    }
  }

  const btn = event.target?.closest?.('.md-copy-btn')
  if (!btn) return
  const card = btn.closest('.md-block-card')
  if (!card) return

  const kind = btn.getAttribute('data-copy-kind')
  let textToCopy = ''

  if (kind === 'code') {
    const codeEl = card.querySelector('pre code')
    textToCopy = codeEl ? codeEl.innerText : ''
  } else if (kind === 'table') {
    const rows = Array.from(card.querySelectorAll('table tr'))
    textToCopy = rows
      .map((tr) =>
        Array.from(tr.querySelectorAll('th, td'))
          .map((cell) => cell.innerText.replace(/\s+/g, ' ').trim())
          .join('\t')
      )
      .join('\n')
  }

  if (!textToCopy) return

  try {
    await navigator.clipboard.writeText(textToCopy)
    btn.classList.add('is-copied')
    const labelEl = btn.querySelector('.md-copy-label')
    const oldText = labelEl ? labelEl.textContent : ''
    if (labelEl) labelEl.textContent = t('ai.copiedCheck')
    ElMessage.success({ message: kind === 'table' ? t('ai.tableCopiedToast') : t('ai.codeCopiedToast'), duration: 1600 })
    setTimeout(() => {
      btn.classList.remove('is-copied')
      if (labelEl && oldText) labelEl.textContent = oldText
    }, 1800)
  } catch {
    ElMessage.warning(t('ai.copyManualWarn'))
  }
}

/**
 * 渲染 AI 消息 HTML：当处于流式输出 (msg.streaming) 时，
 * 通过 DOM 树深度递归定位最后一个包含真实内容的叶子元素（如最后一个 <li> 文本、<td> 单元格、<code> 或 <p>），
 * 将细长针闪烁光标紧贴在正在生成的最后一个文字后面，绝不掉到列表/表格外侧底部的空行。
 */
const renderMessageHtml = (msg) => {
  const rawHtml = renderMarkdown(msg.content || '')
  if (!msg.streaming) return rawHtml
  const needleHtml = '<span class="needle-caret" aria-hidden="true"></span>'
  if (typeof document === 'undefined') {
    return rawHtml + needleHtml
  }
  const tempDiv = document.createElement('div')
  tempDiv.innerHTML = rawHtml

  const findLastContentTarget = (root) => {
    const children = Array.from(root.children || []).filter(
      (el) => !el.classList?.contains('md-block-toolbar')
    )
    for (let i = children.length - 1; i >= 0; i--) {
      const child = children[i]
      const tag = child.tagName?.toLowerCase()
      if (tag === 'hr' || tag === 'br') continue
      const deeper = findLastContentTarget(child)
      if (deeper) return deeper
      if ((child.textContent || '').trim().length > 0 || ['p', 'li', 'td', 'th', 'code', 'h1', 'h2', 'h3', 'h4'].includes(tag)) {
        return child
      }
    }
    return null
  }

  const targetEl = findLastContentTarget(tempDiv) || tempDiv
  const caretSpan = document.createElement('span')
  caretSpan.className = 'needle-caret'
  caretSpan.setAttribute('aria-hidden', 'true')
  targetEl.appendChild(caretSpan)
  return tempDiv.innerHTML
}

const data = reactive({
  user: getStoredLoginUser(),
  incomeList: [],
  payList: [],
  input: ''
})

const quickStarters = computed(() => [
  {
    iconComp: markRaw(Search),
    title: t('ai.starters.0.title'),
    desc: t('ai.starters.0.desc'),
    prompt: t('ai.starters.0.prompt')
  },
  {
    iconComp: markRaw(Aim),
    title: t('ai.starters.1.title'),
    desc: t('ai.starters.1.desc'),
    prompt: t('ai.starters.1.prompt')
  },
  {
    iconComp: markRaw(TrendCharts),
    title: t('ai.starters.2.title'),
    desc: t('ai.starters.2.desc'),
    prompt: t('ai.starters.2.prompt')
  }
])

// ==================== 模型连通性状态检测 & AI 阶梯封禁状态 ====================
const connStatus = reactive({
  checking: false,
  connected: false,
  state: 'checking',
  messageKey: 'ai.connChecking',
  rawMessage: '',
  latencySuffix: ''
})

const localizedBanDuration = computed(() =>
  translateBanDuration(aiBanState.banDuration || '24小时', currentLocaleRef.value)
)

const statusPillText = computed(() => {
  if (isStreaming.value) return t('ai.streamingLabel')
  if (aiBanState.banned) {
    return t('ai.connBanned', { duration: translateBanDuration(aiBanState.banDuration || '受限', currentLocaleRef.value) })
  }
  if (connStatus.messageKey) {
    const base = t(connStatus.messageKey)
    return connStatus.latencySuffix ? `${base} · ${connStatus.latencySuffix}` : base
  }
  return connStatus.rawMessage || t('ai.connOnline')
})

const aiBanState = reactive({
  banned: false,
  banLevel: 0,
  banCount: 0,
  banReason: '',
  banTime: '',
  banDuration: '',
  banExpireTime: '',
  violationCount24h: 0
})

const applyBanMetaFromPayload = (payload = {}) => {
  const isBanned = payload.aiBanned === true || payload.aiBanned === 1 || payload.banned === 1
  aiBanState.banned = isBanned
  aiBanState.banLevel = Number(payload.aiBanLevel || 0)
  aiBanState.banCount = Number(payload.aiBanCount || 0)
  aiBanState.banReason = payload.aiBanReason || payload.banReason || ''
  aiBanState.banTime = payload.aiBanTime || payload.banTime || ''
  aiBanState.banDuration = payload.aiBanDuration || payload.banDuration || (aiBanState.banLevel === 1 ? '24小时' : aiBanState.banLevel === 2 ? '3天' : aiBanState.banLevel === 3 ? '1个月' : aiBanState.banLevel >= 4 ? '永久' : '')
  aiBanState.banExpireTime = payload.aiBanExpireTime || payload.banExpireTime || ''
  if (payload.violationCount24h !== undefined) {
    aiBanState.violationCount24h = Number(payload.violationCount24h || 0)
  }
  if (isBanned) {
    connStatus.connected = false
    connStatus.state = 'error'
    connStatus.messageKey = ''
    connStatus.rawMessage = ''
  }
}

const activeModelState = reactive({
  modelId: DEFAULT_AI_MODEL_ID,
  displayName: resolveModelDisplayFromPayload({ modelId: DEFAULT_AI_MODEL_ID }).displayName,
  badge: resolveModelDisplayFromPayload({ modelId: DEFAULT_AI_MODEL_ID }).badge,
  brandKey: resolveModelDisplayFromPayload({ modelId: DEFAULT_AI_MODEL_ID }).brandKey,
  reasoningEffort: DEFAULT_REASONING_EFFORT
})
const hasSessionEffortOverride = ref(false)

const activeModelDisplay = computed(() => ({
  id: activeModelState.modelId,
  displayName: activeModelState.displayName,
  badge: activeModelState.badge,
  brandKey: activeModelState.brandKey,
  fullLabel: activeModelState.badge
    ? `${activeModelState.displayName} ${activeModelState.badge}`
    : activeModelState.displayName
}))

const activeReasoningOption = computed(() =>
  getReasoningEffortOption(activeModelState.reasoningEffort)
)

const sendButtonTooltip = computed(() => {
  if (aiBanState.banned) return t('ai.sendTipBanned')
  if (isStreaming.value) return t('ai.sendTipStop')
  return t('ai.sendTipSend')
})

const analysisMobileMedia =
  typeof window !== 'undefined' && typeof window.matchMedia === 'function'
    ? window.matchMedia('(max-width: 768px)')
    : null
const isMobileAnalysis = ref(Boolean(analysisMobileMedia?.matches))

const handleAnalysisMobileChange = (event) => {
  isMobileAnalysis.value = Boolean(event?.matches)
}

let activeStreamController = null
let activeTypewriterTimer = null
let activeFinishTypingResolve = null

const stopAnalysisStream = () => {
  if (activeTypewriterTimer) {
    clearInterval(activeTypewriterTimer)
    activeTypewriterTimer = null
  }
  if (activeFinishTypingResolve) {
    const resolve = activeFinishTypingResolve
    activeFinishTypingResolve = null
    resolve()
  }
  if (activeStreamController) {
    activeStreamController.abort()
    activeStreamController = null
  }
}

const applyAiRuntimeMeta = (payload = {}, { forceEffort = false } = {}) => {
  const resolved = resolveModelDisplayFromPayload(payload)
  activeModelState.modelId = resolved.id
  activeModelState.displayName = resolved.displayName
  activeModelState.badge = resolved.badge
  activeModelState.brandKey = resolved.brandKey
  if (payload.reasoningEffort && (forceEffort || !hasSessionEffortOverride.value)) {
    activeModelState.reasoningEffort = normalizeReasoningEffort(payload.reasoningEffort)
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
    // 忽略局部拉取异常，保留内置默认解析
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
  connStatus.messageKey = 'ai.connChecking'
  connStatus.rawMessage = ''
  connStatus.latencySuffix = ''
  try {
    const res = await request.get('/deepseek/status')
    if (res.code === 200 && res.data) {
      applyAiRuntimeMeta(res.data)
      applyBanMetaFromPayload(res.data)
      if (!aiBanState.banned) {
        connStatus.connected = !!res.data.connected
        connStatus.state = res.data.state || (res.data.connected ? 'online' : 'error')
        const serverMsg = String(res.data.message || '').trim()
        const onlineMatch = serverMsg.match(/^(?:已连接|在线)(?:\s*[·•|]\s*(.+))?$/)
        const offlineMatch = serverMsg.match(/^(?:未连接|未配置\s*API\s*Key)(?:\s*[·•|]\s*(.+))?$/i)
        if (!serverMsg || onlineMatch) {
          connStatus.messageKey = res.data.connected ? 'ai.connOnline' : 'ai.connDisconnected'
          connStatus.latencySuffix = onlineMatch?.[1] ? onlineMatch[1].trim() : ''
          connStatus.rawMessage = ''
        } else if (offlineMatch) {
          connStatus.messageKey = 'ai.connDisconnected'
          connStatus.latencySuffix = offlineMatch?.[1] ? offlineMatch[1].trim() : ''
          connStatus.rawMessage = ''
        } else {
          connStatus.messageKey = ''
          connStatus.latencySuffix = ''
          connStatus.rawMessage = serverMsg
        }
      }
    } else {
      connStatus.connected = false
      connStatus.state = 'error'
      connStatus.messageKey = 'ai.connFailed'
      connStatus.rawMessage = ''
      connStatus.latencySuffix = ''
    }
  } catch {
    connStatus.connected = false
    connStatus.state = 'error'
    connStatus.messageKey = 'ai.connUnreachable'
    connStatus.rawMessage = ''
    connStatus.latencySuffix = ''
  } finally {
    connStatus.checking = false
  }
}

// ==================== 收支分类统计数据拉取 ====================
const fetchBillCountsAndRender = async () => {
  try {
    const [incRes, payRes] = await Promise.all([
      request.get('/bills/count', { params: { type: '收入' } }),
      request.get('/bills/count', { params: { type: '支出' } })
    ])
    data.incomeList = incRes.data || []
    data.payList = payRes.data || []
  } catch (e) {
    console.error(e)
  }
}

// ==================== 对话与流式输出控制（按用户隔离 + 多窗口状态同步 + 删除防复活） ====================
const currentUserKey = () => {
  const uid = data.user?.id || data.user?.username || 'guest'
  return {
    historyKey: `star_realm_ai_history_${uid}`,
    activeKey: `star_realm_ai_active_${uid}`,
    deletedKey: `star_realm_ai_deleted_${uid}`
  }
}

const hasStartedChat = ref(false)
const showHistoryDrawer = ref(false)
const inputFocused = ref(false)
const isStreaming = ref(false)
const chatViewportRef = ref(null)
const chatList = ref([])
const currentSessionId = ref(null)

const chatHistoryList = ref([])
const deletedSessionIds = ref(new Set())
let chatStateMutationSeq = 0
let lastResumeSyncAt = 0
let aiSyncChannel = typeof BroadcastChannel !== 'undefined' ? new BroadcastChannel('star_realm_ai_chat_sync') : null

const normalizeSid = (val) => {
  if (val === null || val === undefined || val === '') return ''
  const str = String(val).trim()
  return (str === 'null' || str === 'undefined') ? '' : str
}

const isDeletedSid = (val) => {
  const sid = normalizeSid(val)
  return Boolean(sid) && deletedSessionIds.value.has(sid)
}

const persistDeletedIdsLocal = () => {
  const { deletedKey } = currentUserKey()
  try {
    const arr = Array.from(deletedSessionIds.value).slice(-120)
    localStorage.setItem(deletedKey, JSON.stringify(arr))
  } catch {
    // ignore
  }
}

const mergeLocalDeletedIds = (ids = []) => {
  if (!Array.isArray(ids) || ids.length === 0) return
  const next = new Set(deletedSessionIds.value)
  ids.forEach((item) => {
    const sid = normalizeSid(item)
    if (sid) next.add(sid)
  })
  deletedSessionIds.value = new Set(Array.from(next).slice(-120))
  persistDeletedIdsLocal()
}

const filterActiveHistoryItems = (list = []) => {
  const seen = new Set()
  const result = []
  for (const item of Array.isArray(list) ? list : []) {
    if (!item) continue
    const sid = normalizeSid(item.id)
    if (!sid || deletedSessionIds.value.has(sid) || seen.has(sid)) continue
    seen.add(sid)
    result.push(item)
    if (result.length >= 30) break
  }
  return result
}

const broadcastHistorySync = (eventType = 'history-updated', extra = {}) => {
  if (!aiSyncChannel) return
  try {
    const { historyKey } = currentUserKey()
    aiSyncChannel.postMessage({
      userKey: historyKey,
      type: eventType,
      ...extra,
      ts: Date.now()
    })
  } catch {
    // ignore
  }
}

const resetActiveDeletedViewIfNeeded = ({ notify = false } = {}) => {
  if (isStreaming.value) return false
  const activeSid = normalizeSid(currentSessionId.value)
  if (!activeSid || !isDeletedSid(activeSid)) return false
  const hadVisibleChat = hasStartedChat.value && chatList.value.length > 0
  const { activeKey } = currentUserKey()
  localStorage.removeItem(activeKey)
  hasStartedChat.value = false
  chatList.value = []
  currentSessionId.value = null
  if (notify && hadVisibleChat) {
    ElMessage.info(t('ai.sessionDeletedInfo'))
  }
  return true
}

const applyRemoteChatState = (payload = {}, { applyActiveSessionIfEmpty = false, guardDeletedActive = true } = {}) => {
  if (!payload || typeof payload !== 'object') return
  applyBanMetaFromPayload(payload)

  if (Array.isArray(payload.deletedIds)) {
    const nextDeleted = new Set(payload.deletedIds.map(normalizeSid).filter(Boolean))
    deletedSessionIds.value = nextDeleted
    persistDeletedIdsLocal()
  }

  const { historyKey, activeKey } = currentUserKey()
  const hasServerHistory = Boolean(payload.hasHistoryState) || Array.isArray(payload.historyList)
  if (hasServerHistory) {
    chatHistoryList.value = filterActiveHistoryItems(payload.historyList || [])
    localStorage.setItem(historyKey, JSON.stringify(chatHistoryList.value))
  } else {
    chatHistoryList.value = filterActiveHistoryItems(chatHistoryList.value)
    localStorage.setItem(historyKey, JSON.stringify(chatHistoryList.value))
    if (chatHistoryList.value.length > 0) {
      // 仅首次迁移旧版浏览器本地存档到服务端
      migrateLocalHistoryToBackend()
    }
  }

  if (guardDeletedActive) {
    resetActiveDeletedViewIfNeeded({ notify: true })
  }

  const remoteActive = payload.activeSession
  if (
    applyActiveSessionIfEmpty &&
    (!hasStartedChat.value || chatList.value.length === 0) &&
    remoteActive &&
    Array.isArray(remoteActive.messages) &&
    remoteActive.messages.length > 0 &&
    !isDeletedSid(remoteActive.sessionId)
  ) {
    currentSessionId.value = remoteActive.sessionId || Date.now()
    chatList.value = remoteActive.messages
    hasStartedChat.value = true
    localStorage.setItem(activeKey, JSON.stringify(remoteActive))
    nextTick(() => scrollToBottom(true))
  }
}

// 提取第一条 AI 回复的首行有效文本作为存档标题（若尚未生成完毕则回退到用户首条提问首行）
const extractArchiveTitle = (messages = []) => {
  const firstAi = messages.find(m => m.role === 'assistant' && m.content && !m.waitingFirstToken && !m.content.startsWith('**智能分析中断**') && !m.content.startsWith('**Analysis Interrupted**') && !m.content.startsWith('**分析が中断されました**') && !m.content.startsWith('**Analyse unterbrochen**'))
  const rawSource = firstAi?.content || messages.find(m => m.role === 'user')?.content || t('ai.defaultArchiveTitle')
  const lines = String(rawSource)
    .split(/\r?\n/)
    .map(l => l.replace(/^[#>*\-\d.\s`]+/, '').replace(/[*_`~[\]]/g, '').trim())
    .filter(Boolean)
  const firstLine = lines[0] || t('ai.defaultArchiveTitle')
  return firstLine.length > 26 ? firstLine.slice(0, 26) + '...' : firstLine
}

const buildCleanActiveSessionPayload = () => {
  if (!hasStartedChat.value || chatList.value.length === 0 || isDeletedSid(currentSessionId.value)) {
    return null
  }
  return {
    sessionId: currentSessionId.value,
    hasStartedChat: hasStartedChat.value,
    messages: chatList.value.map(m => ({
      role: m.role,
      content: m.content || '',
      time: m.time || '',
      waitingFirstToken: false,
      streaming: false
    }))
  }
}

// 仅同步当前活跃会话，绝不附带陈旧 historyList 覆盖服务端历史记录
let syncTimer = null
const syncActiveSessionToBackend = (immediate = false) => {
  const doSync = () => {
    const tokenObj = getStoredLoginUser()
    if (!tokenObj || !tokenObj.token) return
    const cleanActive = buildCleanActiveSessionPayload()
    request.post('/deepseek/chat-state', {
      activeSession: cleanActive
    }).catch(() => {})
  }
  if (immediate) {
    if (syncTimer) clearTimeout(syncTimer)
    doSync()
  } else {
    if (syncTimer) clearTimeout(syncTimer)
    syncTimer = setTimeout(doSync, 350)
  }
}

// 仅在服务端尚无历史档案记录时用于首次迁移旧版 localStorage
const migrateLocalHistoryToBackend = () => {
  const tokenObj = getStoredLoginUser()
  if (!tokenObj || !tokenObj.token) return
  request.post('/deepseek/chat-state', {
    historyList: filterActiveHistoryItems(chatHistoryList.value),
    activeSession: buildCleanActiveSessionPayload()
  }).then((res) => {
    if (res.code === 200 && res.data) {
      applyRemoteChatState(res.data, { guardDeletedActive: false })
    }
  }).catch(() => {})
}

// 持久化当前正在进行的会话状态，保证切换到其他子页面或重新编译后内容完全保留不丢失
const persistActiveSessionState = (syncRemote = true, immediateRemote = false) => {
  const { activeKey } = currentUserKey()
  if (!hasStartedChat.value || chatList.value.length === 0 || isDeletedSid(currentSessionId.value)) {
    localStorage.removeItem(activeKey)
    if (syncRemote) syncActiveSessionToBackend(immediateRemote)
    return
  }
  const cleanMessages = chatList.value.map(m => ({
    role: m.role,
    content: m.content || '',
    time: m.time || '',
    waitingFirstToken: false,
    streaming: false
  }))
  localStorage.setItem(activeKey, JSON.stringify({
    sessionId: currentSessionId.value,
    hasStartedChat: hasStartedChat.value,
    messages: cleanMessages
  }))
  if (syncRemote) syncActiveSessionToBackend(immediateRemote)
}

// 当生成第一条回复后（以及后续每轮回复后）以原子 archiveItem 写入历史存档，防止并发窗口互相覆盖
const saveCurrentChatToHistory = () => {
  if (chatList.value.length === 0) return
  if (isDeletedSid(currentSessionId.value)) return
  const hasAnyReply = chatList.value.some(m => m.role === 'assistant' && (m.content || '').trim().length > 0)
  if (!hasAnyReply) return

  const { historyKey } = currentUserKey()
  if (!currentSessionId.value) {
    currentSessionId.value = Date.now()
  }
  const title = extractArchiveTitle(chatList.value)
  const serializedMessages = chatList.value.map(m => ({
    role: m.role,
    content: m.content || '',
    time: m.time || '',
    waitingFirstToken: false,
    streaming: false
  }))

  const archiveItem = {
    id: currentSessionId.value,
    title,
    time: formatMessageDateTime(new Date()),
    messages: serializedMessages
  }

  const targetSid = normalizeSid(currentSessionId.value)
  const existingIdx = chatHistoryList.value.findIndex(h => normalizeSid(h.id) === targetSid)
  if (existingIdx !== -1) {
    chatHistoryList.value.splice(existingIdx, 1, archiveItem)
  } else {
    chatHistoryList.value.unshift(archiveItem)
    chatHistoryList.value = filterActiveHistoryItems(chatHistoryList.value)
  }
  localStorage.setItem(historyKey, JSON.stringify(chatHistoryList.value))
  persistActiveSessionState(false)

  const tokenObj = getStoredLoginUser()
  if (!tokenObj || !tokenObj.token) return
  const seq = ++chatStateMutationSeq
  if (syncTimer) clearTimeout(syncTimer)
  request.post('/deepseek/chat-state', {
    archiveItem,
    activeSession: buildCleanActiveSessionPayload()
  }).then((res) => {
    if (res.code === 200 && res.data && seq >= chatStateMutationSeq) {
      applyRemoteChatState(res.data, { guardDeletedActive: true })
      broadcastHistorySync('history-updated', { sessionId: archiveItem.id })
    }
  }).catch(() => {})
}

let pendingStateSyncPromise = null
const refreshRemoteChatState = async ({ applyActiveSessionIfEmpty = false, guardDeletedActive = true, force = false } = {}) => {
  const tokenObj = getStoredLoginUser()
  if (!tokenObj || !tokenObj.token) return null
  if (pendingStateSyncPromise && !force) {
    return pendingStateSyncPromise
  }
  const seqSnapshot = chatStateMutationSeq
  const req = request.get('/deepseek/chat-state').then((res) => {
    if (res.code === 200 && res.data && seqSnapshot === chatStateMutationSeq) {
      applyRemoteChatState(res.data, { applyActiveSessionIfEmpty, guardDeletedActive })
    }
    return res
  }).catch(() => null).finally(() => {
    if (pendingStateSyncPromise === req) {
      pendingStateSyncPromise = null
    }
  })
  pendingStateSyncPromise = req
  return req
}

const restoreHistoryAndActiveSession = async () => {
  const { historyKey, activeKey, deletedKey } = currentUserKey()
  try {
    const localDeleted = JSON.parse(localStorage.getItem(deletedKey) || '[]')
    if (Array.isArray(localDeleted)) {
      deletedSessionIds.value = new Set(localDeleted.map(normalizeSid).filter(Boolean))
    }
  } catch {
    deletedSessionIds.value = new Set()
  }
  try {
    chatHistoryList.value = filterActiveHistoryItems(JSON.parse(localStorage.getItem(historyKey) || '[]'))
  } catch {
    chatHistoryList.value = []
  }
  try {
    const savedActive = JSON.parse(localStorage.getItem(activeKey) || 'null')
    if (
      savedActive &&
      Array.isArray(savedActive.messages) &&
      savedActive.messages.length > 0 &&
      !isDeletedSid(savedActive.sessionId)
    ) {
      currentSessionId.value = savedActive.sessionId || Date.now()
      chatList.value = savedActive.messages
      hasStartedChat.value = true
      nextTick(() => scrollToBottom(true))
    }
  } catch {
    // ignore
  }

  // 从后端数据库拉取持久化存档（以服务端最新删除与历史状态为准）
  await refreshRemoteChatState({ applyActiveSessionIfEmpty: true, guardDeletedActive: true, force: true })
}

const openHistoryDrawer = async () => {
  showHistoryDrawer.value = true
  await refreshRemoteChatState({ guardDeletedActive: true, force: true })
}

const loadHistorySession = async (item) => {
  if (isStreaming.value || !item || !item.id) return
  const targetSid = normalizeSid(item.id)
  if (isDeletedSid(targetSid)) {
    ElMessage.warning(t('ai.sessionDeletedInfo'))
    return
  }
  await refreshRemoteChatState({ guardDeletedActive: true, force: true })
  const freshItem = chatHistoryList.value.find(h => normalizeSid(h.id) === targetSid)
  if (!freshItem || isDeletedSid(targetSid)) {
    ElMessage.warning(t('ai.sessionDeletedOtherWarn'))
    return
  }
  currentSessionId.value = freshItem.id
  chatList.value = JSON.parse(JSON.stringify(freshItem.messages || []))
  hasStartedChat.value = true
  showHistoryDrawer.value = false
  persistActiveSessionState(true, true)
  scrollToBottom(true)
}

const startNewSession = () => {
  if (isStreaming.value) return
  saveCurrentChatToHistory()
  currentSessionId.value = Date.now()
  chatList.value = []
  hasStartedChat.value = false
  const { activeKey } = currentUserKey()
  localStorage.removeItem(activeKey)
  syncActiveSessionToBackend(true)
}

const deleteHistorySession = async (id, event) => {
  if (event) event.stopPropagation()
  const targetSid = normalizeSid(id)
  if (!targetSid) return

  const { historyKey, activeKey } = currentUserKey()
  chatStateMutationSeq++
  if (syncTimer) clearTimeout(syncTimer)
  mergeLocalDeletedIds([targetSid])
  chatHistoryList.value = filterActiveHistoryItems(chatHistoryList.value.filter(h => normalizeSid(h.id) !== targetSid))
  localStorage.setItem(historyKey, JSON.stringify(chatHistoryList.value))

  if (normalizeSid(currentSessionId.value) === targetSid) {
    currentSessionId.value = null
    chatList.value = []
    hasStartedChat.value = false
    localStorage.removeItem(activeKey)
  }

  broadcastHistorySync('history-deleted', { deletedId: targetSid })

  const tokenObj = getStoredLoginUser()
  if (!tokenObj || !tokenObj.token) return
  try {
    const res = await request.delete(`/deepseek/chat-state/history/${encodeURIComponent(targetSid)}`)
    if (res.code === 200 && res.data) {
      applyRemoteChatState(res.data, { guardDeletedActive: true })
    }
  } catch {
    // ignore
  }
}

const handleStorageSync = (e) => {
  const { historyKey, deletedKey } = currentUserKey()
  if (e.key !== historyKey && e.key !== deletedKey) return
  try {
    const nextDeleted = JSON.parse(localStorage.getItem(deletedKey) || '[]')
    if (Array.isArray(nextDeleted)) {
      deletedSessionIds.value = new Set(nextDeleted.map(normalizeSid).filter(Boolean))
    }
  } catch {
    // ignore
  }
  try {
    chatHistoryList.value = filterActiveHistoryItems(JSON.parse(localStorage.getItem(historyKey) || '[]'))
  } catch {
    // ignore
  }
  resetActiveDeletedViewIfNeeded({ notify: true })
}

const handleWindowResume = () => {
  if (typeof document !== 'undefined' && document.visibilityState === 'hidden') return
  const now = Date.now()
  if (now - lastResumeSyncAt < 500) return
  lastResumeSyncAt = now
  refreshRemoteChatState({ guardDeletedActive: true })
}

const handleBroadcastSync = (event) => {
  const msg = event?.data
  const { historyKey } = currentUserKey()
  if (!msg || msg.userKey !== historyKey) return
  if (msg.deletedId) {
    mergeLocalDeletedIds([msg.deletedId])
  }
  refreshRemoteChatState({ guardDeletedActive: true, force: true })
}

const copyFullMessage = async (text) => {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success(t('ai.fullCopiedToast'))
  } catch {
    ElMessage.warning(t('ai.copyFailedWarn'))
  }
}

const nowTime = () => formatMessageDateTime(new Date())

// 智能跟随滚动：当用户主动向上滚动查阅已生成内容时，暂停强制拉回底部；当用户滚回底部附近（距离底部 <= 72px）时自动恢复跟随
const userScrolledUp = ref(false)

const handleViewportScroll = () => {
  const el = chatViewportRef.value
  if (!el) return
  const distanceToBottom = el.scrollHeight - el.scrollTop - el.clientHeight
  userScrolledUp.value = distanceToBottom > 72
}

const scrollToBottom = (force = false) => {
  if (force) {
    userScrolledUp.value = false
  }
  if (userScrolledUp.value && !force) return
  nextTick(() => {
    if (chatViewportRef.value) {
      chatViewportRef.value.scrollTop = chatViewportRef.value.scrollHeight
    }
  })
}

const useQuickStarter = (promptText) => {
  if (aiBanState.banned) {
    ElMessage.error(t('ai.banSendError'))
    return
  }
  data.input = promptText
  analyze()
}

const analyze = async () => {
  if (aiBanState.banned) {
    ElMessage.error(t('ai.banSendPeriodError'))
    return
  }
  const userText = data.input.trim()
  if (!userText || isStreaming.value) {
    if (!userText) ElMessage.warning(t('ai.emptyPromptWarn'))
    return
  }

  // 1. 触发饼图向输入框左下角收纳动画，进入对话视图
  if (isDeletedSid(currentSessionId.value)) {
    currentSessionId.value = Date.now()
  }
  if (!hasStartedChat.value) {
    hasStartedChat.value = true
    if (!currentSessionId.value) {
      currentSessionId.value = Date.now()
    }
  }

  data.input = ''
  chatList.value.push({
    role: 'user',
    content: userText,
    time: nowTime()
  })
  persistActiveSessionState()

  // 1.2 优先检查当前用户是否已配置个人 DeepSeek API Key（未配置则直接提示，不触发敏感词判定）
  const currentUser = getStoredLoginUser()
  if (!currentUser.hasApiKey) {
    const noKeyMsg = reactive({
      role: 'assistant',
      content: t('ai.noApiKeyMsg'),
      time: nowTime(),
      waitingFirstToken: false,
      streaming: false
    })
    chatList.value.push(noKeyMsg)
    saveCurrentChatToHistory()
    scrollToBottom(true)
    return
  }

  // 1.5 确认配置 Key 后，进行前端本地合规拦截检查（直接拦截并静默记录 24h 违规档案，不消耗 API 算力）
  const localGuard = inspectUserPromptLocally(userText)
  if (localGuard.blocked) {
    const blockedMsg = reactive({
      role: 'assistant',
      content: localGuard.reply,
      time: nowTime(),
      waitingFirstToken: false,
      streaming: false
    })
    chatList.value.push(blockedMsg)
    scrollToBottom(true)

    try {
      const vioRes = await request.post('/deepseek/violations', {
        category: localGuard.category,
        snippet: localGuard.snippet,
        source: '前端拦截'
      })
      if (vioRes.code === 200 && vioRes.data) {
        applyBanMetaFromPayload(vioRes.data)
      }
    } catch {
      // ignore
    }
    saveCurrentChatToHistory()
    scrollToBottom(true)
    return
  }

  // 2. 插入带类 Telegram 输入中等待动画的 AI 气泡
  const aiMsg = reactive({
    role: 'assistant',
    content: '',
    time: nowTime(),
    waitingFirstToken: true,
    streaming: false
  })
  chatList.value.push(aiMsg)
  isStreaming.value = true
  scrollToBottom(true)

  const langPromptMap = {
    'zh-CN': `你是一位经验丰富、客观稳重的私人财务分析师（模型：${activeModelDisplay.value.fullLabel}）。\n请结合以下来自“星界 (Star Realm)”用户的实时收支分类汇总数据，使用结构清晰的 Markdown 格式（包含核心结论、收支结构亮点/风险点、可执行理财建议）回答用户。\n【实时收入分类汇总】：${JSON.stringify(data.incomeList)}\n【实时支出分类汇总】：${JSON.stringify(data.payList)}`,
    'en-US': `You are an experienced, objective personal financial analyst (Model: ${activeModelDisplay.value.fullLabel}). Respond strictly in English using well-structured Markdown (key takeaways, highlights/risks, actionable budget recommendations) based on these live Star Realm category totals.\n[Live Income Totals]: ${JSON.stringify(data.incomeList)}\n[Live Expense Totals]: ${JSON.stringify(data.payList)}`,
    'ja-JP': `あなたは経験豊富で客観的なパーソナルファイナンシャルアナリスト（モデル：${activeModelDisplay.value.fullLabel}）です。Star Realm ユーザーの最新収支データに基づき、構造化されたMarkdown（結論、強み・リスク、実践的な節約・貯蓄提案）で日本語で回答してください。\n【最新収入集計】：${JSON.stringify(data.incomeList)}\n【最新支出集計】：${JSON.stringify(data.payList)}`,
    'de-DE': `Sie sind ein erfahrener, objektiver persönlicher Finanzanalyst (Modell: ${activeModelDisplay.value.fullLabel}). Antworten Sie ausschließlich auf Deutsch in klar strukturiertem Markdown (Kernfazit, Stärken/Risiken, konkrete Budgettipps) anhand dieser Live-Daten.\n[Einnahmen]: ${JSON.stringify(data.incomeList)}\n[Ausgaben]: ${JSON.stringify(data.payList)}`
  }
  const systemPrompt = langPromptMap[currentLocaleRef.value] || langPromptMap['zh-CN']

  const historyMessages = [
    { role: 'system', content: systemPrompt },
    ...chatList.value
      .slice(0, -1)
      .slice(-6)
      .map(m => ({ role: m.role, content: m.content }))
  ]

  const userToken = getStoredLoginUser()?.token

  stopAnalysisStream()
  activeStreamController = new AbortController()

  // ==================== 平滑定速打字机队列（约 28 字/秒，比正常阅读速度稍快且始终匀速丝滑） ====================
  let charQueue = []
  let networkDone = false
  const typingFinishedPromise = new Promise((resolve) => {
    activeFinishTypingResolve = resolve
  })

  const startTypewriterLoop = () => {
    if (activeTypewriterTimer) return
    // 每 34ms 输出 1 个字符（约 29 字/秒），即便后端瞬间吐出大段内容也保持恒定阅读节奏
    activeTypewriterTimer = setInterval(() => {
      if (charQueue.length > 0) {
        if (aiMsg.waitingFirstToken) {
          aiMsg.waitingFirstToken = false
          aiMsg.streaming = true
        }
        // 每次取出 1 个字符，若积压非常多（>260字）也最多只取 2 个字符，确保视觉上柔和匀速
        const step = charQueue.length > 260 ? 2 : 1
        const chunk = charQueue.splice(0, step).join('')
        aiMsg.content += chunk
        scrollToBottom()
      } else if (networkDone) {
        clearInterval(activeTypewriterTimer)
        activeTypewriterTimer = null
        activeFinishTypingResolve?.()
        activeFinishTypingResolve = null
      }
    }, 34)
  }

  try {
    const response = await fetch(buildApiUrl('/deepseek/chat/stream'), {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Accept-Language': currentLocaleRef.value,
        'token': userToken || ''
      },
      signal: activeStreamController.signal,
      body: JSON.stringify({
        messages: historyMessages,
        modelId: activeModelState.modelId,
        reasoningEffort: activeModelState.reasoningEffort
      })
    })

    const contentType = response.headers.get('content-type') || ''
    if (!response.ok || contentType.includes('application/json')) {
      const errJson = await response.json().catch(() => null)
      throw new Error(errJson?.msg || t('ai.reqException', { status: response.status }))
    }

    startTypewriterLoop()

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
          if (parsed.violationMeta) {
            applyBanMetaFromPayload(parsed.violationMeta)
          }
          const delta = parsed.choices?.[0]?.delta?.content
          if (delta) {
            // 将后端到达的文本拆分为单字符推入平滑缓冲队列
            charQueue.push(...Array.from(delta))
          }
        } catch {
          // 忽略半包 JSON
        }
      }
    }

    networkDone = true
    // 等待前端平滑打字机队列全部吐完后再结束流式状态
    if (activeTypewriterTimer) {
      await typingFinishedPromise
    }

    if (aiMsg.waitingFirstToken) {
      aiMsg.waitingFirstToken = false
      if (!aiMsg.content) {
        aiMsg.content = t('ai.noResultFallback')
      }
    }
    aiMsg.streaming = false
    aiMsg.time = nowTime()
    connStatus.connected = true
    connStatus.state = 'online'
    connStatus.messageKey = 'ai.connStreamingOk'
    connStatus.rawMessage = ''
  } catch (err) {
    if (activeTypewriterTimer) {
      clearInterval(activeTypewriterTimer)
      activeTypewriterTimer = null
    }
    if (activeFinishTypingResolve) {
      activeFinishTypingResolve()
      activeFinishTypingResolve = null
    }
    aiMsg.waitingFirstToken = false
    aiMsg.streaming = false
    aiMsg.time = nowTime()
    if (err?.name === 'AbortError') {
      aiMsg.content = aiMsg.content ? `${aiMsg.content}\n\n${t('ai.stoppedSuffix')}` : t('ai.stoppedSuffix')
    } else {
      aiMsg.content = `${t('ai.interruptedPrefix')}：${err.message || t('ai.abortFallbackErr')}`
      connStatus.connected = false
      connStatus.state = 'error'
      connStatus.messageKey = 'ai.connKeyError'
      connStatus.rawMessage = ''
      checkConnectivity()
    }
  } finally {
    activeStreamController = null
    activeFinishTypingResolve = null
    isStreaming.value = false
    // 生成第一条（及后续每条）回复完成后，立即自动生成/更新历史存档（并以回复内容首行作为标题）
    saveCurrentChatToHistory()
    scrollToBottom()
  }
}

const {
  showSkeleton,
  beginLoad: beginAnalysisLoad,
  endLoad: endAnalysisLoad,
} = useSkeletonBuffer()

watch(showSkeleton, (visible) => {
  if (!visible && hasStartedChat.value) {
    nextTick(() => {
      scrollToBottom(true)
      requestAnimationFrame(() => scrollToBottom(true))
    })
  }
})

onMounted(async () => {
  const loadSeq = beginAnalysisLoad()
  analysisMobileMedia?.addEventListener('change', handleAnalysisMobileChange)
  window.addEventListener('ai-config-change', handleAiConfigChange)
  window.addEventListener('storage', handleStorageSync)
  window.addEventListener('focus', handleWindowResume)
  document.addEventListener('visibilitychange', handleWindowResume)
  if (aiSyncChannel) {
    aiSyncChannel.addEventListener('message', handleBroadcastSync)
  }
  try {
    await Promise.all([
      restoreHistoryAndActiveSession(),
      syncPublicModelMappings(),
      checkConnectivity(),
      fetchBillCountsAndRender()
    ])
  } finally {
    endAnalysisLoad(loadSeq)
  }
})

onBeforeUnmount(() => {
  stopAnalysisStream()
  persistActiveSessionState(true, true)
  analysisMobileMedia?.removeEventListener('change', handleAnalysisMobileChange)
  window.removeEventListener('ai-config-change', handleAiConfigChange)
  window.removeEventListener('storage', handleStorageSync)
  window.removeEventListener('focus', handleWindowResume)
  document.removeEventListener('visibilitychange', handleWindowResume)
  if (aiSyncChannel) {
    aiSyncChannel.removeEventListener('message', handleBroadcastSync)
    aiSyncChannel.close()
    aiSyncChannel = null
  }
})
</script>

<style scoped>
.ai-analysis-stage {
  position: relative;
  flex: 1;
  width: 100%;
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border-radius: 18px;
}

.ai-skeleton-wrap {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

/* 主舞台层 */
.stage-main-layer {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
}

/* 顶部云母状态栏 */
.stage-header {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 14px;
  padding: 12px 18px;
  border-radius: 16px;
  background: var(--mica-bg-light);
  backdrop-filter: blur(22px) saturate(180%);
  -webkit-backdrop-filter: blur(22px) saturate(180%);
  border: 1px solid rgba(226, 232, 240, 0.85);
  box-shadow: var(--mica-shadow-light);
  margin-bottom: 14px;
}

html.dark .stage-header {
  background: var(--mica-bg-dark);
  border-color: rgba(255, 255, 255, 0.08);
}

.header-brand {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  flex: 1 1 280px;
}

.ds-glow-badge {
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid rgba(var(--theme-rgb), 0.24);
  color: #0f172a;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4px 12px rgba(15, 23, 42, 0.08);
}

html.dark .ds-glow-badge {
  background: rgba(15, 23, 42, 0.88);
  border-color: rgba(148, 163, 184, 0.28);
  color: #f8fafc;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.35);
}

.model-meta {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.model-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 8px;
}

.model-name {
  font-size: 15.5px;
  font-weight: 700;
  color: var(--el-text-color-primary);
  white-space: nowrap;
}

.model-build {
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 6px;
  background: rgba(var(--theme-rgb), 0.14);
  color: var(--el-color-primary);
  border: 1px solid rgba(var(--theme-rgb), 0.32);
  white-space: nowrap;
  flex-shrink: 0;
  letter-spacing: 0.02em;
}

html.dark .model-build {
  background: rgba(var(--theme-rgb), 0.32);
  color: color-mix(in srgb, var(--el-color-primary) 26%, #ffffff);
  border-color: rgba(var(--theme-rgb), 0.62);
  box-shadow: 0 1px 6px rgba(var(--theme-rgb), 0.24);
}

.conn-status-pill {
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
}

.status-dot.online {
  background: #10b981;
  box-shadow: 0 0 0 3px rgba(16, 185, 129, 0.22);
  animation: pulseDot 2s infinite;
}

.status-dot.checking {
  background: var(--el-color-primary);
  animation: pulseChecking 1s infinite;
}

.status-dot.unconfigured {
  background: #f59e0b;
  box-shadow: 0 0 0 3px rgba(245, 158, 11, 0.22);
}

.status-dot.error {
  background: #ef4444;
  box-shadow: 0 0 0 3px rgba(239, 68, 68, 0.22);
}

@keyframes pulseDot {
  0%, 100% { box-shadow: 0 0 0 2px rgba(16, 185, 129, 0.26); }
  50% { box-shadow: 0 0 0 6px rgba(16, 185, 129, 0.06); }
}

@keyframes pulseChecking {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.35; }
}

.status-label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.header-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-left: auto;
}

.header-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.header-actions :deep(.header-icon-btn) {
  position: relative;
  width: calc(36px * var(--app-font-scale, 1)) !important;
  height: calc(36px * var(--app-font-scale, 1)) !important;
  padding: 0 !important;
  border-radius: 50% !important;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.08);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.header-actions :deep(.header-icon-btn:hover) {
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(var(--theme-rgb), 0.24);
}

.header-actions :deep(.header-icon-btn .el-icon) {
  font-size: calc(18px * var(--app-font-scale, 1)) !important;
  width: calc(18px * var(--app-font-scale, 1)) !important;
  height: calc(18px * var(--app-font-scale, 1)) !important;
}

.header-count-badge {
  position: absolute;
  top: -4px;
  right: -5px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 999px;
  background: #10b981;
  color: #ffffff;
  font-size: 10px;
  font-weight: 700;
  line-height: 17px;
  text-align: center;
  box-shadow: 0 2px 6px rgba(16, 185, 129, 0.4);
  pointer-events: none;
}

/* 中央滚动视口（底部预留给悬浮输入框的空间） */
.stage-viewport {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 4px 4px 175px 4px;
}

/* 初始引导英雄区 */
.initial-hero-stage {
  padding-top: 8px;
}

.hero-intro {
  text-align: center;
  max-width: 680px;
  margin: 4px auto 20px auto;
}

.hero-heading {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin: 0 0 6px 0;
  font-size: 20px;
  font-weight: 700;
}

.hero-sub {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}

/* 快捷提问引导卡片 */
.starter-prompts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 12px;
  max-width: 920px;
  margin: 0 auto;
}

.starter-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  border-radius: 14px;
  background: var(--mica-bg-light);
  border: 1px solid rgba(var(--theme-rgb), 0.16);
  cursor: pointer;
  transition: all 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}

html.dark .starter-card {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
}

.starter-card:hover {
  transform: translateY(-3px);
  border-color: var(--el-color-primary);
  box-shadow: 0 10px 24px -6px rgba(var(--theme-rgb), 0.2);
}

.starter-icon-box {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.starter-title {
  font-size: 13.5px;
  font-weight: 700;
  margin-bottom: 2px;
}

.starter-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

/* 流式对话分析列表 */
.analysis-chat-stream {
  max-width: 880px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.stream-item {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  animation: msgSlideUp 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes msgSlideUp {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.stream-item.is-user {
  justify-content: flex-end;
}

.ai-message-block {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}

.ai-head-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-left: 2px;
}

.ai-badge-icon {
  width: 34px;
  height: 34px;
  border-radius: 11px;
  background: rgba(var(--theme-rgb), 0.12);
  color: var(--el-color-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: all 0.3s ease;
}

.ai-badge-icon.is-active-glow {
  background: linear-gradient(135deg, var(--theme-primary), var(--theme-secondary));
  color: #ffffff;
  box-shadow: 0 4px 14px rgba(var(--theme-rgb), 0.35);
}

.ai-head-info {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.ai-sender-name {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.ai-done-tag {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

/* 头像右侧：从左至右跑马灯式主题色明暗渐变状态词 */
.shimmer-status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 10px;
  border-radius: 999px;
  background: rgba(var(--theme-rgb), 0.08);
  border: 1px solid rgba(var(--theme-rgb), 0.2);
}

.shimmer-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--el-color-primary);
  box-shadow: 0 0 8px var(--el-color-primary);
  animation: pulseChecking 1.2s infinite ease-in-out;
}

.shimmer-marquee-text {
  font-size: 12.5px;
  font-weight: 600;
  letter-spacing: 0.02em;
  background: linear-gradient(
    90deg,
    rgba(var(--theme-rgb), 0.38) 0%,
    var(--theme-primary) 28%,
    var(--theme-secondary) 50%,
    var(--theme-primary) 72%,
    rgba(var(--theme-rgb), 0.38) 100%
  );
  background-size: 220% 100%;
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  color: transparent;
  animation: shimmerMarqueeLTR 2.2s linear infinite;
}

html.dark .shimmer-marquee-text {
  background: linear-gradient(
    90deg,
    rgba(var(--theme-rgb), 0.45) 0%,
    var(--theme-primary) 25%,
    #ffffff 50%,
    var(--theme-secondary) 75%,
    rgba(var(--theme-rgb), 0.45) 100%
  );
  background-size: 220% 100%;
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
}

@keyframes shimmerMarqueeLTR {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: -120% 50%;
  }
}

.stream-bubble-col {
  max-width: 92%;
}

.stream-card {
  padding: 16px 20px;
  border-radius: 16px;
  background: var(--mica-bg-light);
  backdrop-filter: blur(20px) saturate(180%);
  border: 1px solid rgba(226, 232, 240, 0.9);
  box-shadow: var(--mica-shadow-light);
}

html.dark .stream-card {
  background: var(--table-row-bg, #0c1322);
  border-color: var(--table-border-color, #1e2c46);
}

.stream-item.is-user .stream-card {
  background: linear-gradient(135deg, rgba(var(--theme-rgb), 0.92), rgba(var(--theme-rgb), 0.76));
  color: #ffffff;
  border: none;
  border-top-right-radius: 4px;
  padding: 11px 18px;
  box-shadow: 0 8px 20px -4px rgba(var(--theme-rgb), 0.3);
}

.report-meta-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px 12px;
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
  padding-bottom: 10px;
  margin-bottom: 10px;
  border-bottom: 1px dashed rgba(148, 163, 184, 0.25);
}

/* AI 消息底部小工具栏 */
.ai-msg-footer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 14px;
  padding: 8px 12px;
  border-radius: 10px;
  background: rgba(var(--theme-rgb), 0.06);
  border: 1px solid rgba(var(--theme-rgb), 0.16);
  flex-wrap: wrap;
  gap: 10px;
}

html.dark .ai-msg-footer-bar {
  background: rgba(255, 255, 255, 0.04);
  border-color: rgba(255, 255, 255, 0.08);
}

.ai-footer-left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 10px;
}

.ai-footer-divider {
  width: 1px;
  height: 12px;
  background: rgba(148, 163, 184, 0.35);
}

.ai-msg-action-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  background: rgba(var(--theme-rgb), 0.12);
  border: 1px solid rgba(var(--theme-rgb), 0.24);
  color: var(--el-color-primary);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  padding: 3px 10px;
  border-radius: 6px;
  transition: all 0.2s ease;
}

.ai-msg-action-btn:hover {
  background: var(--el-color-primary);
  color: #ffffff;
}

.ai-footer-time {
  font-size: 12px;
  color: var(--el-text-color-regular);
}

.ai-disclaimer-badge {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  font-weight: 500;
}

/* 历史对话存档抽屉样式 */
.history-drawer-body {
  padding: 10px 16px;
}

.history-empty {
  padding: 60px 20px;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  color: var(--el-text-color-regular);
}

.history-empty-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.history-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.history-item-card {
  padding: 12px 16px;
  border-radius: 12px;
  background: var(--table-row-alt-bg, #eef4fc);
  border: 1px solid var(--table-border-color, #d3e1f4);
  cursor: pointer;
  transition: all 0.2s ease;
}

html.dark .history-item-card {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
}

.history-item-card:hover {
  border-color: var(--el-color-primary);
  transform: translateY(-1px);
}

.hist-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 4px;
}

.hist-title {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.hist-time {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

.meta-left {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.user-query-text {
  font-size: 14px;
  line-height: 1.6;
}

/* 唯一末尾细长针闪烁光标（仅在最新输出位置出现一根 1.5px 细针） */
.markdown-body :deep(.needle-caret) {
  display: inline-block;
  width: 1.5px;
  height: 1.08em;
  margin-left: 3px;
  vertical-align: -0.15em;
  border-radius: 1px;
  background: var(--el-color-primary);
  box-shadow: 0 0 6px rgba(var(--theme-rgb), 0.65);
  animation: needleBlink 0.9s cubic-bezier(0.4, 0, 0.6, 1) infinite;
}

@keyframes needleBlink {
  0%, 100% {
    opacity: 1;
    transform: scaleY(1);
  }
  50% {
    opacity: 0.12;
    transform: scaleY(0.88);
  }
}

/* 类 Telegram 等待输入动画 */
.tg-typing-box {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 12px 18px;
  border-radius: 16px;
  border-top-left-radius: 4px;
  background: rgba(var(--theme-rgb), 0.09);
  border: 1px solid rgba(var(--theme-rgb), 0.2);
}

.tg-dots {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.tg-dots span {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--el-color-primary);
  animation: tgWave 1.3s infinite ease-in-out;
}

.tg-dots span:nth-child(1) { animation-delay: 0s; }
.tg-dots span:nth-child(2) { animation-delay: 0.18s; }
.tg-dots span:nth-child(3) { animation-delay: 0.36s; }

@keyframes tgWave {
  0%, 60%, 100% {
    transform: translateY(0) scale(0.85);
    opacity: 0.45;
  }
  30% {
    transform: translateY(-6px) scale(1.12);
    opacity: 1;
  }
}

.tg-text {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-color-primary);
}

/* ================= 子页面底部中央悬浮云母输入坞 ================= */
.floating-dock-wrapper {
  position: absolute;
  left: 50%;
  bottom: 14px;
  transform: translateX(-50%);
  width: min(820px, 94%);
  z-index: 50;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

/* 输入框正上方同款等宽不可关闭的 AI 封禁通知气泡 */
.mica-ban-notice-bar {
  width: 100%;
  box-sizing: border-box;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 18px;
  border-radius: 18px;
  background: rgba(255, 250, 250, 0.92);
  backdrop-filter: blur(26px) saturate(190%);
  -webkit-backdrop-filter: blur(26px) saturate(190%);
  border: 1.5px solid rgba(239, 68, 68, 0.38);
  box-shadow: 0 14px 36px -8px rgba(239, 68, 68, 0.18),
              0 4px 12px -2px rgba(15, 23, 42, 0.08);
}

html.dark .mica-ban-notice-bar {
  background: rgba(28, 16, 24, 0.92);
  border-color: rgba(248, 113, 113, 0.42);
  box-shadow: 0 16px 40px -8px rgba(0, 0, 0, 0.65),
              0 0 0 1px rgba(248, 113, 113, 0.16);
}

.ban-notice-main {
  display: flex;
  align-items: flex-start;
  gap: 13px;
  flex: 1;
  min-width: 0;
}

.ban-shield-icon {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, rgba(239, 68, 68, 0.18), rgba(245, 158, 11, 0.16));
  color: #ef4444;
  border: 1px solid rgba(239, 68, 68, 0.32);
  margin-top: 2px;
}

html.dark .ban-shield-icon {
  color: #f87171;
  background: linear-gradient(135deg, rgba(248, 113, 113, 0.22), rgba(251, 191, 36, 0.16));
  border-color: rgba(248, 113, 113, 0.38);
}

.ban-notice-text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.ban-headline-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.ban-headline {
  font-size: 14px;
  font-weight: 800;
  color: #dc2626;
  letter-spacing: 0.2px;
}

html.dark .ban-headline {
  color: #fca5a5;
}

.ban-level-pill {
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 9px;
  border-radius: 999px;
  background: rgba(239, 68, 68, 0.14);
  color: #dc2626;
  border: 1px solid rgba(239, 68, 68, 0.3);
}

html.dark .ban-level-pill {
  background: rgba(248, 113, 113, 0.18);
  color: #fecaca;
  border-color: rgba(248, 113, 113, 0.35);
}

.ban-count-pill {
  font-size: 11px;
  font-weight: 700;
  padding: 1.5px 8px;
  border-radius: 999px;
  background: rgba(245, 158, 11, 0.15);
  color: #d97706;
  border: 1px solid rgba(245, 158, 11, 0.3);
}

html.dark .ban-count-pill {
  color: #fcd34d;
}

.ban-statement {
  font-size: 12.5px;
  line-height: 1.45;
  color: var(--el-text-color-regular);
  font-weight: 500;
}

.legal-inline-link {
  border: none;
  background: transparent;
  padding: 0 2px;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--el-color-primary, #1677ff);
  cursor: pointer;
}

.legal-inline-link:hover {
  text-decoration: underline;
}

.feedback-dialog-body {
  font-size: 13.5px;
  line-height: 1.65;
  color: var(--el-text-color-regular);
}

.feedback-tip {
  margin: 0 0 12px 0;
}

.feedback-info-box {
  padding: 12px 14px;
  border-radius: 10px;
  background: rgba(var(--theme-rgb), 0.06);
  border: 1px solid rgba(var(--theme-rgb), 0.2);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.feedback-row {
  display: flex;
  align-items: center;
  gap: 6px;
}

.fb-label {
  color: var(--el-text-color-secondary);
  font-weight: 600;
}

.fb-val {
  color: var(--el-color-primary);
  font-weight: 700;
  user-select: text;
}

.ban-sub-reason {
  font-size: 12px;
  line-height: 1.45;
  color: #b91c1c;
  font-weight: 600;
}

html.dark .ban-sub-reason {
  color: #fca5a5;
}

.ban-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}

.ban-meta-row strong {
  color: #dc2626;
  font-weight: 700;
}

html.dark .ban-meta-row strong {
  color: #f87171;
}

.meta-divider {
  opacity: 0.4;
}

.ban-notice-right {
  flex-shrink: 0;
  display: flex;
  align-items: center;
}

.ban-banner-pop-enter-active,
.ban-banner-pop-leave-active {
  transition: all 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

.ban-banner-pop-enter-from,
.ban-banner-pop-leave-to {
  opacity: 0;
  transform: translateY(14px) scale(0.98);
}

.mica-composer-dock.is-banned {
  border-color: rgba(239, 68, 68, 0.28);
  opacity: 0.82;
}

.mica-composer-dock {
  padding: 10px 12px 10px 14px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.82);
  backdrop-filter: blur(26px) saturate(190%);
  -webkit-backdrop-filter: blur(26px) saturate(190%);
  border: 1.5px solid rgba(var(--theme-rgb), 0.24);
  box-shadow: 0 18px 42px -8px rgba(15, 23, 42, 0.14),
              0 4px 12px -2px rgba(var(--theme-rgb), 0.08);
  transition: all 0.25s cubic-bezier(0.22, 1, 0.36, 1);
}

html.dark .mica-composer-dock {
  background: var(--table-row-alt-bg, #101829);
  border-color: rgba(var(--theme-rgb), 0.3);
  box-shadow: 0 18px 42px -8px rgba(0, 0, 0, 0.6);
}

.mica-composer-dock.is-focused {
  border-color: var(--el-color-primary);
  box-shadow: 0 20px 48px -8px rgba(var(--theme-rgb), 0.24),
              0 0 0 3px rgba(var(--theme-rgb), 0.12);
}

/* 隐藏 el-textarea 默认外框，使其融于悬浮云母底座 */
.dock-textarea :deep(.el-textarea__inner) {
  border: none !important;
  box-shadow: none !important;
  background: transparent !important;
  padding: 4px 4px 8px 2px !important;
  font-size: 14px;
  line-height: 1.55;
  resize: none;
}

.dock-inner-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 6px;
  border-top: 1px solid rgba(148, 163, 184, 0.16);
}

.dock-bottom-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.dock-hint {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.dock-bottom-right {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.effort-switch-pill {
  height: 34px;
  padding: 0 11px;
  border-radius: 10px;
  border: 1px solid rgba(148, 163, 184, 0.28);
  background: rgba(148, 163, 184, 0.08);
  color: var(--el-text-color-regular);
  font-size: 12.5px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.18s ease;
}

.effort-switch-pill:hover:not(:disabled) {
  border-color: rgba(var(--theme-rgb), 0.45);
  color: var(--el-color-primary);
  background: rgba(var(--theme-rgb), 0.08);
}

.effort-switch-pill:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.effort-menu-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  min-width: 156px;
}

.effort-menu-row.is-selected {
  color: var(--el-color-primary);
}

.effort-menu-text {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.effort-menu-title {
  font-size: 13px;
  font-weight: 600;
}

.effort-menu-desc {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}

/* 右下角镶嵌发送按钮（加大纯图标高对比度） */
.embedded-send-btn {
  width: calc(44px * var(--app-font-scale, 1)) !important;
  height: calc(36px * var(--app-font-scale, 1)) !important;
  padding: 0 !important;
  border-radius: 11px !important;
  font-weight: 600;
  box-shadow: 0 4px 12px rgba(var(--theme-rgb), 0.3);
}

.embedded-send-btn :deep(.el-icon) {
  font-size: calc(18px * var(--app-font-scale, 1)) !important;
  width: calc(18px * var(--app-font-scale, 1)) !important;
  height: calc(18px * var(--app-font-scale, 1)) !important;
}

/* ================= 精修 Markdown 排版：字距、行距、标题层级比例、表格与代码块独立容器 ================= */
.markdown-body {
  font-size: 14.5px;
  line-height: 1.82;
  letter-spacing: 0.02em;
  color: var(--el-text-color-primary);
  word-break: break-word;
}

.markdown-body :deep(h1) {
  font-size: 1.42em;
  font-weight: 700;
  line-height: 1.38;
  letter-spacing: -0.01em;
  margin: 20px 0 12px 0;
  padding-bottom: 8px;
  border-bottom: 1px solid rgba(var(--theme-rgb), 0.2);
  color: var(--el-text-color-primary);
}

.markdown-body :deep(h2) {
  font-size: 1.24em;
  font-weight: 700;
  line-height: 1.42;
  margin: 18px 0 10px 0;
  padding-left: 10px;
  border-left: 3.5px solid var(--el-color-primary);
  color: var(--el-text-color-primary);
}

.markdown-body :deep(h3) {
  font-size: 1.1em;
  font-weight: 700;
  line-height: 1.48;
  margin: 14px 0 8px 0;
  color: var(--el-text-color-primary);
}

.markdown-body :deep(h4) {
  font-size: 1.02em;
  font-weight: 600;
  margin: 12px 0 6px 0;
}

.markdown-body :deep(h1:first-child),
.markdown-body :deep(h2:first-child),
.markdown-body :deep(h3:first-child) {
  margin-top: 4px;
}

.markdown-body :deep(p) {
  margin: 10px 0;
  line-height: 1.82;
  letter-spacing: 0.02em;
}

.markdown-body :deep(ul),
.markdown-body :deep(ol) {
  padding-left: 22px;
  margin: 10px 0;
}

.markdown-body :deep(li) {
  margin: 6px 0;
  line-height: 1.78;
}

.markdown-body :deep(li::marker) {
  color: var(--el-color-primary);
  font-weight: 600;
}

.markdown-body :deep(strong) {
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.markdown-body :deep(blockquote) {
  margin: 14px 0;
  padding: 10px 16px;
  border-left: 4px solid var(--el-color-primary);
  border-radius: 0 10px 10px 0;
  background: rgba(var(--theme-rgb), 0.06);
  color: var(--el-text-color-regular);
}

.markdown-body :deep(hr) {
  border: none;
  border-top: 1px dashed rgba(148, 163, 184, 0.35);
  margin: 18px 0;
}

/* 行内代码胶囊 */
.markdown-body :deep(:not(pre) > code) {
  font-family: var(--font-mono);
  font-size: 0.88em;
  background: rgba(var(--theme-rgb), 0.1);
  color: var(--el-color-primary);
  border: 1px solid rgba(var(--theme-rgb), 0.2);
  padding: 2px 6px;
  margin: 0 2px;
  border-radius: 6px;
}

/* 代码块与表格共用独立区域卡片容器 */
.markdown-body :deep(.md-block-card) {
  margin: 16px 0;
  border-radius: 13px;
  overflow: hidden;
  border: 1px solid var(--table-border-color, #d3e1f4);
  background: var(--table-row-alt-bg, #eef4fc);
  box-shadow: 0 4px 16px -4px rgba(15, 23, 42, 0.06);
}

html.dark .markdown-body :deep(.md-block-card) {
  background: var(--table-row-alt-bg, #101829);
  border-color: var(--table-border-color, #1e2c46);
  box-shadow: 0 6px 20px -4px rgba(0, 0, 0, 0.45);
}

.markdown-body :deep(.md-block-toolbar) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 14px;
  background: rgba(var(--theme-rgb), 0.08);
  border-bottom: 1px solid rgba(148, 163, 184, 0.26);
}

html.dark .markdown-body :deep(.md-block-toolbar) {
  background: rgba(var(--theme-rgb), 0.14);
  border-bottom-color: rgba(148, 163, 184, 0.2);
}

.markdown-body :deep(.md-block-tag) {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-family: var(--font-mono);
  font-size: 11.5px;
  font-weight: 700;
  color: var(--el-color-primary);
  letter-spacing: 0.04em;
}

.markdown-body :deep(.md-tag-dot) {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--el-color-primary);
}

/* 一键复制按钮与复制成功浮动气泡 */
.markdown-body :deep(.md-copy-btn) {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 10px;
  border-radius: 7px;
  border: 1px solid rgba(var(--theme-rgb), 0.28);
  background: rgba(255, 255, 255, 0.75);
  color: var(--el-color-primary);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
}

html.dark .markdown-body :deep(.md-copy-btn) {
  background: rgba(30, 41, 59, 0.85);
}

.markdown-body :deep(.md-copy-btn:hover) {
  background: var(--el-color-primary);
  color: #ffffff;
  border-color: var(--el-color-primary);
}

.markdown-body :deep(.md-copy-btn.is-copied) {
  background: #10b981;
  color: #ffffff;
  border-color: #10b981;
}

.markdown-body :deep(.md-copied-popover) {
  position: absolute;
  right: 0;
  bottom: calc(100% + 7px);
  white-space: nowrap;
  padding: 4px 10px;
  border-radius: 7px;
  font-size: 11px;
  font-weight: 600;
  background: #0f172a;
  color: #ffffff;
  box-shadow: 0 6px 16px rgba(0, 0, 0, 0.25);
  opacity: 0;
  transform: translateY(4px) scale(0.92);
  pointer-events: none;
  transition: all 0.22s cubic-bezier(0.22, 1, 0.36, 1);
}

.markdown-body :deep(.md-copy-btn.is-copied .md-copied-popover) {
  opacity: 1;
  transform: translateY(0) scale(1);
}

/* 代码块内部排版 */
.markdown-body :deep(.md-pre) {
  margin: 0;
  padding: 14px 16px;
  overflow-x: auto;
  font-family: var(--font-mono);
  font-size: 13px;
  line-height: 1.65;
  color: var(--el-text-color-primary);
}

/* 表格容器与高可视度网格边框 */
.markdown-body :deep(.md-table-scroll) {
  width: 100%;
  overflow-x: auto;
}

.markdown-body :deep(.md-styled-table) {
  width: 100%;
  border-collapse: collapse;
  font-size: 13.5px;
  line-height: 1.6;
}

.markdown-body :deep(.md-styled-table th),
.markdown-body :deep(.md-styled-table td) {
  padding: 10px 14px;
  text-align: left;
  border: 1px solid rgba(148, 163, 184, 0.38);
}

html.dark .markdown-body :deep(.md-styled-table th),
html.dark .markdown-body :deep(.md-styled-table td) {
  border-color: rgba(148, 163, 184, 0.28);
}

.markdown-body :deep(.md-styled-table th) {
  background: rgba(var(--theme-rgb), 0.1);
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.markdown-body :deep(.md-styled-table tbody tr:nth-child(even)) {
  background: rgba(148, 163, 184, 0.06);
}

.markdown-body :deep(.md-styled-table tbody tr:hover) {
  background: rgba(var(--theme-rgb), 0.08);
}

.stop-stream-square {
  width: 11px;
  height: 11px;
  border-radius: 2px;
  background: #ffffff;
  display: inline-block;
}

@media (max-width: 768px) {
  .stage-header {
    padding: 10px 12px;
    border-radius: 12px;
    margin-bottom: 10px;
  }

  .header-brand {
    flex: 1 1 200px;
    gap: 10px;
  }

  .ds-glow-badge {
    width: 36px;
    height: 36px;
    border-radius: 10px;
  }

  .stage-viewport {
    padding: 2px 2px 155px 2px;
  }

  .floating-dock-wrapper {
    width: calc(100% - 14px);
    bottom: 8px;
  }

  .mica-ban-notice-bar {
    flex-direction: column;
    align-items: stretch;
    padding: 12px 14px;
    gap: 10px;
  }
}

@media (max-width: 540px) {
  .starter-prompts {
    grid-template-columns: minmax(0, 1fr);
  }

  .dock-inner-toolbar {
    flex-wrap: wrap;
    gap: 8px;
  }

  .dock-hint {
    display: none;
  }
}
</style>
