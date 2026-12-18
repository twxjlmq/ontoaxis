<template>
    <section class="ont-stats">
        <header>
            <b>{{ name }}</b>
            <span>样例统计 · {{ result.rows.length }} 行</span>
            <el-button
                circle
                text
                aria-label="关闭统计"
                @click="emit('close')">
                <ont-icon name="lucide:x" />
            </el-button>
        </header>
        <div class="ont-distributions">
            <dl>
                <dt>空值</dt>
                <dd>
                    {{ result.nullCounts[index] }} ({{
                        percent(result.nullCounts[index])
                    }})
                </dd>
                <dt>非空去重</dt>
                <dd>{{ result.distinctCounts[index] }}</dd>
                <dt>空字符串</dt>
                <dd>{{ values.filter((v) => v === '').length }}</dd>
                <dt>纯空白</dt>
                <dd>{{ values.filter((v) => /^\s+$/.test(v)).length }}</dd>
            </dl>
            <section
                v-for="chart in charts"
                :key="chart.title">
                <b>{{ chart.title }}</b>
                <div
                    v-for="[label, count] in chart.items"
                    :key="label"
                    class="ont-bin">
                    <span :title="label">{{ label || '空字符串' }}</span>
                    <span>{{ count }}</span>
                    <el-progress
                        :percentage="(count * 100) / result.rows.length"
                        :show-text="false" />
                </div>
            </section>
        </div>
    </section>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElProgress } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Preview } from './api'
const { name, result, index } = defineProps<{
    name: string
    result: Preview
    index: number
}>()
const emit = defineEmits<{ close: [] }>()
const values = computed(() =>
    result.rows.map((row) => row[index]).filter((v) => v !== null)
)
function percent(count: number) {
    return result.rows.length
        ? ((count * 100) / result.rows.length).toFixed(1) + '%'
        : '—'
}
function countBy(key: (value: string) => string) {
    const counts = new Map<string, number>()
    for (const value of values.value) {
        const label = key(value)
        counts.set(label, (counts.get(label) ?? 0) + 1)
    }
    return [...counts.entries()]
}
const charts = computed(() => [
    {
        title: '长度分布',
        items: countBy((v) => String(v.length)).sort(
            (a, b) => Number(a[0]) - Number(b[0])
        ),
    },
    { title: '值分布', items: countBy((v) => v).sort((a, b) => b[1] - a[1]) },
])
</script>
<style scoped>
.ont-stats {
    max-height: 35%;
    border-top: 1px solid var(--el-border-color);
    overflow: auto;
    font-size: 12px;
}
header {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 4px 12px;
    position: sticky;
    top: 0;
    background: var(--el-bg-color);
    z-index: 1;
}
header b {
    overflow-wrap: anywhere;
}
header span {
    margin-right: auto;
}
.ont-distributions {
    display: grid;
    grid-template-columns: repeat(3, minmax(190px, 1fr));
}
.ont-distributions > * {
    padding: 12px;
    margin: 0;
    border: 1px solid var(--el-border-color-lighter);
}
dl,
.ont-bin {
    display: grid;
    grid-template-columns: 1fr auto;
    gap: 10px;
    align-content: start;
}
dd {
    margin: 0;
}
.ont-bin {
    grid-template-columns: 1fr auto 36%;
    align-items: center;
    margin-top: 10px;
}
.ont-bin span {
    white-space: pre;
    overflow: hidden;
    text-overflow: ellipsis;
}
</style>
