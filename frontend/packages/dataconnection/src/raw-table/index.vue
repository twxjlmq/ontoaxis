<template>
    <ont-list-page
        v-model="filters.query"
        :title="source ? '已添加的表' : '原始表管理'"
        :description="
            !source
                ? '统一管理各数据库的表结构。同步仅更新字段信息，预览数据不保存。'
                : source.enabled
                  ? '保存源表的字段名和类型，不复制表中数据。'
                  : '数据源已停用，仍可查看上次保存的结构。'
        "
        search-label="搜索原始表"
        search-placeholder="输入库名或表名"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template
            v-if="!source"
            #filters>
            <ont-list-search
                v-model="filters"
                :fields="searchFields"
                :loading="loading"
                :disabled="busy"
                @search="search">
                <template #default="{ field, filters: model }">
                    <el-input
                        v-if="field === 'query'"
                        v-model="model.query"
                        aria-label="搜索原始表"
                        placeholder="输入数据源、库或表名"
                        maxlength="128"
                        clearable />
                    <database-picker
                        v-else
                        v-model="model.source" />
                </template>
            </ont-list-search>
        </template>
        <template #actions>
            <el-button
                :disabled="busy || loading"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
            <el-button
                v-if="canPull"
                type="primary"
                :disabled="busy || (source && !available(source))"
                @click="source ? emit('explore') : (pulling = true)">
                <template #icon><ont-icon name="lucide:import" /></template>
                {{ source ? '探索来源' : '拉取原始表' }}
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
            :empty-text="
                applied.query || applied.source
                    ? '没有匹配的原始表'
                    : '尚未拉取原始表'
            ">
            <raw-column
                label="表名"
                min-width="126"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="viewing = row">
                        {{ row.tableName }}
                    </el-button>
                </template>
            </raw-column>
            <raw-column
                v-if="!source"
                label="数据源"
                min-width="150">
                <template #default="{ row }">
                    <div class="source-identity">
                        <span :title="row.source.name">
                            {{ row.source.name }}
                        </span>
                        <ont-status-tag :enabled="row.source.enabled" />
                    </div>
                </template>
            </raw-column>
            <raw-column
                prop="schemaName"
                label="库 / 模式"
                min-width="92"
                show-overflow-tooltip />
            <raw-column
                prop="fieldCount"
                label="字段数"
                width="74" />
            <raw-column
                label="更新信息"
                min-width="182">
                <template #default="{ row }">
                    <el-popover
                        v-if="row.audit"
                        trigger="click"
                        width="268"
                        placement="bottom-start">
                        <template #reference>
                            <el-button
                                link
                                class="record-time"
                                title="查看创建与更新信息"
                                @click.stop>
                                {{ latestRecord(row).time }}
                            </el-button>
                        </template>
                        <ont-record-details :record="row" />
                    </el-popover>
                    <span v-else>{{ latestRecord(row).time }}</span>
                </template>
            </raw-column>
            <raw-column
                label="操作"
                :fixed="canPull || canDelete || canSample ? false : 'right'"
                :width="
                    92 +
                    (canSample ? 76 : 0) +
                    (canPull ? 76 : 0) +
                    (canDelete ? 48 : 0)
                ">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            type="primary"
                            link
                            @click="viewing = row">
                            查看结构
                        </el-button>
                        <el-button
                            v-if="canSample"
                            type="primary"
                            link
                            :disabled="busy || !available(row.source)"
                            @click="sampling = row">
                            数据预览
                        </el-button>
                        <el-button
                            v-if="canPull"
                            type="primary"
                            link
                            :disabled="busy || !available(row.source)"
                            :loading="
                                working?.row.id === row.id && !working.remove
                            "
                            @click="pending = { row, remove: false }">
                            同步结构
                        </el-button>
                        <el-button
                            v-if="canDelete"
                            type="danger"
                            link
                            :disabled="busy"
                            :loading="
                                working?.row.id === row.id && working.remove
                            "
                            @click="pending = { row, remove: true }">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </raw-column>
        </ont-data-table>
        <template #overlays>
            <pull-dialog
                v-if="pulling && canPull"
                :initial="applied.source"
                :can-sample="canSample"
                @close="pulling = false"
                @tables="showAddedTables"
                @added="load(1)" />
            <source-browser
                v-if="viewing"
                :source="viewing.source"
                :snapshot="viewing"
                @close="viewing = null" />
            <ont-management-dialog
                v-if="sampling && canSample"
                :title="
                    '数据预览 · ' +
                    sampling.schemaName +
                    '.' +
                    sampling.tableName
                "
                :description="
                    sampling.source.name +
                    ' · 按需读取最多 20 行、50 列，长值截断。'
                "
                width="min(94vw, 1040px)"
                @close="sampling = null">
                <div class="sample-content">
                    <sample-table
                        :source="sampling.source"
                        :schema="sampling.schemaName"
                        :table="sampling.tableName" />
                </div>
                <template #footer>
                    <el-button @click="sampling = null">
                        <template #icon><ont-icon name="lucide:x" /></template>
                        关闭
                    </el-button>
                </template>
            </ont-management-dialog>
            <ont-confirm-dialog
                v-if="pending"
                :title="pending.remove ? '删除原始表登记' : '同步表结构'"
                :message="confirmation"
                :confirm-icon="
                    pending.remove ? 'lucide:trash-2' : 'lucide:refresh-cw'
                "
                :confirm-text="pending.remove ? '确认删除' : '确认同步'"
                @close="pending = null"
                @confirm="commit(pending)" />
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElInput,
    ElPopover,
    ElTableColumn,
} from 'element-plus'
import {
    latestRecord,
    OntConfirmDialog,
    OntDataTable,
    OntIcon,
    OntListPage,
    OntListSearch,
    OntManagementDialog,
    OntRecordDetails,
    OntRowActions,
    OntStatusTag,
    usePermissions,
} from '@ontoaxis/ui'
import {
    fetchRawTables,
    deleteRawTable,
    pullRawTable,
    rawError,
    type Source,
    type TableSource,
} from '../source/api'
import SourceBrowser from '../source/browser.vue'
import SampleTable from '../source/sample-table.vue'
import DatabasePicker from './database-picker.vue'
import PullDialog from './pull-dialog.vue'
import { fetchManagedTables, type TableRow } from './api'

defineOptions({ name: 'RawTablesPage' })
const { source } = defineProps<{ source?: Source }>()
const { canOperate } = usePermissions()
const path = source
    ? '/dataconnection/data-sources'
    : '/dataconnection/raw-tables'
const canPull = computed(() => canOperate(path, 'update'))
const canDelete = computed(() => canOperate(path, 'delete'))
const canSample = computed(() => canOperate(path, 'execute'))
const available = (item: TableSource) => item.enabled && !!item.connector
const RawColumn = ElTableColumn<TableRow>
const rows = ref<TableRow[]>([])
type Filters = { query: string; source?: TableSource }
const searchFields = [
    { key: 'query', label: '关键词' },
    { key: 'source', label: '数据源' },
] as const
const filters = ref<Filters>({ query: '' })
const applied = ref<Filters>({ query: '' })
const page = ref(1),
    total = ref(0)
const loading = ref(false),
    error = ref(''),
    notice = ref(''),
    failed = ref(false)
const emit = defineEmits<{ explore: []; changed: [] }>()
const viewing = ref<TableRow | null>(null)
const sampling = ref<TableRow | null>(null)
const pulling = ref(false)
const working = ref<Change | null>(null)
const busy = computed(() => !!working.value)
type Change = { row: TableRow; remove: boolean }
const pending = ref<Change | null>(null)
const confirmation = computed(() => {
    if (!pending.value) return ''
    const { row, remove } = pending.value
    const name =
        '「' +
        row.source.name +
        ' / ' +
        row.schemaName +
        '.' +
        row.tableName +
        '」'
    return remove
        ? '删除' + name + '的登记和已保存的字段结构？源库中的表和数据将保留。'
        : '从数据源重新读取' + name + '，成功后将替换本地保存的字段结构。'
})
let request: AbortController | undefined
let closed = false
async function load(target: number) {
    if (closed) return
    request?.abort()
    const current = (request = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const { query, source: selected } = applied.value
        const result = source
            ? await fetchRawTables(source, query, target, current.signal)
            : await fetchManagedTables(
                  selected?.id,
                  query,
                  target,
                  current.signal
              )
        if (current.signal.aborted) return
        rows.value = result.items
        total.value = result.total
        page.value = target
    } catch (reason) {
        if (current.signal.aborted) return
        error.value = rawError(reason)
        rows.value = []
        total.value = 0
    } finally {
        if (request === current) loading.value = false
    }
}
function search() {
    applied.value = {
        query: filters.value.query.trim(),
        source: filters.value.source,
    }
    notice.value = ''
    void load(1)
}
function showAddedTables(selected: TableSource) {
    pulling.value = false
    filters.value = { source: selected, query: '' }
    search()
}
async function commit({ row, remove }: Change) {
    if (busy.value) return
    pending.value = null
    working.value = { row, remove }
    notice.value = ''
    failed.value = false
    try {
        if (remove) {
            await deleteRawTable(row.source, row)
            notice.value = '已删除原始表登记，源表保持不变。'
            await load(
                rows.value.length === 1 && page.value > 1
                    ? page.value - 1
                    : page.value
            )
        } else {
            const saved = await pullRawTable(
                row.source,
                row.schemaName,
                row.tableName,
                row
            )
            const result =
                saved.fingerprint === row.fingerprint
                    ? '结构未变化'
                    : '结构已更新'
            notice.value = result + '，共 ' + saved.fieldCount + ' 个字段。'
            await load(1)
        }
        emit('changed')
    } catch (reason) {
        failed.value = true
        notice.value = rawError(reason)
    } finally {
        working.value = null
    }
}
onMounted(() => load(1))
onBeforeUnmount(() => {
    closed = true
    request?.abort()
})
</script>
<style scoped>
.record-time {
    white-space: nowrap;
}
.source-identity {
    display: flex;
    align-items: center;
    gap: 8px;
}
.source-identity > span:first-child {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
.sample-content {
    height: min(60dvh, 540px);
}
</style>
