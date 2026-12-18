<template>
    <ont-management-dialog
        :title="`查看字典 · ${dictionary.name}`"
        width="min(94vw, 720px)"
        @close="emit('close')">
        <div class="ont-dialog-section-heading">
            <h3>{{ dictionary.code }}</h3>
            <ont-status-tag :enabled="dictionary.enabled" />
        </div>
        <p>排序 {{ dictionary.sortOrder }}</p>
        <p class="remark">{{ dictionary.remark || '暂无备注' }}</p>
        <ont-record-details
            v-if="dictionary?.audit"
            :record="dictionary" />
        <template #footer>
            <el-button @click="emit('close')">
                <template #icon><ont-icon name="lucide:x" /></template>
                关闭
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ElButton } from 'element-plus'
import {
    OntRecordDetails,
    OntIcon,
    OntManagementDialog,
    OntStatusTag,
} from '@ontoaxis/ui'
import type { Dictionary } from './api'
defineProps<{ dictionary: Dictionary }>()
const emit = defineEmits<{ close: [] }>()
</script>
<style scoped>
.remark {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
</style>
