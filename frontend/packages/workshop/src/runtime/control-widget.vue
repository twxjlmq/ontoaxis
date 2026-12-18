<template>
    <div
        v-if="widget.kind === 'BUTTON_GROUP'"
        class="ont-button-group"
        role="group"
        :aria-label="widget.name">
        <span v-if="!widget.buttons?.length">请先添加按钮</span>
        <el-button
            v-for="(button, index) in widget.buttons"
            :key="index + '-' + button.label"
            :type="
                button.style === 'PRIMARY'
                    ? 'primary'
                    : button.style === 'DANGER'
                      ? 'danger'
                      : 'default'
            "
            :disabled="
                design ||
                !button.events.length ||
                (!!button.disabledWhen &&
                    context.values.value[button.disabledWhen] === 'true')
            "
            @click="context.execute(button)">
            {{ button.label }}
        </el-button>
    </div>
    <span v-else-if="!control || !variable">请先绑定可写变量</span>
    <div
        v-else
        class="ont-control">
        <el-select
            v-if="widget.kind === 'DROPDOWN'"
            :model-value="control.options.includes(value) ? value : undefined"
            :aria-label="widget.name"
            :placeholder="control.placeholder || '请选择'"
            :disabled="design"
            clearable
            filterable
            @change="commit">
            <el-option
                v-for="item in control.options"
                :key="item"
                :label="item"
                :value="item" />
        </el-select>
        <el-date-picker
            v-else-if="widget.kind === 'DATE_PICKER'"
            style="width: 100%"
            :model-value="invalidDate ? '' : value"
            :aria-label="widget.name"
            type="date"
            value-format="YYYY-MM-DD"
            :placeholder="control.placeholder || '选择日期'"
            :disabled="design"
            clearable
            @update:model-value="commit" />
        <el-checkbox
            v-else-if="widget.kind === 'CHECKBOX'"
            :model-value="value === 'true'"
            :disabled="design"
            @change="commit">
            {{ control.placeholder || widget.name }}
        </el-checkbox>
        <el-input
            v-else
            v-model="input"
            :type="control.multiline ? 'textarea' : 'text'"
            :inputmode="numeric ? 'decimal' : 'text'"
            :aria-label="widget.name"
            :aria-invalid="!!error"
            :placeholder="
                control.placeholder || (numeric ? '输入数字' : '输入文本')
            "
            :disabled="design"
            :maxlength="8192"
            :rows="3"
            clearable
            @change="commit" />
        <small
            v-if="error"
            role="alert">
            {{ error }}
        </small>
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import {
    ElButton,
    ElCheckbox,
    ElDatePicker,
    ElInput,
    ElOption,
    ElSelect,
} from 'element-plus'
import type { Widget } from '../applications/api'
import { useWidgetContext } from './use-workshop-state'

defineOptions({ name: 'WorkshopControlWidget' })
const { widget } = defineProps<{ widget: Widget }>()
const context = useWidgetContext()
const design = context.mode === 'design'
const control = computed(() => widget.control)
const variable = computed(() => context.controlVariable(widget))
const value = computed(() =>
    variable.value ? (context.values.value[variable.value.id] ?? '') : ''
)
const input = ref('')
const numeric = computed(() => widget.kind === 'NUMBER_INPUT')
const invalidDate = computed(
    () => widget.kind === 'DATE_PICKER' && !validDate(value.value)
)
const error = computed(() => {
    if (numeric.value && !validNumber(input.value))
        return '请输入有效的十进制数字'
    if (invalidDate.value) return '当前值不是有效的 YYYY-MM-DD 日期'
    if (
        widget.kind === 'DROPDOWN' &&
        value.value &&
        !control.value?.options.includes(value.value)
    )
        return '当前值不在候选项中'
    return ''
})
watch(
    [value, variable],
    () => {
        input.value = value.value
    },
    { immediate: true }
)
function validNumber(raw: string) {
    return !raw || /^[+-]?\d+(?:\.\d+)?$/.test(raw)
}
function validDate(raw: string) {
    if (!raw) return true
    if (!/^\d{4}-\d{2}-\d{2}$/.test(raw)) return false
    const date = new Date(raw + 'T00:00:00Z')
    return (
        Number.isFinite(date.getTime()) &&
        date.toISOString().slice(0, 10) === raw
    )
}
function commit(raw: unknown) {
    if (design) return
    const next = String(raw ?? '')
    if (next.length > 8192 || (numeric.value && !validNumber(next))) return
    if (widget.kind === 'DATE_PICKER' && !validDate(next)) return
    if (
        widget.kind === 'DROPDOWN' &&
        next &&
        !control.value?.options.includes(next)
    )
        return
    context.change(widget, next)
    input.value = value.value
}
</script>
<style scoped>
.ont-control {
    display: grid;
    gap: 6px;
    grid-template-columns: minmax(0, 1fr);
}
small {
    color: var(--el-color-danger);
}
.ont-button-group {
    display: flex;
    gap: 8px;
    flex-wrap: wrap;
}
.ont-button-group .el-button {
    margin: 0;
    max-width: 100%;
    height: auto;
    min-height: var(--el-component-size);
    white-space: normal;
    overflow-wrap: anywhere;
}
</style>
