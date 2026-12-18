<template>
    <el-button
        text
        @click="load()"
        :loading="loading">
        <template #icon><ont-icon name="lucide:refresh-cw" /></template>
        刷新记录
    </el-button>
    <el-alert
        v-if="error"
        :title="error"
        type="error"
        :closable="false" />
    <ont-data-table
        size="small"
        :data="rows"
        row-key="id"
        :empty-text="loading ? '正在加载…' : '暂无动作记录'">
        <column
            label="动作"
            min-width="145">
            <template #default="{ row }">
                <el-button
                    type="primary"
                    link
                    @click="selected = row">
                    {{ row.name }} · V{{ row.version }}
                </el-button>
            </template>
        </column>
        <column
            label="执行状态"
            min-width="120">
            <template #default="{ row }">{{ outcomes[row.status] }}</template>
        </column>
        <column
            label="执行结果"
            prop="message"
            min-width="135"
            show-overflow-tooltip />
        <ont-record-columns />
    </ont-data-table>
    <el-pagination
        layout="total,prev,pager,next"
        :total="total"
        :page-size="20"
        :current-page="page"
        @current-change="load" />
    <ont-management-dialog
        v-if="selected"
        :title="selected.name + ' · V' + selected.version"
        @close="selected = undefined">
        <p>{{ outcomes[selected.status] }} · {{ selected.message }}</p>
        <p>请求编号　{{ selected.id }}</p>
        <action-diff
            v-if="selected.result"
            :result="selected.result" />
        <ont-record-details :record="selected" />
        <template #footer>
            <el-button @click="selected = undefined">关闭</el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import { ElButton, ElAlert, ElPagination, ElTableColumn } from 'element-plus'
import {
    OntDataTable,
    OntIcon,
    OntManagementDialog,
    OntRecordColumns,
    OntRecordDetails,
} from '@ontoaxis/ui'
import { useObjectPage } from '../use-object-page'
import { fetchRuns, outcomes, type Run } from './api'
import ActionDiff from './action-diff.vue'
const { actionId, objectId } = defineProps<{
    actionId?: string
    objectId?: string
}>()
const Column = ElTableColumn<Run>
const selected = ref<Run>()
const { rows, total, page, loading, error, load } = useObjectPage((p, s) =>
    fetchRuns(
        {
            ...(actionId ? { actionId } : {}),
            ...(objectId ? { objectId } : {}),
        },
        p,
        s
    )
)
</script>
