<template>
    <ont-management-dialog
        :title="`查看字典 · ${dictionary.name}`"
        width="min(94vw, 720px)"
        @close="emit('close')">
        <div class="ont-dialog-section-heading">
            <h3>{{ dictionary.code }}</h3>
            <ont-status-tag :enabled="dictionary.enabled" />
        </div>
        <ont-data-table
            :data="tree"
            row-key="code"
            default-expand-all
            empty-text="暂无字典项">
            <el-table-column
                prop="name"
                label="选项名称"
                min-width="155" />
            <el-table-column
                prop="code"
                label="选项编码"
                min-width="110" />
            <el-table-column
                prop="sortOrder"
                label="排序"
                width="74" />
            <el-table-column
                label="状态"
                width="86">
                <template #default="{ row }">
                    <ont-status-tag :enabled="row.enabled" />
                </template>
            </el-table-column>
        </ont-data-table>
        <template #footer>
            <el-button @click="emit('close')">
                <template #icon><ont-icon name="lucide:x" /></template>
                关闭
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElTableColumn } from 'element-plus'
import {
    OntDataTable,
    OntIcon,
    OntManagementDialog,
    OntStatusTag,
} from '@ontoaxis/ui'
import type { Dictionary } from './api'
import { itemTree } from './tree'
const props = defineProps<{ dictionary: Dictionary }>()
const emit = defineEmits<{ close: [] }>()
const tree = computed(() => itemTree(props.dictionary.items))
</script>
