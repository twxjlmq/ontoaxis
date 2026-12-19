import { onScopeDispose, ref, shallowRef } from 'vue'
import { useListRefresh } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { listAgents, path, type Summary } from './api'

/** 录入中的搜索词与已提交条件分离。评估入口按发布版搜索并分页。 */
export function useAgentList<
    T extends { id: string; name: string; version: number; release: number } =
        Summary,
>(
    options: {
        query?: (
            keyword: string,
            page: number,
            signal: AbortSignal
        ) => Promise<{ items: T[]; total: number }>
        published?: boolean
        versionsOf?: string
        paused?: () => boolean
    } = {}
) {
    const rows = shallowRef<(Summary | T)[]>([])
    const keyword = ref(''),
        recent = ref(false),
        page = ref(1),
        total = ref(0),
        loading = ref(false),
        error = ref('')
    let active: AbortController | undefined,
        applied = ''

    function search() {
        applied = keyword.value.trim()
        void load()
    }

    async function load(next = 1) {
        if (options.paused?.()) return
        active?.abort()
        const controller = (active = new AbortController())
        loading.value = true
        error.value = ''
        rows.value = []
        try {
            const data = options.query
                ? await options.query(applied, next, controller.signal)
                : await listAgents(
                      applied,
                      recent.value,
                      next,
                      controller.signal,
                      options.versionsOf,
                      options.published
                  )
            if (controller.signal.aborted) return
            if (!data.items.length && next > 1) {
                void load(next - 1)
                return
            }
            rows.value = data.items
            total.value = data.total
            page.value = next
        } catch (e) {
            if (!controller.signal.aborted) error.value = failureMessage(e)
        } finally {
            if (!controller.signal.aborted) loading.value = false
        }
    }

    const cancel = () => active?.abort()
    useListRefresh(path, () => load(page.value))
    onScopeDispose(cancel)
    void load()
    return {
        rows,
        keyword,
        recent,
        page,
        total,
        loading,
        error,
        search,
        load,
        cancel,
    }
}
