<template>
    <ont-management-dialog
        title="运行历史"
        description="保留发起人、版本、状态与耗时，不保存输入和输出值。"
        width="min(94vw,1000px)"
        @close="emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <ont-data-table
            row-key="id"
            :data="rows"
            :empty-text="loading ? '正在加载…' : '暂无运行记录'">
            <column
                label="运行方式"
                min-width="110">
                <template #default="{ row }">
                    {{ modes[row.mode] ?? row.mode }}
                </template>
            </column>
            <column
                label="版本"
                min-width="90">
                <template #default="{ row }">
                    {{
                        row.release ? 'V' + row.release : '草稿 ' + row.version
                    }}
                </template>
            </column>
            <column
                label="状态"
                min-width="90">
                <template #default="{ row }">
                    <el-tag
                        :type="
                            row.status === 'SUCCEEDED' ? 'success' : 'danger'
                        ">
                        {{ statuses[row.status] ?? row.status }}
                    </el-tag>
                </template>
            </column>
            <column
                label="耗时"
                min-width="96">
                <template #default="{ row }">{{ row.elapsedUs }} μs</template>
            </column>
            <column
                label="发起人"
                min-width="128"
                show-overflow-tooltip>
                <template #default="{ row }">
                    {{ recordCreator(row) }}
                </template>
            </column>
            <column
                label="执行时间"
                min-width="170">
                <template #default="{ row }">
                    {{ formatRecordTime(row.audit?.createTime) }}
                </template>
            </column>
            <column
                label="说明"
                min-width="150"
                prop="message"
                show-overflow-tooltip />
            <column
                label="调用方"
                prop="caller"
                min-width="130"
                show-overflow-tooltip />
            <column
                label="运行标识"
                prop="id"
                min-width="170"
                show-overflow-tooltip />
        </ont-data-table>
        <el-pagination
            layout="total,prev,pager,next"
            :total="total"
            :page-size="20"
            :current-page="page"
            @current-change="load" />
        <template #footer>
            <el-button
                @click="load()"
                :loading="loading">
                刷新记录
            </el-button>
            <el-button @click="emit('close')">关闭</el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import {
    ElAlert,
    ElPagination,
    ElButton,
    ElTag,
    ElTableColumn,
} from 'element-plus'
import {
    OntManagementDialog,
    OntDataTable,
    formatRecordTime,
    recordCreator,
} from '@ontoaxis/ui'
import { useLogicPage } from './use-logic-page'
import { type Run, fetchRuns } from './api'
const Column = ElTableColumn<Run>
const { id } = defineProps<{ id: string }>()
const emit = defineEmits<{ close: [] }>()
const modes: Record<string, string> = {
    PREVIEW: '草稿试算',
    TEST: '单元测试',
    EXECUTE: '执行函数',
}
const statuses: Record<string, string> = {
    SUCCEEDED: '成功',
    FAILED: '失败',
    TIMED_OUT: '超时',
}
const { page, load, rows, loading, error, total } = useLogicPage((p, s) =>
    fetchRuns(id, p, s)
)
</script>
