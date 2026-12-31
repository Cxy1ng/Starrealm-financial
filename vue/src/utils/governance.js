import { ElMessageBox } from 'element-plus'
import { i18n } from '../i18n/index.js'
export * from './governanceRules.js'

const tr = (key) => i18n.global.t(key)

/**
 * 弹出必填原因输入框（用于管理员删除、隐藏、封禁/解封等需要通知当事人的治理动作）
 * @param {Object} options 弹窗参数
 * @returns {Promise<string|null>} 返回去除首尾空格的理由，取消返回 null
 */
export async function promptGovernanceReason({
  title,
  message,
  placeholder,
  confirmText,
  type = 'warning',
  defaultValue = '',
} = {}) {
  const resolvedTitle = title ?? tr('gov.promptDefaultTitle')
  const resolvedMessage = message ?? tr('gov.promptDefaultMsg')
  const resolvedPlaceholder = placeholder ?? tr('gov.promptPlaceholder')
  const resolvedConfirmText = confirmText ?? tr('gov.promptConfirm')
  try {
    const { value } = await ElMessageBox.prompt(resolvedMessage, resolvedTitle, {
      confirmButtonText: resolvedConfirmText,
      cancelButtonText: tr('common.cancel'),
      type,
      inputValue: defaultValue,
      inputPlaceholder: resolvedPlaceholder,
      inputValidator: (val) => {
        if (!val || !String(val).trim()) {
          return tr('gov.promptEmptyError')
        }
        return true
      },
    })
    return value ? String(value).trim() : null
  } catch {
    return null
  }
}
