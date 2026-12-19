import { watch, shallowReactive, ref } from 'vue'
import { failureMessage } from '@ontoaxis/web'
import type { Variable } from '../applications/api'
import type { Query, SavedSet } from './index'
type Expression = NonNullable<Query['expression']>
export const loadingScope = '正在读取已保存集合…'

/** 固定版本只在当前应用实例内使用。切换版本或刷新时先撤下旧条件，失败时保持不可用。 */
export function useSavedSets(
    variables: () => Variable[],
    read: (
        id: string,
        version: number,
        signal: AbortSignal
    ) => Promise<SavedSet>
) {
    const scopes = shallowReactive(new Map<string, Query>())
    const failures = shallowReactive(new Map<string, string>())
    const revision = ref(0)
    function refresh() {
        revision.value++
    }
    const declarations = () =>
        variables().filter((v) => v.kind === 'OBJECT_SET' && v.savedSetId)
    const signature = () =>
        JSON.stringify(
            declarations().map((v) => [
                v.id,
                v.typeId,
                v.savedSetId,
                v.savedSetVersion,
            ])
        )
    watch(
        [signature, revision],
        (_, __, cleanup) => {
            const active = new AbortController()
            cleanup(() => active.abort())
            scopes.clear()
            failures.clear()
            const pending = new Map<string, Promise<SavedSet>>()
            for (const variable of declarations()) {
                const {
                    savedSetId: id,
                    savedSetVersion: version,
                    typeId,
                } = variable
                if (!id || !version) continue
                const key = id + ':' + version
                const request =
                    pending.get(key) ?? read(id, version, active.signal)
                pending.set(key, request)
                void request
                    .then((result) => {
                        if (active.signal.aborted) return
                        if (result.summary.typeId !== typeId)
                            throw new Error('Saved set does not match type')
                        scopes.set(variable.id, result.query)
                    })
                    .catch((reason) => {
                        // 表格、图表及 Logic 入参共享不可用状态，不回退至全量查询。
                        if (!active.signal.aborted)
                            failures.set(
                                variable.id,
                                '请检查对象集合的类型和保存版本。' +
                                    failureMessage(reason)
                            )
                    })
            }
        },
        { immediate: true, flush: 'sync' }
    )
    function issue(id: string, visited = new Set<string>()): string {
        if (visited.has(id)) return ''
        visited.add(id)
        const variable = variables().find((v) => v.id === id)
        const transform = variable?.transform
        if (transform)
            return (
                issue(transform.left, visited) ||
                issue(transform.right, visited)
            )
        if (variable?.savedSetId && variable.savedSetVersion && !scopes.has(id))
            return failures.get(id) || loadingScope
        return ''
    }
    return { scopes, refresh, issue }
}

/** 保存的查询与运行中的筛选条件取交集。步骤顺序与服务端约束一致。 */
export function appendSaved(steps: Expression, query: Query) {
    const fixed = query.expression || []
    steps.push(...fixed)
    if (query.search || query.filters.length || !fixed.length) {
        steps.push({
            operator: 'MATCH',
            search: query.search,
            filters: query.filters,
        })
        if (fixed.length) steps.push(intersection())
    }
    if (query.keyword) {
        steps.push(
            { operator: 'MATCH', search: query.keyword, filters: [] },
            intersection()
        )
    }
}
export function intersection(): Expression[number] {
    return { operator: 'INTERSECT', search: '', filters: [] }
}
