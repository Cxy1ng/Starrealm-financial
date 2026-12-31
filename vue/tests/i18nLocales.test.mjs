import test from 'node:test'
import assert from 'node:assert/strict'
import zhCN from '../src/i18n/locales/zh-CN.js'
import enUS from '../src/i18n/locales/en-US.js'
import jaJP from '../src/i18n/locales/ja-JP.js'
import deDE from '../src/i18n/locales/de-DE.js'

const LOCALE_MAPS = {
  'zh-CN': zhCN,
  'en-US': enUS,
  'ja-JP': jaJP,
  'de-DE': deDE
}

function collectLeaves(obj, prefix = '', out = new Map()) {
  if (Array.isArray(obj)) {
    assert.ok(obj.length > 0, `数组词条不能为空: ${prefix}`)
    obj.forEach((item, idx) => {
      collectLeaves(item, `${prefix}[${idx}]`, out)
    })
    return out
  }
  if (obj && typeof obj === 'object') {
    for (const [key, val] of Object.entries(obj)) {
      const nextPrefix = prefix ? `${prefix}.${key}` : key
      collectLeaves(val, nextPrefix, out)
    }
    return out
  }
  assert.equal(typeof obj, 'string', `词条必须是字符串: ${prefix}`)
  out.set(prefix, obj)
  return out
}

function extractPlaceholders(str) {
  const matches = str.match(/\{[a-zA-Z0-9_]+\}/g) || []
  return [...new Set(matches)].sort()
}

test('zh-CN / en-US / ja-JP / de-DE 四语种字典结构键名、非空度与占位符 100% 对齐', () => {
  const baseLeaves = collectLeaves(zhCN)
  assert.ok(baseLeaves.size > 150, `基础词条数应大于 150，当前仅 ${baseLeaves.size}`)

  for (const [localeCode, dict] of Object.entries(LOCALE_MAPS)) {
    const leaves = collectLeaves(dict)
    assert.equal(
      leaves.size,
      baseLeaves.size,
      `${localeCode} 词条总数 (${leaves.size}) 与 zh-CN (${baseLeaves.size}) 不一致`
    )

    for (const [pathKey, baseValue] of baseLeaves.entries()) {
      assert.ok(leaves.has(pathKey), `${localeCode} 缺失词条键: ${pathKey}`)
      const targetValue = leaves.get(pathKey)
      // 允许英文极少数前缀/后缀刻意留空（如 activityCard.tooltipTotalSuffix / summaryNoteBefore / entriesUnit）
      const allowEmpty =
        pathKey.startsWith('activityCard.tooltipTotalSuffix') ||
        pathKey.startsWith('activityCard.summaryNoteBefore') ||
        pathKey.startsWith('activityCard.entriesUnit') ||
        pathKey === 'dashboard.billsUnit'
      if (!allowEmpty) {
        assert.ok(
          targetValue.trim().length > 0,
          `${localeCode} 词条为空白字符串: ${pathKey}`
        )
      }

      const expectedVars = extractPlaceholders(baseValue)
      const actualVars = extractPlaceholders(targetValue)
      assert.deepEqual(
        actualVars,
        expectedVars,
        `${localeCode} 占位符不匹配 (${pathKey}): expected ${JSON.stringify(expectedVars)}, got ${JSON.stringify(actualVars)}`
      )
    }
  }
})
