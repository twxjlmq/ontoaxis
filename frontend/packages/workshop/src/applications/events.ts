import type { Definition, Variable, Widget, WorkshopEvent } from './api'

export const events = {
    SET: '设置变量值',
    RESET: '重置变量',
    RECOMPUTE: '重新计算变量',
    NAVIGATE: '切换页面',
    OPEN: '打开浮层',
    CLOSE: '关闭浮层',
    TOGGLE: '切换展开状态',
    EXPAND: '展开分区',
    COLLAPSE: '折叠分区',
} satisfies Record<WorkshopEvent['kind'], string>

export const agentOutputPrefix = '$output.'
export function selectionTargets(w: Widget): Array<[string, string]> {
    if (w.kind === 'OBJECT_SELECTOR' && w.selection)
        return [[w.selection, w.id]]
    if (w.kind !== 'AGENT') return []
    return Object.entries(w.bindings)
        .filter(([, expression]) => expression.startsWith(agentOutputPrefix))
        .map(([name, expression]) => [
            expression.slice(agentOutputPrefix.length),
            w.id + ':' + name,
        ])
}
export function usesFunctionVariable(w: Widget, id: string, objectSet = false) {
    const key = (objectSet ? '$set.' : '$var.') + id
    return (
        Object.values(w.bindings).includes(key) ||
        [w.analysis, ...(w.analysis?.layers ?? [])].some(
            (layer) =>
                layer?.function &&
                Object.values(layer.function.bindings).includes(key)
        )
    )
}
export function functionInput(d: Definition, v: Variable) {
    return d.pages.some((p) =>
        p.sections.some((s) =>
            s.widgets.some(
                (w) => w.kind !== 'AGENT' && usesFunctionVariable(w, v.id)
            )
        )
    )
}
export function isWritable(d: Definition, v: Variable) {
    return !v.transform && !functionInput(d, v)
}

export function targets(d: Definition, kind: WorkshopEvent['kind']) {
    switch (kind) {
        case 'SET':
            return d.variables.filter(
                (v) => v.kind !== 'OBJECT_SET' && isWritable(d, v)
            )
        case 'RESET':
            return d.variables.filter(
                (v) => v.kind === 'OBJECT_SET' || isWritable(d, v)
            )
        case 'RECOMPUTE':
            return d.variables.filter(
                (v) => v.kind === 'OBJECT_SET' || v.transform
            )
        case 'NAVIGATE':
            return d.pages
        default:
            return d.pages.flatMap((p) =>
                p.sections
                    .filter((s) => {
                        const l = s.layout
                        if (!l) return false
                        if (l.mode !== 'INLINE')
                            return ['OPEN', 'CLOSE', 'TOGGLE'].includes(kind)
                        return (
                            l.collapsible &&
                            ['EXPAND', 'COLLAPSE', 'TOGGLE'].includes(kind)
                        )
                    })
                    .map((s) => ({ id: s.id, name: p.name + ' · ' + s.name }))
            )
    }
}
export function sources(d: Definition, target: string) {
    const variable = d.variables.find((v) => v.id === target)
    return d.variables.filter(
        (v) => v.kind === variable?.kind && v.kind !== 'OBJECT_SET'
    )
}

export function stepsFor(w: Widget) {
    return w.buttons?.flatMap((b) => b.events) ?? w.events ?? []
}

export function validateEvents(d: Definition, w: Widget): string {
    if (w.resultVariable) {
        const variable = d.variables.find((v) => v.id === w.resultVariable)
        if (
            (w.kind !== 'FUNCTION' && w.kind !== 'AGENT') ||
            (w.kind === 'AGENT' &&
                (variable?.kind !== 'STRING' ||
                    usesFunctionVariable(w, w.resultVariable))) ||
            !variable ||
            !['NUMBER', 'STRING', 'BOOLEAN'].includes(variable.kind) ||
            !isWritable(d, variable)
        )
            return '请选择有效的函数结果变量'
    }
    if (!w.buttons) return validateSteps(d, w.events ?? [])
    for (const button of w.buttons) {
        const reason = validateSteps(d, button.events)
        if (reason) return button.label + ' · ' + reason
    }
    return ''
}

function validateSteps(d: Definition, steps: WorkshopEvent[]): string {
    for (const [i, step] of steps.entries()) {
        const title = '事件 ' + (i + 1)
        if (!targets(d, step.kind).some((t) => t.id === step.target))
            return title + ' 需要选择有效目标'
        if (
            step.kind === 'SET' &&
            !sources(d, step.target).some((v) => v.id === step.source)
        )
            return title + ' 需要选择来源变量'
        if (
            step.when &&
            !d.variables.some((v) => v.kind === 'BOOLEAN' && v.id === step.when)
        )
            return title + ' 的条件已失效'
    }
    return ''
}
