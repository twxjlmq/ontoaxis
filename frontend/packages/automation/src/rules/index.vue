<template>
    <ont-list-page
        title="自动化"
        description="监测对象和数据集的变更，按条件运行函数、提交动作和发送通知。"
        v-model="keyword"
        search-label="搜索自动化"
        search-placeholder="输入名称或说明"
        :loading="loading"
        :page="page"
        :total="data?.total ?? 0"
        :error="error"
        @search="search"
        @retry="refresh"
        @page-change="page = $event">
        <template #sidebar>
            <el-card shadow="never">
                <b>状态</b>
                <nav aria-label="状态筛选">
                    <el-button
                        v-for="(label, value) in filters"
                        :key="value"
                        text
                        :bg="value === filter"
                        :type="value === filter ? 'primary' : 'default'"
                        :aria-pressed="value === filter"
                        @click="selectFilter(value)">
                        {{ label }}
                    </el-button>
                </nav>
            </el-card>
        </template>
        <template #actions>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                @click="emit('design')">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建自动化
            </el-button>
        </template>
        <ont-data-table
            :data="data?.items ?? []"
            row-key="id"
            empty-text="暂无匹配的自动化">
            <column
                label="名称"
                min-width="206"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="emit('design', row.id)">
                        {{ row.name }}
                    </el-button>
                    <small>{{ row.description }}</small>
                </template>
            </column>
            <column
                label="状态"
                min-width="142">
                <template #default="{ row }">
                    <el-tag :type="row.enabled ? 'success' : 'info'">
                        {{ status(row)
                        }}{{ row.release ? ' · V' + row.release : '' }}
                    </el-tag>
                    <small v-if="row.release && row.changed">
                        有未发布更改
                    </small>
                </template>
            </column>
            <column
                label="执行人"
                prop="owner"
                width="120"
                show-overflow-tooltip />
            <ont-record-columns />
            <column
                label="操作"
                fixed="right"
                width="128">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="emit('design', row.id)">
                            打开
                        </el-button>
                        <el-button
                            link
                            type="danger"
                            v-if="!row.release && canOperate(path, 'delete')"
                            @click="removing = row">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
        <template #overlays>
            <ont-management-dialog
                v-if="removing"
                title="删除草稿"
                width="min(94vw,440px)"
                :busy="busy"
                save-text="确认删除"
                @save="remove"
                @close="cancelRemoval">
                <p>确定删除“{{ removing.name }}”吗？删除后无法恢复。</p>
                <el-alert
                    v-if="warning"
                    :title="warning"
                    type="error"
                    :closable="false" />
            </ont-management-dialog>
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { ref, shallowRef } from 'vue'
import {
    ElButton,
    ElCard,
    ElMessage,
    ElTag,
    ElTableColumn,
    ElAlert,
} from 'element-plus'
import {
    OntManagementDialog,
    OntDataTable,
    OntListPage,
    OntIcon,
    OntRowActions,
    OntRecordColumns,
    useListRefresh,
    usePermissions,
} from '@ontoaxis/ui'
import { fetchRules, deleteRule, path, message, type Summary } from './api'
import { useQuery } from './use-query'
import { status } from './rule-state'
defineOptions({ name: 'AutomatePage' })
const emit = defineEmits<{ design: [id?: string] }>()
const { canOperate } = usePermissions()
const Column = ElTableColumn<Summary>
const removing = shallowRef<Summary>()
const keyword = ref(''),
    query = ref(''),
    page = ref(1),
    filter = ref(''),
    busy = ref(false),
    warning = ref('')
const filters = {
    '': '全部自动化',
    ACTIVE: '运行中',
    PAUSED: '已停用',
    DRAFT: '草稿',
}
const { data, loading, error, refresh } = useQuery((signal) =>
    fetchRules(query.value, filter.value, page.value, signal)
)
useListRefresh(path, refresh)
function selectFilter(value: string) {
    filter.value = value
    page.value = 1
}
function cancelRemoval() {
    removing.value = undefined
    warning.value = ''
}
function search() {
    query.value = keyword.value.trim()
    page.value = 1
    refresh()
}
async function remove() {
    if (!removing.value || busy.value) return
    busy.value = true
    warning.value = ''
    try {
        await deleteRule(removing.value)
        removing.value = undefined
        if (data.value?.items.length === 1 && page.value > 1) page.value--
        refresh()
        ElMessage.success('已删除草稿')
    } catch (e) {
        warning.value = message(e)
    } finally {
        busy.value = false
    }
}
</script>
<style scoped>
nav {
    display: flex;
    flex-direction: column;
    gap: 6px;
    margin-top: 12px;
}
nav .el-button {
    justify-content: flex-start;
    margin: 0;
}
small {
    display: block;
    color: var(--el-text-color-secondary);
    margin-top: 4px;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}
@media (max-width: 960px) {
    nav {
        flex-flow: row wrap;
    }
}
</style>
