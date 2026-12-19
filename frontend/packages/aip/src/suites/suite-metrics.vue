<template>
    <section
        class="ont-metrics"
        aria-label="多轮指标">
        <el-select
            v-model="comparisons"
            :disabled="!options.length"
            multiple
            clearable
            filterable
            :multiple-limit="3"
            aria-label="对照运行"
            :placeholder="
                options.length
                    ? '选择同修订的对照运行，最多 3 次'
                    : '未找到同修订的其他运行'
            ">
            <el-option
                v-for="run in options"
                :key="run.id"
                :value="run.id"
                :label="label(run)" />
        </el-select>
        <small>
            按时间从早到晚展示。每次迭代独立计入通过率，未返回的指标显示为
            —。点击单元格查看未通过的用例，全部通过时显示该组用例。
        </small>
        <ont-data-table
            :data="rows"
            row-key="key"
            size="small"
            empty-text="暂无指标">
            <column
                label="目标 / 指标"
                fixed
                width="156">
                <template #default="{ row }">
                    <strong>{{ row.name }} · V{{ row.release }}</strong>
                    <div>{{ row.field || '联合判定' }}</div>
                </template>
            </column>
            <column
                v-for="run in selected"
                :key="run.id"
                min-width="176"
                :label="(run.id === current.id ? '当前 · ' : '') + label(run)">
                <template #default="{ row }">
                    <button
                        v-if="row.stats[run.id].count"
                        type="button"
                        class="ont-result"
                        :aria-label="
                            row.name +
                            ' · ' +
                            (row.field || '联合判定') +
                            ' · ' +
                            label(run) +
                            ' · ' +
                            row.stats[run.id].rate +
                            '%'
                        "
                        @click="
                            emit(
                                'inspect',
                                run.id,
                                row.name,
                                row.field,
                                row.stats[run.id].failed
                            )
                        ">
                        <header>
                            <strong>{{ row.stats[run.id].rate }}%</strong>
                            <span>
                                {{ row.stats[run.id].passed }} /
                                {{ row.stats[run.id].count }} 通过
                            </span>
                        </header>
                        <el-progress
                            :percentage="row.stats[run.id].rate"
                            :show-text="false"
                            :status="
                                row.stats[run.id].failed ? 'warning' : 'success'
                            " />
                        <span v-if="row.stats[run.id].average != null">
                            平均得分 {{ row.stats[run.id].average }}
                        </span>
                        <span v-if="!row.field">
                            平均 {{ row.stats[run.id].elapsed }} ms ·
                            {{ row.stats[run.id].calls }} 次模型调用
                        </span>
                    </button>
                    <span v-else>—</span>
                </template>
            </column>
            <column
                v-if="selected.length > 1"
                label="首末变化"
                width="150">
                <template #default="{ row }">
                    <span v-if="row.delta == null">—</span>
                    <el-tag
                        v-else
                        :type="
                            row.delta > 0
                                ? 'success'
                                : row.delta < 0
                                  ? 'danger'
                                  : 'info'
                        ">
                        {{ row.delta > 0 ? '+' : '' }}{{ row.delta }} 个百分点
                    </el-tag>
                </template>
            </column>
        </ont-data-table>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
    ElOption,
    ElProgress,
    ElSelect,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import { OntDataTable, formatRecordTime } from '@ontoaxis/ui'
import type { Execution, Result, Target } from './api'
const { history, current } = defineProps<{
    history: Execution[]
    current: Execution
}>()
const emit = defineEmits<{
    inspect: [id: string, target: string, metric: string, failures: boolean]
}>()
const options = computed(() =>
    history.filter(
        (run) => run.id !== current.id && run.version === current.version
    )
)
const comparisons = ref<string[]>([])
watch(
    () => current.id,
    () => {
        comparisons.value = options.value.slice(0, 3).map((r) => r.id)
    },
    { immediate: true }
)
const selected = computed(() =>
    [
        current,
        ...options.value.filter((r) => comparisons.value.includes(r.id)),
    ].sort((a, b) => Date.parse(a.startedAt) - Date.parse(b.startedAt))
)
function label(run: Execution) {
    return formatRecordTime(run.startedAt) + ' · ' + run.id.slice(0, 8)
}
function summarize(results: Result[], field: string) {
    const scores: number[] = []
    let count = 0,
        passed = 0
    for (const result of results) {
        const metric = field
            ? result.metrics.find((m) => m.name === field)
            : undefined
        if (field && !metric) continue
        count++
        if ((metric?.status ?? result.status) === 'PASSED') passed++
        if (metric?.score != null) scores.push(metric.score)
    }
    return {
        count,
        passed,
        failed: count !== passed,
        rate: count ? Math.round((passed * 1000) / count) / 10 : 0,
        elapsed: results.length
            ? Math.round(
                  results.reduce((sum, r) => sum + r.elapsedMs, 0) /
                      results.length
              )
            : 0,
        calls: results.reduce((sum, r) => sum + r.modelCalls, 0),
        average: scores.length
            ? +(scores.reduce((sum, s) => sum + s, 0) / scores.length).toFixed(
                  3
              )
            : undefined,
    }
}
function targetKey(t: Target) {
    return JSON.stringify([t.kind, t.resourceId, t.release, t.name])
}
const rows = computed(() => {
    const all = selected.value.flatMap((run) => run.results)
    const targets = new Map(all.map((r) => [targetKey(r.target), r.target]))
    return [...targets].flatMap(([key, t]) => {
        const fields = new Set([
            '',
            ...all
                .filter((row) => targetKey(row.target) === key)
                .flatMap((r) => r.metrics.map((m) => m.name)),
        ])
        return [...fields].map((field) => {
            const summaries = selected.value.map((run) => {
                const rows = run.results.filter(
                    (row) => targetKey(row.target) === key
                )
                const summary = summarize(rows, field)
                return [run.id, summary] as const
            })
            const stats = Object.fromEntries(summaries)
            const start = stats[selected.value[0].id]
            const end = stats[selected.value[selected.value.length - 1].id]
            return {
                key: key + field,
                name: t.name,
                release: t.release,
                field,
                stats,
                delta:
                    start.count && end.count
                        ? +(end.rate - start.rate).toFixed(1)
                        : undefined,
            }
        })
    })
})
const Column = ElTableColumn<(typeof rows.value)[number]>
</script>
<style scoped>
.ont-metrics {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
}
.ont-result {
    display: grid;
    gap: 6px;
    padding: 8px;
    width: 100%;
    color: var(--el-text-color-regular);
    font: inherit;
    text-align: left;
    cursor: pointer;
    border: none;
    border-radius: var(--el-border-radius-base);
    background: var(--el-fill-color-lighter);
}
.ont-result:hover {
    background: var(--el-color-primary-light-9);
}
header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 6px;
    flex-wrap: wrap;
}
small {
    color: var(--el-text-color-secondary);
}
</style>
