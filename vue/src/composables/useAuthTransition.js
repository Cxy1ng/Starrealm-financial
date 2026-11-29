import { useRouter } from 'vue-router'
import request from '@/utils/request.js'
import { clearLoginSession } from '@/utils/auth.js'
import { playRouteTransition } from '@/composables/useSplashTransition.js'

/**
 * 统一处理主动退出登录 / 改密或注销后的安全退场转场
 * 避免在多个视图中重复编写 clearLoginSession + /logout + router.replace('/login') 逻辑
 */
export function useAuthTransition() {
  const router = useRouter()

  /**
   * 执行安全退出流程并触发方案五「由外向中心收束」转场
   * @param {object} [options] 转场自定义选项
   * @param {boolean} [options.notifyBackend=true] 是否向后端发送 /logout 登出请求
   * @param {string} [options.hint] 自定义遮罩提示语
   * @param {Function} [options.onAfterReveal] 遮罩收束退场完毕后的回调
   */
  const logoutWithSplash = (options = {}) => {
    const {
      notifyBackend = true,
      hint,
      onAfterReveal
    } = options

    return playRouteTransition(
      'logout',
      async () => {
        clearLoginSession()
        if (notifyBackend) {
          request.post('/logout').catch(() => {})
        }
        await router.replace('/login')
      },
      {
        hint,
        onAfterReveal
      }
    )
  }

  return {
    logoutWithSplash
  }
}
