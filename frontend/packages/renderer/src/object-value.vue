<template>
    <el-tag
        v-if="property.display === 'BADGE' && text !== undefined"
        effect="plain">
        {{ text }}
    </el-tag>
    <span v-else-if="property.display !== 'HIDDEN'">{{ text ?? '—' }}</span>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElTag } from 'element-plus'
import type { components } from '@ontoaxis/contract/management'
defineOptions({ name: 'OntObjectValue' })
const { property, values } = defineProps<{
    property: components['schemas']['ObjectPropertyVO']
    values: Record<string, string>
}>()
const time = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium',
    timeZone: 'Asia/Shanghai',
})
const text = computed(() => {
    if (!Object.hasOwn(values, property.code)) return
    const raw = values[property.code]
    if (
        property.type === 'DATETIME' &&
        /(Z|[+-]\d\d:\d\d)$/.test(raw) &&
        Number.isFinite(Date.parse(raw))
    ) {
        return time.format(new Date(raw))
    }
    if (property.type === 'BOOLEAN')
        return raw === 'true' ? '是' : raw === 'false' ? '否' : raw
    return property.unit ? raw + ' ' + property.unit : raw
})
</script>
