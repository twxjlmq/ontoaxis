<template>
    <section>
        <div class="ont-steps">
            <path-step
                v-for="(start, index) in starts"
                :key="start.key"
                :type-id="start.type"
                :number="index + 1"
                :name="start.name"
                :picked="steps[index]"
                @clear="truncate(index)"
                @choose="(row, reverse) => choose(index, row, reverse)" />
        </div>
        <div class="ont-toolbar">
            <template v-if="endpoint">
                <el-select
                    v-model="mode"
                    aria-label="终点过滤方式"
                    class="ont-mode"
                    @change="clearFilter">
                    <el-option
                        value="all"
                        label="全部终点" />
                    <el-option
                        value="search"
                        label="终点名称" />
                    <el-option
                        value="object"
                        label="指定终点" />
                </el-select>
                <el-input
                    v-if="mode === 'search'"
                    class="ont-filter"
                    v-model="search"
                    aria-label="终点名称"
                    placeholder="请输入终点名称"
                    maxlength="128"
                    clearable
                    @input="reset"
                    @keydown.enter.prevent="load(1)" />
                <div
                    v-if="mode === 'object'"
                    class="ont-filter">
                    <resource-select
                        :key="endpoint.type"
                        placeholder="搜索终点对象"
                        :query="instanceChoices(endpoint.type)"
                        :value="target?.id || ''"
                        :label="target?.name"
                        @change="setTarget" />
                </div>
            </template>
            <el-button
                type="primary"
                :loading="loading"
                :disabled="!ready"
                @click="load(1)">
                查询路径
            </el-button>
            <graph-views
                v-if="!readOnly"
                :start-id="startId"
                :query="result ? query(1) : undefined"
                :table="display === '表格'"
                :disabled="loading"
                @open="restore" />
        </div>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false" />
        <template v-else-if="result">
            <div class="ont-toolbar">
                <el-segmented
                    v-model="display"
                    :options="['关系图', '表格']"
                    aria-label="路径视图" />
                <p>
                    {{ result.total }} 个关联终点 ·
                    {{
                        result.plan === 'NEO4J'
                            ? 'Neo4j + PostgreSQL'
                            : 'PostgreSQL'
                    }}
                    · 每个终点展示一条路径
                </p>
            </div>
            <relationship-graph
                v-show="display === '关系图'"
                inspect
                v-if="paths.length"
                :paths="paths"
                @open="(id, type) => emit('open', id, type)" />
            <ont-data-table
                v-if="display === '表格' || !paths.length"
                size="small"
                :data="paths"
                row-key="key"
                empty-text="没有匹配的路径">
                <column
                    v-for="(step, index) in steps"
                    :key="index + '-' + step.id"
                    :label="step.name"
                    min-width="160">
                    <template #default="{ row }">
                        <el-button
                            v-if="row.nodes[index + 1]"
                            link
                            type="primary"
                            @click="visit(row, index + 1)">
                            {{ row.nodes[index + 1]?.title }}
                        </el-button>
                    </template>
                </column>
            </ont-data-table>
            <el-pagination
                layout="total, prev, slot, next"
                :total="result.total"
                :page-size="10"
                :current-page="page"
                @current-change="load">
                {{ page }}
            </el-pagination>
        </template>
    </section>
</template>
<script setup lang="ts">
import { ref, computed, onBeforeUnmount } from 'vue'
import {
    ElButton,
    ElAlert,
    ElPagination,
    ElTableColumn,
    ElSelect,
    ElOption,
    ElInput,
    ElSegmented,
} from 'element-plus'
import { OntDataTable } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    fetchPaths,
    fetchLink,
    type GraphView,
    type GraphQuery,
    type PathResult,
    type LinkType,
} from './api'
import { fetchObject } from '../explorer/api'
import { instanceChoices } from '../actions/choices'
import ResourceSelect from '../actions/resource-select.vue'
import GraphViews from './graph-views.vue'
import PathStep from './path-step.vue'
import RelationshipGraph from './relationship-graph.vue'
const { startId, typeId } = defineProps<{
    startId: string
    typeId: string
    readOnly?: boolean
}>()
const emit = defineEmits<{ open: [id: string, typeId: string] }>()
type Route = PathResult['paths'][number]
const Column = ElTableColumn<Route>
type Step = ReturnType<typeof step>
const steps = ref<Step[]>([])
const endpoint = computed(() => steps.value.at(-1))
const mode = ref<'all' | 'object' | 'search'>('all')
const display = ref('关系图'),
    search = ref(''),
    target = ref<{ id: string; name: string }>()
const ready = computed(
    () =>
        !!endpoint.value &&
        (mode.value === 'all' ||
            (mode.value === 'object' ? !!target.value : !!search.value.trim()))
)
const starts = computed(() => [
    { type: typeId, name: '起点对象', key: 'origin' },
    ...steps.value.slice(0, 2).map((s, i) => ({
        type: s.type,
        name: s.name,
        key: i + '-' + s.id + '-' + s.reverse,
    })),
])
const result = ref<PathResult>(),
    page = ref(1),
    loading = ref(false),
    error = ref('')
const paths = computed(
    () =>
        result.value?.paths.map((p) => ({
            ...p,
            key: p.edgeIds.join('/'),
            labels: steps.value.map((s) => s.label),
        })) ?? []
)
function visit(row: Route, index: number) {
    const node = row.nodes[index]
    if (node) emit('open', node.id, node.typeId)
}
let current: AbortController | undefined
function reset() {
    current?.abort()
    loading.value = false
    result.value = undefined
    error.value = ''
    page.value = 1
}
function clearFilter() {
    reset()
    target.value = undefined
    search.value = ''
}
function setTarget(item?: { id: string; name: string }) {
    reset()
    target.value = item
}
function truncate(index: number) {
    steps.value.splice(index)
    mode.value = 'all'
    clearFilter()
}
function step(row: LinkType, reverse: boolean) {
    const d = row.definition
    return {
        row,
        id: row.id,
        reverse,
        type: reverse ? d.sourceTypeId : d.targetTypeId,
        name: reverse ? row.sourceTypeName : row.targetTypeName,
        label: reverse ? d.reverseName : d.forwardName,
    }
}
function choose(index: number, row: LinkType, reverse: boolean) {
    truncate(index)
    steps.value.push(step(row, reverse))
}
function query(n: number): GraphQuery {
    return {
        startId,
        linkTypeIds: steps.value.map((s) => s.id),
        reverse: steps.value.map((s) => s.reverse),
        search: search.value.trim(),
        targetId: target.value?.id || '',
        page: n,
        pageSize: 10,
    }
}
async function load(n: number) {
    if (!ready.value) return
    reset()
    const controller = (current = new AbortController())
    loading.value = true
    try {
        const next = await fetchPaths(query(n), controller.signal)
        if (controller.signal.aborted) return
        if (
            next.paths.some(
                (p) =>
                    p.nodes[0]?.typeId !== typeId ||
                    steps.value.some(
                        (s, i) => s.type !== p.nodes[i + 1]?.typeId
                    )
            )
        ) {
            error.value = '关联端点已经变化，请重新选择路径。'
            return
        }
        page.value = n
        result.value = next
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (current === controller) loading.value = false
    }
}
// 视图仅保存标识。全部方向、类型和指定终点通过当前权限核对后才应用，任一失败都不能退回无筛选查询。
async function restore(view: GraphView) {
    truncate(0)
    const q = view.query
    if (!q || q.startId !== startId || (q.search && q.targetId)) {
        error.value = '视图与当前起点或终点条件不匹配。'
        return
    }
    const controller = (current = new AbortController())
    const { signal } = controller
    loading.value = true
    try {
        const links = await Promise.all(
            q.linkTypeIds.map((id) => fetchLink(id, 0, signal))
        )
        if (signal.aborted) return
        const restored: Step[] = []
        let expected = typeId
        for (const [index, row] of links.entries()) {
            const reverse = q.reverse[index] === true
            if (
                row.id !== q.linkTypeIds[index] ||
                (reverse
                    ? row.definition.targetTypeId
                    : row.definition.sourceTypeId) !== expected
            ) {
                error.value = '视图所用的关联已变化，请检查路径。'
                return
            }
            const next = step(row, reverse)
            restored.push(next)
            expected = next.type
        }
        if (q.targetId) {
            const { instance } = await fetchObject(expected, q.targetId, signal)
            if (signal.aborted) return
            if (instance.id !== q.targetId) {
                error.value = '无法核对指定终点，请重新选择。'
                return
            }
            target.value = {
                id: instance.id,
                name: instance.title || instance.businessKey,
            }
        }
        steps.value = restored
        search.value = q.search || ''
        mode.value = q.targetId ? 'object' : q.search ? 'search' : 'all'
        display.value = view.table ? '表格' : '关系图'
        await load(1)
    } catch (e) {
        if (!signal.aborted) error.value = failureMessage(e)
    } finally {
        if (current === controller) loading.value = false
    }
}
onBeforeUnmount(() => current?.abort())
</script>
<style scoped>
.ont-steps {
    display: flex;
    align-items: end;
    gap: 14px;
    margin: 16px 0;
    flex-wrap: wrap;
}
.ont-steps > div {
    flex: 1 1 164px;
}
.ont-toolbar {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
    margin: 14px 0;
}
.ont-toolbar > :deep(.el-button) {
    margin-left: 0;
}
.ont-mode {
    width: 134px;
}
.ont-filter {
    flex: 1 1 160px;
    min-width: 0;
    max-width: 285px;
}
p {
    margin: 0;
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
.el-pagination {
    margin-top: 12px;
    justify-content: flex-end;
}
</style>
