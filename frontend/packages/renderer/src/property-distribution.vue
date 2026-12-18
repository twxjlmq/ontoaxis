<template>
    <div class="ont-property-distribution">
        <span>
            {{ field.name }} · 本页 {{ rows.length }} 个对象，共 {{ total }} 个
        </span>
        <p v-if="!rows.length">没有匹配的对象</p>
        <div
            v-for="group in groups"
            :key="group.key"
            class="ont-bar-row">
            <span>
                <ont-object-value
                    v-if="group.value !== undefined"
                    :property="field"
                    :values="{ [field.code]: group.value }" />
                <template v-else>未填写</template>
            </span>
            <div class="ont-bar">
                <div
                    :style="{
                        width:
                            (100 * group.count) / (groups[0]?.count || 1) + '%',
                    }" />
            </div>
            <b>{{ group.count }}</b>
        </div>
    </div>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import type { components } from '@ontoaxis/contract/management'
import OntObjectValue from './object-value.vue'
defineOptions({ name: 'OntPropertyDistribution' })
type Schema = components['schemas']
const { rows, field } = defineProps<{
    rows: Schema['ObjectInstanceVO'][]
    field: Schema['ObjectPropertyVO']
    total: number
}>()
const groups = computed(() => {
    const counts = new Map<string | undefined, number>()
    if (field.display === 'HIDDEN') return []
    for (const row of rows) {
        const value = Object.hasOwn(row.properties, field.code)
            ? row.properties[field.code]
            : undefined
        counts.set(value, (counts.get(value) ?? 0) + 1)
    }
    return [...counts.entries()]
        .map(([value, count]) => ({
            key: JSON.stringify([value]),
            value,
            count,
        }))
        .sort((a, b) => b.count - a.count)
})
</script>
<style scoped>
.ont-property-distribution {
    display: grid;
    gap: 12px;
    max-height: 400px;
    overflow: auto;
}
.ont-property-distribution > span,
p {
    font-size: 13px;
    color: var(--el-text-color-secondary);
}
.ont-bar-row {
    display: grid;
    grid-template-columns: minmax(0, 36%) 1fr 3ch;
    align-items: center;
    gap: 12px;
    overflow-wrap: anywhere;
}
.ont-bar {
    background: var(--el-fill-color-lighter);
    border-radius: 3px;
    overflow: hidden;
}
.ont-bar > div {
    height: 15px;
    background: var(--el-color-primary);
}
</style>
