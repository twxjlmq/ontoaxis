import type { ExecutionSpan } from './api'

export const resourceKinds = new Map([
    ['WORKSHOP', 'Workshop'],
    ['ACTION', '动作'],
    ['AUTOMATION', '自动化'],
    ['FUNCTION', 'Logic 函数'],
    ['AI_LOGIC', 'AIP Logic'],
    ['AGENT', '助手'],
    ['MODEL', '模型'],
])
export const stateLabels = new Map([
    ['SUCCEEDED', '成功'],
    ['FAILED', '失败'],
    ['RUNNING', '运行中'],
])
export function stateType(value: string) {
    return value === 'FAILED'
        ? 'danger'
        : value === 'SUCCEEDED'
          ? 'success'
          : 'info'
}
export function displayName(s: ExecutionSpan) {
    return s.name || resourceKinds.get(s.kind) || s.kind
}
const dateTime = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'short',
    timeStyle: 'medium',
    hour12: false,
    timeZone: 'Asia/Shanghai',
})
export function displayTime(value: string) {
    return dateTime.format(Date.parse(value))
}

/** 只按后端给出的父段标识连线。权限收窄、截断后缺失父段时仍展示允许访问的子段。 */
export function traceTree(spans: ExecutionSpan[]) {
    const ordered = [...spans].sort(
        (a, b) => Date.parse(a.startedAt) - Date.parse(b.startedAt)
    )
    const byId = new Map(ordered.map((s) => [s.id, s]))
    const children = new Map<string, ExecutionSpan[]>()
    for (const s of ordered) {
        const key = byId.has(s.parentId) ? s.parentId : ''
        const group = children.get(key)
        if (group) group.push(s)
        else children.set(key, [s])
    }
    const origin = Date.parse(ordered[0]?.startedAt ?? '')
    const duration = ordered.reduce(
        (max, s) =>
            Math.max(max, Date.parse(s.startedAt) - origin + s.elapsedMs),
        0
    )
    const rows: {
        span: ExecutionSpan
        depth: number
        offset: number
        hasChildren: boolean
    }[] = []
    const stack = (children.get('') ?? [])
        .map((span) => ({ span, depth: 0 }))
        .reverse()
    while (stack.length) {
        const row = stack.pop()
        if (!row) break
        const next = children.get(row.span.id)
        rows.push({
            ...row,
            offset: Date.parse(row.span.startedAt) - origin,
            hasChildren: Boolean(next?.length),
        })
        if (next)
            for (const span of [...next].reverse())
                stack.push({ span, depth: row.depth + 1 })
    }
    return { rows, byId, duration }
}

export const views = {
    history: '执行历史',
    chains: '全链路',
    logs: '服务日志',
    performance: '性能分析',
}
export type ObservationModeKey = keyof typeof views
