<template>
    <ont-management-dialog
        title="拉取原始表"
        description="从已启用的数据库选择表，只保存字段结构。"
        width="min(96vw, 1120px)"
        :busy="busy"
        @close="emit('close')">
        <div class="pull-content">
            <div class="source-selector">
                <span>数据源</span>
                <database-picker
                    v-model="source"
                    for-pull
                    :disabled="busy || loading" />
            </div>
            <source-explore
                v-if="source"
                :key="source.id"
                :source="source"
                can-pull
                :can-sample="canSample"
                @busy="busy = $event"
                @tables="emit('tables', source)"
                @added="emit('added')" />
            <div
                v-else-if="error"
                class="ont-list-error">
                <el-alert
                    type="error"
                    :title="error"
                    :closable="false" />
                <el-button @click="resolveSource">重试</el-button>
            </div>
            <el-empty
                v-else
                :description="
                    loading
                        ? '正在读取数据源…'
                        : '选择数据源后，可展开库或模式查看表结构'
                " />
        </div>
        <template #footer>
            <el-button
                :disabled="busy"
                @click="emit('close')">
                <template #icon><ont-icon name="lucide:x" /></template>
                关闭
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, onBeforeUnmount, onMounted } from 'vue'
import { ElAlert, ElButton, ElEmpty } from 'element-plus'
import { OntIcon, OntManagementDialog } from '@ontoaxis/ui'
import DatabasePicker from './database-picker.vue'
import SourceExplore from '../source/explore.vue'
import { loadDetail, connectionError, type TableSource } from '../source/api'

const { initial, canSample } = defineProps<{
    initial?: TableSource
    canSample: boolean
}>()
const emit = defineEmits<{
    close: []
    added: []
    tables: [source: TableSource]
}>()
const busy = ref(false)
const source = ref<TableSource>()
const loading = ref(false)
const error = ref('')
const request = new AbortController()
async function resolveSource() {
    if (!initial?.enabled || !initial.connector || loading.value) return
    loading.value = true
    error.value = ''
    try {
        const latest = await loadDetail(initial, request.signal)
        if (request.signal.aborted) return
        if (latest.enabled && latest.connector) source.value = latest
        else error.value = '当前来源不可用，请重新选择数据源。'
    } catch (reason) {
        if (!request.signal.aborted) error.value = connectionError(reason)
    } finally {
        loading.value = false
    }
}
onMounted(resolveSource)
onBeforeUnmount(() => request.abort())
</script>
<style scoped>
.pull-content {
    display: grid;
    grid-template-rows: auto minmax(420px, 1fr);
    grid-template-columns: minmax(0, 1fr);
    gap: 16px;
    height: min(65dvh, 630px);
}
.source-selector {
    display: flex;
    align-items: center;
    gap: 12px;
    max-width: 440px;
}
.source-selector span {
    flex: none;
}
@media (max-width: 800px) {
    .pull-content {
        height: auto;
        grid-template-rows: auto auto;
    }
}
</style>
