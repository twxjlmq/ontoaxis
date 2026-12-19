import { ref, shallowRef, computed, onScopeDispose, watch, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import { fetchGraph } from './api'
import {
    indexGraph,
    keyOf,
    endpoint,
    traverse,
    type Index,
    type Direction,
} from './graph'
import {
    arrange,
    empty,
    limit,
    noteVertex,
    type Arrangement,
    type Board,
    type Point,
    type Entry,
    type Snapshot,
} from './workflow'
import { useFrames } from './use-frames'
import type LineageCanvas from './lineage-canvas.vue'

export function useWorkflow() {
    const route = useRoute()
    const source = shallowRef<Index>(new Map())
    const canvas = shallowRef<InstanceType<typeof LineageCanvas>>()
    const board = shallowRef(empty()),
        selection = ref<string[]>([])
    const graph = computed(() => {
        const g = new Map(source.value)
        for (const row of board.value.entries)
            if (row.note) g.set(row.key, noteVertex(row))
        return g
    })
    const visible = computed(
        () => new Set(board.value.entries.map((row) => row.key))
    )
    const vertices = computed(() =>
        selection.value.flatMap((k) => graph.value.get(k) ?? [])
    )
    const resources = computed(() =>
        vertices.value
            .filter((v) => v.resource.kind !== 'TEXT')
            .map((v) => v.resource)
    )
    const active = computed(() => vertices.value.at(-1))
    const before = shallowRef<Board[]>([]),
        after = shallowRef<Board[]>([])
    const loading = ref(false),
        error = ref(''),
        truncated = ref(false)
    const viewerKey = ref('')
    const shots = useFrames(() => viewerKey.value, source),
        playing = ref(-1)
    const panel = ref<'search' | 'details' | 'frames' | ''>('details')
    const workshop = ref('')
    const target = computed(() =>
        keyOf({
            kind: String(route.query.kind || ''),
            id: String(route.query.id || ''),
        })
    )

    function select(keys: string[], show = false) {
        selection.value = [...new Set(keys)].filter((k) => visible.value.has(k))
        if (show) panel.value = 'details'
    }
    function click(key: string, append: boolean) {
        const ids = selection.value
        select(
            !append
                ? [key]
                : ids.includes(key)
                  ? ids.filter((k) => k !== key)
                  : [...ids, key],
            true
        )
    }
    function change(next: Board, keys = selection.value, fit = true) {
        if (next === board.value) return
        before.value = [...before.value.slice(-39), board.value]
        after.value = []
        apply(next, keys, fit)
    }
    function apply(next: Board, keys: string[], fit: boolean) {
        board.value = next
        select(keys)
        if (!visible.value.has(workshop.value)) workshop.value = ''
        if (fit) void nextTick(() => canvas.value?.fit())
    }
    function undo(redo = false) {
        const [from, to] = redo ? [after, before] : [before, after]
        const last = from.value.at(-1)
        if (!last) return
        to.value = [...to.value, board.value]
        from.value = from.value.slice(0, -1)
        apply(last, selection.value, true)
    }
    function addRows(b: Board, keys: string[]) {
        const existing = new Set(b.entries.map((row) => row.key))
        const added = [...new Set(keys)].filter(
            (k) => source.value.has(k) && !existing.has(k)
        )
        const room = limit - b.entries.length
        if (added.length > room)
            ElMessage.warning('画布最多显示 150 个节点，请移出部分节点再添加')
        if (!room || !added.length) return b
        const entries = b.entries.concat(
            added.slice(0, room).map((key) => ({ key, x: 0, y: 0 }))
        )
        return arrange(graph.value, { ...b, entries }, 'hierarchy')
    }
    function focus(key: string, reset = false) {
        const v = source.value.get(key)
        if (!v) return
        const keys = [
            key,
            ...v.up.map((e) => e.source),
            ...v.down.map((e) => e.target),
        ]
        const b = addRows({ ...board.value, entries: [] }, keys)
        if (reset) apply(b, [key], true)
        else change(b, [key])
        panel.value = 'details'
    }
    function add(keys: string[]) {
        const next = addRows(board.value, keys)
        if (next === board.value) void canvas.value?.fit(keys)
        else change(next)
        select([...selection.value, ...keys])
    }
    function remove(keys = selection.value) {
        if (!keys.length) return
        const drop = new Set(keys)
        const entries = board.value.entries.filter((row) => !drop.has(row.key))
        change({ ...board.value, entries })
        if (!entries.length) panel.value = 'search'
    }
    function toggle(key: string, keys: string[]) {
        if (keys.every((k) => visible.value.has(k))) remove(keys)
        else {
            const expanded = addRows(board.value, keys)
            change(expanded, [key])
        }
    }
    function related(direction: Direction, all = false) {
        const ids = new Set<string>()
        for (const v of vertices.value) {
            if (all)
                for (const k of traverse(graph.value, v.key, direction).keys())
                    ids.add(k)
            else for (const e of v[direction]) ids.add(endpoint(e, direction))
        }
        for (const key of selection.value) ids.delete(key)
        return [...ids]
    }
    function expand(direction: Direction, move = false, all = false) {
        const keys = related(direction, all)
        if (!keys.length) return
        const expanded = addRows(board.value, keys)
        change(expanded)
        if (move) select(keys, true)
    }
    function layout(mode: Arrangement, all = false) {
        const subset = all || selection.value.length < 2 ? [] : selection.value
        const arranged = arrange(graph.value, board.value, mode, subset)
        change(arranged)
    }
    function update(
        keys: string[],
        props: Partial<Pick<Entry, 'color' | 'pin' | 'note'>>
    ) {
        change(
            {
                ...board.value,
                entries: board.value.entries.map((e) =>
                    keys.includes(e.key) ? { ...e, ...props } : e
                ),
            },
            selection.value,
            false
        )
    }
    function move(points: Map<string, Point>) {
        change(
            {
                ...board.value,
                entries: board.value.entries.map((e) => ({
                    ...e,
                    ...points.get(e.key),
                })),
            },
            selection.value,
            false
        )
    }
    function text(note: string) {
        if (board.value.entries.length >= limit) {
            ElMessage.warning('画布最多显示 150 个节点')
            return
        }
        const key = 'TEXT:' + crypto.randomUUID()
        const y = Math.min(...board.value.entries.map((e) => e.y), 0) - 158
        change(
            {
                ...board.value,
                entries: [...board.value.entries, { key, note, x: 0, y }],
            },
            [key]
        )
    }
    function showFrame(frame: Snapshot, play = -1) {
        playing.value = play
        if (play < 0) change({ ...frame }, [], !frame.viewport)
        else apply({ ...frame }, [], !frame.viewport)
        const viewport = frame.viewport
        if (viewport) void nextTick(() => canvas.value?.viewport(viewport))
    }
    function step(n: number) {
        const frame = shots.frames.value[n]
        if (!frame) return
        if (playing.value < 0) {
            before.value = [...before.value.slice(-39), board.value]
            after.value = []
        }
        showFrame(frame.state, n)
    }
    function save() {
        if (!viewerKey.value) return
        shots.save({ ...board.value, viewport: canvas.value?.viewport() })
        panel.value = 'frames'
    }
    let request: AbortController | undefined
    async function load() {
        request?.abort()
        const next = (request = new AbortController())
        source.value = new Map()
        viewerKey.value = ''
        shots.frames.value = []
        playing.value = -1
        panel.value = 'details'
        workshop.value = ''
        before.value = []
        after.value = []
        selection.value = []
        board.value = empty()
        truncated.value = false
        loading.value = true
        error.value = ''
        try {
            const data = await fetchGraph(next.signal)
            if (next.signal.aborted) return
            source.value = indexGraph(data.nodes)
            viewerKey.value = data.viewerKey?.trim() || ''
            shots.loadFrames()
            truncated.value = data.truncated
            const first =
                data.nodes.find((r) => r.kind === 'OBJECT') || data.nodes[0]
            if (first)
                focus(
                    source.value.has(target.value)
                        ? target.value
                        : keyOf(first),
                    true
                )
        } catch (err) {
            if (!next.signal.aborted) error.value = failureMessage(err)
        } finally {
            if (!next.signal.aborted) loading.value = false
        }
    }
    void load()
    watch(target, (key) => focus(key))
    onScopeDispose(() => request?.abort())
    return {
        canvas,
        graph,
        source,
        visible,
        board,
        selection,
        vertices,
        active,
        resources,
        panel,
        workshop,
        before,
        after,
        loading,
        error,
        truncated,
        target,
        playing,
        viewerKey,
        shots,
        load,
        change,
        select,
        click,
        add,
        focus,
        toggle,
        remove,
        related,
        expand,
        layout,
        move,
        update,
        text,
        save,
        showFrame,
        step,
        undo,
    }
}
export type Workflow = ReturnType<typeof useWorkflow>
