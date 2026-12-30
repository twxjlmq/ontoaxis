<template>
    <div class="ont-results">
        <set-toolbar
            v-if="canUseSets"
            :type-id="typeId"
            :query="query"
            :ids="selected"
            :disabled="
                loading || !!error || switching || text.trim() !== query.search
            "
            @pending="suspend"
            @failed="failed"
            @apply="apply"
            @clear="selected = []" />
        <div class="ont-tools">
            <strong>
                {{
                    loading
                        ? '查询中…'
                        : error
                          ? '查询失败'
                          : total.toLocaleString('zh-CN') + ' 个对象'
                }}
            </strong>
            <el-input
                v-model="text"
                maxlength="128"
                aria-label="搜索对象"
                placeholder="搜索对象"
                clearable
                @keyup.enter="search"
                @clear="search">
                <template #append>
                    <el-button
                        aria-label="执行搜索"
                        @click="search">
                        <ont-icon name="lucide:search" />
                    </el-button>
                </template>
            </el-input>
            <object-filters
                v-if="searchable.length"
                :filters="query.filters"
                :properties="
                    properties.filter((p) => searchable.includes(p.code))
                "
                @change="filter" />
            <el-popover
                trigger="click"
                width="min(290px,90vw)">
                <template #reference>
                    <el-button>
                        <template #icon>
                            <ont-icon name="lucide:columns-3" />
                        </template>
                        显示列
                    </el-button>
                </template>
                <el-checkbox-group
                    v-model="columns"
                    class="ont-columns"
                    aria-label="可见属性">
                    <el-checkbox
                        v-for="item in properties"
                        :key="item.code"
                        :value="item.code"
                        :disabled="
                            item.code === definition.titleProperty ||
                            item.code === query.sort
                        "
                        :label="item.name" />
                </el-checkbox-group>
            </el-popover>
            <el-button
                aria-label="刷新结果"
                :disabled="loading"
                @click="load">
                <ont-icon name="lucide:refresh-cw" />
            </el-button>
        </div>
        <p v-if="switching">
            {{
                switchError
                    ? '未能读取集合，请重试或选择其他集合。'
                    : '正在读取集合…'
            }}
        </p>
        <el-alert
            v-else-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                type="primary"
                link
                @click="load">
                重试
            </el-button>
        </el-alert>
        <ont-data-table
            v-else
            :key="generation"
            :default-sort="
                query.sort
                    ? {
                          prop: query.sort,
                          order: query.descending ? 'descending' : 'ascending',
                      }
                    : undefined
            "
            :data="rows"
            row-key="id"
            size="small"
            height="max(310px,calc(100dvh - 395px))"
            :empty-text="
                loading
                    ? '查询中…'
                    : query.filters.length || query.search
                      ? '没有匹配的对象'
                      : '暂无已同步的对象'
            "
            @sort-change="sort">
            <column
                v-if="canSelect"
                width="48"
                align="center">
                <template #header>
                    <el-checkbox
                        aria-label="选择本页"
                        :model-value="allSelected"
                        :indeterminate="someSelected && !allSelected"
                        :disabled="
                            loading ||
                            !rows.length ||
                            (!allSelected && combined.length > 200)
                        "
                        @change="togglePage" />
                </template>
                <template #default="{ row }">
                    <el-checkbox
                        :aria-label="'选择 ' + (row.title || row.businessKey)"
                        :model-value="selected.includes(row.id)"
                        :disabled="
                            selected.length >= 200 && !selected.includes(row.id)
                        "
                        @change="toggleObjectSelection(row.id)" />
                </template>
            </column>
            <column
                v-if="
                    !properties.some((p) => p.code === definition.titleProperty)
                "
                label="对象"
                min-width="190">
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="emit('open', row)">
                        {{ row.title }}
                    </el-button>
                </template>
            </column>
            <column
                v-for="item in visible"
                :key="item.code"
                :prop="item.code"
                :label="
                    item.name + (masked.includes(item.code) ? ' · 受限' : '')
                "
                :sortable="searchable.includes(item.code) ? 'custom' : false"
                show-overflow-tooltip
                :min-width="item.code === definition.titleProperty ? 210 : 155">
                <template #header>
                    <span class="ont-results-header">
                        <ont-field-type-icon
                            v-if="item.type"
                            :type="item.type"
                            decorative />
                        <span>
                            {{
                                item.name +
                                (masked.includes(item.code) ? ' · 受限' : '')
                            }}
                        </span>
                    </span>
                </template>
                <template #default="{ row }">
                    <template v-if="item.code === definition.titleProperty">
                        <el-button
                            link
                            type="primary"
                            @click="emit('open', row)">
                            {{ row.title || row.businessKey }}
                        </el-button>
                        <el-tag
                            v-if="row.deletionCandidate"
                            type="warning">
                            待删除
                        </el-tag>
                    </template>
                    <ont-object-value
                        v-else
                        :property="item"
                        :values="row.properties" />
                </template>
            </column>
            <ont-record-columns compact />
        </ont-data-table>
        <el-pagination
            v-if="total"
            :total="total"
            :page-size="query.pageSize"
            :current-page="query.page"
            :pager-count="5"
            :page-sizes="[20, 50, 100]"
            layout="sizes,prev,pager,next"
            @current-change="page"
            @size-change="size" />
    </div>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCheckbox,
    ElCheckboxGroup,
    ElInput,
    ElPagination,
    ElPopover,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import {
    OntDataTable,
    OntFieldTypeIcon,
    OntIcon,
    OntRecordColumns,
    usePermissions,
} from '@ontoaxis/ui'
import { OntObjectValue } from '@ontoaxis/renderer'
import { failureMessage, HttpError } from '@ontoaxis/web'
import type { Definition } from '../types/api'
import { queryObjects, type Instance, type Filter, type Query } from './api'
import ObjectFilters from './object-filters.vue'
import SetToolbar from '../sets/set-toolbar.vue'
import { emptyQuery, explorerPath } from '../sets/api'
const { definition, typeId, refresh, searchable, masked } = defineProps<{
    definition: Definition
    typeId: string
    refresh: number
    searchable: string[]
    masked: string[]
}>()
const emit = defineEmits<{ open: [instance: Instance] }>()
const Column = ElTableColumn<Instance>
const properties = definition.properties
    .filter((p) => p.display !== 'HIDDEN')
    .sort(
        (a, b) =>
            Number(b.code === definition.titleProperty) -
            Number(a.code === definition.titleProperty)
    )
const columns = ref(properties.slice(0, 8).map((p) => p.code))
const visible = computed(() =>
    properties.filter((p) => columns.value.includes(p.code))
)
const text = ref(''),
    loading = ref(false),
    error = ref(''),
    rows = ref<Instance[]>([]),
    total = ref(0)
const query = reactive<Query>(emptyQuery())
const { can, canOperate } = usePermissions()
const canUseSets = computed(
    () =>
        canOperate(explorerPath, 'browse') &&
        can('object:set:read') &&
        can('object:type:read') &&
        can('object:instance:read')
)
const canSelect = computed(
    () =>
        canUseSets.value &&
        (canOperate(explorerPath, 'create') ||
            canOperate(explorerPath, 'update'))
)
const selected = ref<string[]>([]),
    generation = ref(0),
    switching = ref(false),
    switchError = ref(false)
const combined = computed(() => [
    ...new Set([...selected.value, ...rows.value.map((r) => r.id)]),
])
const allSelected = computed(
    () =>
        rows.value.length > 0 &&
        rows.value.every((r) => selected.value.includes(r.id))
)
const someSelected = computed(() =>
    rows.value.some((r) => selected.value.includes(r.id))
)
function togglePage() {
    if (allSelected.value)
        selected.value = selected.value.filter(
            (id) => !rows.value.some((row) => row.id === id)
        )
    else if (combined.value.length <= 200) selected.value = combined.value
}
function toggleObjectSelection(id: string) {
    if (selected.value.includes(id))
        selected.value = selected.value.filter((item) => item !== id)
    else if (selected.value.length < 200) selected.value.push(id)
}
let current: AbortController | undefined
function suspend() {
    current?.abort()
    switching.value = true
    switchError.value = false
    selected.value = []
    rows.value = []
    total.value = 0
}
function failed() {
    switchError.value = true
}
function apply(input: Query, ids: string[]) {
    switching.value = false
    selected.value = [...ids]
    Object.assign(query, { expression: undefined, keyword: undefined }, input, {
        page: 1,
    })
    text.value = query.search
    if (query.sort && !columns.value.includes(query.sort))
        columns.value.push(query.sort)
    generation.value++
    void load()
}
async function load() {
    if (switching.value) return
    current?.abort()
    const controller = (current = new AbortController())
    loading.value = true
    error.value = ''
    rows.value = []
    try {
        const result = await queryObjects(
            typeId,
            { ...query },
            controller.signal
        )
        if (controller.signal.aborted) return
        if (!result.items.length && query.page > 1) {
            page(1)
            return
        }
        total.value = result.total
        rows.value = result.items
    } catch (e) {
        if (controller.signal.aborted) return
        error.value =
            e instanceof HttpError && [400, 422].includes(e.status)
                ? '查询条件无效，请检查属性值格式或移除筛选。'
                : failureMessage(e)
        total.value = 0
    } finally {
        if (current === controller) loading.value = false
    }
}
function page(target: number) {
    query.page = target
    void load()
}
function size(value: number) {
    query.pageSize = value
    page(1)
}
function search() {
    query.search = text.value.trim()
    page(1)
}
function filter(filters: Filter[]) {
    query.filters = filters
    page(1)
}
function sort({ prop, order }: { prop: string; order: string | null }) {
    query.sort = order ? prop : ''
    query.descending = order !== 'ascending'
    page(1)
}
watch(() => refresh, load)
onMounted(load)
onBeforeUnmount(() => current?.abort())
</script>
<style scoped>
.ont-results {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 14px;
}
.ont-results-header {
    display: inline;
    max-width: 100%;
}
.ont-tools {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
}
.ont-tools strong {
    margin-right: auto;
}
.ont-tools .el-input {
    max-width: min(235px, 100%);
}
.ont-tools button {
    margin: 0;
}
.ont-columns {
    display: grid;
    max-height: 320px;
    overflow: auto;
}
.el-pagination {
    justify-self: end;
    max-width: 100%;
    overflow: auto;
}
</style>
