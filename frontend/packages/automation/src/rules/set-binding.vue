<template>
    <div class="ont-set-binding">
        <span v-if="input.description">{{ input.description }}</span>
        <el-select
            filterable
            :aria-label="input.name + ' 参数来源'"
            :placeholder="placeholder"
            :disabled="!typeName"
            :model-value="current?.value"
            @change="emit('change', $event)">
            <el-option
                v-for="option in options"
                :key="option.value"
                :label="option.label + ' · ' + typeName"
                :value="option.value" />
        </el-select>
        <span
            v-if="value && typeName && !current"
            class="ont-invalid"
            role="alert">
            原集合来源已失效，请重新选择。
        </span>
        <span v-if="current">{{ current.detail }}</span>
        <span v-else-if="options.length === 1">
            触发条件中没有同类型的对象集合。
        </span>
    </div>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElSelect, ElOption } from 'element-plus'
import type { Definition } from './api'
import { setSources, type References } from './rule-state'

const { input, d, refs, value } = defineProps<{
    input: { name: string; typeId?: string; description?: string }
    value?: string
    d: Definition
    refs: References
}>()
const emit = defineEmits<{ change: [value: string] }>()
const typeName = computed(() => input.typeId && refs.typeName(input.typeId))
const placeholder = computed(() => {
    if (typeName.value) return '选择' + typeName.value + '集合'
    const error =
        input.typeId && (refs.types.get(input.typeId) ?? refs.source).error
    return error ? '对象类型不可用' : '正在读取对象类型…'
})
const options = computed(() =>
    input.typeId ? setSources(d, refs, input.typeId) : []
)
const current = computed(() => options.value.find((o) => o.value === value))
</script>
<style scoped>
.ont-set-binding {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 6px;
    width: 100%;
    overflow-wrap: anywhere;
    font-size: 13px;
    line-height: 1.5;
    color: var(--el-text-color-regular);
}
.ont-invalid {
    color: var(--el-color-danger);
}
</style>
