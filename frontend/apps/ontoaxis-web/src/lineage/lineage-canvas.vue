<template>
    <div class="ont-canvas">
        <vue-flow
            v-model:nodes="nodes"
            v-model:edges="edges"
            :nodes-connectable="false"
            :edges-reconnectable="false"
            :delete-key-code="null"
            :min-zoom="0.12"
            :max-zoom="1.8"
            v-bind="flowAttribution"
            :fit-view-options="fitOptions"
            fit-view
            @init="instance = $event"
            @node-click="
                emit(
                    'select',
                    $event.node.id,
                    $event.event.ctrlKey ||
                        $event.event.metaKey ||
                        $event.event.shiftKey
                )
            "
            @node-double-click="emit('inspect', $event.node.id)"
            @node-context-menu="context($event.node.id, $event.event)"
            @pane-click="emit('group', [])"
            :selection-on-drag="box"
            :pan-on-drag="!box"
            :nodes-draggable="!playing"
            @selection-end="selectionEnd"
            @selection-drag-stop="moved"
            @node-drag-stop="moved">
            <background
                :gap="20"
                color="var(--el-border-color)" />
            <template #node-resource="{ data }">
                <workflow-node
                    v-if="board"
                    :data="data"
                    :board="board"
                    :access-colors="accessColors"
                    :graph="graph"
                    :visible="visible"
                    :selected="selection?.includes(data.key)"
                    :matching="matches.has(data.key)"
                    :filtered="filtered"
                    :playing="playing"
                    @toggle="emit('toggle', data.key, $event)" />
                <div
                    v-else
                    class="ont-resource"
                    :class="{
                        selected: data.key === selected,
                        matching: matches.has(data.key),
                        dim:
                            filtered &&
                            !matches.has(data.key) &&
                            data.key !== selected,
                    }"
                    :title="data.resource.name"
                    :data-kind="data.resource.kind"
                    :data-eval="colorByEvals ? evaluationState(data) : ''">
                    <handle
                        v-if="data.up.length"
                        type="target"
                        :position="Position.Left" />
                    <div class="ont-node-kind">
                        <ont-icon :name="icon(data.resource.kind)" />
                        <span>{{ label(data.resource.kind) }}</span>
                        <small v-if="colorByEvals && evaluationLabel(data)">
                            {{ evaluationLabel(data) }}
                        </small>
                        <small v-else-if="data.resource.version">
                            V{{ data.resource.version }}
                        </small>
                    </div>
                    <strong>{{ data.resource.name }}</strong>
                    <handle
                        v-if="data.down.length"
                        type="source"
                        :position="Position.Right" />
                </div>
            </template>
            <panel position="bottom-right">
                <div class="ont-zoom">
                    <el-button
                        text
                        aria-label="缩小画布"
                        @click="instance?.zoomOut()">
                        <ont-icon name="lucide:minus" />
                    </el-button>
                    <el-button
                        text
                        aria-label="放大画布"
                        @click="instance?.zoomIn()">
                        <ont-icon name="lucide:plus" />
                    </el-button>
                    <el-button
                        text
                        aria-label="适应画布"
                        @click="fit()">
                        <ont-icon name="lucide:maximize" />
                    </el-button>
                </div>
            </panel>
        </vue-flow>
    </div>
</template>
<script lang="ts" setup>
import { shallowRef, watch, nextTick } from 'vue'
import { ElButton } from 'element-plus'
import { flowAttribution, OntIcon } from '@ontoaxis/ui'
import {
    VueFlow,
    Background,
    Panel,
    Handle,
    Position,
    MarkerType,
    type VueFlowInstance,
    type Edge,
    type NodeDragEvent,
    type Node,
} from '@xyflow/vue'
import '@xyflow/vue/style.css'
import {
    layout,
    icon,
    label,
    evaluationState,
    evaluationLabel,
    type Index,
    type Vertex,
} from './graph'
import type { Board, Point, Snapshot } from './workflow'
import WorkflowNode from './workflow-node.vue'
const props = defineProps<{
    accessColors?: Map<string, string>
    board?: Board
    selection?: string[]
    box?: boolean
    playing?: boolean
    graph: Index
    root: string
    selected: string
    visible: Set<string>
    matches: Set<string>
    filtered: boolean
    colorByEvals: boolean
}>()
const emit = defineEmits<{
    select: [key: string, append: boolean]
    group: [keys: string[]]
    inspect: [key: string]
    context: [key: string, point: Point]
    toggle: [key: string, keys: string[]]
    move: [points: Map<string, Point>]
}>()
function context(key: string, event: MouseEvent | TouchEvent) {
    if (!props.board || !(event instanceof MouseEvent)) return
    event.preventDefault()
    emit('context', key, { x: event.clientX, y: event.clientY })
}
function moved(e: NodeDragEvent) {
    if (!props.board) return
    emit(
        'move',
        new Map(
            e.nodes.map((n) => [n.id, { x: n.position.x, y: n.position.y }])
        )
    )
}
async function selectionEnd() {
    if (!props.board) return
    await nextTick()
    emit(
        'group',
        nodes.value.filter((n) => n.selected).map((n) => n.id)
    )
}

type Visual = Node<Vertex, 'resource'>
const nodes = shallowRef<Visual[]>([]),
    edges = shallowRef<Edge[]>([]),
    instance = shallowRef<VueFlowInstance<Visual>>()
const cardWidth = 204
const cardHeight = 68
const portRadius = 4

// 卡片端口位于左右边线中点。首帧提供位置，避免测量节点时重新注册尺寸监听。
function ports(
    vertex: Vertex,
    width: number,
    height: number
): Visual['handles'] {
    const handles: NonNullable<Visual['handles']> = []
    const bounds = {
        width: 2 * portRadius,
        height: 2 * portRadius,
        y: height / 2 - portRadius,
    }
    if (vertex.up.length)
        handles.push({
            ...bounds,
            type: 'target',
            position: Position.Left,
            x: -portRadius,
        })
    if (vertex.down.length)
        handles.push({
            ...bounds,
            type: 'source',
            position: Position.Right,
            x: width - portRadius,
        })
    return handles
}
const fitOptions = { padding: props.board ? 22 : 0.12, maxZoom: 1 }
function fit(ids?: string[]) {
    void instance.value?.fitView({
        ...fitOptions,
        nodes: ids?.map((id) => ({ id })),
    })
}
function viewport(point?: Snapshot['viewport']) {
    if (point) void instance.value?.setViewport(point)
    return instance.value?.getViewport()
}
defineExpose({ fit, viewport })
watch(
    () => props.selection,
    (keys) => {
        if (keys)
            nodes.value = nodes.value.map((n) => ({
                ...n,
                selected: keys.includes(n.id),
            }))
    }
)
watch(
    () => [props.graph, props.root, props.visible, props.board],
    () => {
        const positions = props.board
            ? new Map(
                  props.board.entries.map((row) => [
                      row.key,
                      { x: row.x, y: row.y },
                  ])
              )
            : layout(props.graph, props.root, props.visible)
        const width = props.board?.width ?? cardWidth
        const height = props.board ? 98 : cardHeight
        const nextNodes: Visual[] = [],
            nextEdges: Edge[] = []
        for (const [key, position] of positions) {
            const vertex = props.graph.get(key)
            if (!vertex) continue
            nextNodes.push({
                id: key,
                type: 'resource',
                width,
                height,
                selected: props.selection?.includes(key),
                handles: ports(vertex, width, height),
                data: vertex,
                position,
                ariaLabel:
                    label(vertex.resource.kind) + ' ' + vertex.resource.name,
            })
            const seen = new Set<string>()
            const possible = new Set(
                vertex.up.filter((e) => e.potential).map((e) => e.source)
            )
            const mismatches = new Set(
                vertex.up
                    .filter((edge) => edge.mismatch)
                    .map((edge) => edge.source)
            )
            for (const edge of vertex.up) {
                if (!positions.has(edge.source) || seen.has(edge.source))
                    continue
                seen.add(edge.source)
                const mismatch = mismatches.has(edge.source)
                const potential = possible.has(edge.source) && !mismatch
                const stroke = potential
                    ? '#9964db'
                    : mismatch
                      ? 'var(--el-color-warning)'
                      : 'var(--el-color-primary-light-3)'
                nextEdges.push({
                    id: edge.key,
                    ...(potential
                        ? {
                              type: 'smoothstep',
                              label: '潜在触发',
                              ariaLabel: '潜在触发源',
                              labelStyle: {
                                  fill: 'var(--el-text-color-regular)',
                              },
                              labelBgStyle: { fill: 'var(--el-bg-color)' },
                          }
                        : {}),
                    source: edge.source,
                    target: key,
                    markerEnd: { type: MarkerType.ArrowClosed, color: stroke },
                    style: {
                        stroke,
                        strokeWidth: 2,
                        ...(mismatch || potential
                            ? { strokeDasharray: '6 4' }
                            : {}),
                    },
                })
            }
        }
        nodes.value = nextNodes
        edges.value = nextEdges
        if (instance.value && !props.board) void nextTick(fit)
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-canvas {
    height: 100%;
    min-height: 0;
    background: var(--el-fill-color-lighter);
}
.ont-resource {
    display: grid;
    gap: 6px;
    width: 100%;
    height: 100%;
    padding: 12px;
    box-sizing: border-box;
    position: relative;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color);
    border-radius: var(--el-border-radius-base);
    box-shadow: var(--el-box-shadow-lighter);
    cursor: grab;
    color: var(--el-text-color-primary);
    --accent: var(--el-color-primary);
}
.ont-resource[data-kind='SOURCE'],
.ont-resource[data-kind='DATASET'],
.ont-resource[data-kind='TABLE'] {
    --accent: var(--el-color-success);
}
.ont-resource[data-kind='FUNCTION'],
.ont-resource[data-kind='ACTION'],
.ont-resource[data-kind='AUTOMATION'] {
    --accent: var(--el-color-warning);
}
.ont-resource.selected {
    outline: 2px solid var(--el-color-primary);
}
.ont-resource.matching {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
.ont-resource[data-eval='passed'] {
    --accent: var(--el-color-success);
    background: var(--el-color-success-light-9);
    border-color: var(--accent);
}
.ont-resource[data-eval='partial'] {
    --accent: var(--el-color-warning);
    background: var(--el-color-warning-light-9);
    border-color: var(--accent);
}
.ont-resource[data-eval='failed'] {
    --accent: var(--el-color-danger);
    background: var(--el-color-danger-light-9);
    border-color: var(--accent);
}
.ont-resource[data-eval='pending'] {
    border-style: dashed;
    border-color: var(--el-color-primary);
}
.ont-resource[data-eval='missing'] {
    --accent: var(--el-color-info);
    background: var(--el-fill-color-light);
}
.ont-resource.dim {
    opacity: 0.5;
}
.ont-resource strong {
    font-size: 14px;
    line-height: 20px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    min-width: 0;
}
.ont-node-kind {
    font-size: 12px;
    line-height: 16px;
    color: var(--el-text-color-secondary);
    display: flex;
    align-items: center;
    gap: 8px;
}
.ont-node-kind .el-icon {
    color: var(--accent);
    font-size: 16px;
}
.ont-node-kind small {
    margin-left: auto;
}
.ont-zoom {
    display: flex;
    background: var(--el-bg-color-overlay);
    border-radius: var(--el-border-radius-base);
    box-shadow: var(--el-box-shadow-light);
}
.ont-zoom .el-button {
    margin: 0;
}
</style>
