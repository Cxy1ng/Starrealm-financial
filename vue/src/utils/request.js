import axios from 'axios'
import router from "@/router/index.js";
import {ElMessage} from "element-plus";
import { getStoredLoginUser, clearLoginSession } from "@/utils/auth.js";
import { API_BASE_URL } from "@/utils/apiBase.js";
import { getLocalePrefs } from "@/utils/localePrefs.js";

export const request = axios.create({
    baseURL: API_BASE_URL,
    timeout: 30000,
    withCredentials: true
})

request.interceptors.request.use(config => {
    if (config.data instanceof FormData) {
        delete config.headers['Content-Type'];
    } else if (!config.headers['Content-Type']) {
        config.headers['Content-Type'] = 'application/json; charset=UTF-8';
    }
    const user = getStoredLoginUser();
    if (user && user.token) {
        config.headers['token'] = user.token;
    }
    config.headers['Accept-Language'] = getLocalePrefs().locale || 'zh-CN';
    return config
}, error => {
    console.error('request error: ' + error)
    return Promise.reject(error)
});

request.interceptors.response.use(
    response => {
        let res = response.data;
        if (typeof res === 'string') {
            res = res ? JSON.parse(res) : res
        }
        if (res.code === 401) {
            const currentToken = getStoredLoginUser()?.token;
            const currentPath = router.currentRoute?.value?.path || window.location.pathname;
            clearLoginSession();
            // 仅在用户原本处于登录状态且不在登录/注册页时提示（主动退出登录时不弹出“无效的token”）
            if (currentToken && currentPath !== '/login' && currentPath !== '/register') {
                ElMessage.error(res.msg);
            }
            if (currentPath !== '/login' && currentPath !== '/register') {
                router.replace('/login');
            }
        }
        return res;
    },
    error => {
        console.error('response error: ' + error)
        return Promise.reject(error)
    }
)

export default request
