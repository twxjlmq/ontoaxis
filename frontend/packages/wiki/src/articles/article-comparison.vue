<template>
    <div class="ont-comparison">
        <section
            v-for="row in changes"
            :key="row.label">
            <h4>{{ row.label }}</h4>
            <div>
                <small>{{ leftLabel }}</small>
                <pre>{{ row.before || '未填写' }}</pre>
            </div>
            <div>
                <small>{{ rightLabel }}</small>
                <pre>{{ row.after || '未填写' }}</pre>
            </div>
        </section>
        <p v-if="!changes.length">两份内容完全相同。</p>
    </div>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { categories, resources, type Definition } from './api'
const props = defineProps<{
    left: Definition
    right: Partial<Definition>
    leftLabel: string
    rightLabel: string
}>()
const fields = {
    title: '标题',
    topic: '主题',
    category: '类别',
    body: '正文',
    scope: '适用范围',
    validFrom: '生效日期',
    validUntil: '到期日期',
    source: '来源',
    aliases: '别名',
    references: '关联资源',
}
function format(def: Partial<Definition>, key: keyof Definition) {
    if (key === 'category' && def.category) return categories[def.category]
    if (key === 'aliases') return def.aliases?.join('、')
    if (key === 'references')
        return def.references
            ?.map((r) =>
                [resources[r.kind], r.refId, r.property]
                    .filter(Boolean)
                    .join(' · ')
            )
            .join('\n')
    return def[key]
}
const changes = computed(() =>
    (Object.keys(fields) as (keyof typeof fields)[])
        .filter((key) => Object.hasOwn(props.right, key))
        .map((key) => ({
            label: fields[key],
            before: format(props.left, key),
            after: format(props.right, key),
        }))
        .filter((row) => row.before !== row.after)
)
</script>
<style scoped>
section {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
    margin: 12px 0;
}
section > div {
    background: var(--el-fill-color-lighter);
    padding: 12px;
    border-left: 3px solid var(--el-color-warning);
}
section > div + div {
    border-left-color: var(--el-color-primary);
}
h4 {
    margin: 0;
    grid-column: 1/-1;
}
pre {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    font: inherit;
    margin: 8px 0;
}
small {
    color: var(--el-text-color-secondary);
}
@media (max-width: 640px) {
    section {
        grid-template-columns: minmax(0, 1fr);
    }
}
</style>
