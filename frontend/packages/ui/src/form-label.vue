<template>
    <span class="ont-form-label">
        <span>{{ label }}</span>
        <el-tooltip
            v-if="description"
            :trigger="['hover', 'focus']"
            placement="top"
            effect="light">
            <template #content>
                <span class="ont-form-label-description">
                    {{ description }}
                </span>
            </template>
            <button
                class="ont-form-label-help"
                type="button"
                :aria-label="`${label}说明`"
                @click.stop.prevent>
                <ont-icon name="QuestionFilled" />
            </button>
        </el-tooltip>
    </span>
</template>
<script lang="ts" setup>
import { ElTooltip } from 'element-plus'
import OntIcon from './icon.vue'

/** 表单标签及可悬停、聚焦的说明；必填标记和控件关联由FormItem负责。 */
defineOptions({ name: 'OntFormLabel' })
defineProps<{ label: string; description?: string }>()
</script>
<style scoped>
.ont-form-label {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    max-width: 100%;
    vertical-align: middle;
}
.ont-form-label-help {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    flex: none;
    width: 20px;
    height: 20px;
    padding: 0;
    border: 0;
    border-radius: 50%;
    color: var(--el-text-color-secondary);
    background: transparent;
    font-size: var(--el-font-size-base);
    cursor: help;
}
.ont-form-label-help:hover {
    color: var(--el-color-primary);
}
.ont-form-label-help:focus-visible {
    outline: 2px solid var(--el-color-primary);
    outline-offset: 2px;
}
.ont-form-label-description {
    display: block;
    max-width: min(300px, 75vw);
    white-space: normal;
    overflow-wrap: anywhere;
    line-height: 1.6;
}
</style>
