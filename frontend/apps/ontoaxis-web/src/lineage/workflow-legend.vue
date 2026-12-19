<template>
    <div class="ont-key">
        <el-select
            :model-value="board.mode"
            aria-label="节点着色"
            @update:model-value="emit('change', $event)">
            <el-option
                v-for="m in available"
                :key="m"
                :value="m"
                :label="m" />
        </el-select>
        <small v-if="usageMode(board.mode)">
            最近 7 天 · {{ loading ? '加载中…' : board.mode }}
        </small>
        <div
            v-if="error"
            role="alert">
            {{ error }}
            <button
                type="button"
                @click="emit('retry')">
                重试
            </button>
        </div>
        <div
            v-else
            class="ont-options">
            <button
                v-for="[name, row] in options"
                :key="name"
                @click="emit('select', row.ids)">
                <span :style="{ background: row.color }" />
                {{ name }}
                <small>{{ row.ids.length }}</small>
            </button>
        </div>
    </div>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElSelect, ElOption } from 'element-plus'
import type { Index } from './graph'
import { swatch, category, modes, shadeNames, type Mode } from './workflow'
import { usageMode, type DisplayBoard } from './use-workflow-usage'
const props = defineProps<{
    board: DisplayBoard
    graph: Index
    allowed: boolean
    loading: boolean
    error: string
}>()
const available = computed(() =>
    modes.filter((m) => props.allowed || !usageMode(m))
)
const emit = defineEmits<{
    retry: []
    change: [mode: Mode]
    select: [keys: string[]]
}>()
const options = computed(() => {
    const m = new Map<string, { ids: string[]; color: string }>()
    for (const row of props.board.entries) {
        const v = props.graph.get(row.key)
        if (!v) continue
        const name =
            props.board.mode === '自定义颜色'
                ? row.color
                    ? shadeNames[row.color]
                    : '未着色'
                : category(v, props.board)
        if (!m.has(name))
            m.set(name, { color: swatch(v, props.board), ids: [] })
        m.get(name)?.ids.push(v.key)
    }
    return m
})
</script>
<style scoped>
.ont-key {
    width: 158px;
    padding: 8px;
    background: var(--el-bg-color-overlay);
    border: 1px solid var(--el-border-color);
    border-radius: 6px;
    box-shadow: var(--el-box-shadow-lighter);
}
.ont-options {
    overflow: auto;
    max-height: min(230px, 24dvh);
    margin-top: 4px;
}
button {
    display: flex;
    align-items: center;
    text-align: left;
    gap: 6px;
    cursor: pointer;
    border: 0;
    background: none;
    color: inherit;
    width: 100%;
    padding: 5px;
    font-size: 12px;
}
button:hover {
    background: var(--el-fill-color);
}
span {
    width: 9px;
    height: 9px;
    border-radius: 50%;
}
small {
    margin-left: auto;
    color: var(--el-text-color-secondary);
}
</style>
