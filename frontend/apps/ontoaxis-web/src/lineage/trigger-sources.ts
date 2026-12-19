import { keyOf, type Index, type Vertex, type Relation } from './graph'

/** 条件可能由写入动作满足，不能当成已发生的调用或正式输入依赖。 */
export function triggerSources(graph: Index, automation: Vertex) {
    if (automation.resource.kind !== 'AUTOMATION') return []
    return (automation.resource.potentialTriggers ?? []).flatMap((input) => {
        const action = graph.get(keyOf(input))
        if (
            !action ||
            action.resource.kind !== 'ACTION' ||
            (input.version > 0 && input.version !== action.resource.version)
        )
            return []
        return [{ action, input }]
    })
}

/** 只增强画布上的可见节点，不参与影响分析、属性统计或保存图。 */
export function triggerOverlay(graph: Index, visible: Set<string>) {
    const result = new Map(graph)
    for (const key of visible) {
        const v = graph.get(key)
        if (!v) continue
        for (const { action, input } of triggerSources(graph, v)) {
            if (!visible.has(action.key)) continue
            const source = result.get(action.key)
            const target = result.get(key)
            if (!source || !target) continue
            const edge: Relation = {
                source: action.key,
                target: key,
                input,
                mismatch: false,
                potential: true,
                key: 'potential:' + action.key + '>' + key,
            }
            result.set(action.key, { ...source, down: [...source.down, edge] })
            result.set(key, { ...target, up: [...target.up, edge] })
        }
    }
    return result
}
