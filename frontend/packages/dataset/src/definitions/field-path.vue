<template>
    <div>
        <strong>
            <ont-field-type-icon
                :type="trace.type"
                decorative />
            {{ trace.type }}
        </strong>
        <p v-if="!trace.complete">来源未知</p>
        <div v-if="trace.sources.length">{{ trace.sources.join('、') }}</div>
        <div v-else-if="trace.complete">无来源字段</div>
        <small v-if="trace.nodes.length">{{ trace.nodes.join(' → ') }}</small>
    </div>
</template>
<script setup lang="ts">
import type { FieldTrace } from './api'
import { OntFieldTypeIcon } from '@ontoaxis/ui'
defineProps<{ trace: FieldTrace }>()
</script>
<style scoped>
p {
    color: var(--el-color-warning-dark-2);
    margin: 0;
}
small {
    color: var(--el-text-color-regular);
}
div {
    overflow-wrap: anywhere;
}
</style>
