import { ref, shallowRef, onMounted, onBeforeUnmount } from 'vue'
import { failureMessage } from '@ontoaxis/web'

export function useLogicPage<T>(
    fetchPage: (
        page: number,
        signal: AbortSignal
    ) => Promise<{ items: T[]; total: number }>
) {
    const rows = shallowRef<T[]>([]),
        loading = ref(false),
        page = ref(1),
        total = ref(0),
        error = ref('')
    let pending: AbortController | undefined
    async function load(target = 1) {
        pending?.abort()
        const request = (pending = new AbortController())
        loading.value = true
        error.value = ''
        rows.value = []
        page.value = target
        try {
            const result = await fetchPage(target, request.signal)
            if (request.signal.aborted) return
            total.value = result.total
            if (!result.items.length && target > 1) return void load()
            rows.value = result.items
        } catch (e) {
            if (!request.signal.aborted) error.value = failureMessage(e)
        } finally {
            if (request === pending) loading.value = false
        }
    }
    onMounted(() => load())
    onBeforeUnmount(() => pending?.abort())
    return { load, rows, loading, page, total, error }
}
