import { createSharedComposable, useStorage } from '@vueuse/core'
import type { BasicColorSchema } from '@vueuse/core'

/** 根组件和切换菜单共用偏好。保留已有的 system 存储值，对接 VueUse 的 auto。 */
export const useThemePreference = createSharedComposable(() =>
    useStorage<BasicColorSchema>('ontoaxis.theme', 'auto', undefined, {
        writeDefaults: false,
        serializer: {
            read: (value) =>
                value === 'light' || value === 'dark' ? value : 'auto',
            write: (value) => (value === 'auto' ? 'system' : value),
        },
        onError() {
            // 浏览器禁用存储时仍可通过当前页面的响应式偏好切换主题。
        },
    })
)
