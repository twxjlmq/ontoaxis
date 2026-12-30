<template>
    <ont-management-dialog
        title="检查记录"
        :description="flow.name + ' · 历史运行中未通过的检查'"
        width="min(94vw,1000px)"
        :busy="busy"
        @close="emit('close')">
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false" />
        <ont-data-table
            :data="rows"
            row-key="id"
            size="small"
            empty-text="暂无质量问题">
            <issue-column
                label="部署"
                width="74">
                <template #default="{ row }">v{{ row.release }}</template>
            </issue-column>
            <issue-column
                label="问题与运行"
                min-width="240">
                <template #default="{ row }">
                    <strong>{{ row.reason }}</strong>
                    <div>
                        节点 {{ nodeName(row.nodeId) }} ·
                        {{ dateTime.format(new Date(row.createdAt)) }}
                    </div>
                    <div>执行人 {{ recordCreator(row) }}</div>
                    <div>运行 {{ row.runId }}</div>
                </template>
            </issue-column>
        </ont-data-table>
        <el-pagination
            :total="total"
            :current-page="page"
            :page-size="20"
            :disabled="busy"
            layout="total,prev,pager,next"
            @current-change="load" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="load(page)">
                刷新
            </el-button>
            <el-button
                :disabled="busy"
                @click="emit('close')">
                关闭
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, onMounted } from 'vue'
import { ElAlert, ElButton, ElPagination, ElTableColumn } from 'element-plus'
import { recordCreator, OntDataTable, OntManagementDialog } from '@ontoaxis/ui'
import { fetchIssues, dateTime, type Issue, type Flow } from './api'
import { meta } from './rules'
import { useFlowRequest } from './use-flow-request'

const IssueColumn = ElTableColumn<Issue>
const { flow } = defineProps<{ flow: Flow }>()
const emit = defineEmits<{ close: [] }>()
const { loading: busy, error, requestLatest } = useFlowRequest()
const rows = ref<Issue[]>([]),
    total = ref(0),
    page = ref(1)
function nodeName(id: string) {
    const index = flow.nodes.findIndex((n) => n.id === id)
    return index < 0
        ? '历史节点'
        : index + 1 + ' · ' + meta(flow.nodes[index].kind).name
}
async function load(target: number) {
    const result = await requestLatest((signal) =>
        fetchIssues(flow.id, target, signal)
    )
    if (!result) return
    rows.value = result.items
    total.value = result.total
    page.value = target
}
onMounted(() => load(1))
</script>
