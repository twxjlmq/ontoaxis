<template>
    <div
        class="ont-w-node"
        :class="{
            chosen: selected,
            found: matching,
            muted: filtered && !matching && !selected,
            note: data.resource.kind === 'TEXT',
        }"
        :style="{ '--accent': color }"
        :title="data.resource.name"
        :data-kind="data.resource.kind">
        <handle
            v-if="data.up.length"
            type="target"
            :position="Position.Left" />
        <template v-if="data.resource.kind === 'TEXT'">
            <workflow-note
                class="ont-text nowheel"
                :note="data.resource.name" />
        </template>
        <template v-else>
            <div class="ont-type">
                <ont-icon :name="icon(data.resource.kind)" />
                {{ label(data.resource.kind) }}
                <span>{{ badge }}</span>
            </div>
            <strong>{{ data.resource.name }}</strong>
            <div
                v-if="connections.length"
                class="ont-ports nodrag nopan nowheel">
                <button
                    v-for="group in connections"
                    :key="group.direction + group.kind"
                    type="button"
                    :disabled="playing"
                    :aria-pressed="group.open"
                    :title="group.hint"
                    :aria-label="group.hint"
                    @click.stop="emit('toggle', group.keys)"
                    @dblclick.stop>
                    {{ group.direction === 'up' ? '←' : '→' }}
                    <ont-icon :name="icon(group.kind)" />
                    {{ group.keys.length }}
                </button>
            </div>
            <small v-else>{{ status(data.resource.status) }}</small>
        </template>
        <handle
            v-if="data.down.length"
            type="source"
            :position="Position.Right" />
    </div>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import WorkflowNote from './workflow-note.vue'
import { Handle, Position } from '@xyflow/vue'
import { OntIcon } from '@ontoaxis/ui'
import {
    evaluationLabel,
    label,
    icon,
    status,
    type Vertex,
    type Index,
} from './graph'
import {
    measure,
    usageMode,
    type DisplayBoard as Board,
} from './use-workflow-usage'
import { category, groups, swatch } from './workflow'
const props = defineProps<{
    graph: Index
    data: Vertex
    board: Board
    accessColors?: Map<string, string>
    visible: Set<string>
    selected?: boolean
    matching: boolean
    filtered: boolean
    playing?: boolean
}>()
const emit = defineEmits<{ toggle: [keys: string[]] }>()
const color = computed(
    () =>
        props.accessColors?.get(props.data.key) ??
        swatch(props.data, props.board)
)
const badge = computed(() => {
    const r = props.data.resource
    if (usageMode(props.board.mode) && ['AGENT', 'AI_LOGIC'].includes(r.kind))
        return measure(props.board, props.data.key).label
    if (props.board.mode === '评估通过率') return evaluationLabel(props.data)
    if (['本体状态', '版本差异'].includes(props.board.mode))
        return category(props.data, props.board)
    return r.version || r.kind === 'MODEL' ? 'V' + r.version : ''
})
const connections = computed(() =>
    [
        ...groups(props.data, props.graph, 'up'),
        ...groups(props.data, props.graph, 'down'),
    ].map((g) => {
        const open = g.keys.every((k) => props.visible.has(k))
        return {
            ...g,
            open,
            hint:
                (open ? '收起' : '展开') +
                (g.direction === 'up' ? '上游' : '下游') +
                label(g.kind) +
                ' · ' +
                g.keys.length,
        }
    })
)
</script>
<style scoped>
.ont-w-node {
    box-sizing: border-box;
    height: 100%;
    border-radius: var(--el-border-radius-base);
    border: 1px solid var(--el-border-color);
    border-top: 3px solid var(--accent);
    background: var(--el-bg-color);
    box-shadow: var(--el-box-shadow-lighter);
    cursor: grab;
    color: var(--el-text-color-primary);
    padding: 9px 11px 6px;
    display: flex;
    flex-direction: column;
    gap: 6px;
}
.ont-w-node.chosen {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 2px;
}
.ont-w-node.found {
    background: var(--el-color-primary-light-9);
}
.ont-w-node.muted {
    opacity: 0.38;
}
.ont-w-node.note {
    background: color-mix(in srgb, var(--accent) 12%, var(--el-bg-color));
}
.ont-text {
    overflow: auto;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    font-size: 14px;
}
.ont-type,
.ont-ports,
.ont-ports button {
    display: flex;
    gap: 4px;
    align-items: center;
    font-size: 12px;
}
.ont-type,
.ont-w-node small {
    color: var(--el-text-color-secondary);
}
.ont-type .el-icon {
    color: var(--accent);
    font-size: 16px;
}
.ont-type span {
    margin-left: auto;
}
.ont-w-node strong {
    font-size: 14px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
.ont-ports {
    overflow-x: auto;
    scrollbar-width: thin;
    min-height: 28px;
}
.ont-ports button {
    cursor: pointer;
    border-radius: 4px;
    background: var(--el-fill-color);
    color: var(--el-text-color-regular);
    border: none;
    padding: 3px 5px;
    flex: none;
}
.ont-ports button:hover,
.ont-ports button[aria-pressed='true'] {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
}
</style>
