<template>
    <div class="ont-analysis">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                link
                @click="refresh">
                重试
            </el-button>
        </el-alert>
        <el-skeleton
            v-else-if="loading || !source.aggregateQuery"
            animated
            :rows="3" />
        <span v-else-if="!analysis || !data">
            请配置分组属性和可用的数值指标
        </span>
        <el-empty
            v-else-if="!data.length"
            description="当前集合没有对象"
            :image-size="48" />
        <template v-else>
            <header>
                <span>
                    {{ fields.map((f) => f.name).join(' / ') }} · {{ metric }} ·
                    全部 {{ total }} 个对象
                </span>
                <el-button
                    v-if="fields.length === 2"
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
            <group-chart
                v-if="widget.kind !== 'PIVOT' && !table"
                :buckets="groups"
                :name="widget.name"
                :display="analysis.display" />
            <template v-else>
                <div class="ont-grid">
                    <table :aria-label="widget.name">
                        <thead>
                            <tr>
                                <th scope="col">
                                    <button
                                        type="button"
                                        @click="descending = !descending">
                                        {{ fields[ri]?.name }}
                                        {{ descending ? '↓' : '↑' }}
                                    </button>
                                </th>
                                <th
                                    v-for="key in columns"
                                    :key="key"
                                    scope="col">
                                    {{
                                        fields.length === 1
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
    ElPagination,
    ElSkeleton,
} from 'element-plus'
import type { Widget } from '../applications/api'
import type { Property } from './index'
import { useWidgetContext, type ObjectSet } from './use-workshop-state'
import { useLoad } from '../applications/use-load'
import GroupChart from './group-chart.vue'
defineOptions({ name: 'WorkshopAnalysisWidget' })
const { source, fields, widget } = defineProps<{
    source: ObjectSet
    fields: Property[]
    widget: Widget
}>()
const { api } = useWidgetContext()
const analysis = computed(() => widget.analysis)
const measure = computed(() =>
    source.fields.find((f) => f.code === analysis.value?.measure)
)
const metric = computed(() => {
    const op = analysis.value?.operator
    if (!op || op === 'COUNT') return '对象数'
    return (
        (measure.value?.name ?? '') +
        ' · ' +
        { SUM: '求和', AVG: '平均值', MIN: '最小值', MAX: '最大值' }[op]
    )
})
const numeric = computed(() =>
    ['INTEGER', 'DECIMAL'].includes(measure.value?.type ?? '')
)
const { data, error, loading, refresh } = useLoad((signal) => {
    const config = analysis.value
    if (!config || !widget.fields.length) return
    if (config.operator !== 'COUNT' && !numeric.value) return
    const query = source.aggregateQuery
    if (!query) return
    return api.aggregateObjects(
        source.typeId,
        {
            query,
            dimensions: [...widget.fields],
            operator: config.operator,
            measure: config.measure,
        },
        signal
    )
})
const total = computed(() => data.value?.reduce((n, g) => n + g.count, 0) ?? 0)
const collator = new Intl.Collator('zh-CN', { numeric: true })
const groups = computed(() =>
    [...(data.value ?? [])].sort((a, b) =>
        collator.compare(a.keys[0], b.keys[0])
    )
)
const rotate = ref(false),
    table = ref(false),
    descending = ref(false),
    page = ref(1)
const ri = computed(() => (fields.length === 2 && rotate.value ? 1 : 0))
const columns = computed(() =>
    Array.from(
        new Set(groups.value.map((g) => g.keys[1 - ri.value] ?? ''))
    ).sort(collator.compare)
)
const matrix = computed(() => {
    const m = new Map<string, Map<string, string>>()
    for (const g of groups.value) {
        const key = g.keys[ri.value]
        const row = m.get(key) ?? new Map<string, string>()
        row.set(g.keys[1 - ri.value] ?? '', g.value)
        m.set(key, row)
    }
    return m
})
const rows = computed(() => {
    const labels = [...matrix.value.keys()].sort(collator.compare)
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
