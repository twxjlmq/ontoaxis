import { onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
import { failureMessage } from '@ontoaxis/web'

// 切换类型、方向或历史范围时立即撤销上一页的请求，避免误对旧记录执行操作。
export function useObjectPage<T>(
    query: (
        page: number,
        signal: AbortSignal
    ) => Promise<{ items: T[]; total: number }>
) {
    const rows = shallowRef<T[]>([]),
        page = ref(1),
        total = ref(0),
        loading = ref(false),
        error = ref('')
    let current: AbortController | undefined
    async function load(target = 1) {
        current?.abort()
        const controller = (current = new AbortController())
        loading.value = true
        error.value = ''
        page.value = target
        rows.value = []
        try {
            const result = await query(target, controller.signal)
            if (controller.signal.aborted) return
            total.value = result.total
            if (
                !result.items.length &&
                target > 1 &&
                result.total <= (target - 1) * 20
            ) {
                void load(1)
                return
            }
            rows.value = result.items
        } catch (e) {
            if (!controller.signal.aborted) {
                error.value = failureMessage(e)
                total.value = 0
            }
        } finally {
            if (current === controller) loading.value = false
        }
    }
    onMounted(() => load())
    onBeforeUnmount(() => current?.abort())
    return { rows, page, total, error, loading, load }
}
