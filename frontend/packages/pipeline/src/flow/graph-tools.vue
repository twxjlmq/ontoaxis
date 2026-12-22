<template>
    <nav
        class="ont-graph-tools"
        aria-label="画布工具">
        <el-button
            text
            :bg="!boxSelect"
            aria-label="平移"
            title="平移"
            :aria-pressed="!boxSelect"
            @click="boxSelect = false">
            <ont-icon name="lucide:hand" />
        </el-button>
        <el-button
            text
            :bg="boxSelect"
            aria-label="框选"
            title="框选"
            :aria-pressed="boxSelect"
            @click="boxSelect = true">
            <ont-icon name="lucide:square-dashed-mouse-pointer" />
        </el-button>
        <template v-if="showTools">
            <el-button
                text
                aria-label="全选"
                title="全选"
                :disabled="!editable || !count"
                @click="emit('all')">
                <ont-icon name="lucide:scan" />
            </el-button>
            <el-button
                text
                aria-label="移除节点"
                title="移除节点"
                :disabled="!editable || !selected"
                @click="emit('remove')">
                <ont-icon name="lucide:trash" />
            </el-button>
            <el-button
                text
                aria-label="自动布局"
                title="自动布局"
                :disabled="!editable || !count"
                @click="emit('layout')">
                <ont-icon name="lucide:network" />
            </el-button>
            <el-divider direction="vertical" />
            <el-button
                v-if="canReadSource"
                text
                :disabled="!editable || !canAddInput"
                :draggable="editable && canAddInput"
                :title="
                    !editable
                        ? '当前不可编辑'
                        : canAddInput
                          ? '添加数据'
                          : '最多 ' + MAX_SOURCES + ' 个来源'
                "
                @dragstart="dragging = 'SOURCE'"
                @dragend="dragging = ''"
                @click="emit('add', 'SOURCE')">
                <template #icon><ont-icon name="lucide:database" /></template>
                添加数据
            </el-button>
            <el-dropdown
                trigger="click"
                :disabled="!editable || !canReadSource || count >= MAX_NODES"
                @command="emit('add', $event)">
                <el-button
                    text
                    :disabled="
                        !editable || !canReadSource || count >= MAX_NODES
                    ">
                    <template #icon>
                        <ont-icon name="lucide:workflow" />
                    </template>
                    变换
                    <ont-icon name="lucide:chevron-down" />
                </el-button>
                <template #dropdown>
                    <el-dropdown-menu>
                        <el-dropdown-item
                            v-for="tool in transforms"
                            :key="tool.kind"
                            :command="tool.kind"
                            :divided="tool.kind === 'SELECT'">
                            <ont-icon :name="'lucide:' + tool.icon" />
                            {{ tool.name }}
                        </el-dropdown-item>
                    </el-dropdown-menu>
                </template>
            </el-dropdown>
            <el-button
                text
                :disabled="!editable || !canAddOutput"
                :draggable="editable && canAddOutput"
                @dragstart="dragging = 'OUTPUT'"
                @dragend="dragging = ''"
                @click="emit('add', 'OUTPUT')">
                <template #icon><ont-icon name="lucide:plus" /></template>
                添加输出
            </el-button>
            <span
                v-if="showTools"
                class="ont-graph-hint">
                选中节点或连线按 Delete 删除 · 双击连线可删除
            </span>
        </template>
        <div class="ont-end">
            <el-button
                text
                :bg="outputOpen"
                :aria-expanded="outputOpen"
                aria-label="输出面板"
                @click="emit('outputs')">
                输出
                <ont-icon name="lucide:panel-right" />
            </el-button>
        </div>
    </nav>
</template>
<script setup lang="ts">
import {
    ElButton,
    ElDivider,
    ElDropdown,
    ElDropdownMenu,
    ElDropdownItem,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { computed } from 'vue'
import {
    palette,
    boardKinds,
    isBoard,
    meta,
    MAX_NODES,
    MAX_SOURCES,
} from './rules'
const boxSelect = defineModel<boolean>('boxSelect', { required: true })
const dragging = defineModel<string>('dragging', { required: true })
const props = defineProps<{
    canUseModel: boolean
    showTools: boolean
    editable: boolean
    canReadSource: boolean
    selected: boolean
    count: number
    canAddInput: boolean
    canAddOutput: boolean
    outputOpen: boolean
}>()
const emit = defineEmits<{
    remove: []
    layout: []
    all: []
    add: [kind: string]
    outputs: []
}>()
const transforms = computed(() => [
    ...boardKinds(props.canUseModel).map(meta),
    ...palette
        .slice(1)
        .flatMap((group) => group.items)
        .filter((item) => !isBoard(item.kind)),
])
</script>
<style scoped>
.ont-graph-tools {
    display: flex;
    align-items: center;
    padding: 5px 10px;
    gap: 4px;
    overflow: auto;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.ont-graph-tools button {
    margin: 0;
    padding-inline: 9px;
}
.ont-end {
    margin-left: auto;
}
.ont-graph-hint {
    margin-inline-start: 6px;
    color: var(--el-text-color-secondary);
    font-size: 12px;
    white-space: nowrap;
}
</style>
