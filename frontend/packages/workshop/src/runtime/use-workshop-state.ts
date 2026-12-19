import {
    computed,
    effectScope,
    inject,
    onScopeDispose,
    provide,
    shallowReactive,
    ref,
    watch,
    type InjectionKey,
} from 'vue'
import { failureMessage } from '@ontoaxis/web'
import type { components } from '@ontoaxis/contract/management'
import { selectionTargets } from '../applications/events'
import { useEvents } from './use-events'
import { useLinkedFilters } from './use-linked-filters'
import type { Definition, Variable } from '../applications/api'
import type { Instance, Property, Query } from './index'
import { useWorkshopApi } from './api'
import {
    useSavedSets,
    appendSaved,
    intersection,
    loadingScope,
} from './saved-sets'

type Policy = components['schemas']['ObjectExplorerSchemaVO']
type Api = ReturnType<typeof useWorkshopApi>
type Mode = 'design' | 'preview' | 'run'
export type ObjectSet = ReturnType<typeof createSet>

// 同一个集合只维护一页数据，所有引用该变量的组件共享选择与过滤条件。
type Criteria = Pick<Query, 'search' | 'filters'>
type Expression = NonNullable<Query['expression']>

// 用后缀顺序传递有界的集合运算。每个节点保留自己的筛选条件，不依赖分页返回的行。
function setExpression(
    root: Variable,
    variables: Map<string, Variable>,
    criteria: Map<string, Criteria>,
    linked: Map<string, Query['filters']>,
    selectedIds: (id: string) => string[] | undefined,
    saved: Map<string, Query>
) {
    const steps: Expression = []
    const visiting = new Set<string>()
    function visit(id: string) {
        const v = variables.get(id)
        if (
            !v ||
            v.kind !== 'OBJECT_SET' ||
            v.typeId !== root.typeId ||
            visiting.has(id) ||
            steps.length >= 31
        )
            return false
        visiting.add(id)
        const op = v.transform?.kind ?? 'MATCH'
        if (
            op !== 'MATCH' &&
            op !== 'INTERSECT' &&
            op !== 'UNION' &&
            op !== 'SUBTRACT'
        )
            return false
        if (
            v.transform &&
            (!visit(v.transform.left) || !visit(v.transform.right))
        )
            return false
        visiting.delete(id)
        if (v.savedSetId || v.savedSetVersion) {
            const fixed = saved.get(id)
            if (!fixed || v.transform) return false
            appendSaved(steps, fixed)
        }
        const current = id !== root.id ? criteria.get(id) : undefined
        steps.push({
            operator: op,
            ...(selectedIds(id) ? { ids: selectedIds(id) } : {}),
            search: current?.search ?? '',
            filters:
                id === root.id
                    ? []
                    : [...(current?.filters ?? []), ...(linked.get(id) ?? [])],
        })
        if (v.savedSetId) steps.push(intersection())
        return steps.length <= 31
    }
    if (
        !root.transform &&
        !selectedIds(root.id) &&
        !root.savedSetId &&
        !root.savedSetVersion
    )
        return steps
    return visit(root.id) ? steps : undefined
}

function baseQuery(): Query {
    return {
        page: 1,
        pageSize: 20,
        search: '',
        filters: [],
        sort: '',
        descending: true,
    }
}
function scopedQuery(
    query: Query,
    steps: Expression | undefined,
    linked: Query['filters']
): Query | undefined {
    if (!steps) return
    return {
        ...query,
        filters: [...query.filters, ...linked],
        ...(steps.length ? { expression: steps } : {}),
    }
}
function filterLimit(query: Query) {
    return (
        query.filters.length > 10 ||
        query.expression?.some((step) => step.filters.length > 10)
    )
}
function createSet(
    typeId: string,
    api: Api,
    expression: () => Expression | undefined,
    scopeIssue: () => string,
    retryScope: () => void,
    linkedFilters: () => Query['filters'],
    changed: (value: Criteria) => void
) {
    const state = shallowReactive({
        typeId,
        policy: undefined as Policy | undefined,
        get model(): Policy['definition'] | undefined {
            return this.policy?.definition
        },
        fields: [] as Property[],
        rows: [] as Instance[],
        total: 0,
        selected: undefined as Instance | undefined,
        query: baseQuery(),
        loading: false,
        error: '',
        load,
        clear,
        select,
        selectCandidate,
        clearSelection,
        dispose,
        getQuery,
        aggregateQuery: undefined as Query | undefined,
    })
    let request: AbortController | undefined
    // 区分首次自动选行与用户主动清空，刷新时不能把远程选择替换成另一个对象。
    let selectionId: string | null | undefined
    const stop = watch(
        () => JSON.stringify([expression(), linkedFilters(), scopeIssue()]),
        () => void load({ page: 1 })
    )
    function dispose() {
        stop()
        request?.abort()
    }
    function clear() {
        return load({
            page: 1,
            filters: [],
            search: '',
            sort: '',
            descending: true,
        })
    }
    function select(row: Instance) {
        const selected = state.rows.find((item) => item.id === row.id)
        if (selected) selectCandidate(selected)
    }
    // 选择器的候选项来自同一授权集合的独立分页，未必在列表当前页。
    function selectCandidate(row: Instance) {
        if (!state.loading && !state.error) {
            selectionId = row.id
            state.selected = row
        }
    }
    function clearSelection() {
        selectionId = null
        state.selected = undefined
    }
    function getQuery(): Query | undefined {
        return scopedQuery(state.query, expression(), linkedFilters())
    }
    async function load(changes: Partial<Query> = {}) {
        request?.abort()
        const next = (request = new AbortController())
        const query = { ...state.query, ...changes }
        if (changes.search !== undefined || changes.filters !== undefined)
            changed({ search: query.search, filters: query.filters })
        const refreshOnly = Object.keys(changes).length === 0
        if (refreshOnly && state.error && scopeIssue()) retryScope()
        state.loading = true
        state.error = ''
        state.query = query
        state.selected = undefined
        state.rows = []
        state.total = 0
        if (scopeIssue() === loadingScope) {
            state.aggregateQuery = undefined
            state.policy = undefined
            state.fields = []
            return
        }
        try {
            const applied = getQuery()
            if (!applied) {
                state.aggregateQuery = undefined
                state.error =
                    scopeIssue() ||
                    '请检查对象集合的类型、保存版本和变量依赖，集合表达式最多 31 步。'
                return
            }
            if (filterLimit(applied)) {
                state.aggregateQuery = undefined
                state.error = '同一集合的筛选条件最多 10 个，请减少筛选项'
                return
            }
            // 分页和排序不改变统计范围。仅范围变化或显式刷新时重查聚合。
            const aggregateQuery = {
                ...applied,
                page: 1,
                sort: '',
                descending: false,
            }
            const aggregateChanged =
                refreshOnly ||
                JSON.stringify(aggregateQuery) !==
                    JSON.stringify(state.aggregateQuery)
            if (aggregateChanged) state.aggregateQuery = undefined
            const [type, result] = await Promise.all([
                api.fetchDetail(typeId, 0, next.signal),
                api.queryObjects(typeId, applied, next.signal),
            ])
            if (next.signal.aborted) return
            if (type.summary.id !== typeId || !type.summary.publishedVersion)
                throw new Error('对象类型尚未发布')
            state.policy = type
            state.fields = type.definition.properties.filter(
                (field) => field.display !== 'HIDDEN'
            )
            if (
                !result.items.length &&
                query.page > 1 &&
                query.page > Math.ceil(result.total / query.pageSize)
            ) {
                await load({ page: 1 })
                return
            }
            if (aggregateChanged) state.aggregateQuery = aggregateQuery
            state.rows = result.items
            state.total = result.total
            const matched = state.rows.find((item) => item.id === selectionId)
            if (selectionId !== null) {
                state.selected =
                    matched ??
                    (refreshOnly && selectionId ? undefined : state.rows[0])
                selectionId =
                    state.selected?.id ??
                    (refreshOnly ? selectionId : undefined)
            }
        } catch (error) {
            if (!next.signal.aborted) {
                state.error = failureMessage(error)
                state.policy = undefined
                state.fields = []
            }
        } finally {
            if (!next.signal.aborted) state.loading = false
        }
    }
    return state
}

const contextKey: InjectionKey<ReturnType<typeof useWorkshopState>> =
    Symbol('Workshop state')

export function useWorkshopState(
    definition: () => Definition | undefined,
    mode: Mode,
    current = () => ({ appId: '', release: 0, version: 0, unsaved: true })
) {
    const api = useWorkshopApi()
    const saved = useSavedSets(() => definition()?.variables ?? [], api.readSet)
    // 集合监听与工作区同寿命，切页或折叠组件不能中断依赖更新。
    const scope = effectScope()
    const sets = new Map<string, ObjectSet>()
    const criteria = shallowReactive(new Map<string, Criteria>())
    const variables = computed(
        () => new Map(definition()?.variables.map((item) => [item.id, item]))
    )
    // 选择器或助手尚未产生输出时，目标必须为空集合，不能暂时展示全部实例。
    const outputs = computed(
        () =>
            new Map(
                definition()
                    ?.pages.flatMap((p) => p.sections.flatMap((s) => s.widgets))
                    .flatMap(selectionTargets)
            )
    )
    const selected = shallowReactive(new Map<string, string[]>())
    function selection(id: string) {
        return selected.get(id) ?? []
    }
    function selectedIds(id: string) {
        return outputs.value.has(id) ? selection(id) : undefined
    }
    function setSelection(id: string, ids: string[]) {
        if (outputs.value.has(id)) selected.set(id, [...new Set(ids)])
    }
    watch(outputs, (next, old) => {
        for (const id of selected.keys())
            if (old.get(id) !== next.get(id)) selected.delete(id)
    })
    function expression(id: string) {
        const root = variables.value.get(id)
        if (root?.kind !== 'OBJECT_SET' || !root.typeId) return
        return setExpression(
            root,
            variables.value,
            criteria,
            linked.value,
            selectedIds,
            saved.scopes
        )
    }
    // 只作为函数入参的集合无需拉取明细。与列表共享搜索、选择和交并差条件。
    const revision = ref(0)
    const recomputed = shallowReactive(new Map<string, number>())
    function functionSets(bindings: Record<string, string>) {
        const ids = new Set(
            Object.values(bindings)
                .filter((v) => v.startsWith('$set.'))
                .map((v) => v.slice(5))
        )
        if (!ids.size) return { key: '', objectSets: undefined, issue: '' }
        const entries: [string, Query][] = []
        const versions = [revision.value]
        for (const id of ids) {
            const query = scopedQuery(
                { ...baseQuery(), ...criteria.get(id), descending: false },
                expression(id),
                linked.value.get(id) ?? []
            )
            if (!query || filterLimit(query))
                return {
                    key: '',
                    objectSets: undefined,
                    issue: query
                        ? '同一集合的筛选条件最多 10 个，请减少筛选项'
                        : saved.issue(id) ||
                          '请检查函数的对象集合绑定与变量依赖',
                }
            entries.push([id, query])
            versions.push(recomputed.get(id) ?? 0)
        }
        return {
            key: JSON.stringify([versions, entries]),
            objectSets: Object.fromEntries(entries),
            issue: '',
        }
    }
    function source(id: string) {
        const variable = variables.value.get(id)
        if (variable?.kind !== 'OBJECT_SET' || !variable.typeId) return
        const previous = sets.get(id)
        if (previous && previous.typeId === variable.typeId) return previous
        previous?.dispose()
        criteria.delete(id)
        const next = scope.run(() =>
            createSet(
                variable.typeId,
                api,
                () => expression(id),
                () => saved.issue(id),
                saved.refresh,
                () => linked.value.get(id) ?? [],
                (value) => criteria.set(id, value)
            )
        )
        if (!next) return
        sets.set(id, next)
        void next.load()
        return next
    }
    watch(
        () => definition()?.variables.map((v) => [v.id, v.typeId, v.kind]),
        () => {
            for (const [id, value] of sets) {
                const variable = variables.value.get(id)
                if (
                    variable?.kind === 'OBJECT_SET' &&
                    variable.typeId === value.typeId
                )
                    continue
                value.dispose()
                sets.delete(id)
                criteria.delete(id)
            }
        }
    )
    onScopeDispose(() => sets.forEach((set) => set.dispose()))
    function refresh() {
        revision.value++
        sets.forEach((set) => void set.load())
    }
    const events = useEvents(definition, (id, reset) => {
        recomputed.set(id, (recomputed.get(id) ?? 0) + 1)
        if (reset) {
            selected.delete(id)
            resetCharts(id)
        }
        const set = sets.get(id)
        if (!set) return
        if (reset) void set.clear()
        else void set.load()
    })
    const { linked, chartSelection, selectChart, resetCharts } =
        useLinkedFilters(definition, events)
    // 只描述已发布组件的位置。身份、资源绑定和父链路由服务端核验。
    function origin(
        widgetId: string
    ): components['schemas']['ComponentOriginVO'] | undefined {
        if (mode !== 'run') return
        const { appId, release } = current()
        return { appId, release, widgetId }
    }
    const state = {
        origin,
        functionSets,
        chartSelection,
        selectChart,
        mode,
        api,
        variables,
        current,
        refresh,
        source,
        selection,
        setSelection,
        ...events,
    }
    provide(contextKey, state)
    return state
}

export function useWidgetContext() {
    const state = inject(contextKey)
    if (!state) throw new Error('缺少 Workshop 工作区')
    return state
}
