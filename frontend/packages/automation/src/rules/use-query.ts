import { shallowRef, ref, watchEffect } from 'vue'
import { message } from './api'

/** 条件变更或页面关闭时取消在途读取，避免旧请求覆盖新选择。 */
export function useQuery<T>(
    query: (signal: AbortSignal) => Promise<T> | undefined
) {
    const data = shallowRef<T>(),
        error = ref(''),
        loading = ref(false),
        sequence = ref(0)
    const refresh = () => sequence.value++
    watchEffect((cleanup) => {
        void sequence.value
        const controller = new AbortController()
        cleanup(() => controller.abort())
        data.value = undefined
        error.value = ''
        const operation = query(controller.signal)
        loading.value = !!operation
        operation
            ?.then((value) => {
                if (!controller.signal.aborted) data.value = value
            })
            .catch((e) => {
                if (!controller.signal.aborted) error.value = message(e)
            })
            .finally(() => {
                if (!controller.signal.aborted) loading.value = false
            })
    })
    return { data, error, loading, refresh }
}
