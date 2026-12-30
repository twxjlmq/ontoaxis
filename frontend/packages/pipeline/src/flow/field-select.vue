<template>
    <el-select
        v-bind="$attrs"
        v-model="modelValue">
        <template #label="{ label, value }">
            <span class="ont-field-select-label">
                <ont-field-type-icon
                    v-if="typeOf(value)"
                    :type="typeOf(value)"
                    decorative />
                <span>{{ label }}</span>
            </span>
        </template>
        <el-option
            v-for="option in normalized"
            :key="option.value"
            :value="option.value"
            :label="option.label">
            <span class="ont-field-select-option">
                <ont-field-type-icon
                    v-if="option.type"
                    :type="option.type"
                    decorative />
                <span>{{ option.label }}</span>
            </span>
        </el-option>
    </el-select>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElOption, ElSelect } from 'element-plus'
import { OntFieldTypeIcon } from '@ontoaxis/ui'

type FieldItem = { name: string; type?: string }
type OptionItem = { label: string; value: string; type?: string }

defineOptions({ inheritAttrs: false })
const { fields, options = [] } = defineProps<{
    fields?: FieldItem[]
    options?: OptionItem[]
}>()
const modelValue = defineModel<string | string[] | undefined>()
const normalized = computed<OptionItem[]>(() =>
    fields
        ? fields.map((field) => ({
              label: field.name,
              value: field.name,
              type: field.type,
          }))
        : options
)
const types = computed(
    () => new Map(normalized.value.map((option) => [option.value, option.type]))
)
function typeOf(value: unknown) {
    return types.value.get(String(value ?? '')) ?? ''
}
</script>
<style scoped>
.ont-field-select-label,
.ont-field-select-option {
    display: inline;
    max-width: 100%;
}
</style>
