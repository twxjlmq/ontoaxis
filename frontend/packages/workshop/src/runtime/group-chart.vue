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
                    :opacity="
                        focus !== undefined
                            ? focus === i
                                ? 1
                                : 0.35
                            : !selection || selection[0] === item.key
                              ? 1
                              : 0.35
                    "
                    :class="{ 'ont-selectable': selectable }"
                    @click="select([item.key])"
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
                :class="{ 'ont-selectable': selectable }"
                :role="selectable ? 'button' : undefined"
                :aria-pressed="
                    selectable ? selection?.[0] === item.key : undefined
                "
                @click="select([item.key])"
                @keydown.enter.prevent="select([item.key])"
                @keydown.space.prevent="select([item.key])"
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
    <xy-series
        v-else
        :buckets="buckets"
        :name="name"
        :display="display"
        :color="color"
        :selection="selection"
        :selected-layer="selectedLayer"
        :left-title="leftTitle"
        :right-title="rightTitle"
        :left-scale="leftScale"
        :right-scale="rightScale"
        :x-type="xType"
        :selectable="selectable"
        @select="select" />
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import XySeries from './xy-series.vue'
import type { Analysis } from '../applications/api'
import type { ChartBucket } from './chart-bucket'
defineOptions({ name: 'WorkshopGroupChart' })
const { buckets, display, name, selection, selectable } = defineProps<{
    buckets: ChartBucket[]
    selectedLayer?: number
    leftTitle?: string
    rightTitle?: string
    leftScale?: Analysis['leftScale']
    rightScale?: Analysis['rightScale']
    xType?: string
    selection?: string[]
    selectable: boolean
    display: Analysis['display']
    name: string
}>()
const emit = defineEmits<{ select: [keys: string[], layer?: number] }>()
function select(keys: string[], layer?: number) {
    if (selectable) emit('select', keys, layer)
}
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
        (pie.value && !Number.isFinite(total.value)) ||
        !Number.isFinite(
            Math.max(...points.value.map((p) => p.n)) -
                Math.min(...points.value.map((p) => p.n))
        )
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
.ont-selectable {
    cursor: pointer;
}
li[aria-pressed='true'] {
    background: var(--el-color-primary-light-9);
}
</style>
