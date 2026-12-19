import type { Input, Resource } from './api'

export const kinds: Record<string, string> = {
    MODEL: '语言模型',
    EVAL_SUITE: '独立评估集',
    TEXT: '文本',
    SOURCE: '数据源',
    TABLE: '原始表',
    PIPELINE: 'Pipeline',
    DATASET: '数据集',
    OBJECT: '对象类型',
    SYNC: '同步运行',
    LINK: '关联类型',
    ACTION: '动作类型',
    SET: '对象集合',
    FUNCTION: 'Logic 函数',
    AUTOMATION: '自动化',
    WORKSHOP: 'Workshop 应用',
    AGENT: 'AIP 助手',
    AI_LOGIC: 'AIP Logic',
    AGENT_EVAL: '助手评估集',
    AI_LOGIC_EVAL: '函数评估集',
}
const icons: Record<string, string> = {
    MODEL: 'cpu',
    EVAL_SUITE: 'flask-conical',
    TEXT: 'type',
    SOURCE: 'database',
    TABLE: 'table-2',
    PIPELINE: 'workflow',
    DATASET: 'layers',
    OBJECT: 'box',
    SYNC: 'refresh-cw',
    LINK: 'link-2',
    ACTION: 'zap',
    SET: 'boxes',
    FUNCTION: 'square-function',
    AUTOMATION: 'bot',
    WORKSHOP: 'panels-top-left',
    AGENT: 'message-square-text',
    AI_LOGIC: 'brain-circuit',
    AGENT_EVAL: 'flask-conical',
    AI_LOGIC_EVAL: 'flask-conical',
}
const statuses: Record<string, string> = {
    ACTIVE: '使用中',
    PAUSED: '已暂停',
    INACTIVE: '未启用',
    EXPERIMENTAL: '实验中',
    DEPRECATED: '已弃用',
    PUBLISHED: '已发布',
    DRAFT: '草稿',
    STATIC: '静态集合',
    DYNAMIC: '动态集合',
    SUCCEEDED: '成功',
    SUCCESS: '成功',
    FAILED: '失败',
    RUNNING: '运行中',
    CANCELLED: '已取消',
    PENDING: '等待中',
    ENABLED: '已启用',
    DISABLED: '已停用',
    READY: '就绪',
    ERROR: '异常',
}
function describe(values: Record<string, string>, code: string) {
    return Object.hasOwn(values, code) ? values[code] : code
}
export function icon(kind: string) {
    return 'lucide:' + (Object.hasOwn(icons, kind) ? icons[kind] : 'file')
}
export function label(kind: string) {
    return describe(kinds, kind)
}
export function status(value: string) {
    return describe(statuses, value) || '未标记'
}
export function keyOf(node: Pick<Resource, 'kind' | 'id'>) {
    return node.kind + ':' + node.id
}
export interface Relation {
    key: string
    source: string
    target: string
    input: Input
    mismatch: boolean
    potential?: boolean
}
export type Direction = 'up' | 'down'
export type Vertex = {
    key: string
    resource: Resource
    up: Relation[]
    down: Relation[]
    suite?: Resource
}
export type Index = Map<string, Vertex>
export function indexGraph(nodes: Resource[]): Index {
    const index: Index = new Map()
    for (const resource of nodes) {
        const key = keyOf(resource)
        index.set(key, { key, resource, up: [], down: [] })
    }
    for (const vertex of index.values()) {
        if (vertex.resource.kind === 'EVAL_SUITE')
            vertex.suite = vertex.resource
        vertex.resource.inputs.forEach((input, position) => {
            const source = index.get(keyOf(input))
            // 仅在两端都可见时绘制边和引用说明。
            if (!source) return
            const edge = {
                key: vertex.key + '#' + position,
                source: source.key,
                target: vertex.key,
                input,
                mismatch:
                    (input.kind === 'MODEL' || input.version > 0) &&
                    input.version !== source.resource.version,
            }
            // 套件与被测资源同标识。评估函数和样本集合也可指向套件，但不共享被测资源的通过率。
            const suite = vertex.resource
            if (
                suite.evaluation &&
                suite.kind === source.resource.kind + '_EVAL' &&
                suite.id === source.resource.id
            ) {
                source.suite = vertex.suite = suite
            }
            vertex.up.push(edge)
            source.down.push(edge)
        })
    }
    return index
}
export function evaluationState(vertex: Vertex) {
    const summary = vertex.suite?.evaluation
    if (!summary)
        return ['AI_LOGIC', 'AGENT'].includes(vertex.resource.kind)
            ? 'missing'
            : ''
    if (!summary.runId) return 'pending'
    if (summary.passed === summary.total) return 'passed'
    return summary.passed ? 'partial' : 'failed'
}
export function evaluationLabel(vertex: Vertex) {
    const summary = vertex.suite?.evaluation
    if (!summary) return evaluationState(vertex) ? '无可见评估' : ''
    if (!summary.runId) return '待运行'
    return Math.round((summary.passed * 1000) / summary.total) / 10 + '%'
}
export function endpoint(edge: Relation, direction: Direction) {
    return direction === 'up' ? edge.source : edge.target
}
/** 从当前资源沿一种方向遍历。每个节点记录最少跳数，避免自关联和闭环重复计数。 */
export function traverse(graph: Index, start: string, direction: Direction) {
    const depth = new Map<string, number>([[start, 0]])
    for (const [key, level] of depth) {
        for (const edge of graph.get(key)?.[direction] || []) {
            if (edge.mismatch) continue
            const next = endpoint(edge, direction)
            if (!depth.has(next)) depth.set(next, level + 1)
        }
    }
    depth.delete(start)
    return depth
}
/** 以定位资源为中心分层。只对画布上的连通子图布局。 */
export function layout(graph: Index, root: string, visible: Set<string>) {
    const layers = new Map<string, number>()
    const seeds = new Set(visible.has(root) ? [root, ...visible] : visible)
    // 从文件搜索单独添加的节点不一定与根连通。逐个布局其余分量。
    for (const seed of seeds) {
        if (layers.has(seed)) continue
        layers.set(seed, 0)
        const pending = new Set([seed])
        for (const key of pending) {
            const vertex = graph.get(key)
            if (!vertex) continue
            for (const direction of ['up', 'down'] as const) {
                for (const edge of vertex[direction]) {
                    const next = endpoint(edge, direction)
                    if (!visible.has(next) || layers.has(next)) continue
                    layers.set(
                        next,
                        (layers.get(key) ?? 0) + (direction === 'up' ? -1 : 1)
                    )
                    pending.add(next)
                }
            }
        }
    }
    const columns = new Map<number, string[]>()
    for (const [key, x] of layers) {
        if (!columns.has(x)) columns.set(x, [])
        columns.get(x)?.push(key)
    }
    const positions = new Map<string, { x: number; y: number }>()
    for (const [x, keys] of columns) {
        keys.forEach((key, i) =>
            positions.set(key, {
                x: x * 292,
                y: (i - (keys.length - 1) / 2) * 120,
            })
        )
    }
    return positions
}
