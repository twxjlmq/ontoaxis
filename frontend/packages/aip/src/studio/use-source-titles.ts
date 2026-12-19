import { ref, watch } from 'vue'
import { usePermissions } from '@ontoaxis/ui'
import { readSource, type Reference } from './api'

/** 版本或权限变化后重新读取标题，不展示旧版本正文。 */
export function useSourceTitles(references: () => Reference[]) {
    const { can } = usePermissions()
    const titles = ref<Record<string, string>>({})
    watch(
        [() => JSON.stringify(references()), () => can('wiki:article:read')],
        async ([, allowed], _, cleanup) => {
            titles.value = {}
            if (!allowed) return
            const controller = new AbortController()
            cleanup(() => controller.abort())
            for (const r of references()) {
                try {
                    const title = await readSource(r, controller.signal)
                    if (!controller.signal.aborted) titles.value[r.id] = title
                } catch {
                    if (controller.signal.aborted) return
                    titles.value[r.id] = '知识不可用'
                }
            }
        },
        { immediate: true }
    )
    return titles
}
