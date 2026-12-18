import { ref, shallowRef, onBeforeUnmount } from 'vue'
import { requestKey } from '@ontoaxis/web'
import {
    read,
    cancel,
    errorMessage,
    type Query,
    type Preview,
    type Detail,
} from './api'
import { saveCsv } from './csv'

/** 统计和导出与服务器预览共用筛选、排序和行数范围。重试沿用失败请求的参数。 */
export function usePreview(detail: Detail, canExport: () => boolean) {
    const result = shallowRef<Preview>()
    const busy = ref(false),
        cancelling = ref(false),
        downloaded = ref(false),
        error = ref('')
    const failed = ref<{ query: Query; download: boolean }>()
    const limit = ref(50)
    const filter = ref<Required<Pick<Query, 'field' | 'value' | 'exclude'>>>()
    const order = ref<Required<Pick<Query, 'sortField' | 'sortDirection'>>>()
    const controller = new AbortController()
    let active = ''
    async function execute(download = false, previous?: Query) {
        if (busy.value || !limit.value || (download && !canExport())) return
        busy.value = true
        downloaded.value = false
        result.value = undefined
        error.value = ''
        failed.value = undefined
        const requestId = requestKey()
        active = requestId
        const query: Query = {
            ...(previous ?? {
                revision: detail.revision,
                ...(filter.value ?? { field: '', value: '' }),
                ...order.value,
                limit: limit.value,
            }),
            requestId,
            retryOf: previous?.requestId ?? '',
        }
        try {
            const data = await read(
                detail.summary.id,
                query,
                download,
                controller.signal
            )
            if (controller.signal.aborted) return
            if (download) {
                if (!canExport()) return
                saveCsv(detail, data)
                downloaded.value = true
            }
            result.value = data
        } catch (e) {
            if (controller.signal.aborted) return
            failed.value = { query, download }
            error.value = error.value || errorMessage(e)
        } finally {
            busy.value = false
            active = ''
        }
    }
    async function stop() {
        if (!active || cancelling.value) return
        const id = active
        cancelling.value = true
        try {
            const cancelled = await cancel(detail.summary.id, id)
            if (cancelled && id === active) error.value = '已取消读取。'
        } catch (e) {
            if (id === active) error.value = errorMessage(e)
        } finally {
            cancelling.value = false
        }
    }
    onBeforeUnmount(() => {
        if (active) void stop()
        controller.abort()
    })
    return {
        execute,
        stop,
        result,
        busy,
        cancelling,
        downloaded,
        error,
        failed,
        limit,
        filter,
        order,
    }
}
