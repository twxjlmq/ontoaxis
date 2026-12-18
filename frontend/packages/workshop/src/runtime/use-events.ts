import { computed, ref, shallowReactive } from 'vue'
import { calculate } from '../applications/transforms'
import { isWritable } from '../applications/events'
import type { Definition, Section, Widget } from '../applications/api'

// 运行中的赋值不修改应用定义，退出预览即丢弃。
export function useEvents(
    definition: () => Definition | undefined,
    reload: (id: string, reset: boolean) => void
) {
    const pageId = ref<string>()
    const overrides = shallowReactive(new Map<string, string>())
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
    function controlVariable(widget: Widget) {
        const d = definition()
        const variable = d?.variables.find(
            (v) => v.id === widget.control?.variable
        )
        if (!d || !variable || !isWritable(d, variable)) return
        const kind =
            widget.kind === 'CHECKBOX'
                ? 'BOOLEAN'
                : widget.kind === 'NUMBER_INPUT'
                  ? 'NUMBER'
                  : 'STRING'
        if (variable.kind === kind) return variable
    }
    // 先写入当前运行会话，再触发一次用户事件。程序赋值、重置和回填均不递归触发。
    function change(widget: Widget, value: string) {
        const variable = controlVariable(widget)
        if (!variable || values.value[variable.id] === value) return
        overrides.set(variable.id, value)
        execute(widget)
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
                    const value = read(step.source)
                    if (value !== undefined && v && !v.transform)
                        overrides.set(id, value)
                    break
                }
                case 'RESET':
                case 'RECOMPUTE':
                    if (v?.kind === 'OBJECT_SET')
                        reload(id, step.kind === 'RESET')
                    else if (step.kind === 'RESET') overrides.delete(id)
                    else if (v?.transform) revision.value++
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
        values,
        visible,
        active,
        setActive,
        execute,
        controlVariable,
        change,
    }
}
