import { normalizeLocaleCode } from '../utils/localePrefs.js'

function pickLang(locale) {
  return normalizeLocaleCode(locale)
}

const CATEGORY_MAP = {
  '餐饮美食': { 'zh-CN': '餐饮美食', 'en-US': 'Dining & Food', 'ja-JP': '飲食・グルメ', 'de-DE': 'Essen & Gastronomie' },
  '交通出行': { 'zh-CN': '交通出行', 'en-US': 'Transport', 'ja-JP': '交通・移動', 'de-DE': 'Mobilität & Verkehr' },
  '日常购物': { 'zh-CN': '日常购物', 'en-US': 'Shopping', 'ja-JP': '日用品・買い物', 'de-DE': 'Einkauf & Alltag' },
  '休闲娱乐': { 'zh-CN': '休闲娱乐', 'en-US': 'Leisure', 'ja-JP': '娯楽・エンタメ', 'de-DE': 'Freizeit & Kultur' },
  '居家物业': { 'zh-CN': '居家物业', 'en-US': 'Housing & Bills', 'ja-JP': '住居・管理費', 'de-DE': 'Wohnen & Nebenkosten' },
  '文化休闲': { 'zh-CN': '文化休闲', 'en-US': 'Entertainment', 'ja-JP': '娯楽・レジャー', 'de-DE': 'Freizeit & Kultur' },
  '医疗健康': { 'zh-CN': '医疗健康', 'en-US': 'Healthcare', 'ja-JP': '医療・健康', 'de-DE': 'Gesundheit' },
  '金融服务': { 'zh-CN': '金融服务', 'en-US': 'Finance & Fees', 'ja-JP': '金融サービス', 'de-DE': 'Finanzdienstleistung' },
  '其他支出': { 'zh-CN': '其他支出', 'en-US': 'Other Expense', 'ja-JP': 'その他支出', 'de-DE': 'Sonstige Ausgaben' },
  '人情往来': { 'zh-CN': '人情往来', 'en-US': 'Gifts & Social', 'ja-JP': '交際・贈答', 'de-DE': 'Geschenke & Soziales' },
  '数码科技': { 'zh-CN': '数码科技', 'en-US': 'Digital & Tech', 'ja-JP': 'デジタル・家電', 'de-DE': 'Technik & Digital' },
  '生活缴费': { 'zh-CN': '生活缴费', 'en-US': 'Utilities', 'ja-JP': '公共料金', 'de-DE': 'Versorgung & Gebühren' },
  '生活服务': { 'zh-CN': '生活服务', 'en-US': 'Life Services', 'ja-JP': '生活サービス', 'de-DE': 'Alltagsservice' },
  '学习成长': { 'zh-CN': '学习成长', 'en-US': 'Education', 'ja-JP': '学習・自己投資', 'de-DE': 'Bildung & Entwicklung' },
  '商户消费': { 'zh-CN': '商户消费', 'en-US': 'Merchant Spend', 'ja-JP': '加盟店決済', 'de-DE': 'Händlerzahlung' },
  '转账': { 'zh-CN': '转账', 'en-US': 'Transfer', 'ja-JP': '送金・振替', 'de-DE': 'Überweisung' },
  '转账红包': { 'zh-CN': '转账红包', 'en-US': 'Transfers & Gifts', 'ja-JP': '送金・お祝い', 'de-DE': 'Überweisung & Geschenke' },
  '微信红包': { 'zh-CN': '微信红包', 'en-US': 'WeChat Red Packet', 'ja-JP': 'WeChatお年玉', 'de-DE': 'WeChat-Geschenk' },
  '群收款': { 'zh-CN': '群收款', 'en-US': 'Group Split', 'ja-JP': 'グループ割り勘', 'de-DE': 'Gruppenzahlung' },
  '扫二维码付款': { 'zh-CN': '扫二维码付款', 'en-US': 'QR Payment', 'ja-JP': 'QRコード決済', 'de-DE': 'QR-Zahlung' },
  '二手闲置': { 'zh-CN': '二手闲置', 'en-US': 'Secondhand', 'ja-JP': 'リユース・中古', 'de-DE': 'Secondhand' },
  '工资薪金': { 'zh-CN': '工资薪金', 'en-US': 'Salary & Wages', 'ja-JP': '給与所得', 'de-DE': 'Gehalt & Lohn' },
  '薪资报酬': { 'zh-CN': '薪资报酬', 'en-US': 'Salary & Pay', 'ja-JP': '給与・報酬', 'de-DE': 'Gehalt & Honorar' },
  '工资': { 'zh-CN': '工资', 'en-US': 'Salary', 'ja-JP': '給与', 'de-DE': 'Gehalt' },
  '兼职副业': { 'zh-CN': '兼职副业', 'en-US': 'Side Income', 'ja-JP': '副業収入', 'de-DE': 'Nebeneinkommen' },
  '副业外快': { 'zh-CN': '副业外快', 'en-US': 'Side Hustle', 'ja-JP': '副業・臨時収入', 'de-DE': 'Nebeneinkünfte' },
  '投资理财': { 'zh-CN': '投资理财', 'en-US': 'Investments', 'ja-JP': '投資・資産運用', 'de-DE': 'Kapitalanlagen' },
  '奖金分红': { 'zh-CN': '奖金分红', 'en-US': 'Bonus & Dividends', 'ja-JP': '賞与・配当', 'de-DE': 'Bonus & Dividende' },
  '补贴奖励': { 'zh-CN': '补贴奖励', 'en-US': 'Grants & Rewards', 'ja-JP': '手当・報奨金', 'de-DE': 'Zuschüsse & Prämien' },
  '退款返现': { 'zh-CN': '退款返现', 'en-US': 'Refunds & Cashback', 'ja-JP': '返金・還元', 'de-DE': 'Rückerstattung' },
  '退款返还': { 'zh-CN': '退款返还', 'en-US': 'Refunds', 'ja-JP': '返金・戻入', 'de-DE': 'Rückerstattungen' },
  '退款': { 'zh-CN': '退款', 'en-US': 'Refund', 'ja-JP': '返金', 'de-DE': 'Erstattung' },
  '红包礼金': { 'zh-CN': '红包礼金', 'en-US': 'Red Packets & Gifts', 'ja-JP': 'お祝い金・贈与', 'de-DE': 'Geldgeschenke' },
  '红包转账': { 'zh-CN': '红包转账', 'en-US': 'Gifts & Transfers', 'ja-JP': '贈答・振込', 'de-DE': 'Geschenke & Überweisung' },
  '其他收入': { 'zh-CN': '其他收入', 'en-US': 'Other Income', 'ja-JP': 'その他収入', 'de-DE': 'Sonstige Einnahmen' },
  '其他': { 'zh-CN': '其他', 'en-US': 'Other', 'ja-JP': 'その他', 'de-DE': 'Sonstiges' },
  '其他收支': { 'zh-CN': '其他收支', 'en-US': 'Other Transaction', 'ja-JP': 'その他取引', 'de-DE': 'Sonstiger Posten' },
  '支出': { 'zh-CN': '支出', 'en-US': 'Expense', 'ja-JP': '支出', 'de-DE': 'Ausgabe' },
  '收入': { 'zh-CN': '收入', 'en-US': 'Income', 'ja-JP': '収入', 'de-DE': 'Einnahme' },
  '未分类': { 'zh-CN': '未分类', 'en-US': 'Uncategorized', 'ja-JP': '未分類', 'de-DE': 'Unkategorisiert' },
  '待确认': { 'zh-CN': '待确认', 'en-US': 'Needs Review', 'ja-JP': '要確認', 'de-DE': 'Prüfung nötig' }
}

const BILL_TYPE_MAP = {
  '支出': { 'zh-CN': '支出', 'en-US': 'Expense', 'ja-JP': '支出', 'de-DE': 'Ausgabe' },
  '收入': { 'zh-CN': '收入', 'en-US': 'Income', 'ja-JP': '収入', 'de-DE': 'Einnahme' }
}

const BILL_STATUS_MAP = {
  '支付成功': { 'zh-CN': '支付成功', 'en-US': 'Paid', 'ja-JP': '決済完了', 'de-DE': 'Bezahlt' },
  '已入账': { 'zh-CN': '已入账', 'en-US': 'Credited', 'ja-JP': '入金済み', 'de-DE': 'Verbucht' },
  '已到账': { 'zh-CN': '已到账', 'en-US': 'Settled', 'ja-JP': '着金済み', 'de-DE': 'Eingegangen' },
  '交易成功': { 'zh-CN': '交易成功', 'en-US': 'Completed', 'ja-JP': '取引完了', 'de-DE': 'Abgeschlossen' },
  '已完成': { 'zh-CN': '已完成', 'en-US': 'Done', 'ja-JP': '完了', 'de-DE': 'Erledigt' },
  '已存入': { 'zh-CN': '已存入', 'en-US': 'Deposited', 'ja-JP': '預入済み', 'de-DE': 'Eingezahlt' },
  '存入成功': { 'zh-CN': '存入成功', 'en-US': 'Deposited', 'ja-JP': '預入完了', 'de-DE': 'Eingezahlt' },
  '已存入零钱': { 'zh-CN': '已存入零钱', 'en-US': 'Saved to Wallet', 'ja-JP': '残高へ預入済み', 'de-DE': 'Auf Guthaben gebucht' },
  '已转入': { 'zh-CN': '已转入', 'en-US': 'Transferred', 'ja-JP': '振込済み', 'de-DE': 'Überwiesen' },
  '已转账': { 'zh-CN': '已转账', 'en-US': 'Transferred', 'ja-JP': '送金済み', 'de-DE': 'Überwiesen' },
  '转账成功': { 'zh-CN': '转账成功', 'en-US': 'Transferred', 'ja-JP': '送金完了', 'de-DE': 'Überwiesen' },
  '收款成功': { 'zh-CN': '收款成功', 'en-US': 'Received', 'ja-JP': '受取完了', 'de-DE': 'Erhalten' },
  '全额退款': { 'zh-CN': '全额退款', 'en-US': 'Full Refund', 'ja-JP': '全額返金', 'de-DE': 'Voll erstattet' },
  '已全额退款': { 'zh-CN': '已全额退款', 'en-US': 'Full Refund', 'ja-JP': '全額返金済み', 'de-DE': 'Voll erstattet' },
  '已退款': { 'zh-CN': '已退款', 'en-US': 'Refunded', 'ja-JP': '返金済み', 'de-DE': 'Erstattet' },
  '退款中': { 'zh-CN': '退款中', 'en-US': 'Refunding', 'ja-JP': '返金処理中', 'de-DE': 'Wird erstattet' },
  '部分退款': { 'zh-CN': '部分退款', 'en-US': 'Partial Refund', 'ja-JP': '一部返金', 'de-DE': 'Teilerstattet' },
  '等待确认收货': { 'zh-CN': '等待确认收货', 'en-US': 'Awaiting Confirm', 'ja-JP': '受取確認待ち', 'de-DE': 'Bestätigung offen' },
  '等待确认': { 'zh-CN': '等待确认', 'en-US': 'Awaiting Confirm', 'ja-JP': '確認待ち', 'de-DE': 'Wartend' },
  '等待付款': { 'zh-CN': '等待付款', 'en-US': 'Awaiting Pay', 'ja-JP': '支払い待ち', 'de-DE': 'Ausstehend' },
  '待付款': { 'zh-CN': '待付款', 'en-US': 'Unpaid', 'ja-JP': '未払い', 'de-DE': 'Offen' },
  '待处理': { 'zh-CN': '待处理', 'en-US': 'Pending', 'ja-JP': '保留中', 'de-DE': 'Ausstehend' },
  '处理中': { 'zh-CN': '处理中', 'en-US': 'Processing', 'ja-JP': '処理中', 'de-DE': 'In Bearbeitung' },
  '已取消': { 'zh-CN': '已取消', 'en-US': 'Cancelled', 'ja-JP': 'キャンセル済み', 'de-DE': 'Storniert' },
  '交易关闭': { 'zh-CN': '交易关闭', 'en-US': 'Closed', 'ja-JP': '取引終了', 'de-DE': 'Geschlossen' },
  '已关闭': { 'zh-CN': '已关闭', 'en-US': 'Closed', 'ja-JP': '終了', 'de-DE': 'Beendet' },
  '支付失败': { 'zh-CN': '支付失败', 'en-US': 'Pay Failed', 'ja-JP': '決済失敗', 'de-DE': 'Fehlgeschlagen' },
  '失败': { 'zh-CN': '失败', 'en-US': 'Failed', 'ja-JP': '失敗', 'de-DE': 'Fehlgeschlagen' },
  '异常': { 'zh-CN': '异常', 'en-US': 'Exception', 'ja-JP': '異常', 'de-DE': 'Fehler' }
}

const PAYMENT_EXACT_MAP = {
  '微信支付': { 'zh-CN': '微信支付', 'en-US': 'WeChat Pay', 'ja-JP': 'WeChat Pay', 'de-DE': 'WeChat Pay' },
  '零钱通': { 'zh-CN': '零钱通', 'en-US': 'WeChat LQT', 'ja-JP': '零銭通', 'de-DE': 'WeChat LQT' },
  '零钱': { 'zh-CN': '零钱', 'en-US': 'WeChat Wallet', 'ja-JP': 'WeChat残高', 'de-DE': 'WeChat-Guthaben' },
  '支付宝': { 'zh-CN': '支付宝', 'en-US': 'Alipay', 'ja-JP': 'Alipay', 'de-DE': 'Alipay' },
  '余额宝': { 'zh-CN': '余额宝', 'en-US': 'Yu’ebao', 'ja-JP': '余額宝', 'de-DE': 'Yu’ebao' },
  '余额': { 'zh-CN': '余额', 'en-US': 'Balance', 'ja-JP': '残高', 'de-DE': 'Guthaben' },
  '花呗': { 'zh-CN': '花呗', 'en-US': 'Huabei', 'ja-JP': '花唄', 'de-DE': 'Huabei' },
  '银行卡流水': { 'zh-CN': '银行卡流水', 'en-US': 'Bank Card', 'ja-JP': '銀行カード', 'de-DE': 'Bankkarte' },
  '银行卡支付': { 'zh-CN': '银行卡支付', 'en-US': 'Bank Card Pay', 'ja-JP': '銀行カード決済', 'de-DE': 'Bankkartenzahlung' },
  '现金及其他': { 'zh-CN': '现金及其他', 'en-US': 'Cash & Others', 'ja-JP': '現金・その他', 'de-DE': 'Bar & Sonstige' },
  '现金支付': { 'zh-CN': '现金支付', 'en-US': 'Cash Pay', 'ja-JP': '現金払い', 'de-DE': 'Barzahlung' },
  '账户余额': { 'zh-CN': '账户余额', 'en-US': 'Account Balance', 'ja-JP': 'アカウント残高', 'de-DE': 'Kontoguthaben' },
  '银行卡': { 'zh-CN': '银行卡', 'en-US': 'Bank Card', 'ja-JP': '銀行カード', 'de-DE': 'Bankkarte' },
  '现金': { 'zh-CN': '现金', 'en-US': 'Cash', 'ja-JP': '現金', 'de-DE': 'Bargeld' },
  '其他': { 'zh-CN': '其他', 'en-US': 'Other', 'ja-JP': 'その他', 'de-DE': 'Sonstige' },
  '暂无': { 'zh-CN': '暂无', 'en-US': 'None', 'ja-JP': 'なし', 'de-DE': 'Keine' },
  '暂无流水': { 'zh-CN': '暂无流水', 'en-US': 'No Data', 'ja-JP': 'データなし', 'de-DE': 'Keine Daten' }
}

const PLAN_STATUS_MAP = {
  '进行中': { 'zh-CN': '进行中', 'en-US': 'Active', 'ja-JP': '進行中', 'de-DE': 'Aktiv' },
  '已完成': { 'zh-CN': '已完成', 'en-US': 'Completed', 'ja-JP': '達成済み', 'de-DE': 'Erreicht' },
  '未开始': { 'zh-CN': '未开始', 'en-US': 'Upcoming', 'ja-JP': '開始前', 'de-DE': 'Geplant' },
  '已结束': { 'zh-CN': '已结束', 'en-US': 'Ended', 'ja-JP': '終了', 'de-DE': 'Beendet' }
}

const AUDIT_MODULE_MAP = {
  BILL: { 'zh-CN': '账单流水', 'en-US': 'Bills', 'ja-JP': '収支明細', 'de-DE': 'Buchungen' },
  PLAN: { 'zh-CN': '存钱计划', 'en-US': 'Savings Plans', 'ja-JP': '貯蓄プラン', 'de-DE': 'Sparziele' },
  PLAN_DETAIL: { 'zh-CN': '存钱明细', 'en-US': 'Plan Entries', 'ja-JP': '積立記録', 'de-DE': 'Sparbuchungen' },
  BLOG: { 'zh-CN': '理财博客', 'en-US': 'Finance Blog', 'ja-JP': '資産ブログ', 'de-DE': 'Finanzblog' },
  NOTEBOOK: { 'zh-CN': '理财博客', 'en-US': 'Finance Blog', 'ja-JP': '資産ブログ', 'de-DE': 'Finanzblog' },
  USER: { 'zh-CN': '普通用户', 'en-US': 'Users', 'ja-JP': '一般ユーザー', 'de-DE': 'Benutzer' },
  ADMIN: { 'zh-CN': '管理员', 'en-US': 'Admins', 'ja-JP': '管理者', 'de-DE': 'Admins' },
  AUTH: { 'zh-CN': '登录会话', 'en-US': 'Sessions', 'ja-JP': 'ログイン端末', 'de-DE': 'Sitzungen' },
  SITE_CONFIG: { 'zh-CN': '站点配置', 'en-US': 'Site Config', 'ja-JP': 'サイト設定', 'de-DE': 'Konfiguration' },
  NOTICE: { 'zh-CN': '平台公告', 'en-US': 'Notices', 'ja-JP': 'お知らせ', 'de-DE': 'Meldungen' },
  CATEGORY: { 'zh-CN': '收支分类', 'en-US': 'Categories', 'ja-JP': 'カテゴリ', 'de-DE': 'Kategorien' },
  SYSTEM: { 'zh-CN': '系统', 'en-US': 'System', 'ja-JP': 'システム', 'de-DE': 'System' }
}

const AUDIT_MODULE_SHORT_MAP = {
  BILL: { 'zh-CN': '账单', 'en-US': 'Bills', 'ja-JP': '収支', 'de-DE': 'Buch.' },
  PLAN: { 'zh-CN': '计划', 'en-US': 'Plans', 'ja-JP': '貯蓄', 'de-DE': 'Ziele' },
  PLAN_DETAIL: { 'zh-CN': '明细', 'en-US': 'Entry', 'ja-JP': '積立', 'de-DE': 'Spar.' },
  BLOG: { 'zh-CN': '博客', 'en-US': 'Blog', 'ja-JP': '記事', 'de-DE': 'Blog' },
  USER: { 'zh-CN': '用户', 'en-US': 'User', 'ja-JP': '利用者', 'de-DE': 'Nutzer' },
  SITE_CONFIG: { 'zh-CN': '配置', 'en-US': 'Config', 'ja-JP': '設定', 'de-DE': 'Konfig' }
}

const AUDIT_ACTION_MAP = {
  CREATE: { 'zh-CN': '新建', 'en-US': 'Created', 'ja-JP': '新規作成', 'de-DE': 'Erstellt' },
  BATCH_CREATE: { 'zh-CN': '批量入账', 'en-US': 'Batch Deposit', 'ja-JP': '一括入金', 'de-DE': 'Sammeleinzahlung' },
  CREATE_ON_BEHALF: { 'zh-CN': '代建记录', 'en-US': 'Created on Behalf', 'ja-JP': '代理作成', 'de-DE': 'Stellv. erstellt' },
  IMPORT: { 'zh-CN': '批量导入', 'en-US': 'Imported', 'ja-JP': '一括インポート', 'de-DE': 'Importiert' },
  IMPORT_ON_BEHALF: { 'zh-CN': '代为导入', 'en-US': 'Imported on Behalf', 'ja-JP': '代理インポート', 'de-DE': 'Stellv. importiert' },
  UPDATE: { 'zh-CN': '编辑修改', 'en-US': 'Updated', 'ja-JP': '編集更新', 'de-DE': 'Aktualisiert' },
  DELETE: { 'zh-CN': '删除', 'en-US': 'Deleted', 'ja-JP': '削除', 'de-DE': 'Gelöscht' },
  BATCH_DELETE: { 'zh-CN': '批量删除', 'en-US': 'Batch Deleted', 'ja-JP': '一括削除', 'de-DE': 'Mehrfach gelöscht' },
  HIDE: { 'zh-CN': '移入小黑屋', 'en-US': 'Sent to Review', 'ja-JP': '非公開措置', 'de-DE': 'Ausgeblendet' },
  RESTORE: { 'zh-CN': '审核恢复', 'en-US': 'Restored', 'ja-JP': '承認復元', 'de-DE': 'Wiederhergestellt' },
  REPUBLISH: { 'zh-CN': '整改重发', 'en-US': 'Republished', 'ja-JP': '修正再公開', 'de-DE': 'Neu veröffentlicht' },
  ROLLBACK: { 'zh-CN': '撤回/回滚', 'en-US': 'Rolled Back', 'ja-JP': '取消・戻し', 'de-DE': 'Zurückgesetzt' },
  BAN: { 'zh-CN': '账号封禁', 'en-US': 'Account Banned', 'ja-JP': 'アカウント停止', 'de-DE': 'Konto gesperrt' },
  UNBAN: { 'zh-CN': '解除封禁', 'en-US': 'Account Unbanned', 'ja-JP': '停止解除', 'de-DE': 'Entsperrt' },
  AI_BAN: { 'zh-CN': 'AI权限限制', 'en-US': 'AI Restricted', 'ja-JP': 'AI利用制限', 'de-DE': 'KI gesperrt' },
  AI_DOWNGRADE: { 'zh-CN': 'AI档位降级', 'en-US': 'AI Tier Lowered', 'ja-JP': 'AI制限緩和', 'de-DE': 'KI herabgestuft' },
  DOWNGRADE: { 'zh-CN': '档位降级', 'en-US': 'Tier Lowered', 'ja-JP': '制限緩和', 'de-DE': 'Herabgestuft' },
  AI_UNBAN: { 'zh-CN': 'AI解封', 'en-US': 'AI Unbanned', 'ja-JP': 'AI制限解除', 'de-DE': 'KI entsperrt' },
  DEREGISTER_REQUEST: { 'zh-CN': '申请注销', 'en-US': 'Closure Requested', 'ja-JP': '退会申請', 'de-DE': 'Löschung beantragt' },
  DEREGISTER_CANCEL: { 'zh-CN': '取消注销', 'en-US': 'Closure Cancelled', 'ja-JP': '退会取消', 'de-DE': 'Löschung widerrufen' },
  DEREGISTER_PURGED: { 'zh-CN': '到期注销清理', 'en-US': 'Purged on Expiry', 'ja-JP': '期限切れ抹消', 'de-DE': 'Endgültig gelöscht' },
  REVOKE_SESSION: { 'zh-CN': '下线设备', 'en-US': 'Device Signed Out', 'ja-JP': '端末ログアウト', 'de-DE': 'Gerät abgemeldet' },
  REVOKE_OTHER_SESSIONS: { 'zh-CN': '下线其他设备', 'en-US': 'Signed Out Others', 'ja-JP': '他端末ログアウト', 'de-DE': 'Andere abgemeldet' },
  REPORT: { 'zh-CN': '内容举报', 'en-US': 'Reported', 'ja-JP': '通報', 'de-DE': 'Gemeldet' },
  COLLAB_JOIN: { 'zh-CN': '申请共攒', 'en-US': 'Join Requested', 'ja-JP': '共同参加申請', 'de-DE': 'Beitritt angefragt' },
  COLLAB_APPROVE: { 'zh-CN': '通过共攒申请', 'en-US': 'Member Approved', 'ja-JP': '参加承認', 'de-DE': 'Beitritt genehmigt' },
  COLLAB_REJECT: { 'zh-CN': '拒绝共攒申请', 'en-US': 'Member Rejected', 'ja-JP': '参加拒否', 'de-DE': 'Beitritt abgelehnt' },
  COLLAB_REMOVE: { 'zh-CN': '移出共攒成员', 'en-US': 'Member Removed', 'ja-JP': 'メンバー除外', 'de-DE': 'Mitglied entfernt' },
  COLLAB_LEAVE: { 'zh-CN': '退出共攒计划', 'en-US': 'Left Shared Plan', 'ja-JP': '共同貯蓄退出', 'de-DE': 'Sparziel verlassen' },
  LOGIN: { 'zh-CN': '登录', 'en-US': 'Signed In', 'ja-JP': 'ログイン', 'de-DE': 'Angemeldet' },
  LOGOUT: { 'zh-CN': '退出登录', 'en-US': 'Signed Out', 'ja-JP': 'ログアウト', 'de-DE': 'Abgemeldet' },
  EXPORT: { 'zh-CN': '导出数据', 'en-US': 'Exported', 'ja-JP': 'エクスポート', 'de-DE': 'Exportiert' }
}

const ROLLBACK_STATUS_MAP = {
  NONE: { 'zh-CN': '生效中', 'en-US': 'Active', 'ja-JP': '有効', 'de-DE': 'Aktiv' },
  ROLLED_BACK: { 'zh-CN': '已回滚', 'en-US': 'Rolled Back', 'ja-JP': '取消済み', 'de-DE': 'Zurückgesetzt' },
  EXPIRED_PURGED: { 'zh-CN': '已物理清理', 'en-US': 'Purged', 'ja-JP': '完全消去済み', 'de-DE': 'Bereinigt' }
}

const WEEKDAY_MAP = {
  '周一': { 'zh-CN': '周一', 'en-US': 'Mon', 'ja-JP': '月', 'de-DE': 'Mo' },
  '周二': { 'zh-CN': '周二', 'en-US': 'Tue', 'ja-JP': '火', 'de-DE': 'Di' },
  '周三': { 'zh-CN': '周三', 'en-US': 'Wed', 'ja-JP': '水', 'de-DE': 'Mi' },
  '周四': { 'zh-CN': '周四', 'en-US': 'Thu', 'ja-JP': '木', 'de-DE': 'Do' },
  '周五': { 'zh-CN': '周五', 'en-US': 'Fri', 'ja-JP': '金', 'de-DE': 'Fr' },
  '周六': { 'zh-CN': '周六', 'en-US': 'Sat', 'ja-JP': '土', 'de-DE': 'Sa' },
  '周日': { 'zh-CN': '周日', 'en-US': 'Sun', 'ja-JP': '日', 'de-DE': 'So' }
}

const GOVERNANCE_ITEM_MAP = {
  '正常流转记录': { 'zh-CN': '正常流转记录', 'en-US': 'Normal Records', 'ja-JP': '通常ログ', 'de-DE': 'Reguläre Vorgänge' },
  '用户 5 分钟自撤回': { 'zh-CN': '用户 5 分钟自撤回', 'en-US': 'User 5m Undo', 'ja-JP': '5分以内自己取消', 'de-DE': '5-Min.-Widerruf' },
  '小黑屋整改重发': { 'zh-CN': '小黑屋整改重发', 'en-US': 'Review Republish', 'ja-JP': '修正後の再公開', 'de-DE': 'Neu veröffentlicht' },
  '超管 30 天回滚': { 'zh-CN': '超管 30 天回滚', 'en-US': 'Admin 30d Rollback', 'ja-JP': '30日管理者戻し', 'de-DE': 'Admin-Rücksetzung' },
  '当前小黑屋待改': { 'zh-CN': '当前小黑屋待改', 'en-US': 'Pending Review', 'ja-JP': '修正待ち件数', 'de-DE': 'Ausstehende Prüfung' },
  '冷静期到期销毁': { 'zh-CN': '冷静期到期销毁', 'en-US': 'Expired & Purged', 'ja-JP': '期限後完全消去', 'de-DE': 'Abgelaufen & gelöscht' }
}

const ZODIAC_MAP = {
  '白羊座': { 'zh-CN': '白羊座', 'en-US': 'Aries', 'ja-JP': '牡羊座', 'de-DE': 'Widder' },
  '金牛座': { 'zh-CN': '金牛座', 'en-US': 'Taurus', 'ja-JP': '牡牛座', 'de-DE': 'Stier' },
  '双子座': { 'zh-CN': '双子座', 'en-US': 'Gemini', 'ja-JP': '双子座', 'de-DE': 'Zwillinge' },
  '巨蟹座': { 'zh-CN': '巨蟹座', 'en-US': 'Cancer', 'ja-JP': '蟹座', 'de-DE': 'Krebs' },
  '狮子座': { 'zh-CN': '狮子座', 'en-US': 'Leo', 'ja-JP': '獅子座', 'de-DE': 'Löwe' },
  '处女座': { 'zh-CN': '处女座', 'en-US': 'Virgo', 'ja-JP': '乙女座', 'de-DE': 'Jungfrau' },
  '天秤座': { 'zh-CN': '天秤座', 'en-US': 'Libra', 'ja-JP': '天秤座', 'de-DE': 'Waage' },
  '天蝎座': { 'zh-CN': '天蝎座', 'en-US': 'Scorpio', 'ja-JP': '蠍座', 'de-DE': 'Skorpion' },
  '射手座': { 'zh-CN': '射手座', 'en-US': 'Sagittarius', 'ja-JP': '射手座', 'de-DE': 'Schütze' },
  '摩羯座': { 'zh-CN': '摩羯座', 'en-US': 'Capricorn', 'ja-JP': '山羊座', 'de-DE': 'Steinbock' },
  '水瓶座': { 'zh-CN': '水瓶座', 'en-US': 'Aquarius', 'ja-JP': '水瓶座', 'de-DE': 'Wassermann' },
  '双鱼座': { 'zh-CN': '双鱼座', 'en-US': 'Pisces', 'ja-JP': '魚座', 'de-DE': 'Fische' }
}

const GENDER_MAP = {
  '男': { 'zh-CN': '男', 'en-US': 'Male', 'ja-JP': '男性', 'de-DE': 'Männlich' },
  '女': { 'zh-CN': '女', 'en-US': 'Female', 'ja-JP': '女性', 'de-DE': 'Weiblich' },
  '保密': { 'zh-CN': '保密', 'en-US': 'Prefer not to say', 'ja-JP': '非公開', 'de-DE': 'Keine Angabe' }
}

const RANGE_LABEL_MAP = {
  '30d': { 'zh-CN': '近 30 天', 'en-US': 'Last 30 Days', 'ja-JP': '過去30日間', 'de-DE': 'Letzte 30 Tage' },
  '90d': { 'zh-CN': '近 90 天', 'en-US': 'Last 90 Days', 'ja-JP': '過去90日間', 'de-DE': 'Letzte 90 Tage' },
  '365d': { 'zh-CN': '近 1 年', 'en-US': 'Last 1 Year', 'ja-JP': '過去1年間', 'de-DE': 'Letztes Jahr' },
  'all': { 'zh-CN': '全部历史', 'en-US': 'All Time', 'ja-JP': '全期間', 'de-DE': 'Gesamtzeitraum' },
  '近 30 天': { 'zh-CN': '近 30 天', 'en-US': 'Last 30 Days', 'ja-JP': '過去30日間', 'de-DE': 'Letzte 30 Tage' },
  '近 90 天': { 'zh-CN': '近 90 天', 'en-US': 'Last 90 Days', 'ja-JP': '過去90日間', 'de-DE': 'Letzte 90 Tage' },
  '近 1 年': { 'zh-CN': '近 1 年', 'en-US': 'Last 1 Year', 'ja-JP': '過去1年間', 'de-DE': 'Letztes Jahr' },
  '全部历史': { 'zh-CN': '全部历史', 'en-US': 'All Time', 'ja-JP': '全期間', 'de-DE': 'Gesamtzeitraum' }
}

export function translateCategoryName(name, locale) {
  const key = String(name || '').trim()
  if (!key) return translateCategoryName('未分类', locale)
  const lang = pickLang(locale)
  return CATEGORY_MAP[key]?.[lang] || key
}

export function translateBillType(type, locale) {
  const key = String(type || '').trim()
  const lang = pickLang(locale)
  return BILL_TYPE_MAP[key]?.[lang] || key
}

export function translateBillStatus(status, locale) {
  const key = String(status || '').trim()
  if (!key) return ''
  const lang = pickLang(locale)
  return BILL_STATUS_MAP[key]?.[lang] || key
}

export function translatePaymentChannel(name, locale) {
  const key = String(name || '').trim()
  if (!key) return '-'
  const lang = pickLang(locale)
  if (lang === 'zh-CN') return key
  if (PAYMENT_EXACT_MAP[key]?.[lang]) return PAYMENT_EXACT_MAP[key][lang]
  // 常见拼串或卡号后缀兜底（例如 支付宝&优惠 / 农业银行储蓄卡(1078) / 零钱）
  return key
    .replace(/支付宝/g, PAYMENT_EXACT_MAP['支付宝'][lang])
    .replace(/微信支付/g, PAYMENT_EXACT_MAP['微信支付'][lang])
    .replace(/零钱通/g, PAYMENT_EXACT_MAP['零钱通'][lang])
    .replace(/零钱/g, PAYMENT_EXACT_MAP['零钱'][lang])
    .replace(/余额宝/g, PAYMENT_EXACT_MAP['余额宝'][lang])
    .replace(/账户余额/g, PAYMENT_EXACT_MAP['账户余额'][lang])
    .replace(/花呗/g, PAYMENT_EXACT_MAP['花呗'][lang])
    .replace(/银行卡流水/g, PAYMENT_EXACT_MAP['银行卡流水'][lang])
    .replace(/现金及其他/g, PAYMENT_EXACT_MAP['现金及其他'][lang])
    .replace(/储蓄卡/g, { 'en-US': 'Debit Card', 'ja-JP': 'デビットカード', 'de-DE': 'Girokarte' }[lang])
    .replace(/信用卡/g, { 'en-US': 'Credit Card', 'ja-JP': 'クレジットカード', 'de-DE': 'Kreditkarte' }[lang])
}

export function translatePaymentGroup(groupKey, locale) {
  const lang = pickLang(locale)
  const map = {
    wechat: { 'zh-CN': '微信', 'en-US': 'WeChat', 'ja-JP': 'WeChat', 'de-DE': 'WeChat' },
    alipay: { 'zh-CN': '支付宝', 'en-US': 'Alipay', 'ja-JP': 'Alipay', 'de-DE': 'Alipay' },
    bank: { 'zh-CN': '银行卡', 'en-US': 'Bank Cards', 'ja-JP': '銀行カード', 'de-DE': 'Bankkarten' },
    other: { 'zh-CN': '其他渠道', 'en-US': 'Other Channels', 'ja-JP': 'その他', 'de-DE': 'Weitere' }
  }
  return map[groupKey]?.[lang] || map.other[lang]
}

export function translateBanDuration(duration, locale) {
  const key = String(duration || '').trim()
  const lang = pickLang(locale)
  const map = {
    '24小时': { 'zh-CN': '24小时', 'en-US': '24 hours', 'ja-JP': '24時間', 'de-DE': '24 Stunden' },
    '3天': { 'zh-CN': '3天', 'en-US': '3 days', 'ja-JP': '3日間', 'de-DE': '3 Tage' },
    '1个月': { 'zh-CN': '1个月', 'en-US': '1 month', 'ja-JP': '1ヶ月', 'de-DE': '1 Monat' },
    '永久': { 'zh-CN': '永久', 'en-US': 'Permanent', 'ja-JP': '永久', 'de-DE': 'Dauerhaft' },
    '受限': { 'zh-CN': '受限', 'en-US': 'Restricted', 'ja-JP': '制限中', 'de-DE': 'Eingeschränkt' }
  }
  return map[key]?.[lang] || key
}

export function translatePlanStatus(status, locale) {
  const key = String(status || '').trim()
  const lang = pickLang(locale)
  return PLAN_STATUS_MAP[key]?.[lang] || key
}

export function translateAuditModule(moduleCode, locale) {
  const key = String(moduleCode || '').trim()
  if (!key) return '-'
  const lang = pickLang(locale)
  return AUDIT_MODULE_MAP[key]?.[lang] || key
}

export function translateAuditModuleShort(moduleCode, locale) {
  const key = String(moduleCode || '').trim()
  if (!key) return '-'
  const lang = pickLang(locale)
  return AUDIT_MODULE_SHORT_MAP[key]?.[lang] || translateAuditModule(key, lang)
}

export function translateAuditAction(actionCode, locale) {
  const key = String(actionCode || '').trim()
  if (!key) return '-'
  const lang = pickLang(locale)
  return AUDIT_ACTION_MAP[key]?.[lang] || key
}

export function translateRollbackStatus(statusCode, locale) {
  const key = String(statusCode || '').trim()
  if (!key) return '-'
  const lang = pickLang(locale)
  return ROLLBACK_STATUS_MAP[key]?.[lang] || key
}

export function translateWeekday(weekdayLabel, locale) {
  const key = String(weekdayLabel || '').trim()
  const lang = pickLang(locale)
  return WEEKDAY_MAP[key]?.[lang] || key
}

export function translateGovernanceItem(label, locale) {
  const key = String(label || '').trim()
  const lang = pickLang(locale)
  return GOVERNANCE_ITEM_MAP[key]?.[lang] || key
}

export function translateZodiac(zodiac, locale) {
  const key = String(zodiac || '').trim()
  if (!key) return ''
  const lang = pickLang(locale)
  return ZODIAC_MAP[key]?.[lang] || key
}

export function translateGender(gender, locale) {
  const key = String(gender || '').trim()
  if (!key) return ''
  const lang = pickLang(locale)
  return GENDER_MAP[key]?.[lang] || key
}

export function translateRangeLabel(rangeMetaOrKey, locale) {
  const lang = pickLang(locale)
  if (!rangeMetaOrKey) return RANGE_LABEL_MAP['90d'][lang]
  if (typeof rangeMetaOrKey === 'object') {
    const k = String(rangeMetaOrKey.rangeKey || '').trim()
    if (RANGE_LABEL_MAP[k]?.[lang]) return RANGE_LABEL_MAP[k][lang]
    const lbl = String(rangeMetaOrKey.label || '').trim()
    if (RANGE_LABEL_MAP[lbl]?.[lang]) return RANGE_LABEL_MAP[lbl][lang]
    return lbl || RANGE_LABEL_MAP['90d'][lang]
  }
  const s = String(rangeMetaOrKey).trim()
  return RANGE_LABEL_MAP[s]?.[lang] || s
}

export function translateRoleBadge(permOrRole, locale) {
  const lang = pickLang(locale)
  const isSuper = permOrRole === 15 || permOrRole === 'SUPER_ADMIN'
  const isAdmin = permOrRole === 10 || permOrRole === 'ADMIN' || (typeof permOrRole === 'number' && permOrRole >= 10)
  if (isSuper) {
    return { 'zh-CN': '超级管理员', 'en-US': 'Super Admin', 'ja-JP': '最高管理者', 'de-DE': 'Super-Admin' }[lang]
  }
  if (isAdmin) {
    return { 'zh-CN': '普通管理员', 'en-US': 'Administrator', 'ja-JP': '管理者', 'de-DE': 'Admin' }[lang]
  }
  return { 'zh-CN': '普通账户', 'en-US': 'Standard Account', 'ja-JP': '一般アカウント', 'de-DE': 'Standardkonto' }[lang]
}
