<template>
    <header>
        <ont-icon :name="'lucide:' + node.icon" />
        <strong>{{ node.name }}</strong>
        <slot />
        <el-input
            v-model="name"
            :maxlength="maxlength"
            placeholder="节点名称"
            aria-label="节点名称"
            :disabled="!editable || applying" />
        <div class="ont-board-actions">
            <slot name="actions" />
            <el-button @click="emit('cancel')">
                <template #icon>
                    <ont-icon
                        :name="editable ? 'lucide:x' : 'lucide:arrow-left'" />
                </template>
                {{ editable ? '取消' : '返回' }}
            </el-button>
            <el-button
                v-if="editable"
                type="primary"
                :loading="applying"
                :disabled="disabled"
                @click="emit('apply')">
                <template #icon><ont-icon name="lucide:check" /></template>
                应用
            </el-button>
        </div>
    </header>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElInput } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { meta } from './rules'

const name = defineModel<string>({ required: true })
const { kind, editable, applying, disabled, maxlength } = defineProps<{
    kind: string
    editable: boolean
    applying: boolean
    disabled: boolean
    maxlength: number
}>()
const emit = defineEmits<{ apply: []; cancel: [] }>()
const node = computed(() => meta(kind))
</script>
<style scoped>
header,
.ont-board-actions {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
}
header {
    padding: 10px 16px;
    border-bottom: 1px solid var(--el-border-color);
}
header > .el-input,
header > :slotted(.el-select) {
    flex: 1 1 148px;
    max-width: 280px;
}
.ont-board-actions {
    margin-left: auto;
}
.ont-board-actions button,
.ont-board-actions :slotted(button) {
    margin: 0;
}
@media (max-width: 750px) {
    header {
        padding: 8px;
    }
    header > .el-input,
    header > :slotted(.el-select) {
        max-width: none;
    }
}
</style>
