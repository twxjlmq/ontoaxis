import {
    layout,
    kinds,
    label,
    status,
    endpoint,
    evaluationState,
    type Direction,
    type Index,
    type Vertex,
} from './graph'
import { measure, usageMode, type DisplayBoard } from './use-workflow-usage'
import type { Resource } from './api'
export const limit = 150
export const colors = [
    'primary',
    'success',
    'warning',
    'danger',
    'info',
] as const
export const modes = [
    '资源类型',
    '本体状态',
    '版本差异',
    '评估通过率',
    '模型请求',
    'Token 用量',
    '自定义颜色',
] as const
export const layouts = {
    hierarchy: '层级布局',
    cluster: '聚类层级布局',
    grid: '网格布局',
    horizontal: '水平布局',
    vertical: '垂直布局',
}
export type Arrangement = keyof typeof layouts
export type Shade = (typeof colors)[number]
export type Mode = (typeof modes)[number]
export interface Point {
    x: number
    y: number
}
export interface Entry extends Point {
    key: string
    note?: string
    color?: Shade
    pin?: boolean
}
export interface Board {
    entries: Entry[]
    mode: Mode
    width: number
}
export type Snapshot = Board & { viewport?: Point & { zoom: number } }
export function empty(): Board {
    return { entries: [], mode: '资源类型', width: 216 }
}
export function noteVertex(row: Entry): Vertex {
    return {
        key: row.key,
        resource: {
            kind: 'TEXT',
            id: row.key,
            name: row.note ?? '',
            inputs: [],
            version: 0,
            status: '',
        },
        up: [],
        down: [],
    }
}
export function category(v: Vertex, board: DisplayBoard) {
    const mode = board.mode
    if (usageMode(mode))
        return ['AGENT', 'AI_LOGIC'].includes(v.resource.kind)
            ? measure(board, v.key).bucket
            : '不适用'
    const r = v.resource
    if (mode === '本体状态') return status(r.status)
    if (mode === '版本差异')
        return v.up.some((e) => e.mismatch)
            ? '引用版本不同'
            : v.up.some((e) => e.input.version || e.input.kind === 'MODEL')
              ? '已对齐'
              : '无固定版本'
    if (mode === '评估通过率') {
        return (
            (
                {
                    passed: '全部通过',
                    partial: '部分通过',
                    failed: '均未通过',
                    missing: '无可见评估',
                    pending: '待运行',
                } as Record<string, string>
            )[evaluationState(v)] || '非评估资源'
        )
    }
    return label(r.kind)
}
export function groups(v: Vertex, g: Index, direction: Direction) {
    const grouped = new Map<string, Set<string>>()
    for (const e of v[direction]) {
        if (e.potential) continue
        const key = endpoint(e, direction),
            kind = g.get(key)?.resource.kind
        if (!kind || key === v.key) continue
        if (!grouped.has(kind)) grouped.set(kind, new Set())
        grouped.get(kind)?.add(key)
    }
    return [...grouped].map(([kind, keys]) => ({
        kind,
        keys: [...keys],
        direction,
    }))
}
export function nativePath(r: Resource) {
    const id = encodeURIComponent(r.id)
    const paths: Record<string, string> = {
        DATASET: '/dataset/definitions?datasetId=' + id,
        PIPELINE: '/pipeline/flows/design/' + id,
        WORKSHOP: '/workshop/apps/design/' + id,
        AUTOMATION: '/automation/rules/design/' + id,
        FUNCTION: '/logic/functions/design/' + id,
    }
    return Object.hasOwn(paths, r.kind) ? paths[r.kind] : undefined
}
export function arrange(
    g: Index,
    b: Board,
    mode: Arrangement,
    selection: string[] = []
): Board {
    const range = new Set(selection)
    const items = b.entries.filter(
        (row) => !row.note && (!range.size || range.has(row.key))
    )
    if (!items.length) return b
    const visible = new Set(items.map((i) => i.key))
    const width = b.width + 98
    const origin = {
        x: Math.min(...items.map((i) => i.x)),
        y: Math.min(...items.map((i) => i.y)),
    }
    const positions = new Map<string, Point>()
    if (mode === 'hierarchy' || mode === 'cluster') {
        const defaults = layout(g, items[0].key, visible)
        const columns = new Map<number, string[]>()
        for (const [key, p] of defaults) {
            if (!columns.has(p.x)) columns.set(p.x, [])
            columns.get(p.x)?.push(key)
        }
        let col = 0
        for (const [, ids] of [...columns].sort(([a], [b]) => a - b)) {
            const kind = (id: string) => g.get(id)?.resource.kind || ''
            if (mode === 'cluster')
                ids.sort((a, b) => kind(a).localeCompare(kind(b)))
            let gap = 0
            ids.forEach((key, i) => {
                if (
                    mode === 'cluster' &&
                    i > 0 &&
                    kind(key) !== kind(ids[i - 1])
                )
                    gap += 54
                positions.set(key, {
                    x: col * width,
                    y: (i - (ids.length - 1) / 2) * 138 + gap,
                })
            })
            col++
        }
    } else {
        const count =
            mode === 'horizontal'
                ? items.length
                : mode === 'vertical'
                  ? 1
                  : Math.ceil(Math.sqrt(items.length))
        items.forEach((row, i) =>
            positions.set(row.key, {
                x: (i % count) * width,
                y: Math.floor(i / count) * 138,
            })
        )
    }
    const dy =
        origin.y - Math.min(...Array.from(positions.values(), (p) => p.y))
    return {
        ...b,
        entries: b.entries.map((row) => {
            const p = positions.get(row.key)
            return p ? { ...row, x: p.x + origin.x, y: p.y + dy } : row
        }),
    }
}

export const shadeNames = {
    primary: '蓝色',
    success: '绿色',
    warning: '橙色',
    danger: '红色',
    info: '灰色',
}
export function swatch(v: Vertex, b: DisplayBoard) {
    const cat = category(v, b)
    const palette: Record<string, Shade> = {
        '0': 'success',
        '1–10': 'primary',
        '11–100': 'warning',
        '> 100': 'danger',
        '1–1,000': 'primary',
        '1,001–10,000': 'warning',
        '> 10,000': 'danger',
        部分上报: 'warning',
        全部通过: 'success',
        部分通过: 'warning',
        均未通过: 'danger',
        待运行: 'primary',
        引用版本不同: 'warning',
        已对齐: 'success',
        已弃用: 'danger',
        使用中: 'success',
        已发布: 'success',
        失败: 'danger',
        异常: 'danger',
        实验中: 'warning',
        已启用: 'success',
        就绪: 'success',
    }
    let color: Shade = 'info'
    if (b.mode === '自定义颜色' || v.resource.kind === 'TEXT')
        color = b.entries.find((e) => e.key === v.key)?.color ?? 'info'
    else if (b.mode === '资源类型')
        return (
            'hsl(' +
            ((Object.keys(kinds).indexOf(v.resource.kind) * 137 + 214) % 360) +
            ' 64% 48%)'
        )
    else if (Object.hasOwn(palette, cat)) color = palette[cat]
    return 'var(--el-color-' + color + ')'
}
