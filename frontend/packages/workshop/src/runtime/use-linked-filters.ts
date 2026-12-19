import { computed, shallowReactive, watch } from 'vue'
import type { Definition, Widget } from '../applications/api'
import { validDate, validInstant } from '../applications/date-value'
import type { Query } from './index'
import type { useEvents } from './use-events'

// 控件、图表和筛选列表分别持有条件，清空任一组件不会移除其他组件的筛选。
export function useLinkedFilters(
    definition: () => Definition | undefined,
    events: ReturnType<typeof useEvents>
) {
    const widgets = computed(
        () =>
            definition()?.pages.flatMap((p) =>
                p.sections.flatMap((s) => s.widgets)
            ) ?? []
    )
    const selected = shallowReactive(
        new Map<string, { keys: string[]; layer: number }>()
    )
    function chartSelection(id: string) {
        return selected.get(id)
    }
    function selectChart(widget: Widget, keys?: string[], layer = 0) {
        if (keys) selected.set(widget.id, { keys: [...keys], layer })
        else selected.delete(widget.id)
        events.execute(widget)
    }
    function resetCharts(id: string) {
        for (const w of widgets.value) {
            const index = chartSelection(w.id)?.layer
            const target = index
                ? w.analysis?.layers?.[index - 1]?.filterSource
                : w.analysis?.filterSource
            if (target === id) selected.delete(w.id)
        }
    }
    // 修改分组或切换目标时，原有分组键失效。
    const configuration = computed(
        () =>
            new Map(
                widgets.value
                    .filter((w) => w.analysis)
                    .map((w) => [
                        w.id,
                        JSON.stringify([
                            w.source,
                            w.fields,
                            w.analysis?.filterSource,
                            w.analysis?.layers?.map((l) => [
                                l.source,
                                l.fields,
                                l.filterSource,
                            ]),
                        ]),
                    ])
            )
    )
    watch(configuration, (next, previous) => {
        for (const id of selected.keys())
            if (next.get(id) !== previous.get(id)) selected.delete(id)
    })
    const linked = computed(() => {
        const result = new Map<string, Query['filters']>()
        function add(id: string, filter: Query['filters'][number]) {
            const filters = result.get(id) ?? []
            filters.push(filter)
            result.set(id, filters)
        }
        for (const w of widgets.value) {
            const pick = chartSelection(w.id)
            const layer = pick?.layer
                ? w.analysis?.layers?.[pick.layer - 1]
                : undefined
            const target = pick?.layer
                ? layer?.filterSource
                : w.analysis?.filterSource
            const fields = layer?.fields ?? w.fields
            const keys = pick?.keys
            if (target && keys && keys.length === fields.length) {
                keys.forEach((value, i) =>
                    add(target, {
                        property: fields[i],
                        operator: value ? 'EQ' : 'EMPTY',
                        value,
                    })
                )
            }
            const c = w.control
            if (!c?.filterSource || !c.filterProperty || !c.variable) continue
            const property = c.filterProperty
            if (c.multiple) {
                const values = events.arrayValue(c.variable)
                if (values.length)
                    add(c.filterSource, {
                        property,
                        operator: 'IN',
                        value: '',
                        values,
                    })
                continue
            }
            const value = events.values.value[c.variable]
            if (w.kind === 'DATE_PICKER') {
                const end = c.range
                    ? events.values.value[c.endVariable ?? '']
                    : value
                const valid = c.dateTime ? validInstant : validDate
                // 事件可能只重置了一个端点。无效范围不应退化为单边条件。
                if (
                    !value ||
                    !end ||
                    !valid(value) ||
                    !valid(end) ||
                    (c.dateTime
                        ? Date.parse(value) > Date.parse(end)
                        : value > end)
                )
                    continue
            }
            if (value)
                add(c.filterSource, {
                    property,
                    operator: c.range ? 'GTE' : 'EQ',
                    value,
                })
            const end =
                c.range && c.endVariable && events.values.value[c.endVariable]
            if (end)
                add(c.filterSource, { property, operator: 'LTE', value: end })
        }
        return result
    })
    return { linked, chartSelection, selectChart, resetCharts }
}
