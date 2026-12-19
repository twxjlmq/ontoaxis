import type {
    Analysis,
    Definition,
    Variable,
    Widget,
    WidgetButton,
} from './api'
import { validDate, validInstant } from './date-value'
import { isWritable, selectionTargets } from './events'

type Kind = Widget['kind']
const controlTypes: Partial<Record<Kind, Variable['kind']>> = {
    TEXT_INPUT: 'STRING',
    NUMBER_INPUT: 'NUMBER',
    CHECKBOX: 'BOOLEAN',
    DATE_PICKER: 'STRING',
    DROPDOWN: 'STRING',
}

export function controlType(kind: Kind, multiple = false) {
    if (kind === 'DROPDOWN' && multiple) return 'STRING_ARRAY' as const
    return controlTypes[kind]
}

export function usesObjects(kind: Kind) {
    return (
        !controlType(kind) &&
        !['TEXT', 'BUTTON', 'BUTTON_GROUP', 'AGENT'].includes(kind)
    )
}

export function newButton(index: number): WidgetButton {
    return {
        label: '按钮 ' + index,
        style: index === 1 ? 'PRIMARY' : 'DEFAULT',
        disabledWhen: '',
        events: [],
    }
}

export function widgetOptions(kind: Kind): Partial<Widget> {
    if (controlType(kind))
        return {
            control: {
                variable: '',
                placeholder: '',
                options: [],
                multiline: false,
            },
        }
    if (kind === 'BUTTON_GROUP') return { buttons: [newButton(1)] }
    const display: Partial<Record<Kind, Analysis['display']>> = {
        PIVOT: 'TABLE',
        XY: 'BAR',
        PIE: 'PIE',
    }
    const chart = display[kind]
    return chart
        ? { analysis: { display: chart, operator: 'COUNT', measure: '' } }
        : {}
}

export function variableOptions(d: Definition, kind: Kind, multiple = false) {
    return d.variables.filter(
        (v) => v.kind === controlType(kind, multiple) && isWritable(d, v)
    )
}

// 同一集合可以同时受多个图表和选择器影响，变量依赖视图和循环检查共用这些边。
export function linkedInputs(d: Definition) {
    const links = new Map<string, Set<string>>()
    function link(target?: string, source?: string) {
        if (!target || !source) return
        const upstream = links.get(target) ?? new Set<string>()
        upstream.add(source)
        links.set(target, upstream)
    }
    for (const p of d.pages)
        for (const s of p.sections)
            for (const w of s.widgets) {
                link(w.selection, w.source)
                link(w.analysis?.filterSource, w.source)
                for (const layer of w.analysis?.layers ?? [])
                    link(layer.filterSource, layer.source)
                const c = w.control
                if (!c) continue
                link(c.filterSource, c.optionsSource)
                link(c.filterSource, c.variable)
                link(c.filterSource, c.endVariable)
                link(c.variable, c.optionsSource)
                link(c.variable, c.optionsVariable)
            }
    return links
}

export function dependsOn(d: Definition, source: string, target: string) {
    const variables = new Map(d.variables.map((v) => [v.id, v]))
    const links = linkedInputs(d)
    const seen = new Set<string>()
    function visit(id: string): boolean {
        if (!id || seen.has(id)) return false
        if (id === target) return true
        seen.add(id)
        const t = variables.get(id)?.transform
        if (t && (visit(t.left) || visit(t.right))) return true
        for (const upstream of links.get(id) ?? [])
            if (visit(upstream)) return true
        return false
    }
    return visit(source)
}

export function chartFilterOptions(d: Definition, w: Pick<Widget, 'source'>) {
    const source = d.variables.find((v) => v.id === w.source)
    if (!source?.typeId) return []
    return d.variables.filter(
        (v) =>
            v.kind === 'OBJECT_SET' &&
            v.typeId === source.typeId &&
            !dependsOn(d, w.source, v.id)
    )
}

export function writtenSets(d: Definition, owner: string) {
    return new Set(
        d.pages
            .flatMap((p) =>
                p.sections.flatMap((s) => s.widgets.flatMap(selectionTargets))
            )
            .filter(([, source]) => source !== owner)
            .map(([id]) => id)
    )
}
export function selectionOptions(d: Definition, w: Widget) {
    const written = writtenSets(d, w.id)
    return chartFilterOptions(d, w).filter(
        (v) => !v.transform && !written.has(v.id)
    )
}

// 配置面板与提交共享写入及引用约束。未完成的绑定允许先保存为草稿。
export function configurationIssue(
    d: Definition,
    w: Widget,
    publishing: boolean
) {
    if (controlType(w.kind)) {
        const control = w.control
        if (
            control?.variable &&
            !variableOptions(d, w.kind, control.multiple).some(
                (v) => v.id === control.variable
            )
        )
            return '请选择可写的同类型变量'
        if (publishing && !control?.variable) return '请选择输出变量'
        if (control?.range) {
            if (publishing && !control.endVariable) return '请选择结束日期变量'
            if (
                control.endVariable &&
                (control.variable === control.endVariable ||
                    !variableOptions(d, w.kind).some(
                        (v) => v.id === control.endVariable
                    ))
            )
                return '请选择独立的可写结束日期变量'
        }
        if (
            publishing &&
            w.kind === 'DATE_PICKER' &&
            (control?.range || control?.filterSource || control?.dateTime)
        ) {
            const start =
                d.variables.find((v) => v.id === control.variable)?.value ?? ''
            const end = control.range
                ? (d.variables.find((v) => v.id === control.endVariable)
                      ?.value ?? '')
                : start
            const valid = control.dateTime ? validInstant : validDate
            if (
                !valid(start) ||
                !valid(end) ||
                !!start !== !!end ||
                (control.dateTime
                    ? Date.parse(start) > Date.parse(end)
                    : start > end)
            )
                return '请检查日期初始值，范围需同时设置起止日期或同时留空'
        }
        if (publishing && control?.filterSource && !control.filterProperty)
            return '请选择联动筛选的属性'
        if (w.kind === 'DROPDOWN') {
            const options = control?.options ?? []
            const input = control?.optionsSource || control?.optionsVariable
            if (
                input &&
                control?.variable &&
                dependsOn(d, input, control.variable)
            )
                return '动态选项不能依赖当前输出变量'
            if (
                control?.filterSource &&
                control.variable &&
                dependsOn(d, control.variable, control.filterSource)
            )
                return '当前变量已依赖筛选目标'
            if (control?.optionsVariable) {
                if (
                    control.optionsVariable === control.variable ||
                    !d.variables.some(
                        (v) =>
                            v.id === control.optionsVariable &&
                            v.kind === 'STRING_ARRAY'
                    )
                )
                    return '请选择独立的字符串数组作为选项'
            } else if (control?.optionsSource) {
                if (publishing && !control.optionsProperty)
                    return '请选择生成选项的属性'
                if (
                    control.filterSource &&
                    dependsOn(d, control.optionsSource, control.filterSource)
                )
                    return '选项来源不能依赖筛选目标'
            } else if (publishing && !options.length) return '请添加下拉选项'
            if (
                options.length > 100 ||
                options.some((item) => !item.trim() || item.length > 128)
            )
                return '最多设置 100 项，每项 1 至 128 个字符'
            if (new Set(options).size !== options.length)
                return '请移除重复选项'
        }
    }
    if (w.kind === 'OBJECT_SELECTOR') {
        if (publishing && !w.selection) return '请选择输出对象集合'
        if (
            w.selection &&
            !selectionOptions(d, w).some((v) => v.id === w.selection)
        )
            return '输出集合不能重复写入、引用上游或使用其他对象类型'
    }
    if (w.kind === 'BUTTON_GROUP') {
        if (publishing && !w.buttons?.length) return '请添加按钮'
        const names = new Set<string>()
        for (const button of w.buttons ?? []) {
            const label = button.label.trim()
            if (names.has(label)) return '组内按钮文字不能重复'
            names.add(label)
            if (!label) return '请填写按钮文字'
            if (
                button.disabledWhen &&
                !d.variables.some(
                    (v) => v.kind === 'BOOLEAN' && v.id === button.disabledWhen
                )
            )
                return '请检查按钮禁用条件'
            if (publishing && !button.events.length)
                return '请为“' + button.label + '”添加事件'
        }
    }
    if (
        w.analysis?.filterSource &&
        !chartFilterOptions(d, w).some((v) => v.id === w.analysis?.filterSource)
    )
        return '请选择独立的同类型筛选集合'
    for (const [index, layer] of (w.analysis?.layers ?? []).entries()) {
        const name = '图层 ' + (index + 2)
        if (layer.function) {
            if (
                publishing &&
                (!layer.function.refId || !layer.function.version)
            )
                return name + ' 需要选择已发布的聚合函数'
            continue
        }
        if (
            publishing &&
            (!layer.source ||
                !layer.fields.length ||
                (layer.operator !== 'COUNT' && !layer.measure))
        )
            return name + ' 需要配置来源、分组和度量'
        if (
            layer.filterSource &&
            !chartFilterOptions(d, layer).some(
                (v) => v.id === layer.filterSource
            )
        )
            return name + ' 需要独立的同类型筛选集合'
    }
    if (w.analysis?.series?.length) {
        const metrics = [w.analysis, ...w.analysis.series]
        if (w.fields.length > 1) return '按属性拆分系列时不能添加其他度量'
        if (
            publishing &&
            metrics.some((m) => m.operator !== 'COUNT' && !m.measure)
        )
            return '请为每个系列选择数值属性'
        const keys = metrics
            .filter((m) => m.operator === 'COUNT' || m.measure)
            .map((m) => m.operator + ':' + m.measure)
        if (new Set(keys).size !== keys.length) return '请移除重复的度量'
    }
    if (publishing && ['PIVOT', 'XY', 'PIE'].includes(w.kind)) {
        if (w.analysis?.function)
            return w.analysis.function.refId && w.analysis.function.version
                ? ''
                : '图层 1 需要选择已发布的聚合函数'
        if (!w.fields.length)
            return w.kind === 'PIVOT' ? '请选择行属性' : '请选择分组属性'
        if (
            !w.analysis ||
            (w.analysis.operator !== 'COUNT' && !w.analysis.measure)
        )
            return '请选择数值属性'
    }
    return ''
}
