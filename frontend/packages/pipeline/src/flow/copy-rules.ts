import type { Rule } from './api'
import type { Expression } from './transform-functions'
import { createRule, sourceId } from './rules'

// 同一次粘贴使用同一组新标识。外部依赖保留原引用，避免无意改变查询含义。
export function copyRules(nodes: Rule[], copied: Rule[]) {
    const ids = new Map(
        copied.map((rule) => [rule.id, createRule(rule.kind, []).id])
    )
    const parameters = new Map<string, string>()
    const reserved = new Set(
        [...nodes, ...copied].flatMap(
            (rule) => rule.parameters?.map((p) => p.name) ?? []
        )
    )
    for (const node of copied) {
        for (const param of node.parameters ?? []) {
            let index = 2
            const prefix = param.name.slice(0, 58)
            let name = prefix + '_' + index
            while (reserved.has(name)) name = prefix + '_' + ++index
            parameters.set(param.name, name)
            reserved.add(name)
        }
    }
    function remap(ref: string) {
        const source = sourceId(ref)
        return (ids.get(source) ?? source) + ref.slice(source.length)
    }
    function expression(expr: Expression): Expression {
        const { op, value } = expr
        if (op === 'REUSE' && value) return { ...expr, value: remap(value) }
        if (op === 'PARAMETER' && value)
            return { ...expr, value: parameters.get(value) ?? value }
        return { ...expr, args: expr.args?.map(expression) }
    }
    const clones: Rule[] = []
    const labels = new Set(
        nodes.filter((n) => n.kind === 'OUTPUT').map((n) => n.label)
    )
    for (const node of copied) {
        const inputs = node.inputs
            .filter(
                (input) =>
                    ids.has(sourceId(input)) ||
                    nodes.some((n) => n.id === sourceId(input))
            )
            .map(remap)
        let y = node.y + 104
        while (
            [...nodes, ...clones].some(
                (n) => Math.abs(n.y - y) < 90 && Math.abs(n.x - node.x) < 210
            )
        )
            y += 104
        let label = node.label
        if (node.kind === 'OUTPUT') {
            const title = (label || '输出').slice(0, 90) + ' 副本'
            let i = 2
            label = title
            while (labels.has(label)) label = title + ' ' + i++
            labels.add(label)
        }
        clones.push({
            ...node,
            id: remap(node.id),
            inputs,
            y,
            label,
            parameters: node.parameters?.map((param) => ({
                ...param,
                name: parameters.get(param.name) ?? param.name,
            })),
            steps: node.steps?.map((step) => ({
                ...step,
                field:
                    step.kind === 'REUSE' && step.field
                        ? remap(step.field)
                        : step.field,
                expression: step.expression
                    ? expression(step.expression)
                    : undefined,
            })),
        })
    }
    return clones
}
