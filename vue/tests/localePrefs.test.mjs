import test from 'node:test'
import assert from 'node:assert/strict'
import {
  CURRENCY_META,
  formatCurrencyAmount,
  formatLocalizedDate,
  getCurrencySymbol,
  getLocalePrefs,
  normalizeLocalePrefs,
  setLocalePrefs
} from '../src/utils/localePrefs.js'

test('normalizeLocalePrefs 对语言、日期格式与主货币白名单归一化', () => {
  assert.deepEqual(normalizeLocalePrefs({ locale: 'en', dateFormat: 'US', currency: 'usd' }), {
    locale: 'en-US',
    dateFormat: 'us',
    currency: 'USD'
  })

  assert.deepEqual(normalizeLocalePrefs({ locale: 'ja-JP', dateFormat: 'de', currency: 'JPY' }), {
    locale: 'ja-JP',
    dateFormat: 'de',
    currency: 'JPY'
  })

  assert.deepEqual(normalizeLocalePrefs({ locale: 'fr', dateFormat: 'invalid', currency: 'BTC' }), {
    locale: 'zh-CN',
    dateFormat: 'auto',
    currency: 'CNY'
  })
})

test('formatCurrencyAmount 正确按货币单位与区域格式展示并保留日元非整小数', () => {
  assert.equal(CURRENCY_META.EUR.symbol, '€')
  assert.equal(getCurrencySymbol('USD'), '$')

  assert.equal(formatCurrencyAmount(1234.5, { currency: 'CNY', locale: 'zh-CN' }), '¥1,234.50')
  assert.equal(formatCurrencyAmount(-89.4, { currency: 'USD', locale: 'en-US' }), '-$89.40')
  assert.equal(formatCurrencyAmount(1500, { currency: 'JPY', locale: 'ja-JP' }), '¥1,500')
  assert.equal(formatCurrencyAmount(1500.25, { currency: 'JPY', locale: 'ja-JP' }), '¥1,500.25')
  assert.equal(formatCurrencyAmount(1234.56, { currency: 'EUR', locale: 'de-DE' }), '€1.234,56')
  assert.equal(formatCurrencyAmount(50, { currency: 'USD', locale: 'en-US', withSymbol: false }), '50.00')
})

test('formatLocalizedDate 与 setLocalePrefs 正确应用日期展示格式并保持状态同步', () => {
  const sample = '2026-12-30 14:35:08'
  assert.equal(formatLocalizedDate(sample, { locale: 'zh-CN', dateFormat: 'auto' }), '2026-12-30')
  assert.equal(formatLocalizedDate(sample, { locale: 'en-US', dateFormat: 'auto' }), '12/30/2026')
  assert.equal(formatLocalizedDate(sample, { locale: 'ja-JP', dateFormat: 'auto' }), '2026/12/30')
  assert.equal(formatLocalizedDate(sample, { locale: 'de-DE', dateFormat: 'auto' }), '30.12.2026')
  assert.equal(formatLocalizedDate(sample, { locale: 'en-US', dateFormat: 'iso', withTime: true }), '2026-12-30 14:35:08')
  assert.equal(formatLocalizedDate('', { locale: 'zh-CN' }), '-')

  setLocalePrefs({ locale: 'de-DE', dateFormat: 'de', currency: 'EUR' })
  assert.deepEqual(getLocalePrefs(), { locale: 'de-DE', dateFormat: 'de', currency: 'EUR' })
  setLocalePrefs({ locale: 'zh-CN', dateFormat: 'auto', currency: 'CNY' })
})
