import { computed, onScopeDispose, ref, shallowRef } from 'vue'
import {
    failureMessage,
    integer,
    list,
    record,
    requestJson,
} from '@ontoaxis/web'
import { url as logicUrl } from '../logic/api'
import { endpoint } from './api'
import { parseEvalRun, type EvalRun } from './eval-api'

/** 首屏复用套件带回的历史。血缘引用的旧记录按 ID 单独查询，不替换列表里的其他运行。 */
export function useEvalHistory(
    id: string,
    logic: boolean,
    recent: () => EvalRun[],
    selected?: string
) {
    const extra = shallowRef<EvalRun[]>([])
    const page = ref(1)
    const hasMore = ref(recent().length === 20)
    const loading = ref(false)
    const error = ref('')
    const all = computed(() => [
        ...new Map(
            [...recent(), ...extra.value].map((run) => [run.id, run])
        ).values(),
    ])
    const controller = new AbortController()
    onScopeDispose(() => controller.abort())
    async function load(runId?: string) {
        if (loading.value) return
        loading.value = true
        error.value = ''
        try {
            const params = new URLSearchParams({
                page: String(runId ? 1 : page.value + 1),
                pageSize: '20',
            })
            if (runId) params.set('runId', runId)
            const path = logic ? logicUrl(id) : endpoint(id)
            const response = await requestJson(
                path + '/evals/runs?' + params,
                undefined,
                {
                    signal: controller.signal,
                }
            )
            const data = record(response)
            const items = list(data.items, parseEvalRun)
            extra.value = [...extra.value, ...items]
            if (!runId) {
                page.value++
                hasMore.value = page.value * 20 < integer(data.total)
            }
        } catch (cause) {
            if (!controller.signal.aborted) error.value = failureMessage(cause)
        } finally {
            loading.value = false
        }
    }
    if (selected && !recent().some((r) => r.id === selected))
        void load(selected)
    return { all, hasMore, loading, error, load }
}

/** 文件只含已经可见的判定、指标、请求标识，不包含套件输入或真实输出。 */
export function downloadResults(run: EvalRun) {
    const {
        id,
        version,
        release,
        startedAt,
        fullSuite,
        experimentId,
        variant,
        pricePerCall,
        results,
    } = run
    const report = {
        id,
        version,
        release,
        startedAt,
        fullSuite,
        experimentId,
        variant,
        pricePerCall,
        results,
    }
    const link = document.createElement('a')
    link.download = 'eval-' + id + '.json'
    link.href = URL.createObjectURL(
        new Blob([JSON.stringify(report, null, 2)], {
            type: 'application/json',
        })
    )
    link.click()
    setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}
