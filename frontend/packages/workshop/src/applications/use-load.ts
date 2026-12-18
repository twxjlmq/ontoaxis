import { ref, shallowRef, watchEffect } from 'vue'
import { message } from './api'

/** 与查询依赖及视图生命周期绑定，每次变更取消前一次请求。 */
export function useLoad<T>(
    query: (signal: AbortSignal) => Promise<T> | undefined
) {
    const data = shallowRef<T>()
    const loading = ref(false),
        error = ref(''),
        revision = ref(0)
    watchEffect((cleanup) => {
        void revision.value
        const controller = new AbortController()
        cleanup(() => controller.abort())
        error.value = ''
        data.value = undefined
        const request = query(controller.signal)
        loading.value = !!request
        if (!request) return
        request
            .then((value) => {
                if (!controller.signal.aborted) data.value = value
            })
            .catch((e) => {
                if (!controller.signal.aborted) error.value = message(e)
            })
            .finally(() => {
                if (!controller.signal.aborted) loading.value = false
            })
    })
    return { data, error, loading, refresh: () => revision.value++ }
}
