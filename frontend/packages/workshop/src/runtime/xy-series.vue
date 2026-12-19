<template>
    <div
        v-if="series.length > 1 || series[0]?.name !== undefined"
        class="ont-legend"
        aria-label="图例">
        <button
            v-for="s in series"
            :key="s.name"
            type="button"
            :aria-pressed="!hidden.has(s.name)"
            :disabled="visible.length === 1 && !hidden.has(s.name)"
            @click="toggle(s.name)">
            <i
                :class="{
                    'ont-line': s.display === 'LINE',
                    'ont-area': s.display === 'AREA',
                    'ont-scatter': s.display === 'SCATTER',
                }"
                :style="{ background: s.color }"></i>
            {{ s.name || '（空）' }}
            <small v-if="dual">{{ s.axis === 'LEFT' ? '左轴' : '右轴' }}</small>
        </button>
    </div>
    <div
        v-if="leftTitle || rightTitle || log.LEFT || log.RIGHT"
        class="ont-titles">
        <span
            v-show="axes.LEFT.active"
            :title="leftTitle">
            {{ axisTitle(leftTitle, log.LEFT) }}
        </span>
        <span
            v-show="axes.RIGHT.active"
            :title="rightTitle">
            {{ axisTitle(rightTitle, log.RIGHT) }}
        </span>
    </div>
    <div
        v-if="omitted.log || omitted.x"
        role="status"
        class="ont-skipped">
        <span v-if="omitted.log">
            对数轴已略过 {{ omitted.log }} 个零值或负值。
        </span>
        <span v-if="omitted.x">
            已略过 {{ omitted.x }} 个横轴值为空或无效的数据点。
        </span>
        可在数据表查看原值。
    </div>
    <div
        v-if="axes.LEFT.active || axes.RIGHT.active"
        class="ont-xy">
        <svg
            :viewBox="'0 0 ' + width + ' 258'"
            :style="{ minWidth: width + 'px' }"
            :aria-label="name"
            :role="selectable ? 'group' : 'img'">
            <g
                v-for="(y, i) in grid"
                :key="y">
                <text
                    v-if="axes.LEFT.active"
                    x="67"
                    :y="y + 4"
                    text-anchor="end">
                    {{ axes.LEFT.ticks[i] }}
                </text>
                <text
                    v-if="axes.RIGHT.active"
                    :x="end + 8"
                    :y="y + 4">
                    {{ axes.RIGHT.ticks[i] }}
                </text>
                <line
                    :x1="start"
                    :x2="end"
                    :y1="y"
                    :y2="y"
                    :class="
                        (axes.LEFT.active && axes.LEFT.zero === y) ||
                        (axes.RIGHT.active && axes.RIGHT.zero === y)
                            ? 'ont-axis'
                            : 'ont-grid'
                    " />
            </g>
            <text
                v-for="{ key, center } in labels"
                :key="key"
                :x="center"
                y="240"
                text-anchor="middle">
                <title>{{ key || '（空）' }}</title>
                {{ short(key || '（空）') }}
            </text>
            <path
                v-for="s in areas"
                :key="s.name"
                :d="s.area"
                :fill="s.color"
                opacity=".14" />
            <g
                v-for="s in plots"
                :key="s.name"
                :fill="s.color">
                <path
                    v-if="s.display === 'LINE' || s.display === 'AREA'"
                    :d="s.line"
                    fill="none"
                    :stroke="s.color"
                    pointer-events="none"
                    stroke-width="2.5" />
                <g
                    v-for="p in s.points"
                    :key="p.keys[0]"
                    tabindex="0"
                    :role="s.interactive ? 'button' : undefined"
                    :aria-label="p.label"
                    :aria-pressed="s.interactive ? p.selected : undefined"
                    :class="{ 'ont-selectable': s.interactive }"
                    :opacity="
                        !selection || p.selected || focus === p.label ? 1 : 0.45
                    "
                    @focus="focus = p.label"
                    @blur="focus = undefined"
                    @mouseenter="focus = p.label"
                    @mouseleave="focus = undefined"
                    @click="s.interactive && emit('select', p.keys, s.layer)"
                    @keydown.enter.prevent="
                        s.interactive && emit('select', p.keys, s.layer)
                    "
                    @keydown.space.prevent="
                        s.interactive && emit('select', p.keys, s.layer)
                    ">
                    <rect
                        v-if="s.display === 'BAR'"
                        :x="p.x - p.width / 2"
                        :width="p.width"
                        :y="Math.min(s.zero, p.y)"
                        :height="Math.max(2, Math.abs(p.y - s.zero))"
                        rx="2" />
                    <template v-else>
                        <circle
                            :cx="p.x"
                            :cy="p.y"
                            r="10"
                            fill="transparent" />
                        <circle
                            :cx="p.x"
                            :cy="p.y"
                            :class="{ 'ont-marker': s.display === 'SCATTER' }"
                            :r="
                                focus === p.label || p.selected
                                    ? 6
                                    : s.display === 'SCATTER'
                                      ? 5
                                      : 3.5
                            " />
                    </template>
                    <title>{{ p.label }}</title>
                </g>
            </g>
        </svg>
        <div class="ont-caption">
            {{ focus ?? plots.find((s) => s.points.length)?.points[0]?.label }}
        </div>
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import type { Analysis } from '../applications/api'
import { grid, scatterPositions, tick, valueScale } from './xy-scale'
import type { ChartBucket } from './chart-bucket'
defineOptions({ name: 'WorkshopXySeries' })
const {
    buckets,
    display,
    selection,
    selectable,
    color,
    selectedLayer = 0,
    leftScale,
    rightScale,
    xType,
} = defineProps<{
    buckets: ChartBucket[]
    selectedLayer?: number
    leftTitle?: string
    rightTitle?: string
    leftScale?: Analysis['leftScale']
    rightScale?: Analysis['rightScale']
    xType?: string
    display: Analysis['display']
    name: string
    selectable: boolean
    selection?: string[]
    color: (i: number) => string
}>()
const emit = defineEmits<{ select: [keys: string[], layer?: number] }>()
const hidden = ref(new Set<string | undefined>())
const focus = ref<string>()
function toggle(name?: string) {
    if (!hidden.value.delete(name)) hidden.value.add(name)
    focus.value = undefined
}
const log = computed(() => ({
    LEFT: leftScale === 'LOGARITHMIC',
    RIGHT: rightScale === 'LOGARITHMIC',
}))
const keys = computed(() => [...new Set(buckets.map((b) => b.keys[0]))])
const positions = computed(() =>
    buckets.some((b) => (b.display ?? display) === 'SCATTER')
        ? scatterPositions(keys.value, xType)
        : undefined
)
const categories = computed(() => {
    const map = positions.value
    return map
        ? Array.from(map)
              .sort(([, a], [, b]) => a - b)
              .map(([key]) => key)
        : keys.value
})
const series = computed(() => {
    const rows = new Map<string | undefined, typeof buckets>()
    for (const b of buckets) {
        if (b.value === '') continue
        const group = rows.get(b.series) ?? []
        group.push(b)
        rows.set(b.series, group)
    }
    // 按层号固定图例与配色顺序，不因某一层缺少首个分类而交换。
    const entries = Array.from(rows).sort(([a, first], [b, second]) => {
        const order = (first[0].layer ?? 0) - (second[0].layer ?? 0)
        if (order || first[0].keys.length < 2) return order
        return (a ?? '').localeCompare(b ?? '', 'zh-CN', { numeric: true })
    })
    return entries.map(([name, items], i) => ({
        name,
        items,
        color: color(i),
        layer: items[0].layer ?? 0,
        axis: items[0].axis ?? 'LEFT',
        display: items[0].display ?? display,
        interactive: selectable && items[0].selectable !== false,
    }))
})
const dual = computed(
    () =>
        series.value.some((s) => s.axis === 'LEFT') &&
        series.value.some((s) => s.axis === 'RIGHT')
)
const filtered = computed(() => {
    let skippedX = 0,
        skippedLog = 0
    const map = positions.value
    const rows = series.value
        .filter((s) => !hidden.value.has(s.name))
        .map((s) => {
            const items = s.items.filter((item) => {
                if (map && !map.has(item.keys[0])) {
                    skippedX++
                    return false
                }
                if (log.value[s.axis] && Number(item.value) <= 0) {
                    skippedLog++
                    return false
                }
                return true
            })
            if (map)
                items.sort(
                    (a, b) =>
                        (map.get(a.keys[0]) ?? 0) - (map.get(b.keys[0]) ?? 0)
                )
            return { ...s, items }
        })
    return { rows, omitted: { x: skippedX, log: skippedLog } }
})
const visible = computed(() => filtered.value.rows)
const omitted = computed(() => filtered.value.omitted)
watch(visible, (current) => {
    if (!current.length && hidden.value.size) hidden.value.clear()
    focus.value = undefined
})
function scale(axis: 'LEFT' | 'RIGHT') {
    const values = visible.value
        .filter((s) => s.axis === axis)
        .flatMap((s) => s.items.map((b) => Number(b.value)))
    return valueScale(values, log.value[axis])
}
function axisTitle(title: string | undefined, logarithmic: boolean) {
    if (!logarithmic) return title
    return title ? title + '（对数）' : '对数刻度'
}
const axes = computed(() => ({ LEFT: scale('LEFT'), RIGHT: scale('RIGHT') }))
const start = computed(() => (axes.value.LEFT.active ? 75 : 8))
const barCount = computed(
    () => visible.value.filter((s) => s.display === 'BAR').length
)
const bar = computed(() =>
    Math.min(44, Math.max(14, 60 / Math.max(1, barCount.value) - 4))
)
// 稀疏分类只为存在的柱子分配槽位，宽度随实际点数增长。
const widths = computed(() => {
    const counts = new Map<string, number>()
    for (const s of visible.value) {
        if (s.display !== 'BAR') continue
        for (const b of s.items)
            counts.set(b.keys[0], (counts.get(b.keys[0]) ?? 0) + 1)
    }
    const count = categories.value.length
    const map = positions.value
    if (map) {
        const padding = Math.max(
            43,
            (Math.max(0, ...counts.values()) * (bar.value + 4)) / 2 + 10
        )
        const span = Math.max(336, Math.min(1600, count * 60))
        const end = start.value + span + 2 * padding
        const centers = categories.value.map(
            (key) => start.value + padding + span * (map.get(key) ?? 0)
        )
        return categories.value.map((key, i) => {
            const center = centers[i]
            const space = Math.min(
                center - (centers[i - 1] ?? start.value),
                (centers[i + 1] ?? end) - center
            )
            const size = counts.get(key) ?? 0
            const slot = Math.min(
                bar.value + 4,
                Math.max(1, space / Math.max(1, size))
            )
            return { key, center, end, size, slot }
        })
    }
    let left = start.value
    return categories.value.map((key) => {
        const size = counts.get(key) ?? 0
        const step = Math.max(86, 336 / count, size * (bar.value + 4) + 20)
        const center = left + step / 2
        left += step
        return { key, center, end: left, size, slot: bar.value + 4 }
    })
})
// 连续横轴的密集数据点保留原始位置，跳过会互相覆盖的刻度文字。
const labels = computed(() => {
    let right = -Infinity
    return widths.value.filter(({ key, center }) => {
        const label = short(key || '（空）')
        const half =
            (label.length * (/^[\x20-\x7e]+$/.test(label) ? 8 : 12)) / 2
        if (center - half < right + 12) return false
        right = center + half
        return true
    })
})
const end = computed(() => widths.value.at(-1)?.end ?? 411)
const width = computed(() => end.value + (axes.value.RIGHT.active ? 75 : 9))
function x(i: number) {
    return widths.value[i].center
}
function short(s: string) {
    if (xType === 'DATETIME' && positions.value) {
        const utc = new Date(s).toISOString()
        return utc.slice(5, 10) + ' ' + utc.slice(11, 16) + 'Z'
    }
    if (positions.value && (xType === 'INTEGER' || xType === 'DECIMAL'))
        return tick(Number(s))
    if (/^\d{4}-\d{2}-\d{2}$/.test(s)) return s.slice(5)
    return [...s].length > 6 ? [...s].slice(0, 5).join('') + '…' : s
}
const plots = computed(() => {
    const indexes = new Map(categories.value.map((k, i) => [k, i]))
    const slots = categories.value.map(() => 0)
    // 柱形先画，折线和面积的数据点放在上方以保证可选中。
    const ordered = [...visible.value].sort(
        (a, b) => Number(b.display === 'BAR') - Number(a.display === 'BAR')
    )
    return ordered.map((s) => {
        const { y, zero } = axes.value[s.axis]
        let last = -2
        let line = '',
            area = ''
        // 分组不存在或度量为空时断开折线和填充，不补零。
        const points = s.items.map((item) => {
            const i = indexes.get(item.keys[0]) ?? 0
            const cx = x(i),
                cy = y(Number(item.value))
            if (i !== last + 1) {
                if (last >= 0) area += ' L ' + x(last) + ' ' + zero + ' Z '
                area += 'M ' + cx + ' ' + zero
                line += ' M ' + cx + ' ' + cy
            } else line += ' L ' + cx + ' ' + cy
            area += ' L ' + cx + ' ' + cy
            last = i
            const { size, slot } = widths.value[i]
            const offset =
                s.display === 'BAR' ? (slots[i]++ - (size - 1) / 2) * slot : 0
            const labels = [item.keys[0], s.name]
                .filter((v) => v !== undefined)
                .map((v) => v || '（空）')
            return {
                width: Math.max(1, slot - Math.min(4, slot / 4)),
                x: cx + offset,
                y: cy,
                keys: item.keys,
                label: [...labels, item.value].join(' · '),
                selected:
                    !!selection &&
                    s.layer === selectedLayer &&
                    selection.length === item.keys.length &&
                    item.keys.every((key, j) => selection[j] === key),
            }
        })
        if (last >= 0) area += ' L ' + x(last) + ' ' + zero + ' Z'
        return { ...s, points, line, area, zero }
    })
})
const areas = computed(() => plots.value.filter((s) => s.display === 'AREA'))
</script>
<style scoped>
.ont-legend {
    display: flex;
    flex-wrap: wrap;
    gap: 6px 12px;
    max-height: 96px;
    overflow: auto;
}
.ont-legend button {
    display: flex;
    align-items: center;
    gap: 6px;
    border: none;
    background: transparent;
    color: var(--el-text-color-regular);
    font: inherit;
    font-size: 13px;
    cursor: pointer;
    padding: 3px;
    overflow-wrap: anywhere;
}
.ont-legend button[aria-pressed='false'] {
    opacity: 0.6;
    text-decoration: line-through;
}
.ont-legend button:disabled {
    cursor: default;
}
.ont-legend i {
    flex: 0 0 10px;
    height: 10px;
    border-radius: 3px;
}
.ont-legend .ont-scatter {
    border-radius: 50%;
}
.ont-marker {
    stroke: var(--el-bg-color);
    stroke-width: 1.5;
}
.ont-skipped {
    margin-top: 6px;
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
.ont-legend .ont-line {
    height: 3px;
    border-radius: 2px;
}
.ont-legend .ont-area {
    clip-path: polygon(0 65%, 40% 30%, 70% 50%, 100% 0, 100% 100%, 0 100%);
}
.ont-legend small,
.ont-titles {
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
.ont-titles {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px;
    margin-top: 8px;
}
.ont-titles span {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}
.ont-titles span:last-child {
    grid-column: 2;
    text-align: right;
}
.ont-xy {
    overflow: auto;
}
.ont-xy svg {
    display: block;
    width: 100%;
    max-height: 310px;
}
svg text {
    fill: var(--el-text-color-regular);
    font-size: 12px;
}
.ont-grid {
    stroke: var(--el-border-color-lighter);
    stroke-dasharray: 4 3;
}
.ont-axis {
    stroke: var(--el-border-color);
}
.ont-selectable {
    cursor: pointer;
}
.ont-caption {
    position: sticky;
    left: 0;
    text-align: center;
    overflow-wrap: anywhere;
    font-size: 13px;
}
</style>
