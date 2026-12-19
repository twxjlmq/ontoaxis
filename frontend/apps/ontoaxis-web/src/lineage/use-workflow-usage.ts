import { computed, ref, shallowRef, watch, type ShallowRef } from 'vue'
import { usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { loadLineageUsage } from '@ontoaxis/aip'
import { keyOf, type Index } from './graph'
import { type Board, type Mode } from './workflow'

type Usage = Awaited<ReturnType<typeof loadLineageUsage>>[number]
export type DisplayBoard = Board & { usage?: Map<string, Usage> }
export function usageMode(mode: Mode) {
    return mode === '模型请求' || mode === 'Token 用量'
}

/** 图例按执行资源着色，服务端无记录或用量未上报时不推断为零。 */
export function measure(board: DisplayBoard, key: string) {
    const item = board.usage?.get(key)
    if (!item) return { bucket: '未知', label: '未知' }
    const count = board.mode === '模型请求'
    if (!count) {
        if (!item.calls) return { bucket: '无模型请求', label: '—' }
        if (!item.reported && !item.tokens)
            return { bucket: '未上报', label: '未上报' }
        if (item.reported !== item.calls)
            return {
                bucket: '部分上报',
                label: item.tokens.toLocaleString() + '（部分）',
            }
    }
    const n = count ? item.calls : item.tokens
    const bucket = !n
        ? '0'
        : count
          ? n <= 10
              ? '1–10'
              : n <= 100
                ? '11–100'
                : '> 100'
          : n <= 1000
            ? '1–1,000'
            : n <= 10000
              ? '1,001–10,000'
              : '> 10,000'
    return { bucket, label: n.toLocaleString() + (count ? ' 次' : ' Token') }
}

/** 仅向画布和图例提供临时统计，撤销历史、演示快照与本机存储只引用原始 board。 */
export function useWorkflowUsage(
    board: ShallowRef<Board>,
    source: ShallowRef<Index>
) {
    const { can } = usePermissions()
    const allowed = computed(() => can('aip:observability:read'))
    const usage = shallowRef<Map<string, Usage>>()
    const loading = ref(false),
        error = ref(''),
        attempt = ref(0)
    const mode = computed(() =>
        allowed.value || !usageMode(board.value.mode)
            ? board.value.mode
            : '资源类型'
    )
    watch([mode, source, attempt], async ([current, g], _, cleanup) => {
        usage.value = undefined
        loading.value = false
        error.value = ''
        if (!usageMode(current) || !g.size) return
        const request = new AbortController()
        cleanup(() => request.abort())
        loading.value = true
        try {
            const rows = await loadLineageUsage(request.signal)
            if (request.signal.aborted) return
            const map = new Map<string, Usage>()
            for (const row of rows) {
                const key = keyOf({ kind: row.kind, id: row.resourceId })
                if (g.has(key)) map.set(key, row)
            }
            usage.value = map
        } catch (err) {
            if (!request.signal.aborted) error.value = failureMessage(err)
        } finally {
            if (!request.signal.aborted) loading.value = false
        }
    })
    const display = computed<DisplayBoard>(() => ({
        ...board.value,
        mode: mode.value,
        usage: allowed.value && usageMode(mode.value) ? usage.value : undefined,
    }))
    return { allowed, display, loading, error, retry: () => attempt.value++ }
}
