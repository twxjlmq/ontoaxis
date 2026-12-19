<template>
    <div class="ont-source">
        <strong>
            对象集合 V{{ source.setVersion }} · 样本 {{ source.row }}
        </strong>
        <small>集合标识 {{ source.setId }}</small>
        <span
            v-for="(field, input) in source.bindings"
            :key="input">
            {{ input }} ← {{ field }}
        </span>
        <span v-if="source.expectedProperty">
            预期输出 ← {{ source.expectedProperty }}
        </span>
        <small>执行时读取映射的可见属性，样本变化后须重新生成。</small>
    </div>
</template>
<script setup lang="ts">
import type { EvalSource } from './eval-source'
defineProps<{ source: EvalSource }>()
</script>
<style scoped>
.ont-source {
    display: grid;
    gap: 4px;
    line-height: 1.5;
    margin-block: 6px 12px;
    overflow-wrap: anywhere;
}
small {
    color: var(--el-text-color-secondary);
}
</style>
