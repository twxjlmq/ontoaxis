<template>
    <ont-management-dialog
        title="运行历史"
        description="查看试跑和已发布函数的执行链路。记录仅保留参数名与安全摘要。"
        width="min(94vw, 860px)"
        @close="emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <ont-data-table
            v-else
            :data="rows"
            row-key="requestId"
            :empty-text="loading ? '正在加载…' : '暂无运行记录'">
            <column
                label="运行版本"
                width="110">
                <template #default="{ row }">
                    {{ row.release ? 'V' + row.release : '试跑' }}
                </template>
            </column>
            <column
                label="状态"
                min-width="124">
                <template #default="{ row }">
                    <el-tag
                        :type="
                            row.status === 'FAILED'
                                ? 'danger'
                                : row.status === 'SUCCEEDED'
                                  ? 'success'
                                  : 'info'
                        ">
                        {{
                            row.status === 'FAILED'
                                ? '失败'
                                : row.status === 'SUCCEEDED'
                                  ? '成功'
                                  : '运行中'
                        }}
                    </el-tag>
                    {{ row.errorCode }}
                </template>
            </column>
            <column
                label="耗时"
                width="112">
                <template #default="{ row }">{{ row.elapsedMs }} ms</template>
            </column>
            <column
                label="执行时间"
                min-width="180">
                <template #default="{ row }">
                    {{ formatRecordTime(row.audit.createTime) }}
                </template>
            </column>
            <column
                label="操作"
                fixed="right"
                width="115">
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="request = row.requestId">
                        执行链路
                    </el-button>
                </template>
            </column>
        </ont-data-table>
        <el-pagination
            v-if="total > 20"
            :page-size="20"
            :current-page="page"
            :total="total"
            layout="prev,pager,next"
            @current-change="load" />
        <template #footer>
            <el-button
                :loading="loading"
                @click="load(page)">
                刷新
            </el-button>
            <el-button @click="emit('close')">关闭</el-button>
        </template>
    </ont-management-dialog>
    <trace-dialog
        v-if="request"
        logic
        :agent-id="id"
        :request-id="request"
        @close="request = ''" />
</template>
<script setup lang="ts">
import { onScopeDispose, ref, shallowRef } from 'vue'
import {
    ElAlert,
    ElButton,
    ElTableColumn,
    ElTag,
    ElPagination,
} from 'element-plus'
import {
    OntManagementDialog,
    OntDataTable,
    formatRecordTime,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import TraceDialog from '../studio/trace-dialog.vue'
import { runHistory, type RunSummary } from './api'
const { id } = defineProps<{ id: string }>()
const emit = defineEmits<{ close: [] }>()
const Column = ElTableColumn<RunSummary>
const rows = shallowRef<RunSummary[]>([]),
    page = ref(1),
    total = ref(0),
    loading = ref(false),
    error = ref(''),
    request = ref('')
let active: AbortController | undefined
async function load(next: number) {
    active?.abort()
    const controller = (active = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const data = await runHistory(id, next, controller.signal)
        if (controller.signal.aborted) return
        rows.value = data.items
        total.value = data.total
        page.value = next
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
void load(1)
onScopeDispose(() => active?.abort())
</script>
