import test from 'node:test'
import assert from 'node:assert/strict'
import {
  DEFAULT_SITE_MODEL_MAPPINGS,
  formatAiModelDisplay,
  formatMessageDateTime,
  formatRateSyncTime,
  formatShortTime,
  normalizeReasoningEffort,
  getReasoningEffortOption,
  resolveModelDisplayFromPayload,
  setSiteModelMappings
} from '../src/utils/aiModel.js'

test('formatAiModelDisplay：准确解析 DeepSeek 1214 / 1017 / DSV4Pro 及连字符标签', () => {
  const chat = formatAiModelDisplay('deepseek-chat')
  assert.equal(chat.displayName, 'DeepSeek V4.1 Flash')
  assert.equal(chat.badge, '1214')
  assert.equal(chat.dashedLabel, 'DeepSeek-V4.1-Flash-1214')
  assert.equal(chat.brandKey, 'deepseek')
  assert.equal(chat.fullLabel, 'DeepSeek V4.1 Flash [1214]')

  const v1214 = formatAiModelDisplay('deepseek-v4.1-flash-1214')
  assert.equal(v1214.displayName, 'DeepSeek V4.1 Flash')
  assert.equal(v1214.badge, '1214')
  assert.equal(v1214.dashedLabel, 'DeepSeek-V4.1-Flash-1214')

  const v1017 = formatAiModelDisplay('deepseek-v4.1-flash-1017')
  assert.equal(v1017.displayName, 'DeepSeek V4.1 Flash')
  assert.equal(v1017.badge, '1017')
  assert.equal(v1017.dashedLabel, 'DeepSeek-V4.1-Flash-1017')

  assert.equal(formatAiModelDisplay('deepseek-reasoner').displayName, 'DeepSeek V4.1 R1')

  const dsPro = formatAiModelDisplay('DSV4Pro')
  assert.equal(dsPro.displayName, 'DeepSeek V4')
  assert.equal(dsPro.badge, 'Pro')
  assert.equal(dsPro.dashedLabel, 'DeepSeek-V4-Pro')
  assert.equal(dsPro.brandKey, 'deepseek')
  assert.equal(dsPro.brandName, 'DeepSeek')

  assert.equal(formatAiModelDisplay('gemini-4-neon').brandName, 'Gemini')
  assert.equal(formatAiModelDisplay('gpt-6.3-astra').brandName, 'GPT')
  assert.equal(formatAiModelDisplay('claude-5.5-sonnet').brandName, 'Claude')

  const dsV41Pro = formatAiModelDisplay('deepseek-v4.1-pro')
  assert.equal(dsV41Pro.displayName, 'DeepSeek V4.1')
  assert.equal(dsV41Pro.badge, 'Pro')
  assert.equal(dsV41Pro.dashedLabel, 'DeepSeek-V4.1-Pro')
})

test('formatAiModelDisplay：准确解析 Gemini / GPT / Claude / GLM / Qwen 及品牌键', () => {
  assert.equal(formatAiModelDisplay('gemini-4-hydrogen').fullLabel, 'Gemini 4 [Hydrogen]')
  assert.equal(formatAiModelDisplay('google/gemini-4-carbon').brandKey, 'gemini')
  assert.equal(formatAiModelDisplay('gemini-4-neon').dashedLabel, 'Gemini-4-Neon')

  assert.equal(formatAiModelDisplay('gpt-6.3-astra').fullLabel, 'GPT 6.3 [Astra]')
  assert.equal(formatAiModelDisplay('openai/gpt-6.3-terra').brandKey, 'gpt')
  assert.equal(formatAiModelDisplay('grok-4').brandKey, 'grok')
  assert.equal(formatAiModelDisplay('kimi-k2').brandKey, 'kimi')
  assert.equal(formatAiModelDisplay('doubao-1.5-pro').brandKey, 'doubao')
  assert.equal(formatAiModelDisplay('hunyuan-turbo').brandKey, 'hunyuan')
  assert.equal(formatAiModelDisplay('minimax-01').brandKey, 'minimax')
  assert.equal(formatAiModelDisplay('llama-4-scout').brandKey, 'meta')
  assert.equal(formatAiModelDisplay('mistral-large').brandKey, 'mistral')
  assert.equal(formatAiModelDisplay('sonar-pro').brandKey, 'perplexity')
  assert.equal(formatAiModelDisplay('ernie-4.5').brandKey, 'wenxin')
  assert.equal(formatAiModelDisplay('step-2-16k').brandKey, 'stepfun')

  assert.equal(formatAiModelDisplay('claude-5.5-sonnet').fullLabel, 'Claude 5.5 [Sonnet]')
  assert.equal(formatAiModelDisplay('claude-opus-5-5-20260901').brandKey, 'claude')

  assert.equal(formatAiModelDisplay('glm-5.3').fullLabel, 'GLM [5.3]')
  assert.equal(formatAiModelDisplay('glm-5.3').brandKey, 'glm')
  assert.equal(formatAiModelDisplay('qwen-4').fullLabel, 'Qwen [4]')
  assert.equal(formatAiModelDisplay('qwen4-max').fullLabel, 'Qwen 4 [Max]')
  assert.equal(formatAiModelDisplay('qwen4-max').brandKey, 'qwen')
})

test('全站自定义映射表注入、思考强度与日期/汇率时间格式化', () => {
  setSiteModelMappings([
    {
      pattern: 'deepseek-chat',
      matchType: 'exact',
      displayName: 'DeepSeek V4.2 Flash',
      badge: '0301',
      dashedLabel: 'DeepSeek-V4.2-Flash-0301',
      brandKey: 'deepseek'
    }
  ])
  const overridden = formatAiModelDisplay('deepseek-chat')
  assert.equal(overridden.fullLabel, 'DeepSeek V4.2 Flash [0301]')
  assert.equal(overridden.dashedLabel, 'DeepSeek-V4.2-Flash-0301')
  setSiteModelMappings(DEFAULT_SITE_MODEL_MAPPINGS)

  assert.equal(normalizeReasoningEffort(undefined), 'medium')
  assert.equal(normalizeReasoningEffort('none'), 'off')
  assert.equal(normalizeReasoningEffort('HIGH'), 'high')
  assert.equal(normalizeReasoningEffort('invalid'), 'medium')

  assert.equal(getReasoningEffortOption('off').shortLabel, '关')
  assert.equal(getReasoningEffortOption('medium').label, '中')

  const fromStatus = resolveModelDisplayFromPayload({
    modelId: 'gemini-4-neon',
    model: 'Gemini 4',
    build: 'Neon'
  })
  assert.equal(fromStatus.fullLabel, 'Gemini 4 [Neon]')
  assert.equal(fromStatus.dashedLabel, 'Gemini-4-Neon')
  assert.equal(fromStatus.brandKey, 'gemini')

  assert.match(formatMessageDateTime(new Date(2026, 11, 17, 1, 35, 42)), /^2026-12-17 01:35:42$/)
  assert.equal(formatMessageDateTime('23:48'), '23:48')
  assert.equal(formatShortTime(new Date(2026, 11, 17, 2, 33, 45)), '02:33')
  assert.match(formatRateSyncTime('1797442161'), /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/)
})
