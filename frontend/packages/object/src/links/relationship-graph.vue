<template>
    <div
        class="ont-graph"
        ref="container"
        @fullscreenchange="fullscreen = documentIsFullscreen()">
        <div
            ref="viewport"
            class="ont-viewport">
            <vue-flow
                v-model:nodes="nodes"
                v-model:edges="edges"
                fit-view
                :fit-view-options="options"
                v-bind="flowAttribution"
                :nodes-connectable="false"
                :nodes-draggable="true"
                :delete-key-code="null"
                :min-zoom="0.12"
                :max-zoom="2"
                @init="flow = $event">
                <background
                    :gap="20"
                    color="var(--el-border-color-dark)" />
                <template #node-object="{ data }">
                    <div class="ont-node">
                        <handle
                            type="target"
                            :position="Position.Left" />
                        <button
                            :title="data.object.title"
                            type="button"
                            :aria-pressed="
                                inspect
                                    ? selected?.id === data.object.id
                                    : undefined
                            "
                            @click="select(data.object)">
                            <ont-icon name="lucide:box" />
                            <span>{{ data.object.title }}</span>
                        </button>
                        <handle
                            type="source"
                            :position="Position.Right" />
                    </div>
                </template>
                <panel position="bottom-right">
                    <el-button-group>
                        <el-button
                            aria-label="缩小"
                            @click="flow?.zoomOut()">
                            −
                        </el-button>
                        <el-button
                            aria-label="放大"
                            @click="flow?.zoomIn()">
                            +
                        </el-button>
                        <el-button
                            aria-label="适应视图"
                            @click="flow?.fitView(options)">
                            <ont-icon name="lucide:scan" />
                        </el-button>
                        <el-button
                            v-if="fullscreenAvailable"
                            :aria-label="fullscreen ? '退出全屏' : '全屏'"
                            @click="toggleFullscreen">
                            <ont-icon
                                :name="
                                    fullscreen
                                        ? 'lucide:minimize'
                                        : 'lucide:maximize'
                                " />
                        </el-button>
                    </el-button-group>
                </panel>
            </vue-flow>
        </div>
        <node-inspector
            v-if="inspect && selected"
            :id="selected.id"
            :type-id="selected.typeId"
            :origin="selected.id === paths[0]?.nodes[0]?.id"
            @close="selected = undefined"
            @open="openSelection" />
    </div>
</template>
<script setup lang="ts">
import { shallowRef, ref, watch, nextTick } from 'vue'
import { ElButtonGroup, ElButton, ElMessage } from 'element-plus'
import { flowAttribution, OntIcon } from '@ontoaxis/ui'
import {
    VueFlow,
    Background,
    Handle,
    Position,
    Panel,
    MarkerType,
    type Node,
    type Edge,
    type VueFlowInstance,
} from '@xyflow/vue'
import '@xyflow/vue/style.css'
import type { PathResult } from './api'
import NodeInspector from './node-inspector.vue'
type Step = PathResult['paths'][number]
type Visual = Node<{ object: Step['nodes'][number] }, 'object'>
const { paths, inspect } = defineProps<{
    inspect?: boolean
    paths: (Step & { labels: string[] })[]
}>()
const emit = defineEmits<{ open: [id: string, typeId: string] }>()
const nodes = shallowRef<Visual[]>([]),
    edges = shallowRef<Edge[]>([]),
    flow = shallowRef<VueFlowInstance<Visual>>()
const options = { padding: 18, maxZoom: 1 }
const container = ref<HTMLElement>(),
    viewport = ref<HTMLElement>()
const fullscreenAvailable = document.fullscreenEnabled
const fullscreen = ref(false)
async function toggleFullscreen() {
    try {
        if (fullscreen.value) await document.exitFullscreen()
        else await container.value?.requestFullscreen()
    } catch {
        ElMessage.warning('当前浏览器无法切换全屏')
    }
}
const selected = ref<Step['nodes'][number]>()
function select(object: Step['nodes'][number]) {
    if (inspect) selected.value = object
    else void openObject(object)
}
function openSelection() {
    if (selected.value) void openObject(selected.value)
}
async function openObject(object: Step['nodes'][number]) {
    if (fullscreen.value) await toggleFullscreen()
    emit('open', object.id, object.typeId)
}
function documentIsFullscreen() {
    return document.fullscreenElement === container.value
}
// 全屏切换时，先等画布完成尺寸更新，再按实际可用空间居中。
watch(viewport, (element, _, cleanup) => {
    if (!element) return
    const observer = new ResizeObserver(() =>
        requestAnimationFrame(() => void flow.value?.fitView(options))
    )
    observer.observe(element)
    cleanup(() => observer.disconnect())
})
// 同一层按对象合并。环路回到前一层时仍保留每一步的方向。
watch(
    () => paths,
    async (paths) => {
        selected.value = undefined
        const layers = Array.from(
            { length: 4 },
            () => new Map<string, Visual>()
        )
        const edgesById = new Map<string, Edge>()
        for (const path of paths) {
            path.nodes.forEach((object, index) => {
                const id = index + '-' + object.id
                layers[index]?.set(id, {
                    id,
                    type: 'object',
                    position: { x: 0, y: 0 },
                    data: { object },
                })
                const prev = path.nodes[index - 1]
                if (!prev) return
                const edgeId = index + '-' + path.edgeIds[index - 1]
                edgesById.set(edgeId, {
                    id: edgeId,
                    source: index - 1 + '-' + prev.id,
                    target: id,
                    label: path.labels[index - 1]?.replace(
                        /^(.{7}).+$/u,
                        '$1…'
                    ),
                    labelStyle: {
                        fontSize: 14,
                        fill: 'var(--el-text-color-primary)',
                    },
                    markerEnd: { type: MarkerType.ArrowClosed },
                })
            })
        }
        nodes.value = layers.flatMap((layer, x) =>
            Array.from(layer.values(), (node, y) => ({
                ...node,
                position: { x: 268 * x, y: 96 * (y - (layer.size - 1) / 2) },
            }))
        )
        edges.value = [...edgesById.values()]
        await nextTick()
        void flow.value?.fitView(options)
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-viewport {
    min-width: 0;
    flex: 1;
    overflow: hidden;
}
.ont-graph {
    position: relative;
    display: flex;
    height: clamp(310px, 46vh, 580px);
    background: var(--el-fill-color-lighter);
    border: 1px solid var(--el-border-color);
    border-radius: 8px;
    --xy-edge-label-background-color: var(--el-bg-color);
    --xy-edge-label-color: var(--el-text-color-primary);
    --xy-edge-stroke: var(--el-color-primary);
    --xy-handle-background-color: var(--el-color-primary);
}
button:not(.el-button) {
    display: flex;
    align-items: center;
    gap: 8px;
    border: 1px solid var(--el-border-color);
    border-radius: 8px;
    background: var(--el-bg-color);
    box-shadow: var(--el-box-shadow-lighter);
    color: var(--el-color-primary);
    padding: 14px 8px;
    font-size: 17px;
    width: 148px;
    cursor: pointer;
}
button[aria-pressed='true'] {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
span {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}
</style>
