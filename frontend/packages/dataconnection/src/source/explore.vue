<template>
    <div class="source-explorer">
        <aside>
            <div class="source-bar ont-dialog-section-heading">
                <h3>预览来源</h3>
                <el-button
                    link
                    type="primary"
                    :disabled="adding"
                    @click="refresh">
                    <template #icon>
                        <ont-icon name="lucide:refresh-cw" />
                    </template>
                    刷新
                </el-button>
            </div>
            <el-input
                v-model="query"
                clearable
                placeholder="搜索库或已展开的表"
                aria-label="搜索来源"
                maxlength="256" />
            <div class="tree">
                <strong>
                    <ont-icon name="lucide:database" />
                    {{ source.name }}
                </strong>
                <el-alert
                    v-if="treeError"
                    type="error"
                    :title="treeError"
                    :closable="false" />
                <p v-else-if="!visibleSchemas.length">
                    {{ loadingTree ? '正在读取来源…' : '没有匹配的库或模式' }}
                </p>
                <div
                    v-for="schemaName in visibleSchemas.slice(0, schemasLimit)"
                    :key="schemaName">
                    <button
                        :aria-expanded="schema === schemaName"
                        :disabled="adding"
                        @click="expand(schemaName)">
                        <ont-icon
                            :name="
                                schema === schemaName
                                    ? 'lucide:chevron-down'
                                    : 'lucide:chevron-right'
                            " />
                        <ont-icon name="lucide:folder" />
                        <span :title="schemaName">{{ schemaName }}</span>
                    </button>
                    <div
                        class="leaves"
                        v-if="schema === schemaName">
                        <p v-if="loadingTree">正在加载表…</p>
                        <p v-else-if="!visibleTables.length">没有匹配的表</p>
                        <button
                            v-for="name in visibleTables.slice(0, tablesLimit)"
                            :key="name"
                            :class="{ selected: table === name }"
                            :disabled="adding"
                            @click="select(name)">
                            <ont-icon name="lucide:table-2" />
                            <span :title="name">{{ name }}</span>
                            <small v-if="registered.has(name)">已添加</small>
                        </button>
                        <el-button
                            v-if="visibleTables.length > tablesLimit"
                            link
                            type="primary"
                            @click="tablesLimit += 100">
                            加载更多表
                        </el-button>
                    </div>
                </div>
                <el-button
                    v-if="visibleSchemas.length > schemasLimit"
                    link
                    type="primary"
                    @click="schemasLimit += 100">
                    加载更多库
                </el-button>
            </div>
        </aside>
        <section>
            <div class="source-bar ont-dialog-section-heading">
                <h3>{{ table ? schema + '.' + table : '表预览' }}</h3>
                <div>
                    <el-button
                        v-if="added"
                        type="primary"
                        link
                        @click="emit('tables')">
                        查看已添加的表
                    </el-button>
                    <el-button
                        v-if="canPull"
                        type="primary"
                        :loading="adding"
                        :disabled="added || !fields.length || loadingFields"
                        @click="add">
                        <template #icon>
                            <ont-icon
                                :name="
                                    added ? 'lucide:check' : 'lucide:plus'
                                " />
                        </template>
                        {{ added ? '已添加到原始表' : '添加到原始表' }}
                    </el-button>
                </div>
            </div>
            <el-empty
                v-if="!table"
                description="在左侧展开库或模式，选择一张表进行预览" />
            <template v-else>
                <div class="source-bar ont-dialog-section-heading">
                    <el-radio-group
                        v-model="mode"
                        aria-label="预览内容">
                        <el-radio-button value="fields">
                            字段结构（{{ fields.length }}）
                        </el-radio-button>
                        <el-radio-button
                            v-if="canSample"
                            value="sample"
                            :disabled="!fields.length">
                            数据预览
                        </el-radio-button>
                    </el-radio-group>
                    <el-input
                        v-if="mode === 'fields'"
                        v-model="fieldQuery"
                        placeholder="搜索字段名或类型"
                        aria-label="搜索字段"
                        clearable
                        maxlength="128" />
                    <span v-else>最多显示 20 行、50 列，长值截断</span>
                </div>
                <el-alert
                    v-if="notice"
                    :type="failed ? 'error' : 'success'"
                    :title="notice"
                    @close="notice = ''" />
                <el-alert
                    v-if="previewError"
                    type="error"
                    :title="previewError"
                    :closable="false" />
                <div
                    class="preview-table"
                    v-else-if="mode === 'fields'">
                    <ont-data-table
                        height="100%"
                        :data="filtered.slice((page - 1) * 50, page * 50)"
                        row-key="name"
                        :empty-text="
                            loadingFields ? '正在读取字段…' : '无匹配字段'
                        ">
                        <el-table-column
                            label="字段名"
                            prop="name"
                            min-width="150"
                            show-overflow-tooltip>
                            <template #default="{ row }">
                                <ont-field-type-icon
                                    :type="row.type"
                                    decorative />
                                {{ row.name }}
                            </template>
                        </el-table-column>
                        <el-table-column
                            label="字段类型"
                            prop="type"
                            min-width="140"
                            show-overflow-tooltip />
                    </ont-data-table>
                </div>
                <div
                    class="preview-table"
                    v-else-if="canSample">
                    <sample-table
                        :source="source"
                        :schema="schema"
                        :table="table"
                        :fields="fields" />
                </div>
                <el-pagination
                    v-if="mode === 'fields' && filtered.length > 50"
                    v-model:current-page="page"
                    :page-size="50"
                    :total="filtered.length"
                    layout="prev, pager, next" />
            </template>
        </section>
    </div>
</template>
<script setup lang="ts">
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import {
    ElButton,
    ElAlert,
    ElInput,
    ElEmpty,
    ElPagination,
    ElRadioGroup,
    ElRadioButton,
    ElTableColumn,
} from 'element-plus'
import { OntIcon, OntDataTable, OntFieldTypeIcon } from '@ontoaxis/ui'
import {
    fetchMetadata,
    registeredNames,
    pullRawTable,
    rawError,
    connectionError,
    type TableSource,
    type Metadata,
} from './api'
import SampleTable from './sample-table.vue'
const { source, canSample, canPull } = defineProps<{
    source: TableSource
    canSample: boolean
    canPull: boolean
}>()
const emit = defineEmits<{ added: []; tables: []; busy: [value: boolean] }>()
const schema = ref(''),
    table = ref(''),
    query = ref(''),
    fieldQuery = ref(''),
    page = ref(1)
const schemas = ref<string[]>([]),
    tables = ref<string[]>([]),
    registered = ref(new Set<string>()),
    fields = ref<Metadata[]>([])
const mode = ref('fields')
const loadingTree = ref(false),
    loadingFields = ref(false),
    treeError = ref(''),
    previewError = ref('')
const notice = ref(''),
    failed = ref(false),
    adding = ref(false)
const schemasLimit = ref(100),
    tablesLimit = ref(100)
const matches = (name: string) =>
    name.toLowerCase().includes(query.value.trim().toLowerCase())
const visibleTables = computed(() =>
    tables.value.filter((name) => matches(schema.value) || matches(name))
)
const visibleSchemas = computed(() =>
    schemas.value.filter((name) => matches(name) || name === schema.value)
)
const filtered = computed(() =>
    fields.value.filter((f) =>
        (f.name + ' ' + f.type)
            .toLowerCase()
            .includes(fieldQuery.value.trim().toLowerCase())
    )
)
const added = computed(() => registered.value.has(table.value))
let tree: AbortController | undefined, preview: AbortController | undefined
watch(fieldQuery, () => (page.value = 1))
function clearPreview() {
    preview?.abort()
    table.value = ''
    fields.value = []
    fieldQuery.value = ''
    page.value = 1
    notice.value = ''
    previewError.value = ''
    mode.value = 'fields'
}
async function branch(name: string) {
    tree?.abort()
    const current = (tree = new AbortController())
    clearPreview()
    schema.value = name
    tables.value = []
    registered.value = new Set()
    tablesLimit.value = 100
    loadingTree.value = true
    treeError.value = ''
    try {
        const [items, stored] = await Promise.all([
            fetchMetadata(source.id, current.signal, name),
            name ? registeredNames(source, name, current.signal) : undefined,
        ])
        if (current.signal.aborted) return
        if (stored) {
            tables.value = items.map((i) => i.name)
            registered.value = stored
        } else schemas.value = items.map((i) => i.name)
    } catch (e) {
        if (!current.signal.aborted) treeError.value = connectionError(e)
    } finally {
        if (current === tree) loadingTree.value = false
    }
}
function refresh() {
    schemas.value = []
    schemasLimit.value = 100
    query.value = ''
    void branch('')
}
function expand(name: string) {
    if (name !== schema.value) {
        void branch(name)
        return
    }
    tree?.abort()
    clearPreview()
    schema.value = ''
    treeError.value = ''
    loadingTree.value = false
}
async function select(name: string) {
    clearPreview()
    table.value = name
    const current = (preview = new AbortController())
    loadingFields.value = true
    try {
        const data = await fetchMetadata(
            source.id,
            current.signal,
            schema.value,
            name
        )
        if (!current.signal.aborted) fields.value = data
    } catch (e) {
        if (!current.signal.aborted) previewError.value = connectionError(e)
    } finally {
        if (current === preview) loadingFields.value = false
    }
}
async function add() {
    if (
        !canPull ||
        adding.value ||
        !table.value ||
        added.value ||
        !fields.value.length
    )
        return
    adding.value = true
    emit('busy', true)
    notice.value = ''
    failed.value = false
    try {
        const row = await pullRawTable(source, schema.value, table.value)
        registered.value.add(row.tableName)
        notice.value =
            '已添加 ' +
            row.schemaName +
            '.' +
            row.tableName +
            '，共 ' +
            row.fieldCount +
            ' 个字段。'
        emit('added')
    } catch (e) {
        failed.value = true
        notice.value = rawError(e, true)
    } finally {
        adding.value = false
        emit('busy', false)
    }
}
onMounted(refresh)
onBeforeUnmount(() => {
    tree?.abort()
    preview?.abort()
})
</script>
<style scoped>
.source-explorer {
    height: 100%;
    display: grid;
    grid-template-columns: clamp(240px, 25%, 360px) minmax(0, 1fr);
    gap: 20px;
    min-height: 420px;
}
aside,
section {
    display: flex;
    flex-direction: column;
    min-height: 0;
    gap: 16px;
    padding: 18px;
    border-radius: 14px;
    border: 1px solid var(--el-border-color-lighter);
    background: var(--el-bg-color);
}
.tree {
    overflow: auto;
    min-height: 0;
}
.tree strong,
.tree button {
    display: flex;
    gap: 8px;
    align-items: center;
    font: inherit;
    background: transparent;
    text-align: left;
    color: inherit;
    width: 100%;
    border: 0;
    border-radius: 6px;
    padding: 9px 6px;
    box-sizing: border-box;
}
.tree strong {
    font-weight: 600;
    overflow-wrap: anywhere;
}
.tree button {
    cursor: pointer;
}
.tree button:hover {
    background: var(--el-fill-color-light);
}
.tree button.selected {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
}
.tree button span {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
    min-width: 0;
}
.tree small {
    margin-left: auto;
    color: var(--el-color-success);
    white-space: nowrap;
}
.leaves {
    margin-left: 28px;
}
.source-bar {
    flex-wrap: wrap;
}
.source-bar .el-input {
    width: min(250px, 100%);
}
h3 {
    overflow-wrap: anywhere;
}
.preview-table {
    flex: 1;
    min-height: 0;
}
@media (max-width: 800px) {
    .source-explorer {
        height: auto;
        grid-template-columns: minmax(0, 1fr);
        grid-template-rows: 300px 510px;
        gap: 12px;
    }
    aside,
    section {
        padding: 12px;
        gap: 10px;
    }
}
</style>
