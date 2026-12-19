<template>
    <div class="ont-analysis">
        <div
            v-if="selection"
            class="ont-selection">
            <span>
                已选择
                {{ layered ? '图层 ' + ((chosen?.layer ?? 0) + 1) + ' · ' : ''
                }}{{ selection.map((k) => k || '（空）').join(' / ') }}
            </span>
            <el-button
                link
                type="primary"
                @click="selectChart(widget)">
                清除选择
            </el-button>
        </div>
        <el-alert
            v-if="error || failed"
            :title="failed?.error || error"
            type="error"
            :closable="false">
            <el-button
                link
                @click="failed ? failed.load() : refresh()">
                重试
            </el-button>
        </el-alert>
        <el-skeleton
            v-else-if="loading || pending"
            animated
            :rows="3" />
        <div
            class="ont-function-state"
            v-else-if="issue">
            <ont-icon name="lucide:square-function" />
            <span>{{ issue }}</span>
        </div>
        <span v-else-if="!analysis || !data">
            请检查各图层的对象集合、横轴属性类型和数值指标
        </span>
        <el-empty
            v-else-if="!groups.length"
            :description="
                analysis.function ? '函数未返回数据' : '当前集合没有对象'
            "
            :image-size="48" />
        <template v-else>
            <header>
                <span>
                    {{
                        fields.length
                            ? fields.map((f) => f.name).join(' / ') + ' · '
                            : ''
                    }}{{ metric }} ·
                    {{
                        layered
                            ? '各层独立统计'
                            : analysis.function
                              ? groups.length + ' 个数据点'
                              : '全部 ' + total + ' 个对象'
                    }}
                </span>
                <el-button
                    v-if="
                        !layered &&
                        fields.length === 2 &&
                        (widget.kind === 'PIVOT' || table)
                    "
                    link
                    type="primary"
                    @click="rotate = !rotate">
                    交换行列
                </el-button>
                <el-button
                    v-if="widget.kind !== 'PIVOT'"
                    link
                    type="primary"
                    @click="table = !table">
                    {{ table ? '查看图表' : '查看数据' }}
                </el-button>
            </header>
            <div
                v-if="widget.kind !== 'PIVOT'"
                v-show="!table">
                <group-chart
                    :buckets="groups"
                    :name="widget.name"
                    :display="analysis.display"
                    :selection="selection"
                    :selected-layer="chosen?.layer"
                    :left-scale="analysis.leftScale"
                    :right-scale="analysis.rightScale"
                    :x-type="xType"
                    :left-title="analysis.leftTitle"
                    :right-title="analysis.rightTitle"
                    :selectable="selectable"
                    @select="choose" />
            </div>
            <template v-if="widget.kind === 'PIVOT' || table">
                <div class="ont-grid">
                    <table :aria-label="widget.name">
                        <thead>
                            <tr>
                                <th scope="col">
                                    <button
                                        type="button"
                                        @click="descending = !descending">
                                        {{ fields[ri]?.name ?? '分组' }}
                                        {{ descending ? '↓' : '↑' }}
                                    </button>
                                </th>
                                <th
                                    v-for="key in columns"
                                    :key="key"
                                    scope="col">
                                    {{
                                        (fields.length === 1 ||
                                            (analysis.function && !key)) &&
                                        !layered &&
                                        !analysis.series?.length
                                            ? metric
                                            : key || '（空）'
                                    }}
                                </th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr
                                v-for="row in pageRows"
                                :key="row">
                                <th scope="row">{{ row || '（空）' }}</th>
                                <td
                                    v-for="key in columns"
                                    :key="key">
                                    {{ matrix.get(row)?.get(key) || '—' }}
                                </td>
                            </tr>
                        </tbody>
                    </table>
                </div>
                <el-pagination
                    v-if="rows.length > 20"
                    v-model:current-page="page"
                    :total="rows.length"
                    :page-size="20"
                    layout="prev,pager,next"
                    :pager-count="5"
                    size="small" />
            </template>
        </template>
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElEmpty,
    ElMessage,
    ElPagination,
    ElSkeleton,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Widget } from '../applications/api'
import type { Property } from './index'
import { useWidgetContext, type ObjectSet } from './use-workshop-state'
import { useChartData, compareKeys } from './use-chart-data'
import GroupChart from './group-chart.vue'
defineOptions({ name: 'WorkshopAnalysisWidget' })
const { source, fields, widget } = defineProps<{
    source?: ObjectSet
    fields: Property[]
    widget: Widget
}>()
const { mode, chartSelection, selectChart } = useWidgetContext()
const analysis = computed(() => widget.analysis)
const {
    data,
    error,
    loading,
    refresh,
    groups,
    metric,
    total,
    layered,
    failed,
    pending,
    issue,
    xType,
} = useChartData({
    get widget() {
        return widget
    },
    get source() {
        return source
    },
})
const chosen = computed(() => chartSelection(widget.id))
const selection = computed(() => chosen.value?.keys)
const selectable = computed(
    () =>
        mode !== 'design' &&
        !!(
            analysis.value?.filterSource ||
            analysis.value?.layers?.some((l) => l.filterSource) ||
            widget.events?.length
        )
)
function choose(keys: string[], layer = 0) {
    const filter = layer
        ? analysis.value?.layers?.[layer - 1]?.filterSource
        : analysis.value?.filterSource
    if (!selectable.value || (!filter && !widget.events?.length)) return
    if (filter && keys.some((k) => k.length > 256)) {
        ElMessage.warning('分组值超过 256 个字符，无法用于联动筛选')
        return
    }
    const same =
        chosen.value?.layer === layer &&
        selection.value?.every((k, i) => keys[i] === k)
    selectChart(widget, same ? undefined : keys, layer)
}
const rotate = ref(false),
    table = ref(false),
    descending = ref(false),
    page = ref(1)
const ri = computed(() =>
    !layered.value && fields.length === 2 && rotate.value ? 1 : 0
)
function column(g: (typeof groups.value)[number]) {
    return (ri.value ? g.keys[0] : g.series) ?? ''
}
const columns = computed(() =>
    Array.from(new Set(groups.value.map((g) => column(g)))).sort(compareKeys)
)
const matrix = computed(() => {
    const m = new Map<string, Map<string, string>>()
    for (const g of groups.value) {
        const key = g.keys[ri.value]
        const row = m.get(key) ?? new Map<string, string>()
        row.set(column(g), g.value)
        m.set(key, row)
    }
    return m
})
const rows = computed(() => {
    const labels = [...matrix.value.keys()].sort(compareKeys)
    return descending.value ? labels.reverse() : labels
})
watch(rows, () => {
    page.value = 1
})
const pageRows = computed(() =>
    rows.value.slice((page.value - 1) * 20, page.value * 20)
)
</script>
<style scoped>
.ont-analysis {
    display: grid;
    gap: 12px;
    grid-template-columns: minmax(0, 1fr);
}
.ont-function-state {
    display: grid;
    justify-items: center;
    align-content: center;
    min-height: 156px;
    padding: 12px;
    gap: 12px;
    text-align: center;
    color: var(--el-text-color-secondary);
    background: var(--el-fill-color-lighter);
    border-radius: var(--el-border-radius-base);
    font-size: 24px;
}
.ont-function-state span {
    font-size: 13px;
}
.ont-selection {
    display: flex;
    gap: 8px;
    align-items: center;
    color: var(--el-color-primary);
    font-size: 13px;
    overflow-wrap: anywhere;
}
.ont-selection span {
    min-width: 0;
}
header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 6px;
    font-size: 13px;
    flex-wrap: wrap;
}
.ont-grid {
    overflow: auto;
    max-height: 420px;
}
table {
    font-size: 13px;
    font-variant-numeric: tabular-nums;
    border-spacing: 0;
    width: 100%;
    text-align: right;
}
th,
td {
    padding: 9px 12px;
    white-space: nowrap;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
th {
    font-weight: 500;
    position: sticky;
    background: var(--el-bg-color);
}
th:first-child {
    left: 0;
    text-align: left;
    max-width: 280px;
    overflow: auto;
}
thead th {
    top: 0;
    background: var(--el-fill-color-light);
    z-index: 1;
}
thead th:first-child {
    z-index: 2;
}
tbody tr:hover td {
    background: var(--el-fill-color-lighter);
}
button {
    border: 0;
    background: none;
    padding: 0;
    font: inherit;
    color: inherit;
    cursor: pointer;
}
</style>
