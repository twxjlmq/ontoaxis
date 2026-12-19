<template>
    <section aria-label="执行趋势">
        <div class="ont-metrics">
            <button
                v-for="item in metrics"
                :key="item.key"
                type="button"
                :aria-pressed="metric === item.key"
                @click="metric = item.key">
                <span>{{ item.name }}</span>
                <strong>{{ format(item.key, data.summary) }}</strong>
            </button>
        </div>
        <div
            class="ont-chart"
            v-if="points.length">
            <div class="ont-legend">
                <span>{{ label }} · UTC</span>
                <small>按日汇总 · 仅统计直接模型调用</small>
            </div>
            <svg
                viewBox="0 0 960 102"
                preserveAspectRatio="none"
                role="img"
                :aria-label="label + '分日趋势'">
                <path
                    d="M0 8H960 M0 49H960 M0 90H960"
                    class="ont-axis" />
                <path
                    :d="lines"
                    class="ont-line"
                    vector-effect="non-scaling-stroke" />
            </svg>
            <div class="ont-points">
                <el-tooltip
                    v-for="p in points"
                    :key="p.date"
                    :content="p.date + ' · ' + label + ' ' + p.value"
                    placement="top">
                    <button
                        type="button"
                        :aria-label="p.date + ' ' + label + ' ' + p.value"
                        :style="{
                            left: p.x / 9.6 + '%',
                            top: p.y / 1.02 + '%',
                        }"
                        :class="{ 'ont-unknown': p.missing }" />
                </el-tooltip>
            </div>
            <div class="ont-dates">
                <small>{{ points[0]?.date }}</small>
                <small>{{ points.at(-1)?.date }}</small>
            </div>
        </div>
        <p
            v-if="data.summary.calls > data.summary.reported"
            class="ont-note">
            共 {{ data.summary.calls }} 次模型请求，{{ data.summary.reported }}
            次完整上报用量。未上报的部分未计入 Token。
        </p>
    </section>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElTooltip } from 'element-plus'
import { tokens, type Observation, type Bucket } from './api'
const { data, days } = defineProps<{ data: Observation; days: number }>()
const metrics = [
    { key: 'executions', name: '执行次数' },
    { key: 'failures', name: '失败次数' },
    { key: 'p95Ms', name: 'P95 耗时' },
    { key: 'calls', name: '模型请求' },
    { key: 'tokens', name: '已报告 Token' },
] as const
type Metric = (typeof metrics)[number]['key']
const metric = ref<Metric>('executions')
const label = computed(() => metrics.find((m) => m.key === metric.value)?.name)
function format(key: Metric, b: Bucket) {
    if (key === 'tokens') return tokens(b)
    if (key === 'p95Ms')
        return b.p95Ms < 0 ? '—' : b.p95Ms.toLocaleString() + ' ms'
    return b[key].toLocaleString()
}
const points = computed(() => {
    if (!data.daily.length) return []
    const key = metric.value
    const byDay = new Map(data.daily.map((day) => [day.bucket, day]))
    const end = Math.max(Date.now(), Date.parse(data.daily.at(-1)!.bucket))
    const max = Math.max(1, ...data.daily.map((day) => day[key]))
    return Array.from({ length: days + 1 }, (_, i) => {
        const date = new Date(end - (days - i) * 86400000)
            .toISOString()
            .slice(0, 10)
        const b = byDay.get(date)
        const missing =
            key === 'p95Ms'
                ? !b || b.p95Ms < 0
                : key === 'tokens' && !!b?.calls && !b.reported && !b.tokens
        return {
            date,
            x: 8 + (i * 944) / days,
            y: 90 - (missing ? 0 : (b?.[key] ?? 0) / max) * 82,
            value: b ? format(key, b) : missing ? '—' : '0',
            missing,
        }
    })
})
const lines = computed(() =>
    points.value
        .map((p, i) =>
            p.missing
                ? ''
                : (i === 0 || points.value[i - 1]?.missing ? 'M' : 'L') +
                  p.x +
                  ' ' +
                  p.y
        )
        .join(' ')
)
</script>
<style scoped>
.ont-metrics {
    display: grid;
    grid-template-columns: repeat(5, minmax(0, 1fr));
    gap: 8px;
    padding: 14px 0;
}
button {
    cursor: pointer;
    color: inherit;
    font: inherit;
}
.ont-metrics button {
    display: grid;
    gap: 6px;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color-lighter);
    border-radius: 6px;
    text-align: left;
    padding: 10px 14px;
    overflow-wrap: anywhere;
}
.ont-metrics span,
.ont-legend,
.ont-note,
.ont-dates {
    color: var(--el-text-color-regular);
    font-size: 13px;
}
.ont-metrics strong {
    font-size: 19px;
    font-variant-numeric: tabular-nums;
}
.ont-metrics button[aria-pressed='true'] {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
}
.ont-chart {
    position: relative;
    margin-bottom: 14px;
}
.ont-chart svg,
.ont-points {
    display: block;
    height: 102px;
    width: 100%;
}
.ont-points {
    position: absolute;
    top: 24px;
}
.ont-points button {
    position: absolute;
    transform: translate(-50%, -50%);
    padding: 0;
    width: 8px;
    height: 8px;
    border-radius: 50%;
    border: 1px solid var(--el-bg-color);
    background: var(--el-color-primary);
}
.ont-points button:hover {
    width: 12px;
    height: 12px;
}
.ont-points .ont-unknown {
    background: var(--el-text-color-placeholder);
}
.ont-axis {
    fill: none;
    stroke: var(--el-border-color-light);
    stroke-dasharray: 4;
}
.ont-line {
    fill: none;
    stroke: var(--el-color-primary);
    stroke-width: 2;
}
.ont-legend,
.ont-dates {
    display: flex;
    justify-content: space-between;
    gap: 6px;
    align-items: center;
}
.ont-legend {
    height: 24px;
}
@media (max-width: 760px) {
    .ont-metrics {
        grid-template-columns: repeat(2, minmax(0, 1fr));
    }
    .ont-legend small {
        display: none;
    }
    .ont-metrics button {
        padding: 8px;
    }
}
</style>
