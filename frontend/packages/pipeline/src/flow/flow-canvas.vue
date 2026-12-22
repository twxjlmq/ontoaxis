<template>
    <div
        ref="root"
        class="ont-flow-canvas"
        @dragover.prevent
        @drop.prevent="drop">
        <vue-flow
            :key="rules.length ? 'graph' : 'empty'"
            v-model:nodes="visual"
            v-model:edges="edges"
            :nodes-draggable="editable"
            :pan-on-drag="!boxSelect"
            :selection-on-drag="boxSelect"
            @pane-click="emit('select', '')"
            @selection-change="groupSelected($event.nodes)"
            @selection-end="finishSelection"
            :nodes-connectable="editable"
            :delete-key-code="null"
            :min-zoom="0.16"
            :max-zoom="1.8"
            v-bind="flowAttribution"
            :fit-view-options="fitOptions"
            fit-view
            @init="instance = $event"
            @node-click="emit('select', $event.node.id)"
            @node-drag-stop="moved"
            :edges-reconnectable="editable"
            @reconnect="connect($event.connection, $event.edge)"
            @edge-double-click="disconnect($event.edge)"
            @connect="connect($event)">
            <background
                :gap="20"
                color="var(--el-border-color-dark)" />
            <template #node-rule="{ data }">
                <el-popover
                    :disabled="data.rule.kind !== 'OUTPUT' || !$slots.outputs"
                    :persistent="false"
                    trigger="contextmenu"
                    placement="bottom-start"
                    :width="265">
                    <template #reference>
                        <div
                            class="ont-step"
                            :class="{
                                active:
                                    selected === data.rule.id ||
                                    group.includes(data.rule.id),
                            }"
                            :data-kind="data.rule.kind">
                            <handle
                                v-if="data.rule.kind !== 'SOURCE'"
                                type="target"
                                :position="Position.Left" />
                            <span class="ont-chip">
                                <ont-icon
                                    :name="
                                        'lucide:' + meta(data.rule.kind).icon
                                    " />
                            </span>
                            <button
                                type="button"
                                :title="
                                    nodeTitle(data.rule) +
                                    (hint(data.rule)
                                        ? ' · ' + hint(data.rule)
                                        : '')
                                "
                                @keydown.enter.prevent="
                                    emit('select', data.rule.id)
                                ">
                                <b>{{ nodeTitle(data.rule) }}</b>
                                <small>{{ hint(data.rule) }}</small>
                            </button>
                            <span
                                v-if="problem(data.rule)"
                                :title="problem(data.rule)"
                                class="ont-warning">
                                <ont-icon
                                    name="lucide:circle-exclamation-point" />
                            </span>
                            <template v-if="data.rule.kind === 'SPLIT'">
                                <handle
                                    v-for="branch in ['true', 'false']"
                                    :id="branch"
                                    :key="branch"
                                    type="source"
                                    :aria-label="branch"
                                    :position="Position.Right"
                                    :style="{
                                        top: branch === 'true' ? '25%' : '75%',
                                    }">
                                    <span class="ont-branch">
                                        {{ branch === 'true' ? 'T' : 'F' }}
                                    </span>
                                </handle>
                            </template>
                            <handle
                                v-else-if="data.rule.kind !== 'OUTPUT'"
                                type="source"
                                :position="Position.Right" />
                        </div>
                    </template>
                    <slot
                        v-if="data.rule.kind === 'OUTPUT'"
                        :output-id="data.rule.id"
                        name="outputs" />
                </el-popover>
            </template>
            <node-action-toolbar
                v-if="$slots.actions"
                :ids="group.length ? group : [selected]">
                <slot name="actions" />
            </node-action-toolbar>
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
                        @click="fit">
                        <ont-icon name="lucide:maximize" />
                    </el-button>
                </div>
            </panel>
        </vue-flow>
        <div
            v-if="!rules.length"
            class="ont-no-input">
            <ont-icon name="lucide:workflow" />
            <strong>
                {{ editable ? '从一张原始表开始' : '暂无节点' }}
            </strong>
            <el-button
                v-if="editable && canAddInput"
                type="primary"
                plain
                @click="emit('add')">
                添加输入
            </el-button>
        </div>
    </div>
</template>
<script lang="ts" setup>
import { shallowRef, watch, nextTick, useTemplateRef } from 'vue'
import { ElButton, ElPopover } from 'element-plus'
import { flowAttribution, OntIcon } from '@ontoaxis/ui'
import {
    VueFlow,
    Background,
    Handle,
    Position,
    MarkerType,
    Panel,
    type Node,
    type Edge,
    type Connection,
    type NodeDragEvent,
    type VueFlowInstance,
} from '@xyflow/vue'
import '@xyflow/vue/style.css'
import type { Rule } from './api'
import NodeActionToolbar from './node-action-toolbar.vue'
import {
    problem,
    meta,
    hint,
    nodeTitle,
    canInput,
    inputCount,
    sourceId,
    port,
} from './rules'

const { rules, selected, editable, group } = defineProps<{
    rules: Rule[]
    selected: string
    editable: boolean
    boxSelect: boolean
    group: string[]
    canAddInput: boolean
}>()
const emit = defineEmits<{
    select: [id: string]
    group: [ids: string[]]
    change: [nodes: Rule[]]
    add: []
    place: [x: number, y: number]
    warn: [reason: string]
}>()
function groupSelected(nodes: Node[]) {
    if (nodes.length > 1 || (group.length && nodes.length !== group.length))
        emit(
            'group',
            nodes.map((n) => n.id)
        )
}
async function finishSelection() {
    await nextTick()
    emit(
        'group',
        visual.value.filter((n) => n.selected).map((n) => n.id)
    )
}
type Visual = Node<{ rule: Rule }, 'rule'>
const visual = shallowRef<Visual[]>([])
const edges = shallowRef<Edge[]>([])
const instance = shallowRef<VueFlowInstance<Visual>>()
const root = useTemplateRef<HTMLDivElement>('root')
const fitOptions = { padding: 24, maxZoom: 1 }
function fit() {
    void instance.value?.fitView(fitOptions)
}
// 优先沿用相邻节点的位置；不在当前可视范围时改为视口中心，避免添加后跳回图的起点。
function visiblePosition(preferred?: { x: number; y: number }) {
    const flow = instance.value
    if (!root.value || !flow) return preferred
    const bounds = root.value.getBoundingClientRect()
    if (preferred) {
        const point = flow.flowToScreenPosition(preferred)
        const zoom = flow.getViewport().zoom
        if (
            point.x >= bounds.left &&
            point.y >= bounds.top &&
            point.x + 220 * zoom <= bounds.right &&
            point.y + 80 * zoom <= bounds.bottom
        )
            return preferred
    }
    const center = flow.screenToFlowPosition({
        x: bounds.left + bounds.width / 2,
        y: bounds.top + bounds.height / 2,
    })
    return {
        x: Math.round(center.x - 110),
        y: Math.round(center.y - 40),
    }
}
defineExpose({ fit, visiblePosition, deleteSelectedEdges })
// 面板开合和分隔条拖动保留用户的平移及缩放，只有图结构变化和显式操作重新适配。
function drop(event: DragEvent) {
    if (!editable || !instance.value) return
    const point = instance.value.screenToFlowPosition({
        x: event.clientX,
        y: event.clientY,
    })
    emit('place', Math.round(point.x - 110), Math.round(point.y - 36))
}

function links() {
    return rules.flatMap((rule) =>
        rule.inputs.map((input, i) => ({
            id: input + '>' + rule.id + ':' + i,
            source: sourceId(input),
            sourceHandle: input.split(':')[1] ?? null,
            target: rule.id,
            data: { index: i },
            label: rule.kind === 'JOIN' ? (i === 0 ? '左' : '右') : undefined,
            markerEnd: { type: MarkerType.ArrowClosed },
            style: {
                stroke: 'var(--el-color-primary-light-3)',
                strokeWidth: 2,
            },
        }))
    )
}

watch(
    () => rules,
    (nodes) => {
        // 保留 Vue Flow 已测量的尺寸和端口，编辑参数时无须重新挂载每个节点。
        const existing = new Map(visual.value.map((node) => [node.id, node]))
        visual.value = nodes.map((rule) => ({
            ...existing.get(rule.id),
            id: rule.id,
            type: 'rule',
            position: { x: rule.x, y: rule.y },
            data: { rule },
            ariaLabel: nodeTitle(rule) + ' · ' + hint(rule),
        }))
        edges.value = links()
        const added = nodes.filter((node) => !existing.has(node.id))
        if (existing.size && added.length)
            void nextTick(() => {
                // 先测量新增节点的端口，避免在首次尺寸通知中重新订阅同一个节点。
                instance.value?.updateNodeInternals(
                    added.map((node) => node.id)
                )
            })
    },
    { immediate: true }
)

function moved({ nodes }: NodeDragEvent) {
    if (!editable) return
    const positions = new Map(nodes.map((n) => [n.id, n.position]))
    emit(
        'change',
        rules.map((rule) => {
            const pos = positions.get(rule.id)
            return pos
                ? { ...rule, x: Math.round(pos.x), y: Math.round(pos.y) }
                : rule
        })
    )
}

function withoutLink(edge: Edge) {
    return rules.map((rule) =>
        rule.id !== edge.target
            ? rule
            : {
                  ...rule,
                  inputs: rule.inputs.filter((_, i) => i !== edge.data?.index),
              }
    )
}
function disconnect(edge: Edge) {
    if (!editable) return
    emit('change', withoutLink(edge))
    emit('select', edge.target)
}
function deleteSelectedEdges() {
    if (!editable) return false
    const selectedEdges = edges.value.filter((edge) => edge.selected)
    if (!selectedEdges.length) return false
    const removed = new Map<string, Set<number>>()
    for (const edge of selectedEdges) {
        const index = edge.data?.index
        if (typeof index !== 'number') continue
        const indexes = removed.get(edge.target) ?? new Set<number>()
        indexes.add(index)
        removed.set(edge.target, indexes)
    }
    emit(
        'change',
        rules.map((rule) => {
            const indexes = removed.get(rule.id)
            return indexes
                ? {
                      ...rule,
                      inputs: rule.inputs.filter((_, i) => !indexes.has(i)),
                  }
                : rule
        })
    )
    emit('select', selectedEdges.at(-1)!.target)
    return true
}
function connect(link: Connection, previous?: Edge) {
    const graph = previous ? withoutLink(previous) : rules
    const target = graph.find((n) => n.id === link.target),
        source = graph.find((n) => n.id === link.source)
    if (!editable || !target || !source) return
    const input = port(source, link.sourceHandle ?? 'true')
    if (target.kind === 'SOURCE' || !canInput(graph, target, source))
        emit('warn', '不能连接自己或下游节点。')
    else if (
        target.inputs.length >= inputCount(target.kind) ||
        (target.kind !== 'JOIN' && target.inputs.includes(input))
    )
        emit('warn', '输入已连接，请在节点配置中更换上游。')
    else {
        const inputs = [...target.inputs]
        const index =
            previous?.target === target.id ? previous.data?.index : undefined
        inputs.splice(
            typeof index === 'number' ? index : inputs.length,
            0,
            input
        )
        emit(
            'change',
            graph.map((n) => (n !== target ? n : { ...target, inputs }))
        )
        emit('select', target.id)
    }
    // 连接仅由业务图确定，撤销画布库默认创建的临时边。
    void nextTick(() => {
        edges.value = links()
    })
}
</script>
<style scoped>
.ont-flow-canvas {
    --xy-background-color: var(--el-fill-color-lighter);
    position: relative;
    min-width: 0;
    min-height: 0;
    overflow: hidden;
    background: var(--el-fill-color-lighter);
    --xy-handle-background-color: var(--el-color-primary);
    --xy-handle-border-color: var(--el-bg-color);
    --xy-edge-label-background-color: var(--el-bg-color);
    --xy-edge-label-color: var(--el-text-color-primary);
}
.ont-flow-canvas :deep(.vue-flow__edge.selected .vue-flow__edge-path) {
    stroke: var(--el-color-primary) !important;
    stroke-width: 3px !important;
}
.ont-step {
    display: flex;
    align-items: center;
    padding: 11px 12px;
    gap: 10px;
    width: 220px;
    box-sizing: border-box;
    position: relative;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color);
    border-radius: 5px;
    box-shadow: var(--el-box-shadow-lighter);
}
.ont-step[data-kind='OUTPUT'] {
    border-left: 3px solid var(--el-color-primary);
}
.ont-step[data-kind='SOURCE'] {
    border-left: 3px solid var(--el-color-success);
}
.ont-step.active {
    border-color: var(--el-color-primary);
    box-shadow: 0 0 0 3px var(--el-color-primary-light-8);
}
.ont-chip {
    display: grid;
    place-items: center;
    flex: none;
    width: 34px;
    height: 34px;
    font-size: 18px;
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
    border-radius: 4px;
}
.ont-step[data-kind='SOURCE'] .ont-chip {
    color: var(--el-color-success);
    background: var(--el-color-success-light-9);
}
.ont-step[data-kind='OUTPUT'] .ont-chip {
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
.ont-branch {
    position: absolute;
    right: 10px;
    top: 50%;
    transform: translateY(-50%);
    font-size: 11px;
    color: var(--el-text-color-secondary);
    pointer-events: none;
}
.ont-step[data-kind='SPLIT'] {
    padding-right: 24px;
}
.ont-step button {
    display: grid;
    align-content: center;
    gap: 5px;
    text-align: left;
    min-width: 0;
    min-height: 54px;
    cursor: inherit;
    border: 0;
    padding: 0;
    background: none;
    color: var(--el-text-color-primary);
    font: inherit;
}
.ont-step b {
    display: -webkit-box;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    overflow: hidden;
    overflow-wrap: anywhere;
    line-height: 1.35;
}
.ont-step small {
    color: var(--el-text-color-secondary);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 12px;
}
.ont-warning {
    margin-left: auto;
    color: var(--el-color-warning);
}
.ont-zoom {
    display: flex;
    padding: 3px;
    gap: 2px;
    border-radius: 8px;
    background: var(--el-bg-color);
    box-shadow: var(--el-box-shadow-light);
}
.ont-zoom button {
    margin: 0;
    padding: 8px;
}
.ont-no-input {
    position: absolute;
    inset: 0;
    display: grid;
    align-content: center;
    justify-items: center;
    gap: 16px;
    pointer-events: none;
    color: var(--el-text-color-regular);
}
.ont-no-input > i {
    font-size: 34px;
    color: var(--el-color-primary);
}
.ont-no-input button {
    pointer-events: auto;
}
</style>
