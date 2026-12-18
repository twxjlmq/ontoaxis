<template>
    <p
        v-if="invalid"
        role="status">
        {{ invalid }}
    </p>
    <div
        v-else-if="pie"
        class="ont-pie">
        <svg
            viewBox="0 0 120 120"
            role="img"
            :aria-label="name">
            <g transform="rotate(-90 60 60)">
                <circle
                    v-for="(item, i) in slices"
                    :key="item.key"
                    cx="60"
                    cy="60"
                    :r="ring ? 44 : 28"
                    fill="none"
                    :stroke-width="ring ? 24 : 56"
                    :stroke="color(i)"
                    pathLength="100"
                    :stroke-dasharray="item.percent + ' 100'"
                    :stroke-dashoffset="-item.offset"
                    :opacity="focus === undefined || focus === i ? 1 : 0.35"
                    @mouseenter="focus = i"
                    @mouseleave="focus = undefined">
                    <title>
                        {{ item.label }} · {{ item.value }} ·
                        {{ item.percent.toFixed(1) }}%
                    </title>
                </circle>
            </g>
            <text
                v-if="ring"
                x="60"
                y="63"
                text-anchor="middle">
                {{
                    focus === undefined
                        ? points.length + ' 组'
                        : slices[focus]?.percent.toFixed(1) + '%'
                }}
            </text>
        </svg>
        <ul>
            <li
                v-for="(item, i) in slices"
                :key="item.key"
                tabindex="0"
                @focus="focus = i"
                @blur="focus = undefined"
                @mouseenter="focus = i"
                @mouseleave="focus = undefined">
                <i :style="{ background: color(i) }"></i>
                <span :title="item.label">{{ item.label }}</span>
                <b>{{ item.value }}</b>
                <small>{{ item.percent.toFixed(1) }}%</small>
            </li>
        </ul>
    </div>
    <div
        v-else
        class="ont-xy">
        <svg
            :viewBox="'0 0 ' + width + ' 258'"
            :style="{ minWidth: width + 'px' }"
            :aria-label="name"
            role="img">
            <g
                v-for="tick in ticks"
                :key="tick">
                <text
                    x="67"
                    :y="y(tick) + 4"
                    text-anchor="end">
                    {{ format.format(tick) }}
                </text>
                <line
                    x1="75"
                    :x2="width - 8"
                    :y1="y(tick)"
                    :y2="y(tick)"
                    class="ont-grid" />
            </g>
            <line
                x1="75"
                :x2="width - 8"
                :y1="y(0)"
                :y2="y(0)"
                class="ont-axis" />
            <polygon
                v-if="display === 'AREA'"
                :points="area"
                fill="var(--el-color-primary)"
                opacity=".14" />
            <polyline
                v-if="display !== 'BAR'"
                :points="path"
                fill="none"
                stroke="var(--el-color-primary)"
                stroke-width="2.5" />
            <g
                v-for="(item, i) in points"
                :key="item.key"
                tabindex="0"
                :aria-label="item.label + ' ' + item.value"
                class="ont-point"
                @focus="focus = i"
                @blur="focus = undefined"
                @mouseenter="focus = i"
                @mouseleave="focus = undefined">
                <rect
                    :x="x(i) - step / 2"
                    y="8"
                    :width="step"
                    height="230"
                    :fill="
                        focus === i
                            ? 'var(--el-fill-color-light)'
                            : 'transparent'
                    "
                    opacity=".45" />
                <rect
                    v-if="display === 'BAR'"
                    :x="x(i) - bar / 2"
                    :width="bar"
                    :y="Math.min(y(0), y(item.n))"
                    :height="Math.abs(y(item.n) - y(0))"
                    fill="currentColor"
                    rx="2" />
                <circle
                    v-else
                    :cx="x(i)"
                    :cy="y(item.n)"
                    :r="focus === i ? 6 : 3.5"
                    fill="currentColor" />
                <text
                    :x="x(i)"
                    y="240"
                    text-anchor="middle">
                    {{ short(item.label) }}
                </text>
                <title>{{ item.label }} · {{ item.value }}</title>
            </g>
        </svg>
        <div class="ont-caption">
            {{ points[focus ?? 0]?.label }} · {{ points[focus ?? 0]?.value }}
        </div>
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import type { Analysis } from '../applications/api'
import type { Bucket } from './index'
defineOptions({ name: 'WorkshopGroupChart' })
const { buckets, display, name } = defineProps<{
    buckets: Bucket[]
    display: Analysis['display']
    name: string
}>()
const focus = ref<number>()
watch(
    () => buckets,
    () => {
        focus.value = undefined
    }
)
const ring = computed(() => display === 'DONUT')
const pie = computed(() => ring.value || display === 'PIE')
const points = computed(() =>
    buckets
        .filter((b) => b.value !== '')
        .map((b) => ({
            key: b.keys[0],
            label: b.keys[0] || '（空）',
            value: b.value,
            n: Number(b.value),
        }))
)
const total = computed(() => points.value.reduce((sum, p) => sum + p.n, 0))
const invalid = computed(() => {
    if (!points.value.length) return '没有可绘制的数值'
    if (
        points.value.some((p) => !Number.isFinite(p.n)) ||
        !Number.isFinite(total.value)
    )
        return '数值超过绘图范围，请查看数据表'
    if (pie.value && (total.value <= 0 || points.value.some((p) => p.n < 0)))
        return '占比图需要非负值且合计大于零，请查看数据表'
    return ''
})
const slices = computed(() => {
    let offset = 0
    return points.value.map((p) => {
        const percent = 100 * (p.n / total.value)
        const slice = { ...p, percent, offset }
        offset += percent
        return slice
    })
})
function color(i: number) {
    return (
        [
            'var(--el-color-primary)',
            '#129978',
            '#e79a31',
            '#8268d9',
            '#cf527a',
            '#319bc2',
        ][i] ?? 'hsl(' + ((i * 137.5) % 360) + ' 57% 49%)'
    )
}
const format = new Intl.NumberFormat('zh-CN', {
    notation: 'compact',
    maximumSignificantDigits: 4,
})
const low = computed(() => Math.min(0, ...points.value.map((p) => p.n)))
const high = computed(
    () =>
        Math.max(0, ...points.value.map((p) => p.n)) || (low.value < 0 ? 0 : 1)
)
const ticks = computed(() =>
    Array.from(
        { length: 5 },
        (_, i) => low.value + ((high.value - low.value) * i) / 4
    )
)
const width = computed(() => Math.max(420, 84 + points.value.length * 86))
const step = computed(
    () => (width.value - 84) / Math.max(1, points.value.length)
)
const bar = computed(() => Math.min(44, step.value * 0.62))
function x(i: number) {
    return 75 + step.value * (i + 0.5)
}
function y(n: number) {
    return 216 - (196 * (n - low.value)) / (high.value - low.value)
}
function short(s: string) {
    if (/^\d{4}-\d{2}-\d{2}$/.test(s)) return s.slice(5)
    return [...s].length > 6 ? [...s].slice(0, 5).join('') + '…' : s
}
const path = computed(() =>
    points.value.map((p, i) => x(i) + ',' + y(p.n)).join(' ')
)
const area = computed(
    () =>
        x(0) +
        ',' +
        y(0) +
        ' ' +
        path.value +
        ' ' +
        x(points.value.length - 1) +
        ',' +
        y(0)
)
</script>
<style scoped>
.ont-pie {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 18px;
    justify-content: center;
}
.ont-pie svg {
    width: min(100%, 212px);
}
svg text {
    fill: var(--el-text-color-regular);
    font-size: 12px;
}
.ont-pie text {
    font-size: 9px;
}
ul {
    padding: 0;
    margin: 0;
    flex: 1 1 180px;
    min-width: 0;
    max-height: 245px;
    overflow: auto;
}
li {
    display: grid;
    grid-template-columns: 10px minmax(40px, 1fr) auto 54px;
    gap: 8px;
    align-items: center;
    font-size: 13px;
    padding: 8px;
}
li:hover,
li:focus {
    background: var(--el-fill-color-light);
}
li i {
    width: 10px;
    height: 10px;
    border-radius: 3px;
}
li span {
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
}
li small {
    text-align: right;
    color: var(--el-text-color-secondary);
}
.ont-xy {
    overflow: auto;
}
.ont-xy svg {
    display: block;
    width: 100%;
    max-height: 310px;
}
.ont-grid {
    stroke: var(--el-border-color-lighter);
    stroke-dasharray: 4 3;
}
.ont-axis {
    stroke: var(--el-border-color);
}
.ont-point {
    color: var(--el-color-primary);
}
.ont-caption {
    position: sticky;
    left: 0;
    text-align: center;
    overflow-wrap: anywhere;
    font-size: 13px;
}
</style>
