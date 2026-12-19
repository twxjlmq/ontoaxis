<template>
    <div class="ont-picker">
        <el-button
            v-if="selected"
            text
            bg
            @click="select(undefined)">
            {{ label(selected) }} · 更换
        </el-button>
        <search-pane
            v-else
            v-slot="{ row }"
            :name="name"
            :size="size"
            :read="read">
            <el-button
                text
                :disabled="disabled?.(row)"
                @click="select(row)">
                {{ label(row) }}{{ disabled?.(row) ? '（未发布）' : '' }}
            </el-button>
        </search-pane>
    </div>
</template>
<script setup lang="ts" generic="T extends { id: string }">
import { ElButton } from 'element-plus'
import SearchPane from '../chat/search-pane.vue'
import type { Page } from './bindings'
defineProps<{
    name: string
    size?: number
    label: (row: T) => string
    disabled?: (row: T) => boolean
    read: (q: string, p: number, s: AbortSignal) => Promise<Page<T>>
}>()
const selected = defineModel<T>()
function select(item?: T) {
    selected.value = item
}
</script>
<style scoped>
.ont-picker {
    min-width: 0;
    width: 100%;
    margin: 8px 0;
}
.ont-picker :deep(.ont-search-panel) {
    max-height: 36vh;
}
.ont-picker > .el-button,
.ont-picker :deep(.ont-options > .el-button) {
    height: auto;
    padding: 10px;
    text-align: left;
    justify-content: start;
    line-height: 1.5;
    white-space: normal;
    overflow-wrap: anywhere;
    margin: 0;
    max-width: 100%;
}
</style>
