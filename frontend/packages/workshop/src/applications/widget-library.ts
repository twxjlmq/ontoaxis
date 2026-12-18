import type {
    Analysis,
    Definition,
    Variable,
    Widget,
    WidgetButton,
} from './api'
import { isWritable } from './events'

type Kind = Widget['kind']
const controlTypes: Partial<Record<Kind, Variable['kind']>> = {
    TEXT_INPUT: 'STRING',
    NUMBER_INPUT: 'NUMBER',
    CHECKBOX: 'BOOLEAN',
    DATE_PICKER: 'STRING',
    DROPDOWN: 'STRING',
}

export function controlType(kind: Kind) {
    return controlTypes[kind]
}

export function usesObjects(kind: Kind) {
    return (
        !controlType(kind) && !['TEXT', 'BUTTON', 'BUTTON_GROUP'].includes(kind)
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

export function variableOptions(d: Definition, kind: Kind) {
    return d.variables.filter(
        (v) => v.kind === controlType(kind) && isWritable(d, v)
    )
}

// 每个输出集合只允许一个写入者。沿选择器和集合转换反向追溯，禁止间接写回自己的来源。
export function selectionOptions(d: Definition, w: Widget) {
    const variables = new Map(d.variables.map((v) => [v.id, v]))
    const source = variables.get(w.source)
    if (!source?.typeId) return []
    const writers = new Map<string, string>()
    for (const p of d.pages)
        for (const s of p.sections)
            for (const item of s.widgets) {
                if (item.id !== w.id && item.selection)
                    writers.set(item.selection, item.source)
            }
    const upstream = new Set<string>()
    function visit(id: string) {
        if (!id || upstream.has(id)) return
        upstream.add(id)
        const t = variables.get(id)?.transform
        if (t) {
            visit(t.left)
            visit(t.right)
        }
        const writer = writers.get(id)
        if (writer) visit(writer)
    }
    visit(w.source)
    return d.variables.filter(
        (v) =>
            v.kind === 'OBJECT_SET' &&
            v.typeId === source.typeId &&
            !v.transform &&
            !upstream.has(v.id) &&
            !writers.has(v.id)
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
            !variableOptions(d, w.kind).some((v) => v.id === control.variable)
        )
            return '请选择可写的同类型变量'
        if (publishing && !control?.variable) return '请选择输出变量'
        if (w.kind === 'DROPDOWN') {
            const options = control?.options ?? []
            if (publishing && !options.length) return '请添加下拉选项'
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
    if (publishing && ['PIVOT', 'XY', 'PIE'].includes(w.kind)) {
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
