<template>
    <ont-list-page
        v-model="query"
        title="Pipeline Builder"
        description="创建和管理数据管道，查看部署状态。"
        search-label="搜索管道"
        search-placeholder="输入管道名称"
        :page="page"
        :total="total"
        :loading="loading"
        :error="error"
        @search="search"
        @retry="load(page)"
        @page-change="load">
        <template #actions>
            <el-button
                :disabled="loading"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <el-button
                v-if="allowed('create')"
                type="primary"
                :disabled="loading"
                @click="emit('design')">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建管道
            </el-button>
        </template>
        <ont-data-table
            :data="rows"
            row-key="id"
            :empty-text="term ? '未找到匹配的管道' : '暂无管道'">
            <flow-column
                label="管道名称"
                min-width="170"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="emit('design', row.id)">
                        {{ row.name }}
                    </el-button>
                </template>
            </flow-column>
            <flow-column
                prop="description"
                label="说明"
                min-width="156"
                show-overflow-tooltip />
            <flow-column
                label="部署状态"
                width="146">
                <template #default="{ row }">
                    <el-tag :type="row.publishedVersion ? 'success' : 'info'">
                        {{
                            row.publishedVersion
                                ? '已部署 · v' + row.publishedVersion
                                : '未部署'
                        }}
                    </el-tag>
                </template>
            </flow-column>
            <ont-record-columns />
            <flow-column
                label="操作"
                :width="allowed('delete') ? 148 : 90"
                fixed="right">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="emit('design', row.id)">
                            打开画布
                        </el-button>
                        <el-button
                            v-if="allowed('delete')"
                            link
                            type="danger"
                            @click="pending = row">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </flow-column>
        </ont-data-table>
        <template #overlays>
            <ont-confirm-dialog
                v-if="pending"
                title="删除管道"
                :message="
                    '删除「' + pending.name + '」？已有输出数据集将保留。'
                "
                confirm-icon="lucide:trash"
                confirm-text="确认删除"
                @confirm="remove(pending)"
                @close="pending = undefined" />
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref, shallowRef } from 'vue'
import { ElButton, ElTag, ElTableColumn } from 'element-plus'
import {
    OntRecordColumns,
    OntListPage,
    OntDataTable,
    OntIcon,
    OntRowActions,
    OntConfirmDialog,
    useListRefresh,
    usePermissions,
} from '@ontoaxis/ui'
import { fetchFlows, deleteFlow, type Summary } from './api'
import { useFlowRequest } from './use-flow-request'

const FlowColumn = ElTableColumn<Summary>
defineOptions({ name: 'PipelinesPage' })
const emit = defineEmits<{ design: [id?: string] }>()
const { canOperate } = usePermissions()
const allowed = (op: string) => canOperate('/pipeline/flows', op)
const query = ref(''),
    term = ref(''),
    page = ref(1),
    total = ref(0)
const { loading, error, requestLatest } = useFlowRequest()
const rows = shallowRef<Summary[]>([]),
    pending = shallowRef<Summary>()
async function list(target: number, signal: AbortSignal) {
    rows.value = []
    const data = await fetchFlows(term.value, target, signal)
    if (signal.aborted) return
    rows.value = data.items
    page.value = target
    total.value = data.total
}
function load(target: number) {
    void requestLatest((signal) => list(target, signal))
}
function search() {
    term.value = query.value.trim()
    load(1)
}
function remove(row: Summary) {
    pending.value = undefined
    void requestLatest(async (signal) => {
        await deleteFlow(row)
        if (!signal.aborted)
            await list(
                rows.value.length === 1
                    ? Math.max(1, page.value - 1)
                    : page.value,
                signal
            )
    })
}
load(1)
useListRefresh('/pipeline/flows', () => load(page.value))
</script>
