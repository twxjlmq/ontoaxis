<template>
    <ont-management-dialog
        :title="
            snapshot
                ? '原始表结构 · ' +
                  snapshot.schemaName +
                  '.' +
                  snapshot.tableName
                : '浏览库表 · ' + source.name
        "
        :busy="pulling"
        :description="snapshot ? '数据源 · ' + source.name : undefined"
        class="ont-source-browser"
        width="min(94vw, 840px)"
        @close="emit('close')">
        <el-form
            v-if="!snapshot"
            :disabled="pulling"
            class="ont-source-selectors"
            label-position="top">
            <el-form-item
                class="ont-source-selector"
                label="库 / 模式">
                <el-select-v2
                    v-model="schema"
                    :options="schemaOptions"
                    aria-label="库 / 模式"
                    filterable
                    placeholder="选择库或模式"
                    :disabled="!schemas.length"
                    @change="chooseSchema" />
            </el-form-item>
            <el-form-item
                class="ont-source-selector"
                label="表">
                <el-select-v2
                    v-model="table"
                    :options="tableOptions"
                    aria-label="数据表"
                    filterable
                    :placeholder="schema ? '按表名搜索' : '请先选择库或模式'"
                    :disabled="!tables.length"
                    @change="chooseTable" />
            </el-form-item>
        </el-form>
        <div class="ont-dialog-section-heading ont-source-toolbar">
            <h3>
                字段列表
                <span v-if="fields.length">（{{ matched.length }}）</span>
            </h3>
            <div class="ont-source-search">
                <ont-list-search
                    v-model="filters"
                    :disabled="!fields.length"
                    :fields="searchFields"
                    @search="search"
                    v-slot="{ filters: values }">
                    <el-input
                        v-model="values.query"
                        :disabled="!fields.length"
                        aria-label="搜索字段"
                        maxlength="128"
                        clearable
                        placeholder="输入字段名或类型" />
                </ont-list-search>
            </div>
        </div>
        <el-alert
            v-if="pullError"
            type="error"
            show-icon
            :title="pullError"
            @close="pullError = ''" />
        <div
            class="ont-source-fields"
            :aria-busy="loading">
            <el-alert
                v-if="error"
                type="error"
                show-icon
                :closable="false"
                :title="error" />
            <ont-data-table
                v-else
                :data="shown"
                :empty-text="emptyText"
                row-key="name"
                height="100%">
                <el-table-column
                    prop="name"
                    label="字段名"
                    min-width="120"
                    show-overflow-tooltip>
                    <template #default="{ row }">
                        <ont-field-type-icon
                            :type="row.type"
                            decorative />
                        {{ row.name }}
                    </template>
                </el-table-column>
                <el-table-column
                    prop="type"
                    label="字段类型"
                    min-width="120"
                    show-overflow-tooltip />
            </ont-data-table>
        </div>
        <el-pagination
            v-if="matched.length > pageSize"
            v-model:current-page="page"
            class="ont-source-pages"
            :page-size="pageSize"
            :total="matched.length"
            layout="prev, pager, next"
            :pager-count="5"
            size="small" />
        <template #footer>
            <el-button
                :disabled="loading || pulling"
                @click="refresh">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                重新加载
            </el-button>
            <el-button
                :disabled="pulling"
                :type="canPull ? 'default' : 'primary'"
                @click="emit('close')">
                <template #icon><ont-icon name="lucide:x" /></template>
                关闭
            </el-button>
            <el-button
                v-if="canPull"
                type="primary"
                :loading="pulling"
                :disabled="loading || !table || !fields.length"
                @click="pull">
                <template #icon><ont-icon name="lucide:import" /></template>
                拉取原始表
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, onMounted, onBeforeUnmount, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElSelectV2,
    ElPagination,
    ElInput,
    ElTableColumn,
} from 'element-plus'
import {
    OntManagementDialog,
    OntDataTable,
    OntFieldTypeIcon,
    OntListSearch,
    OntIcon,
} from '@ontoaxis/ui'
import {
    fetchMetadata,
    fetchRawFields,
    pullRawTable,
    rawError,
    type RawTable,
    connectionError,
    type TableSource,
    type Metadata,
} from './api'

const { source, snapshot, canPull } = defineProps<{
    source: TableSource
    snapshot?: RawTable
    canPull?: boolean
}>()
const emit = defineEmits<{ close: []; pulled: [table: RawTable] }>()
const pulling = ref(false)
const pullError = ref('')
const schema = ref(''),
    table = ref(''),
    schemas = ref<Metadata[]>([]),
    tables = ref<Metadata[]>([]),
    fields = ref<Metadata[]>([])
const loading = ref(false),
    error = ref('')
function option(item: Metadata) {
    return { label: item.name, value: item.name }
}
const schemaOptions = computed(() => schemas.value.map(option))
const tableOptions = computed(() => tables.value.map(option))
const filters = ref({ query: '' }),
    term = ref(''),
    page = ref(1),
    pageSize = 30
const searchFields = [{ key: 'query', label: '字段名或类型' }] as const
const emptyText = computed(() => {
    if (loading.value) return '正在读取结构…'
    if (snapshot) return term.value ? '没有匹配的字段' : '没有已保存的字段'
    if (!schemas.value.length) return '没有可访问的库或模式'
    if (!schema.value) return '请选择库或模式和数据表，查看字段信息'
    if (!tables.value.length) return '当前模式没有可访问的表'
    if (!table.value) return '请选择数据表，查看字段信息'
    return term.value ? '没有匹配的字段' : '没有可访问的字段'
})
const matched = computed(() =>
    fields.value.filter(
        (field) =>
            field.name.toLowerCase().includes(term.value) ||
            field.type.toLowerCase().includes(term.value)
    )
)
const shown = computed(() =>
    matched.value.slice((page.value - 1) * pageSize, page.value * pageSize)
)
function search() {
    term.value = filters.value.query.trim().toLowerCase()
    page.value = 1
}
let request: AbortController | undefined
function refresh() {
    schema.value = ''
    schemas.value = []
    chooseSchema()
}
function chooseSchema() {
    table.value = ''
    tables.value = []
    chooseTable()
}
async function chooseTable() {
    request?.abort()
    const current = (request = new AbortController())
    loading.value = true
    error.value = ''
    pullError.value = ''
    fields.value = []
    filters.value.query = ''
    search()
    try {
        const rows = snapshot
            ? await fetchRawFields(source, snapshot, current.signal)
            : await fetchMetadata(
                  source.id,
                  current.signal,
                  schema.value,
                  table.value
              )
        if (current.signal.aborted) return
        if (snapshot || table.value) fields.value = rows
        else if (schema.value) tables.value = rows
        else schemas.value = rows
    } catch (e) {
        if (!current.signal.aborted)
            error.value = snapshot ? rawError(e) : connectionError(e)
    } finally {
        if (current === request) loading.value = false
    }
}
async function pull() {
    if (!canPull || pulling.value || !fields.value.length) return
    pulling.value = true
    pullError.value = ''
    try {
        const saved = await pullRawTable(source, schema.value, table.value)
        emit('pulled', saved)
    } catch (reason) {
        pullError.value = rawError(reason, true)
    } finally {
        pulling.value = false
    }
}
onMounted(refresh)
onBeforeUnmount(() => request?.abort())
</script>

<style>
/* 保持标题、选择区和页脚的位置稳定，字段表格使用剩余高度。 */
.ont-source-browser {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: auto minmax(0, 1fr) auto;
    height: min(92dvh, 960px);
}
.ont-source-browser .ont-dialog-title,
.ont-source-browser .ont-dialog-description {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
.ont-source-browser .ont-dialog-content {
    display: flex;
    flex-direction: column;
    gap: 16px;
    height: 100%;
    max-height: none;
}
.ont-source-selectors {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 16px;
}
.ont-source-selectors .ont-source-selector {
    min-width: 0;
    margin-bottom: 0;
}
.ont-source-toolbar {
    flex: none;
}
.ont-source-toolbar h3 span {
    color: var(--el-text-color-secondary);
    font-weight: 400;
}
.ont-source-search {
    width: min(100%, 360px);
}
.ont-source-search .ont-list-search {
    justify-content: flex-end;
}
.ont-source-fields {
    flex: 1 0 144px;
    min-height: 0;
}
.ont-source-pages {
    flex: none;
    justify-content: flex-end;
}
@media (max-width: 560px) {
    .ont-source-browser .ont-dialog-content,
    .ont-source-selectors {
        gap: 12px;
    }
    .ont-source-toolbar h3 {
        display: none;
    }
    .ont-source-search {
        width: 100%;
    }
    .ont-source-search .ont-list-search {
        justify-content: space-between;
    }
}
@media (max-height: 540px) {
    .ont-source-browser .ont-dialog-header {
        padding-bottom: 8px;
    }
    .ont-source-browser .ont-dialog-body {
        padding-block: 12px;
    }
    .ont-source-browser .ont-dialog-footer {
        padding-top: 8px;
    }
    .ont-source-browser .ont-dialog-content {
        gap: 12px;
    }
    .ont-source-fields {
        flex-basis: 104px;
    }
}
</style>
