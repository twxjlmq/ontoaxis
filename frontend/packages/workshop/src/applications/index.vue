<template>
    <section
        v-if="runId"
        class="ont-run">
        <header>
            <el-button
                text
                @click="navigate(can('workshop:app:read') ? path : '/')">
                <template #icon><ont-icon name="lucide:arrow-left" /></template>
                返回
            </el-button>
            <strong>{{ app?.definition.name }}</strong>
            <el-tag
                v-if="app"
                type="info">
                V{{ app.summary.release }}
            </el-tag>
        </header>
        <el-skeleton
            v-if="reading"
            animated />
        <el-result
            v-else-if="issue"
            icon="warning"
            title="暂时无法运行"
            :sub-title="issue">
            <template #extra>
                <el-button @click="retry">重试</el-button>
            </template>
        </el-result>
        <runtime-workspace
            v-else-if="app"
            :key="app.summary.id"
            :definition="app.definition"
            :app-id="app.summary.id"
            :release="app.summary.release"
            :version="app.summary.version" />
    </section>
    <ont-list-page
        v-else
        title="Workshop"
        description="组合对象、函数和动作，构建并发布业务应用。"
        v-model="keyword"
        search-label="搜索应用"
        search-placeholder="输入应用名称或说明"
        :loading="loading"
        :page="page"
        :total="data?.total ?? 0"
        :error="error"
        @search="search"
        @retry="refresh"
        @page-change="page = $event">
        <template #actions>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                @click="emit('design')">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建应用
            </el-button>
        </template>
        <ont-data-table
            :data="data?.items ?? []"
            row-key="id"
            empty-text="暂无匹配的应用">
            <column
                label="应用名称"
                min-width="200"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="emit('design', row.id)">
                        <template #icon>
                            <ont-icon name="lucide:panels-top-left" />
                        </template>
                        {{ row.name }}
                    </el-button>
                    <small>{{ row.description }}</small>
                </template>
            </column>
            <column
                label="发布状态"
                min-width="150">
                <template #default="{ row }">
                    <el-tag :type="row.release ? 'success' : 'info'">
                        {{ row.release ? '已发布 · V' + row.release : '草稿' }}
                    </el-tag>
                    <small v-if="row.release && row.changed">
                        有未发布更改
                    </small>
                </template>
            </column>
            <ont-record-columns />
            <column
                label="操作"
                fixed="right"
                width="196">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="emit('design', row.id)">
                            打开
                        </el-button>
                        <el-button
                            v-if="row.release && canOperate(path, 'execute')"
                            link
                            type="primary"
                            @click="
                                navigate(
                                    '/workshop/run/' +
                                        encodeURIComponent(row.id)
                                )
                            ">
                            运行
                        </el-button>
                        <el-button
                            v-if="canOperate(path, 'create')"
                            link
                            type="primary"
                            @click="confirm = { row, mode: 'copy' }">
                            复制
                        </el-button>
                        <el-button
                            v-if="canOperate(path, 'delete')"
                            link
                            type="danger"
                            @click="confirm = { row, mode: 'delete' }">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
        <template #overlays>
            <ont-management-dialog
                v-if="confirm"
                :title="confirm.mode === 'copy' ? '复制应用' : '删除应用'"
                width="min(94vw,440px)"
                :busy="busy"
                :save-text="confirm.mode === 'copy' ? '确认复制' : '确认删除'"
                @close="cancel"
                @save="commit">
                <p v-if="confirm.mode === 'copy'">
                    将“{{ confirm.row.name }}”的工作定义复制为独立草稿。
                </p>
                <p v-else>
                    确定删除“{{ confirm.row.name }}”吗？删除后该应用将无法访问。
                </p>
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
    ElAlert,
    ElButton,
    ElMessage,
    ElResult,
    ElSkeleton,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import {
    OntIcon,
    OntListPage,
    OntManagementDialog,
    OntDataTable,
    OntRecordColumns,
    OntRowActions,
    useListRefresh,
    usePermissions,
} from '@ontoaxis/ui'
import {
    path,
    copyApp,
    deleteApp,
    fetchApps,
    message,
    runApp,
    type Summary,
} from './api'
import { useLoad } from './use-load'
import RuntimeWorkspace from '../runtime/workspace.vue'

defineOptions({ name: 'WorkshopApps' })
const { runId } = defineProps<{
    runId?: string
    navigate: (path: string) => void
}>()
const emit = defineEmits<{ design: [id?: string] }>()
const { canOperate, can } = usePermissions()
const Column = ElTableColumn<Summary>
const confirm = shallowRef<{ row: Summary; mode: 'copy' | 'delete' }>()
const busy = ref(false),
    warning = ref(''),
    keyword = ref(''),
    query = ref(''),
    page = ref(1)
const { data, loading, error, refresh } = useLoad((signal) =>
    runId ? undefined : fetchApps(query.value, page.value, signal)
)
const {
    data: app,
    error: issue,
    loading: reading,
    refresh: retry,
} = useLoad((signal) => (runId ? runApp(runId, signal) : undefined))
if (!runId) useListRefresh(path, refresh)
function search() {
    query.value = keyword.value.trim()
    page.value = 1
    refresh()
}

function cancel() {
    confirm.value = undefined
    warning.value = ''
}
async function commit() {
    if (!confirm.value || busy.value) return
    busy.value = true
    warning.value = ''
    const { row, mode } = confirm.value
    try {
        if (mode === 'delete') {
            await deleteApp(row)
            if (page.value > 1 && data.value?.items.length === 1) page.value--
            ElMessage.success('应用已删除')
            refresh()
        } else {
            const result = await copyApp(row)
            ElMessage.success('已复制为新草稿')
            refresh()
            emit('design', result.summary.id)
        }
        cancel()
    } catch (e) {
        warning.value = message(e)
    } finally {
        busy.value = false
    }
}
</script>
<style scoped>
small {
    display: block;
    color: var(--el-text-color-secondary);
    text-overflow: ellipsis;
    white-space: nowrap;
    overflow: hidden;
    margin-top: 4px;
}
.ont-run {
    display: grid;
    grid-template-rows: auto minmax(0, 1fr);
    height: 100%;
    overflow: auto;
}
header {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 6px 12px;
    border-bottom: 1px solid var(--el-border-color);
}
strong {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
</style>
