import {
    configurationIssue,
    usesObjects,
    widgetOptions,
} from './widget-library'
import { stepsFor, usesFunctionVariable } from './events'
import { validateTransforms } from './transforms'
import { requestKey } from '@ontoaxis/web'
import {
    kinds,
    type Definition,
    type Widget,
    type Section,
    type Page,
    type Variable,
} from './api'

export const icons: Record<Widget['kind'], string> = {
    BUTTON: 'mouse-pointer-click',
    BUTTON_GROUP: 'panels-top-left',
    LIST: 'list',
    OBJECT_PICKER: 'list-filter',
    OBJECT_SELECTOR: 'list-checks',
    DROPDOWN: 'chevron-down',
    DATE_PICKER: 'calendar',
    TEXT_INPUT: 'text-cursor-input',
    NUMBER_INPUT: 'hash',
    CHECKBOX: 'square-check',
    PIVOT: 'table-properties',
    XY: 'chart-line',
    PIE: 'chart-pie',
    TABLE: 'table-2',
    DETAIL: 'panel-right',
    FILTER: 'list-filter',
    METRIC: 'hash',
    CHART: 'chart-column',
    GRAPH: 'network',
    TEXT: 'type',
    AGENT: 'bot',
    FUNCTION: 'square-function',
    ACTION: 'zap',
}
export const newId = () => 'w' + requestKey()
export function newWidget(kind: Widget['kind']): Widget {
    return {
        id: newId(),
        name: kinds[kind],
        ...widgetOptions(kind),
        kind,
        source: '',
        fields: [],
        text: '',
        refId: '',
        version: 0,
        bindings: {},
    }
}
export function newSection(name = '分区 1'): Section {
    return { id: newId(), name, columns: 2, widgets: [] }
}
export function newPage(name = '首页'): Page {
    return { id: newId(), name, sections: [newSection()] }
}

export function widgets(d: Definition) {
    return d.pages.flatMap((p) => p.sections.flatMap((s) => s.widgets))
}
export function newObjectSet(
    variables: Variable[],
    typeId: string,
    title: string
): Variable {
    const base = title.slice(0, 90)
    let name = base
    let suffix = 1
    while (variables.some((v) => v.name === name)) name = base + ' ' + ++suffix
    return { id: newId(), name, kind: 'OBJECT_SET', typeId, value: '' }
}

export function references(d: Definition, v: Variable) {
    return [
        ...d.variables.filter(
            (item) =>
                item.transform?.left === v.id || item.transform?.right === v.id
        ),
        ...d.pages
            .flatMap((p) => p.sections)
            .filter(
                (s) =>
                    s.layout?.visibleWhen === v.id ||
                    s.layout?.stateVariable === v.id
            ),
        ...widgets(d).filter(
            (w) =>
                w.source === v.id ||
                w.resultVariable === v.id ||
                (w.kind === 'TEXT' && w.text.includes('{{' + v.id + '}}')) ||
                w.control?.variable === v.id ||
                w.control?.endVariable === v.id ||
                w.control?.optionsSource === v.id ||
                w.control?.optionsVariable === v.id ||
                w.control?.filterSource === v.id ||
                w.analysis?.filterSource === v.id ||
                w.analysis?.layers?.some(
                    (layer) =>
                        layer.source === v.id || layer.filterSource === v.id
                ) ||
                w.selection === v.id ||
                w.buttons?.some((b) => b.disabledWhen === v.id) ||
                stepsFor(w).some((e) =>
                    [e.target, e.source, e.when].includes(v.id)
                ) ||
                usesFunctionVariable(w, v.id, v.kind === 'OBJECT_SET')
        ),
    ]
}
export function isReferenced(
    d: Definition,
    id: string,
    excluded = new Set<string>()
) {
    return d.pages.some((p) =>
        p.sections.some(
            (s) =>
                !excluded.has(s.id) &&
                s.widgets.some((w) => stepsFor(w).some((e) => e.target === id))
        )
    )
}
export function move<T>(items: T[], item: T, delta: number) {
    const from = items.indexOf(item)
    const to = from + delta
    if (from < 0 || to < 0 || to >= items.length) return
    items.splice(from, 1)
    items.splice(to, 0, item)
}

/** 切换类型时丢弃旧属性和目标动作，保留固定值和标量变量。 */
export function setSource(w: Widget, id?: string) {
    w.source = id ?? ''
    w.fields = []
    if (w.analysis) {
        w.analysis.measure = ''
        delete w.analysis.filterSource
        delete w.analysis.series
    }
    if (w.kind === 'OBJECT_SELECTOR') w.selection = ''
    if (w.kind === 'ACTION') {
        w.refId = ''
        w.version = 0
    }
    clearFieldBindings(w.bindings)
    clearFieldBindings(w.analysis?.function?.bindings)
}

export function clearFieldBindings(bindings?: Widget['bindings']) {
    if (!bindings) return
    for (const [key, value] of Object.entries(bindings)) {
        if (value.startsWith('$field.')) delete bindings[key]
    }
}

/** 给出可定位的缺失项，发布时访问资格和引用版本仍由服务端核验。 */
export function validatePublish(d: Definition) {
    if (!widgets(d).length) return '请至少添加一个组件'
    const unbound = d.variables.find(
        (v) => v.kind === 'OBJECT_SET' && !v.typeId
    )
    if (unbound) return '请为变量“' + unbound.name + '”选择对象类型'
    for (const p of d.pages) {
        for (const section of p.sections) {
            for (const w of section.widgets) {
                const where = p.name + ' · ' + section.name + ' · ' + w.name
                if (w.kind === 'BUTTON' && !w.events?.length)
                    return where + ' 需要添加事件'
                const issue = configurationIssue(d, w, true)
                if (issue) return where + ' · ' + issue
                if (w.kind === 'AGENT' && (!w.refId || !w.version))
                    return where + ' 需要选择已发布的助手'
                if (!usesObjects(w.kind)) continue
                if (w.kind !== 'FUNCTION' && !w.analysis?.function && !w.source)
                    return where + ' 需要绑定对象集合'
                if (w.kind === 'CHART' && w.fields.length !== 1)
                    return where + ' 需要选择分组属性'
                if (
                    (w.kind === 'FUNCTION' || w.kind === 'ACTION') &&
                    (!w.refId || !w.version)
                )
                    return where + ' 需要选择已发布的' + kinds[w.kind]
            }
        }
    }
    return ''
}

export function validateDraft(d: Definition) {
    if (!d.name.trim()) return '请输入应用名称'
    if (d.variables.some((v) => !v.name.trim())) return '请填写变量名称'
    if (
        new Set(d.variables.map((v) => v.name.trim())).size !==
        d.variables.length
    )
        return '请为变量设置不同名称'
    if (d.pages.some((p) => !p.name.trim())) return '请填写页面名称'
    if (d.pages.some((p) => p.sections.some((s) => !s.name.trim())))
        return '请填写分区名称'
    if (widgets(d).some((w) => !w.name.trim())) return '请填写组件名称'
    for (const w of widgets(d)) {
        const issue = configurationIssue(d, w, false)
        if (issue) return w.name + ' · ' + issue
    }
    return validateTransforms(d)
}
