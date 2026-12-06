import { shallowRef } from 'vue'
import type { IconifyJSON } from '@iconify/vue/offline'

/** 本地离线图标目录，按首次使用加载并在会话中共享。 */
export const lucideCatalog = shallowRef<IconifyJSON>()
let pending: Promise<IconifyJSON> | undefined
export function loadLucideCatalog(): Promise<IconifyJSON> {
    if (!pending)
        pending = import('@iconify-json/lucide')
            .then(({ icons }) => {
                lucideCatalog.value = icons
                return icons
            })
            .catch((cause) => {
                pending = undefined
                throw cause
            })
    return pending
}
export function getLucideNames(): string[] {
    return Object.keys(lucideCatalog.value?.icons || {})
        .filter((name) => `lucide:${name}`.length <= 40)
        .sort()
}
