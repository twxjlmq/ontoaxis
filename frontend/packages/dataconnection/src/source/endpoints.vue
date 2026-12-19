<template>
    <ont-list-page
        v-model="query"
        title="接口管理"
        description="按接口预览 JSON，或将提取的记录同步到本地。每个接口保留最近 20 个有变化的版本。"
        search-label="搜索接口"
        search-placeholder="输入名称或相对路径"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-button
                :disabled="busy || loading"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <el-button
                v-if="canEdit"
                type="primary"
                :disabled="busy"
                @click="editor = {}">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新增接口
            </el-button>
        </template>
        <el-alert
            v-if="notice"
            :title="notice"
            :type="failed ? 'error' : 'success'"
            show-icon
            @close="notice = ''" />
        <ont-data-table
            :data="rows"
            row-key="id"
            :empty-text="applied ? '没有匹配的接口' : '尚未添加接口'">
            <endpoint-column
                prop="name"
                label="接口名称"
                min-width="144"
                show-overflow-tooltip />
            <endpoint-column
                label="请求方式与路径"
                min-width="184"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-tag
                        size="small"
                        :type="row.method === 'GET' ? 'success' : 'warning'">
                        {{ row.method }}
                    </el-tag>
                    {{ row.path || '来源地址' }}
                </template>
            </endpoint-column>
            <endpoint-column
                label="状态"
                width="80">
                <template #default="{ row }">
                    <ont-status-tag :enabled="row.enabled" />
                </template>
            </endpoint-column>
            <endpoint-column
                label="最近同步"
                min-width="184">
                <template #default="{ row }">
                    <template v-if="row.syncedAt">
                        <div>
                            {{ formatter.format(new Date(row.syncedAt)) }}
                        </div>
                        <el-button
                            v-if="canExecute"
                            type="primary"
                            link
                            :disabled="busy"
                            @click="executeEndpointAction(row, 'snapshot')">
                            查看 {{ row.recordCount }} 条记录
                        </el-button>
                        <span v-else>{{ row.recordCount }} 条记录</span>
                        <el-button
                            v-if="canExecute && source.enabled"
                            type="primary"
                            link
                            :disabled="busy"
                            @click="historyRow = row">
                            历史版本
                        </el-button>
                    </template>
                    <span v-else>未同步</span>
                </template>
            </endpoint-column>
            <ont-record-columns compact />
            <endpoint-column
                v-if="canEdit || canDelete || canExecute"
                label="操作"
                :width="
                    32 +
                    (canExecute ? 188 : 0) +
                    (canEdit ? 98 : 0) +
                    (canDelete ? 52 : 0)
                ">
                <template #default="{ row }">
                    <ont-row-actions>
                        <template v-if="canExecute">
                            <el-button
                                link
                                type="primary"
                                :disabled="
                                    busy || !source.enabled || !row.enabled
                                "
                                :loading="
                                    working?.row.id === row.id &&
                                    working.action === 'preview'
                                "
                                @click="request(row, 'preview')">
                                预览
                            </el-button>
                            <el-button
                                link
                                type="primary"
                                :disabled="
                                    busy || !source.enabled || !row.enabled
                                "
                                :loading="
                                    working?.row.id === row.id &&
                                    working.action === 'sync'
                                "
                                @click="request(row, 'sync')">
                                同步
                            </el-button>
                            <sync-plan
                                v-if="row.method === 'GET'"
                                :source="source"
                                :endpoint-id="row.id"
                                :endpoint-name="row.name"
                                :endpoint-version="row.version"
                                :enabled="row.enabled" />
                        </template>
                        <el-button
                            v-if="canEdit"
                            type="primary"
                            link
                            :disabled="busy"
                            @click="editor = { row }">
                            编辑
                        </el-button>
                        <el-button
                            v-if="canEdit"
                            type="primary"
                            link
                            :disabled="busy"
                            @click="executeEndpointAction(row, 'switch')">
                            {{ row.enabled ? '停用' : '启用' }}
                        </el-button>
                        <el-button
                            v-if="canDelete"
                            type="danger"
                            link
                            :disabled="busy"
                            @click="request(row, 'delete')">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </endpoint-column>
        </ont-data-table>
        <template #overlays>
            <source-versions
                v-if="historyRow && canExecute && source.enabled"
                :source="source"
                :endpoint="historyRow"
                @close="historyRow = null"
                @restored="restored" />
            <endpoint-editor
                v-if="editor"
                :source="source"
                :row="editor.row"
                @close="editor = null"
                @saved="saved" />
            <ont-confirm-dialog
                v-if="pending"
                :title="pending.title"
                :message="pending.message"
                :confirm-text="pending.confirm"
                :confirm-icon="
                    pending.action === 'delete'
                        ? 'lucide:trash-2'
                        : 'lucide:send'
                "
                @close="pending = null"
                @confirm="
                    executeEndpointAction(pending.row, pending.action, true)
                " />
            <ont-management-dialog
                v-if="result"
                :title="result.title"
                :description="
                    result.data.syncedAt
                        ? '同步时间 ' +
                          formatter.format(new Date(result.data.syncedAt))
                        : result.paged
                          ? '仅预览第一页，执行同步时会按分页设置采集。'
                          : '实时请求结果，仅供预览。'
                "
                width="min(94vw, 840px)"
                @close="result = null">
                <el-radio-group
                    v-model="raw"
                    aria-label="查看结果">
                    <el-radio-button :value="false">
                        提取记录（{{ result.data.recordCount }}）
                    </el-radio-button>
                    <el-radio-button
                        v-if="result.data.responseJson"
                        :value="true">
                        原始 JSON
                    </el-radio-button>
                </el-radio-group>
                <pre
                    class="ont-endpoint-output"
                    tabindex="0"
                    >{{ output }}</pre>
                <template #footer>
                    <el-button
                        type="primary"
                        @click="result = null">
                        关闭
                    </el-button>
                </template>
            </ont-management-dialog>
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElRadioButton,
    ElRadioGroup,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import {
    OntRecordColumns,
    OntConfirmDialog,
    OntDataTable,
    OntIcon,
    OntListPage,
    OntManagementDialog,
    OntRowActions,
    OntStatusTag,
} from '@ontoaxis/ui'
import type { Source } from './api'
import {
    fetchEndpoints,
    runEndpoint,
    endpointError,
    type Endpoint,
    type EndpointAction,
    type EndpointResult,
} from './endpoint-api'
import EndpointEditor from './endpoint-editor.vue'
import SyncPlan from './sync-plan.vue'
import SourceVersions from './versions/index.vue'

const { source, canEdit, canDelete, canExecute } = defineProps<{
    source: Source
    canEdit: boolean
    canDelete: boolean
    canExecute: boolean
}>()
const emit = defineEmits<{ changed: [] }>()
const EndpointColumn = ElTableColumn<Endpoint>
const formatter = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium',
})
type Operation = { row: Endpoint; action: EndpointAction }
const working = ref<Operation | null>(null)
const busy = computed(() => !!working.value)
const pending = ref<
    (Operation & { title: string; message: string; confirm: string }) | null
>(null)
const historyRow = ref<Endpoint | null>(null)
function restored() {
    historyRow.value = null
    void load(page.value)
    emit('changed')
}
const editor = ref<{ row?: Endpoint } | null>(null)
const rows = ref<Endpoint[]>([])
const query = ref(''),
    applied = ref(''),
    page = ref(1),
    total = ref(0)
const loading = ref(false),
    error = ref(''),
    notice = ref(''),
    failed = ref(false)
const result = ref<{
        title: string
        data: EndpointResult
        paged: boolean
    } | null>(null),
    raw = ref(false)
const output = computed(() => {
    if (!result.value) return ''
    const { responseJson, recordsJson } = result.value.data
    const json = raw.value ? responseJson : recordsJson
    if (json.length > 65536) return json
    // 大整数等内容经 JavaScript 转换可能丢失精度，只格式化可原样还原的 JSON。
    try {
        const parsed: unknown = JSON.parse(json)
        return JSON.stringify(parsed) === json
            ? JSON.stringify(parsed, null, 2)
            : json
    } catch {
        return json
    }
})
const lifetime = new AbortController()
let current: AbortController | undefined

async function load(target: number) {
    if (lifetime.signal.aborted) return
    current?.abort()
    const controller = (current = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const data = await fetchEndpoints(
            source,
            applied.value,
            target,
            controller.signal
        )
        if (controller.signal.aborted) return
        rows.value = data.items
        page.value = target
        total.value = data.total
    } catch (reason) {
        if (controller.signal.aborted) return
        rows.value = []
        total.value = 0
        error.value = endpointError(reason)
    } finally {
        if (current === controller) loading.value = false
    }
}
function search() {
    applied.value = query.value.trim()
    notice.value = ''
    void load(1)
}
function saved() {
    editor.value = null
    query.value = ''
    search()
    emit('changed')
}
function request(row: Endpoint, action: 'preview' | 'sync' | 'delete') {
    if (action === 'preview' && row.method === 'GET')
        return void executeEndpointAction(row, action)
    const name = '「' + row.name + '」'
    if (action === 'delete') {
        pending.value = {
            row,
            action,
            title: '删除接口',
            message:
                '删除' +
                name +
                '的配置、已同步记录和历史版本？远端数据将保留。',
            confirm: '确认删除',
        }
        return
    }
    const title = action === 'sync' ? '同步' : '预览'
    const warning =
        row.method === 'POST' ? '将实际发送 POST 请求，可能修改远端数据。' : ''
    const destination = row.path
        ? source.address.replace(/\/$/, '') + '/' + row.path
        : source.address
    pending.value = {
        row,
        action,
        title: title + '接口',
        message:
            warning +
            '确认' +
            title +
            name +
            '（' +
            row.method +
            ' ' +
            destination +
            '）？' +
            (action === 'sync'
                ? '成功后将更新当前快照，保留最近 20 个有变化的版本。'
                : ''),
        confirm: '确认' + title,
    }
}
async function executeEndpointAction(
    row: Endpoint,
    action: EndpointAction,
    confirmed = false
) {
    if (busy.value) return
    pending.value = null
    working.value = { row, action }
    notice.value = ''
    failed.value = false
    try {
        const data = await runEndpoint(
            source,
            row,
            action,
            confirmed && row.method === 'POST',
            lifetime.signal
        )
        if (lifetime.signal.aborted) return
        if (data) {
            raw.value = !!data.responseJson
            result.value = {
                data,
                paged: !!row.rules.pagination,
                title:
                    (action === 'preview'
                        ? '预览接口'
                        : action === 'sync'
                          ? '同步成功'
                          : '同步结果') +
                    ' · ' +
                    row.name,
            }
        } else
            notice.value =
                action === 'delete'
                    ? '已删除接口及同步结果。'
                    : row.enabled
                      ? '已停用接口。'
                      : '已启用接口。'
        if (action === 'preview' || action === 'snapshot') return
        await load(
            action === 'delete' && rows.value.length === 1 && page.value > 1
                ? page.value - 1
                : page.value
        )
        emit('changed')
    } catch (reason) {
        if (lifetime.signal.aborted) return
        failed.value = true
        notice.value = endpointError(reason)
    } finally {
        working.value = null
    }
}
onMounted(() => load(1))
onBeforeUnmount(() => {
    current?.abort()
    lifetime.abort()
})
</script>
<style scoped>
.ont-endpoint-output {
    height: min(48dvh, 500px);
    overflow: auto;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    padding: 16px;
    margin: 16px 0 0;
    border-radius: var(--el-border-radius-base);
    background: var(--el-fill-color-light);
    line-height: 1.6;
}
</style>
