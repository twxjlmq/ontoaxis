import { onScopeDispose, ref, shallowRef, watch } from 'vue'
import { failureMessage } from '@ontoaxis/web'

/** 依赖改变时立即撤下旧内容，避免切换词条时短暂显示上一条的正文。 */
export function useQuery<T>(
    dependencies: () => unknown,
    read: (signal: AbortSignal) => Promise<T>
) {
    const data = shallowRef<T>(),
        error = ref(''),
        loading = ref(false)
    let active: AbortController | undefined
    async function load() {
        active?.abort()
        const controller = (active = new AbortController())
        loading.value = true
        error.value = ''
        data.value = undefined
        try {
            const next = await read(controller.signal)
            if (!controller.signal.aborted) data.value = next
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        } finally {
            if (!controller.signal.aborted) loading.value = false
        }
    }
    watch(dependencies, load, { immediate: true })
    onScopeDispose(() => active?.abort())
    return { data, loading, error, load }
}
