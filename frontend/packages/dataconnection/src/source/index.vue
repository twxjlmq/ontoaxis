<template>
    <ont-list-page
        title="数据源管理"
        description="管理数据库、文档和 API 接口，测试连接并查看来源信息。"
        v-model="query"
        search-label="搜索数据源"
        search-placeholder="输入名称或地址"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-button
                :disabled="loading || busy"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                :disabled="!types.length || loading || busy"
                @click="edit(null)">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新增数据源
            </el-button>
        </template>
        <el-alert
            v-if="notice"
            :title="notice"
            :type="success ? 'success' : 'error'"
            show-icon
            @close="notice = ''" />
        <ont-data-table
            :data="rows"
            empty-text="暂无符合条件的数据源"
            row-key="id">
            <source-column
                label="数据源名称"
                min-width="176"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="openDetail(row)">
                        {{ row.name }}
                    </el-button>
                </template>
            </source-column>
            <source-column
                prop="address"
                label="来源地址"
                min-width="174"
                show-overflow-tooltip />
            <source-column
                label="类型"
                min-width="112">
                <template #default="{ row }">
                    {{ typeName(row) }}
                </template>
            </source-column>
            <source-column
                prop="owner"
                label="负责人"
                min-width="110"
                show-overflow-tooltip />
            <source-column
                label="状态"
                width="98">
                <template #default="{ row }">
                    <ont-status-tag :enabled="row.enabled" />
                </template>
            </source-column>
            <ont-record-columns />
            <source-column
                label="操作"
                fixed="right"
                :width="canOperate(path, 'update') ? 260 : 164">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            :loading="testing === row.id"
                            :disabled="busy || !row.enabled || !row.connector"
                            @click="test(row)">
                            测试连接
                        </el-button>
                        <el-button
                            link
                            type="primary"
                            :disabled="busy || !row.enabled || !row.connector"
                            v-if="!resourceInfo(row.connector)"
                            @click="browsing = row">
                            浏览库表
                        </el-button>
                        <template v-if="canOperate(path, 'update')">
                            <el-button
                                link
                                type="primary"
                                :disabled="busy"
                                @click="edit(row)">
                                编辑
                            </el-button>
                            <el-button
                                link
                                :type="row.enabled ? 'danger' : 'primary'"
                                :disabled="
                                    busy || (!row.enabled && !row.connector)
                                "
                                @click="pending = row">
                                {{ row.enabled ? '停用' : '启用' }}
                            </el-button>
                        </template>
                    </ont-row-actions>
                </template>
            </source-column>
        </ont-data-table>
        <template #overlays>
            <source-editor
                v-if="editor"
                :row="editing"
                :types="types"
                @close="editor = false"
                @saved="saved" />
            <source-browser
                v-if="browsing"
                :source="browsing"
                :can-pull="canOperate(path, 'update')"
                @pulled="showPulled"
                @close="browsing = null" />
            <ont-confirm-dialog
                v-if="pending"
                :title="pending.enabled ? '停用数据源' : '启用数据源'"
                :message="
                    pending.enabled
                        ? '确认停用“' +
                          pending.name +
                          '”？停用后将无法访问此来源。'
                        : '确认启用“' + pending.name + '”？'
                "
                :confirm-icon="pending.enabled ? 'lucide:pause' : 'lucide:play'"
                @close="pending = null"
                @confirm="toggle(pending)" />
            <source-detail
                v-if="detail"
                :source="detail"
                :types="types"
                :start-tables="startTables"
                :can-sample="canOperate(path, 'execute')"
                @saved="updatedDetail"
                :can-pull="canOperate(path, 'update')"
                :can-delete="canOperate(path, 'delete')"
                @close="detail = null" />
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { computed, ref, onBeforeUnmount, onMounted } from 'vue'
import { ElTableColumn, ElAlert, ElButton } from 'element-plus'
import {
    OntRecordColumns,
    OntConfirmDialog,
    OntDataTable,
    OntListPage,
    OntRowActions,
    OntStatusTag,
    OntIcon,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    type SourceType,
    type Source,
    fetchSources,
    checkSaved,
    resourceInfo,
    connectionError,
    switchSource,
} from './api'
import SourceEditor from './edit.vue'
import SourceBrowser from './browser.vue'
import SourceDetail from './detail.vue'
const SourceColumn = ElTableColumn<Source>
const { canOperate } = usePermissions(),
    path = '/dataconnection/data-sources'
const rows = ref<Source[]>([]),
    types = ref<SourceType[]>([]),
    labels = computed(
        () => new Map(types.value.map((type) => [type.connector, type.name]))
    )
function typeName(row: Source) {
    return labels.value.get(row.connector) ?? (row.connector || '未配置')
}
const loading = ref(false),
    busy = ref(false),
    testing = ref(''),
    notice = ref(''),
    success = ref(false)
const page = ref(1),
    total = ref(0),
    query = ref(''),
    error = ref('')
const editing = ref<Source | null>(null),
    editor = ref(false),
    pending = ref<Source | null>(null),
    browsing = ref<Source | null>(null),
    detail = ref<Source | null>(null)
let applied = '',
    request: AbortController | undefined
const lifetime = new AbortController()
async function load(target: number) {
    if (lifetime.signal.aborted) return
    request?.abort()
    const current = (request = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const data = await fetchSources(applied, target, current.signal)
        if (current.signal.aborted) return
        page.value = target
        rows.value = data.items
        total.value = data.total
        types.value = data.types
    } catch (e) {
        if (current.signal.aborted) return
        error.value = failureMessage(e)
        rows.value = []
        types.value = []
    } finally {
        if (current === request) loading.value = false
    }
}
function search() {
    notice.value = ''
    applied = query.value
    void load(1)
}
function edit(row: Source | null) {
    editing.value = row
    editor.value = true
}
const startTables = ref(false)
function openDetail(row: Source) {
    startTables.value = false
    detail.value = row
}
function updatedDetail(row: Source) {
    detail.value = row
    void load(page.value)
}
function showPulled() {
    startTables.value = true
    detail.value = browsing.value
    browsing.value = null
}
function saved() {
    editor.value = false
    if (!editing.value) query.value = ''
    search()
}
async function toggle(row: Source) {
    pending.value = null
    notice.value = ''
    busy.value = true
    try {
        await switchSource(row)
    } catch (e) {
        success.value = false
        notice.value = failureMessage(e)
    } finally {
        busy.value = false
        await load(page.value)
    }
}
async function test(row: Source) {
    busy.value = true
    testing.value = row.id
    notice.value = ''
    try {
        const info = await checkSaved(row, lifetime.signal)
        success.value = true
        notice.value = '“' + row.name + '”连接成功，' + info + '。'
    } catch (e) {
        success.value = false
        notice.value = connectionError(e, row.connector)
    } finally {
        testing.value = ''
        busy.value = false
    }
}
onMounted(() => load(1))
onBeforeUnmount(() => {
    lifetime.abort()
    request?.abort()
})
</script>
