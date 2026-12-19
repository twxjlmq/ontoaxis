import { computed, onBeforeUnmount, ref, shallowRef } from 'vue'
import { flowError } from './api'

// 每个查询入口独立管理等待状态，切换目标后只接收最后一次请求的结果。
export function useFlowRequest() {
    const current = shallowRef<AbortController>()
    const loading = computed(() => !!current.value)
    const error = ref('')

    function cancel() {
        current.value?.abort()
        current.value = undefined
        error.value = ''
    }

    async function requestLatest<T>(
        read: (signal: AbortSignal) => Promise<T>,
        describe = flowError
    ) {
        cancel()
        const request = new AbortController()
        current.value = request
        try {
            const data = await read(request.signal)
            if (current.value === request) return data
        } catch (cause) {
            if (current.value === request) error.value = describe(cause)
        } finally {
            if (current.value === request) current.value = undefined
        }
    }

    onBeforeUnmount(cancel)
    return { loading, error, requestLatest, cancel }
}
