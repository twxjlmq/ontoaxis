<template>
    <ont-management-dialog
        title="文本节点"
        description="仅保存在本机，请勿填写敏感信息。"
        save-text="保存"
        :save-disabled="!value.trim() || value.length > 360"
        @close="emit('close')"
        @save="emit('save', value.trim())">
        <el-input
            v-model="value"
            type="textarea"
            aria-label="文本内容"
            :rows="5"
            maxlength="360"
            show-word-limit
            placeholder="支持 Markdown 标题、加粗、斜体、行内代码和列表" />
        <p>预览</p>
        <workflow-note
            class="ont-preview"
            :note="value || '暂无内容'" />
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import { ElInput } from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import WorkflowNote from './workflow-note.vue'
const { initial } = defineProps<{ initial: string }>()
const emit = defineEmits<{ close: []; save: [note: string] }>()
const value = ref(initial)
</script>
<style scoped>
.ont-preview {
    height: 120px;
    overflow: auto;
    border: 1px solid var(--el-border-color-light);
    border-radius: var(--el-border-radius-base);
    padding: 10px;
}
</style>
