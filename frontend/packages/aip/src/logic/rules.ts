import type { Block, Definition } from './api'
export type Kind = Block['kind']
export interface ResourceStatus {
    issue: string
    title: string
    setNames: Map<string, string>
    unresolvedSet: boolean
}
export const identifier = /^[A-Za-z_][A-Za-z0-9_]{0,63}$/
export const conditionKeys = {
    test: '比较变量',
    yes: '相等时返回',
    no: '否则返回',
}
export function variables(d: Definition, end = d.blocks.length) {
    return [...d.inputs, ...d.blocks.slice(0, end).map((b) => b.name)]
}
export function external(b: Block) {
    return b.kind === 'LLM' || b.kind === 'AGENT'
}
export function uses(b: Block, name: string) {
    return Object.values(b.bindings).includes(name)
}
export function rename(d: Definition, key: string, name: string) {
    const i = d.inputs.indexOf(key)
    if (i !== -1) d.inputs[i] = name
    for (const b of d.blocks) {
        if (b.name === key) b.name = name
        if (uses(b, key))
            b.bindings = Object.fromEntries(
                Object.entries(b.bindings).map(([k, v]) => [
                    b.kind === 'LLM' && k === key ? name : k,
                    v === key ? name : v,
                ])
            )
    }
    if (d.output === key) d.output = name
}
export function validate(d: Definition) {
    if (!d.name.trim()) return '请填写函数名称。'
    const names = variables(d)
    if (
        new Set(names).size !== names.length ||
        names.some((n) => !identifier.test(n))
    )
        return '输入和步骤名称应为不重复的英文标识符。'
    if (!d.blocks.length) return '请添加至少一个步骤。'
    if (d.blocks.filter(external).length > 4)
        return '最多可使用四个模型或助手步骤。'
    for (const [i, b] of d.blocks.entries()) {
        const available = variables(d, i)
        if (Object.values(b.bindings).some((v) => !available.includes(v)))
            return b.name + ' 引用了不可用的变量。'
        if (
            b.kind === 'CONDITION' &&
            Object.keys(conditionKeys).some((k) => !b.bindings[k])
        )
            return '请补全 ' + b.name + ' 的条件。'
        if (b.kind === 'VARIABLE' || b.kind === 'CONDITION') continue
        if (!b.resourceId) return '请为 ' + b.name + ' 选择资源。'
        if (b.kind === 'LLM' && (!b.model || !b.prompt.trim()))
            return '请为 ' + b.name + ' 选择模型并填写指令。'
        if (b.kind === 'AGENT' && !b.bindings.question)
            return '请为 ' + b.name + ' 绑定问题。'
    }
    if (!names.includes(d.output)) return '请选择输出变量。'
    if (d.outputType === 'EDITS' && !d.blocks.some((b) => b.kind === 'ACTION'))
        return '输出本体编辑需要至少一个应用动作步骤。'
    return ''
}
