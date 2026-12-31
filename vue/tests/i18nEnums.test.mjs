import test from 'node:test'
import assert from 'node:assert/strict'
import {
  translateAuditAction,
  translateAuditModule,
  translateBillStatus,
  translateCategoryName,
  translateGender,
  translatePaymentChannel,
  translatePlanStatus,
  translateRangeLabel,
  translateRoleBadge,
  translateWeekday,
  translateZodiac
} from '../src/i18n/enums.js'

test('固定业务枚举支持 zh-CN / en-US / ja-JP / de-DE 四语精准映射与自定义值兜底', () => {
  assert.equal(translateCategoryName('餐饮美食', 'en-US'), 'Dining & Food')
  assert.equal(translateCategoryName('餐饮美食', 'ja-JP'), '飲食・グルメ')
  assert.equal(translateCategoryName('餐饮美食', 'de-DE'), 'Essen & Gastronomie')
  assert.equal(translateCategoryName('自定义旅行', 'en-US'), '自定义旅行')

  assert.equal(translateBillStatus('支付成功', 'en-US'), 'Paid')
  assert.equal(translateBillStatus('支付成功', 'ja-JP'), '決済完了')
  assert.equal(translateBillStatus('支付成功', 'de-DE'), 'Bezahlt')

  assert.equal(translatePaymentChannel('支付宝', 'en-US'), 'Alipay')
  assert.equal(translatePaymentChannel('微信支付', 'de-DE'), 'WeChat Pay')
  assert.equal(translatePaymentChannel('现金及其他', 'ja-JP'), '現金・その他')

  assert.equal(translatePlanStatus('进行中', 'en-US'), 'Active')
  assert.equal(translateAuditModule('AUTH', 'ja-JP'), 'ログイン端末')
  assert.equal(translateAuditAction('BATCH_CREATE', 'en-US'), 'Batch Deposit')
  assert.equal(translateAuditAction('REVOKE_OTHER_SESSIONS', 'de-DE'), 'Andere abgemeldet')

  assert.equal(translateWeekday('周一', 'de-DE'), 'Mo')
  assert.equal(translateZodiac('摩羯座', 'en-US'), 'Capricorn')
  assert.equal(translateGender('男', 'ja-JP'), '男性')
  assert.equal(translateRangeLabel({ rangeKey: 'all', label: '全部历史' }, 'en-US'), 'All Time')
  assert.equal(translateRoleBadge(1, 'de-DE'), 'Standardkonto')
  assert.equal(translateRoleBadge(15, 'ja-JP'), '最高管理者')
})
