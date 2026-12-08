import { readonly, shallowRef } from 'vue'

/** 主题偏好属于当前浏览器，不参与身份或权限判断。 */
export type ThemePreference = 'system' | 'light' | 'dark'
const storageKey = 'ontoaxis.theme'
const preference = shallowRef<ThemePreference>('system')
export const themePreference = readonly(preference)
let systemTheme: MediaQueryList | undefined

/** 忽略损坏、旧版本或外部写入的未知值，默认跟随系统。 */
function normalizePreference(value: unknown): ThemePreference {
    return value === 'light' || value === 'dark' ? value : 'system'
}

function readPreference(): ThemePreference {
    try {
        return normalizePreference(window.localStorage.getItem(storageKey))
    } catch {
        return 'system'
    }
}

/** 在根元素设置主题，使传送到body的弹窗和菜单同样生效。 */
function applyTheme(): void {
    const dark =
        preference.value === 'dark' ||
        (preference.value === 'system' && !!systemTheme?.matches)
    document.documentElement.classList.toggle('dark', dark)
    document.documentElement.style.colorScheme = dark ? 'dark' : 'light'
}

/** 切换立即生效；浏览器禁止存储时仍保留本次页面选择。 */
export function setThemePreference(value: ThemePreference): void {
    preference.value = normalizePreference(value)
    applyTheme()
    try {
        window.localStorage.setItem(storageKey, preference.value)
    } catch {
        // 隐私模式或存储不可用不应阻止用户使用主题切换。
    }
}

/** 挂载应用前初始化；返回清理函数，避免卸载后遗留全局监听。 */
export function initializeTheme(): () => void {
    systemTheme = window.matchMedia('(prefers-color-scheme: dark)')
    preference.value = readPreference()
    applyTheme()
    const mediaQuery = systemTheme
    const handleSystemChange = () => {
        if (preference.value === 'system') applyTheme()
    }
    const handleStorageChange = (event: StorageEvent) => {
        if (event.key !== storageKey && event.key !== null) return
        try {
            if (event.storageArea !== window.localStorage) return
        } catch {
            return
        }
        preference.value = normalizePreference(event.newValue)
        applyTheme()
    }
    mediaQuery.addEventListener('change', handleSystemChange)
    window.addEventListener('storage', handleStorageChange)
    return () => {
        mediaQuery.removeEventListener('change', handleSystemChange)
        window.removeEventListener('storage', handleStorageChange)
    }
}
