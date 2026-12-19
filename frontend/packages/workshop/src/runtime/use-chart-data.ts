import { computed } from 'vue'
import type { Widget, ChartMetric } from '../applications/api'
import { useLoad } from '../applications/use-load'
import { executeAggregation, useFunctionAccess } from './api'
import type { Query } from './index'
import type { ChartBucket } from './chart-bucket'
import { useWidgetContext, type ObjectSet } from './use-workshop-state'

type FunctionRequest = {
    scopeKey: string
    appId: string
    body: Parameters<typeof executeAggregation>[1]
}
type ObjectRequest = Pick<ChartMetric, 'operator' | 'measure'> & {
    typeId: string
    query: Query
    dimensions: string[]
}

type Request = ObjectRequest | FunctionRequest
function sameRequest(a: Request, b: Request) {
    if ('body' in a || 'body' in b) {
        return (
            'body' in a &&
            'body' in b &&
            a.appId === b.appId &&
            a.scopeKey === b.scopeKey &&
            a.body.widgetId === b.body.widgetId &&
            a.body.layer === b.body.layer &&
            a.body.release === b.body.release &&
            a.body.version === b.body.version &&
            a.body.objectId === b.body.objectId
        )
    }
    return (
        a.query === b.query &&
        a.typeId === b.typeId &&
        a.operator === b.operator &&
        a.measure === b.measure &&
        a.dimensions.length === b.dimensions.length &&
        a.dimensions.every((value, i) => value === b.dimensions[i])
    )
}

function label(m: ChartMetric, source?: ObjectSet) {
    if (m.operator === 'COUNT') return '对象数'
    const field = source?.fields.find((f) => f.code === m.measure)
    return (
        (field?.name ?? m.measure) +
        ' · ' +
        { SUM: '求和', AVG: '平均值', MIN: '最小值', MAX: '最大值' }[m.operator]
    )
}

export const compareKeys = new Intl.Collator('zh-CN', { numeric: true }).compare

// 主图层沿用旧快照的来源和附加系列。其余图层各自解析集合，对象走集合聚合，函数按保存的图层序号执行。
export function useChartData(props: { widget: Widget; source?: ObjectSet }) {
    const context = useWidgetContext()
    const functionAccess = useFunctionAccess()
    const plots = computed(() => {
        const { widget, source } = props
        const a = widget.analysis
        if (!a) return []
        const display =
            a.display === 'BAR' ||
            a.display === 'AREA' ||
            a.display === 'LINE' ||
            a.display === 'SCATTER'
                ? a.display
                : undefined
        return [
            ...[a, ...(a.series ?? [])].map((metric) => ({
                layer: 0,
                fn: a.function,
                source,
                fields: widget.fields,
                metric,
                display,
                axis: metric.axis ?? a.axis,
                filter: a.filterSource,
            })),
            ...(a.layers ?? []).map((layer, index) => ({
                layer: index + 1,
                source: layer.source ? context.source(layer.source) : undefined,
                fn: layer.function,
                fields: layer.fields,
                metric: layer,
                display: layer.display,
                axis: layer.axis,
                filter: layer.filterSource,
            })),
        ]
    })
    const failed = computed(
        () => plots.value.find((p) => p.source?.error)?.source
    )
    const pending = computed(() =>
        plots.value.some(
            (p) => p.source && !p.source.aggregateQuery && p.source.loading
        )
    )
    const xType = computed(() => {
        const plot = plots.value.find((p) => !p.fn)
        return plot?.source?.fields.find((f) => f.code === plot.fields[0])?.type
    })
    const inputs = computed(() =>
        plots.value.map((p) =>
            p.fn && context.mode !== 'design'
                ? context.functionSets(p.fn.bindings)
                : undefined
        )
    )
    const issue = computed(() => {
        for (const { fn, source, layer } of plots.value) {
            if (!fn) continue
            if (!fn.refId || !fn.version)
                return '请为图层 ' + (layer + 1) + ' 选择已发布的聚合函数'
            if (context.mode === 'design')
                return '保存草稿后在预览中查看函数图层'
            const denied = functionAccess()
            if (denied) return denied
            if (context.current().unsaved || !context.current().appId)
                return '保存草稿后可试算函数'
            if (
                !source?.selected &&
                Object.values(fn.bindings).some((v) => v.startsWith('$field.'))
            )
                return '请先在图层 ' + (layer + 1) + ' 的参数来源中选择对象'
        }
        return inputs.value.find((s) => s?.issue)?.issue ?? ''
    })
    // 轴、标题、颜色和选择只改变展示。明细翻页时保留原查询，避免反复拉取整组聚合。
    const requests = computed<Request[] | undefined>((previous) => {
        const items: Request[] = []
        if (issue.value) return
        const category = xType.value
        for (const [
            index,
            { source, fields, metric, fn, layer },
        ] of plots.value.entries()) {
            if (fn) {
                if (source?.error) return
                const { appId, release, version } = context.current()
                const needsObject = Object.values(fn.bindings).some((v) =>
                    v.startsWith('$field.')
                )
                const objectId = needsObject ? (source?.selected?.id ?? '') : ''
                const scope = inputs.value[index]
                items.push({
                    appId,
                    scopeKey: scope?.key ?? '',
                    body: {
                        objectSets: scope?.objectSets,
                        widgetId: props.widget.id,
                        layer,
                        release,
                        version,
                        objectId,
                    },
                })
                continue
            }
            if (
                !source?.aggregateQuery ||
                source.error ||
                !category ||
                !fields.length
            )
                return
            if (
                source.fields.find((f) => f.code === fields[0])?.type !==
                category
            )
                return
            const { operator, measure } = metric
            if (
                operator !== 'COUNT' &&
                !source.fields.some(
                    (f) =>
                        f.code === measure &&
                        ['INTEGER', 'DECIMAL'].includes(f.type)
                )
            )
                return
            items.push({
                typeId: source.typeId,
                query: source.aggregateQuery,
                dimensions: [...fields],
                operator,
                measure,
            })
        }
        if (!items.length) return
        if (
            previous?.length === items.length &&
            previous.every((old, i) => sameRequest(old, items[i]))
        )
            return previous
        return items
    })
    const { data, error, loading, refresh } = useLoad((signal) => {
        const items = requests.value
        if (!items) return
        // 柱、线两层可复用同一指标。同一次绘制中只请求一次，避免重复统计。
        const results: ReturnType<typeof context.api.aggregateObjects>[] = []
        for (const item of items) {
            if ('body' in item) {
                results.push(executeAggregation(item.appId, item.body, signal))
                continue
            }
            const { typeId, ...query } = item
            const index = items.findIndex((other) => sameRequest(other, item))
            results.push(
                results[index] ??
                    context.api.aggregateObjects(typeId, query, signal)
            )
        }
        return Promise.all(results)
    })
    const layered = computed(() => !!props.widget.analysis?.layers?.length)
    const metric = computed(() => {
        if (layered.value)
            return 1 + (props.widget.analysis?.layers?.length ?? 0) + ' 个图层'
        if (plots.value.length > 1) return plots.value.length + ' 个系列'
        const first = plots.value[0]
        return first?.fn
            ? '函数聚合'
            : first && label(first.metric, first.source)
    })
    const total = computed(
        () => data.value?.[0].reduce((n, g) => n + g.count, 0) ?? 0
    )
    const groups = computed(() => {
        const rows: ChartBucket[] = []
        const labels = plots.value.map((p) =>
            p.fn ? '函数聚合' : label(p.metric, p.source)
        )
        data.value?.forEach((result, i) => {
            const p = plots.value[i]
            if (!p) return
            const duplicate = plots.value.some(
                (other, j) =>
                    other.layer === p.layer &&
                    j !== i &&
                    labels[i] === labels[j]
            )
            const title = duplicate
                ? labels[i] + ' (' + p.metric.measure + ')'
                : labels[i]
            // 空分组和同名的实际文本必须使用不同图例，否则数据视图中会被合并。
            const keys = new Set(result.map((bucket) => bucket.keys[1]))
            let empty = '（空）'
            while (keys.has(empty)) empty += '*'
            for (const bucket of result) {
                const segment = bucket.keys[1]
                const series = layered.value
                    ? '图层 ' +
                      (p.layer + 1) +
                      ' · ' +
                      (segment === undefined ? title : segment || empty)
                    : labels.length > 1
                      ? title
                      : segment === ''
                        ? empty
                        : segment
                rows.push({
                    ...bucket,
                    series,
                    layer: p.layer,
                    display: p.display,
                    axis: p.axis,
                    selectable:
                        context.mode !== 'design' &&
                        !!(p.filter || props.widget.events?.length),
                })
            }
        })
        return rows.sort((a, b) => compareKeys(a.keys[0], b.keys[0]))
    })
    return {
        data,
        error,
        loading,
        refresh,
        groups,
        metric,
        total,
        layered,
        failed,
        pending,
        issue,
        xType,
    }
}
