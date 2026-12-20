import { ElMessageBox } from 'element-plus'
export * from './governanceRules.js'

/**
 * 弹出必填原因输入框（用于管理员删除、隐藏、封禁/解封等需要通知当事人的治理动作）
 * @param {Object} options 弹窗参数
 * @returns {Promise<string|null>} 返回去除首尾空格的理由，取消返回 null
 */
export async function promptGovernanceReason({
  title = '请填写操作理由',
  message = '该理由将记入操作审计日志并作为站内通知发送给相关用户：',
  placeholder = '请输入具体理由（必填）',
  confirmText = '确认执行',
  type = 'warning',
  defaultValue = '',
} = {}) {
  try {
    const { value } = await ElMessageBox.prompt(message, title, {
      confirmButtonText: confirmText,
      cancelButtonText: '取消',
      type,
      inputValue: defaultValue,
      inputPlaceholder: placeholder,
      inputValidator: (val) => {
        if (!val || !String(val).trim()) {
          return '操作理由不能为空'
        }
        return true
      },
    })
    return value ? String(value).trim() : null
  } catch {
    return null
  }
}
