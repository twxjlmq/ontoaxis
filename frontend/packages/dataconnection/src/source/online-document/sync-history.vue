<template>
    <div class="source-bar">
        <span class="ont-field-help">
            此处记录所有配置的同步结果。可在文档预览中查看当前连接的历史版本。
        </span>
        <el-button
            :loading="loading"
            @click="load(page)">
            <template #icon><ont-icon name="lucide:refresh-cw" /></template>
            刷新
        </el-button>
    </div>
    <el-alert
        v-if="error"
        :title="error"
        type="error"
        :closable="false" />
    <ont-data-table
        v-else
        :data="items"
        row-key="id"
        :empty-text="loading ? '正在读取同步记录…' : '暂无同步记录'">
        <sync-column
            label="同步时间"
            min-width="195">
            <template #default="{ row }">
                {{ sourceDate.format(new Date(row.syncedAt)) }}
            </template>
        </sync-column>
        <sync-column
            label="触发方式"
            width="100">
            <template #default="{ row }">
                {{ row.scheduled ? '定时' : '手动' }}
            </template>
        </sync-column>
        <sync-column
            label="同步结果"
            width="110">
            <template #default="{ row }">
                <el-tag
                    :type="
                        !row.success
                            ? 'danger'
                            : row.changed
                              ? 'success'
                              : 'info'
                    ">
                    {{
                        !row.success
                            ? '失败'
                            : row.changed
                              ? '已更新'
                              : '未变化'
                    }}
                </el-tag>
            </template>
        </sync-column>
        <sync-column
            label="内容 / 原因"
            min-width="230"
            show-overflow-tooltip>
            <template #default="{ row }">
                {{
                    row.success
                        ? (row.message.startsWith('恢复版本')
                              ? row.message + ' · '
                              : '') +
                          row.contentType +
                          ' · ' +
                          formatBytes(row.size)
                        : row.message
                }}
            </template>
        </sync-column>
        <sync-column
            label="耗时"
            width="110">
            <template #default="{ row }">{{ row.elapsedMs }} ms</template>
        </sync-column>
        <sync-column
            prop="sourceVersion"
            label="配置版本"
            width="100" />
        <sync-column
            label="操作人"
            min-width="130"
            show-overflow-tooltip>
            <template #default="{ row }">
                {{ row.scheduled ? '系统定时任务' : recordCreator(row) }}
            </template>
        </sync-column>
        <sync-column
            label="SHA-256"
            min-width="155"
            show-overflow-tooltip>
            <template #default="{ row }">{{ row.sha256 || '—' }}</template>
        </sync-column>
    </ont-data-table>
    <div class="source-pagination">
        <el-pagination
            :total="total"
            :page-size="20"
            :current-page="page"
            layout="total, prev, pager, next"
            @current-change="load" />
    </div>
</template>
<script setup lang="ts">
import { ref, onBeforeUnmount, watch } from 'vue'
import {
    ElButton,
    ElPagination,
    ElAlert,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import { recordCreator, OntIcon, OntDataTable } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { sourceDate, type Source } from '../api'
import { documentHistory, formatBytes, type SyncRecord } from './api'

const { source } = defineProps<{ source: Source }>()
const SyncColumn = ElTableColumn<SyncRecord>
const items = ref<SyncRecord[]>([])
const page = ref(1)
const total = ref(0)
const loading = ref(false)
const error = ref('')
let request: AbortController | undefined
async function load(target: number) {
    request?.abort()
    const current = (request = new AbortController())
    loading.value = true
    items.value = []
    error.value = ''
    try {
        const result = await documentHistory(source, target, current.signal)
        if (current.signal.aborted) return
        items.value = result.items
        page.value = target
        total.value = result.total
    } catch (e) {
        if (!current.signal.aborted) {
            error.value = failureMessage(e)
            total.value = 0
        }
    } finally {
        if (current === request) loading.value = false
    }
}
watch(
    () => source.id,
    () => load(1),
    { immediate: true }
)
onBeforeUnmount(() => request?.abort())
</script>
<style scoped>
.source-bar {
    margin-bottom: 18px;
}
</style>
