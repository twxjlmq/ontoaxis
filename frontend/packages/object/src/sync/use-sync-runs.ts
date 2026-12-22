import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { failureMessage, requestKey, HttpError } from '@ontoaxis/web'
import {
    cancelSync,
    fetchRuns,
    startSync,
    type Run,
    type RunRequest,
} from './api'

export function useSyncRuns(typeId: string, release: number) {
    const runs = ref<Run[]>([]),
        page = ref(1),
        total = ref(0),
        loading = ref(false),
        loadError = ref('')
    const pending = ref<RunRequest>(),
        unconfirmed = ref<RunRequest>(),
        cancelling = ref(''),
        error = ref('')
    const active = computed(() =>
        runs.value.some((row) => row.status === 'RUNNING')
    )
    const disabled = computed(
        () =>
            !!pending.value ||
            !!unconfirmed.value ||
            active.value ||
            !!loadError.value ||
            loading.value
    )
    let controller: AbortController | undefined,
        timer: ReturnType<typeof setTimeout> | undefined
    let disposed = false
    async function load(target = page.value, background = false) {
        if (disposed) return
        clearTimeout(timer)
        controller?.abort()
        const current = (controller = new AbortController())
        loading.value = !background
        loadError.value = ''
        try {
            const result = await fetchRuns(typeId, target, current.signal)
            if (current.signal.aborted) return
            runs.value = result.items
            page.value = target
            total.value = result.total
            if (
                unconfirmed.value &&
                result.items.some((row) => row.id === unconfirmed.value?.runId)
            ) {
                unconfirmed.value = undefined
                error.value = ''
            }
        } catch (e) {
            if (!current.signal.aborted) loadError.value = failureMessage(e)
        } finally {
            if (!disposed && controller === current) {
                loading.value = false
                if ((pending.value || active.value) && !loadError.value) {
                    timer = setTimeout(() => void load(1, true), 2500)
                }
            }
        }
    }
    async function execute(
        preview: boolean,
        cursorField: string,
        retryOf = ''
    ) {
        if (pending.value || (!unconfirmed.value && disabled.value)) return
        // 响应丢失时沿用同一幂等标识。只有已确认的失败或取消才允许新建重试运行。
        const request = unconfirmed.value ?? {
            release,
            preview,
            retryOf,
            cursorField,
            runId: requestKey(),
        }
        pending.value = request
        error.value = ''
        timer = setTimeout(() => void load(1, true), 800)
        try {
            await startSync(typeId, request)
            unconfirmed.value = undefined
        } catch (e) {
            if (
                e instanceof HttpError &&
                [400, 401, 403, 404, 409, 422].includes(e.status)
            ) {
                unconfirmed.value = undefined
                error.value = failureMessage(e)
            } else {
                unconfirmed.value = request
                error.value =
                    '未收到执行结果，请核对同步历史，或用同一运行号再次请求。'
            }
        } finally {
            pending.value = undefined
            await load(1)
        }
    }
    async function cancel(id: string) {
        if (cancelling.value) return
        cancelling.value = id
        error.value = ''
        try {
            await cancelSync(typeId, id)
        } catch (e) {
            error.value = '取消结果未确认。' + failureMessage(e)
        } finally {
            cancelling.value = ''
            await load(1)
        }
    }
    onMounted(() => load())
    onBeforeUnmount(() => {
        disposed = true
        clearTimeout(timer)
        controller?.abort()
    })
    return {
        runs,
        page,
        total,
        loading,
        loadError,
        pending,
        unconfirmed,
        cancelling,
        error,
        disabled,
        active,
        load,
        execute,
        cancel,
    }
}
