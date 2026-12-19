import { computed, ref, shallowReactive } from 'vue'
import { calculate } from '../applications/transforms'
import { isWritable } from '../applications/events'
import { variableOptions } from '../applications/widget-library'
import type { Definition, Section, Widget } from '../applications/api'

// 运行中的赋值不修改应用定义，退出预览即丢弃。
export function useEvents(
    definition: () => Definition | undefined,
    reload: (id: string, reset: boolean) => void
) {
    const pageId = ref<string>()
    const overrides = shallowReactive(new Map<string, string>())
    const arrays = shallowReactive(new Map<string, string[]>())
    const toggles = shallowReactive(new Map<string, boolean>())
    const revision = ref(0)
    const values = computed(() => {
        // 主动重算与输入变化都使缓存失效，同一轮同步事件只在最后触发渲染。
        void revision.value
        return calculate(
            definition()?.variables ?? [],
            Object.fromEntries(overrides)
        )
    })
    function visible(section: Section) {
        const condition = section.layout?.visibleWhen
        return !condition || values.value[condition] === 'true'
    }
    function active(section: Section) {
        const layout = section.layout
        if (layout?.stateVariable)
            return values.value[layout.stateVariable] === 'true'
        return toggles.get(section.id) ?? layout?.collapsed ?? false
    }
    function setActive(section: Section, value: boolean) {
        const variable = section.layout?.stateVariable
        if (variable) overrides.set(variable, String(value))
        else toggles.set(section.id, value)
    }
    function arrayValue(id: string): string[] {
        return (
            arrays.get(id) ??
            definition()?.variables.find((v) => v.id === id)?.values ??
            []
        )
    }
    function controlVariable(widget: Widget) {
        const d = definition()
        const c = widget.control
        if (!d || !c) return
        const choices = variableOptions(d, widget.kind, c.multiple)
        if (
            c.range &&
            (c.endVariable === c.variable ||
                !choices.some((v) => v.id === c.endVariable))
        )
            return
        return choices.find((v) => v.id === c.variable)
    }
    // 将起止日期作为一次输入处理，所有输出就绪后再执行事件。
    function change(widget: Widget, value: string | string[]) {
        const variable = controlVariable(widget)
        if (!variable) return
        const id = variable.id
        const current = values.value
        if (variable.kind === 'STRING_ARRAY') {
            if (!Array.isArray(value) || value.length > 100) return
            const previous = arrayValue(id)
            if (
                previous.length === value.length &&
                previous.every((v, i) => v === value[i])
            )
                return
            arrays.set(id, [...value])
        } else if (widget.control?.range) {
            const end = widget.control.endVariable
            if (!end || !Array.isArray(value) || value.length !== 2) return
            if (current[id] === value[0] && current[end] === value[1]) return
            overrides.set(id, value[0])
            overrides.set(end, value[1])
        } else {
            if (typeof value !== 'string' || current[id] === value) return
            overrides.set(id, value)
        }
        execute(widget)
    }
    function completeFunction(
        widget: Widget,
        result: { type: string; value: string }
    ) {
        if (widget.resultVariable) {
            const app = definition()
            const variable = app?.variables.find(
                (v) => v.id === widget.resultVariable
            )
            if (
                !app ||
                !variable ||
                !['STRING', 'NUMBER', 'BOOLEAN'].includes(result.type) ||
                variable.kind !== result.type ||
                !isWritable(app, variable)
            )
                return false
            overrides.set(variable.id, result.value)
        }
        execute(widget)
        return true
    }
    function execute(widget: Pick<Widget, 'events'>) {
        const d = definition()
        if (!d || !widget.events?.length) return
        // 同一组事件内直接赋值立即可见，派生值沿用触发时的快照。
        const snapshot = values.value
        function read(id: string) {
            const variable = d?.variables.find((v) => v.id === id)
            if (!variable) return
            return variable.transform
                ? snapshot[id]
                : (overrides.get(id) ?? variable.value)
        }
        for (const step of widget.events) {
            if (step.when && read(step.when) !== 'true') continue
            const id = step.target
            const v = d.variables.find((item) => item.id === id)
            switch (step.kind) {
                case 'SET': {
                    if (v?.kind === 'STRING_ARRAY') {
                        arrays.set(id, [...arrayValue(step.source)])
                        break
                    }
                    const value = read(step.source)
                    if (value !== undefined && v && !v.transform)
                        overrides.set(id, value)
                    break
                }
                case 'RESET':
                case 'RECOMPUTE':
                    if (v?.kind === 'OBJECT_SET')
                        reload(id, step.kind === 'RESET')
                    else if (step.kind === 'RESET') {
                        arrays.delete(id)
                        overrides.delete(id)
                    } else if (v?.transform) revision.value++
                    break
                case 'NAVIGATE':
                    pageId.value = id
                    break
                default: {
                    const section = d.pages
                        .flatMap((p) => p.sections)
                        .find((s) => s.id === id)
                    if (section)
                        setActive(
                            section,
                            step.kind === 'TOGGLE'
                                ? !active(section)
                                : step.kind === 'OPEN' ||
                                      step.kind === 'COLLAPSE'
                        )
                }
            }
        }
    }
    return {
        pageId,
        arrayValue,
        values,
        visible,
        active,
        setActive,
        execute,
        completeFunction,
        controlVariable,
        change,
    }
}
