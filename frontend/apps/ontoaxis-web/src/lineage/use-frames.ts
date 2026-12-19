import { shallowRef, type ShallowRef } from 'vue'
import { ElMessage } from 'element-plus'
import { colors, modes, limit, type Entry, type Snapshot } from './workflow'
import type { Index } from './graph'
type Frame = { title: string; state: Snapshot }

function coordinate(v: unknown): v is number {
    return typeof v === 'number' && Number.isFinite(v) && Math.abs(v) < 1e7
}
/** 保存的画面均按不可信输入处理，先依据本次接口结果限制资源，再决定能否展示文字。 */
export function restore(
    value: unknown,
    graph: Index,
    requireAll = false
): Frame | undefined {
    if (
        !value ||
        typeof value !== 'object' ||
        !('state' in value) ||
        !('title' in value) ||
        typeof value.title !== 'string'
    )
        return
    const b = value.state
    if (
        !b ||
        typeof b !== 'object' ||
        !('entries' in b) ||
        !Array.isArray(b.entries) ||
        b.entries.length > limit
    )
        return
    const ids = new Set<string>()
    const rows: Entry[] = []
    let restricted = false
    for (const row of b.entries) {
        if (
            !row ||
            typeof row.key !== 'string' ||
            ids.has(row.key) ||
            !coordinate(row.x) ||
            !coordinate(row.y)
        )
            return
        ids.add(row.key)
        const note =
            /^TEXT:[0-9a-f-]{36}$/.test(row.key) && typeof row.note === 'string'
                ? row.note.slice(0, 360)
                : undefined
        if (!note && !graph.has(row.key)) {
            if (requireAll) return
            restricted = true
            continue
        }
        rows.push({
            key: row.key,
            x: row.x,
            y: row.y,
            color: colors.find((c) => c === row.color),
            pin: row.pin === true,
            note,
        })
    }
    const entries = restricted ? rows.filter((row) => !row.note) : rows
    if (!entries.length) return
    const v = 'viewport' in b && b.viewport
    const viewport =
        v &&
        typeof v === 'object' &&
        'x' in v &&
        'y' in v &&
        'zoom' in v &&
        coordinate(v.x) &&
        coordinate(v.y) &&
        coordinate(v.zoom) &&
        v.zoom >= 0.12 &&
        v.zoom <= 1.8
            ? { x: v.x, y: v.y, zoom: v.zoom }
            : undefined
    return {
        title: restricted ? '部分资源不可见' : value.title.slice(0, 50),
        state: {
            entries,
            viewport: restricted ? undefined : viewport,
            width: 'width' in b && b.width === 280 ? 280 : 216,
            mode: modes.find((m) => 'mode' in b && m === b.mode) ?? modes[0],
        },
    }
}
export function useFrames(viewerKey: () => string, graph: ShallowRef<Index>) {
    const frames = shallowRef<Frame[]>([])
    const key = () =>
        'ontoaxis:workflow-lineage:2:' + encodeURIComponent(viewerKey())
    function loadFrames() {
        frames.value = []
        if (!viewerKey()) return
        try {
            const data: unknown = JSON.parse(
                localStorage.getItem(key()) || '[]'
            )
            if (Array.isArray(data))
                frames.value = data
                    .slice(0, 20)
                    .flatMap((f) => restore(f, graph.value) ?? [])
        } catch {
            ElMessage.warning('未能读取本机保存的视图')
        }
    }
    function persist(list: Frame[]) {
        if (!viewerKey()) return
        try {
            if (list.length) localStorage.setItem(key(), JSON.stringify(list))
            else localStorage.removeItem(key())
            frames.value = list
        } catch {
            ElMessage.error('无法保存，请检查浏览器存储空间及权限')
        }
    }
    function save(state: Snapshot) {
        if (!state.entries.length) return
        if (frames.value.length >= 20) {
            ElMessage.warning('本机最多保存 20 帧，请移除不再使用的视图')
            return
        }
        persist([
            ...frames.value,
            { title: '画面 (' + (frames.value.length + 1) + ')', state },
        ])
    }
    function reorder(from: number, to: number) {
        const next = frames.value.slice()
        if (!next[from] || !next[to] || from === to) return
        next.splice(to, 0, ...next.splice(from, 1))
        persist(next)
    }
    return { frames, loadFrames, save, reorder, persist }
}
