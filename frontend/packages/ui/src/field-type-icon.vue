<template>
    <span
        class="ont-field-type-icon"
        :class="'is-' + meta.kind"
        :title="typeText"
        :aria-hidden="decorative ? 'true' : undefined"
        :role="decorative ? undefined : 'img'"
        :aria-label="decorative ? undefined : '字段类型 ' + typeText">
        <ont-icon :name="meta.icon" />
    </span>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import OntIcon from './icon.vue'
import { fieldTypeMeta } from './field-type'

const { type, decorative = false } = defineProps<{
    type?: string
    decorative?: boolean
}>()
const meta = computed(() => fieldTypeMeta(type))
const typeText = computed(() => type?.trim() || '未知类型')
</script>
<style scoped>
.ont-field-type-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    flex: none;
    width: 1em;
    height: 1em;
    vertical-align: middle;
    margin-inline-end: 4px;
    font-size: 0.75em;
    line-height: 1;
    color: var(--el-text-color-secondary);
}
.ont-field-type-icon :deep(.el-icon) {
    top: -1px;
    width: 1em;
    height: 1em;
    font-size: inherit;
    line-height: 1;
    border-radius: 0;
    cursor: inherit;
}
.ont-field-type-icon.is-string {
    font-size: 1.34em;
    color: var(--el-color-primary);
}
.ont-field-type-icon.is-string :deep(svg) {
    transform: translateY(0.042em);
}
.ont-field-type-icon.is-decimal,
.ont-field-type-icon.is-binary {
    font-size: 0.9em;
}
.ont-field-type-icon.is-integer,
.ont-field-type-icon.is-decimal {
    color: var(--el-color-success);
}
.ont-field-type-icon.is-boolean,
.ont-field-type-icon.is-enum {
    font-size: 1em;
}
.ont-field-type-icon.is-boolean {
    color: var(--el-color-warning);
}
.ont-field-type-icon.is-date {
    font-size: 0.8em;
}
.ont-field-type-icon.is-date :deep(svg) {
    transform: translateY(0.021em);
}
.ont-field-type-icon.is-array,
.ont-field-type-icon.is-struct,
.ont-field-type-icon.is-reference {
    font-size: 0.83em;
}
.ont-field-type-icon.is-object-set {
    font-size: 0.78em;
}
.ont-field-type-icon.is-date,
.ont-field-type-icon.is-time,
.ont-field-type-icon.is-datetime {
    color: var(--el-color-info);
}
.ont-field-type-icon.is-json,
.ont-field-type-icon.is-array,
.ont-field-type-icon.is-map,
.ont-field-type-icon.is-struct {
    color: var(--el-color-primary-light-3);
}
</style>
