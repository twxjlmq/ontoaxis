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
    <date-time-input
        v-else-if="widget.kind === 'DATE_PICKER' && control.dateTime"
        :widget="widget"
        :config="control.dateTime"
        :start="value"
        :end="endDate"
        :disabled="design"
        @commit="context.change(widget, $event)" />
    <div
        v-else
        class="ont-control">
        <string-selector
            v-if="widget.kind === 'DROPDOWN'"
            :widget="widget"
            :control="control" />
        <el-date-picker
            v-else-if="widget.kind === 'DATE_PICKER' && control.range"
            style="width: 100%; min-width: 0; box-sizing: border-box"
            type="daterange"
            :model-value="dates"
            value-format="YYYY-MM-DD"
            :start-placeholder="control.placeholder || '开始日期'"
            end-placeholder="结束日期"
            range-separator="至"
            :aria-label="widget.name"
            clearable
            :disabled="design"
            @update:model-value="commitRange" />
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
            {{ error
            }}{{
                widget.kind === 'DATE_PICKER' && control.filterSource
                    ? '，未应用筛选'
                    : ''
            }}
        </small>
        <el-button
            v-if="error && widget.kind === 'DATE_PICKER' && !design"
            type="primary"
            link
            @click="control.range ? commitRange(null) : commit('')">
            清空日期
        </el-button>
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import { ElButton, ElCheckbox, ElDatePicker, ElInput } from 'element-plus'
import { validDate } from '../applications/date-value'
import StringSelector from './string-selector.vue'
import DateTimeInput from './date-time-input.vue'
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
const endDate = computed(
    () => context.values.value[control.value?.endVariable ?? ''] ?? ''
)
const dates = computed<[string, string] | undefined>(() =>
    value.value &&
    endDate.value &&
    value.value <= endDate.value &&
    !invalidDate.value
        ? [value.value, endDate.value]
        : undefined
)
const invalidDate = computed(
    () =>
        widget.kind === 'DATE_PICKER' &&
        (!validDate(value.value) ||
            (control.value?.range && !validDate(endDate.value)))
)
const error = computed(() => {
    if (numeric.value && !validNumber(input.value))
        return '请输入有效的十进制数字'
    if (invalidDate.value) return '当前值不是有效的 YYYY-MM-DD 日期'
    if (control.value?.range) {
        if (!!value.value !== !!endDate.value) return '请同时设置开始和结束日期'
        if (value.value > endDate.value) return '结束日期不能早于开始日期'
    }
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
function commitRange(raw: unknown) {
    if (design) return
    if (!raw || (Array.isArray(raw) && !raw.length)) {
        context.change(widget, ['', ''])
        return
    }
    if (
        Array.isArray(raw) &&
        raw.length === 2 &&
        raw.every(
            (v): v is string => typeof v === 'string' && !!v && validDate(v)
        ) &&
        raw[0] <= raw[1]
    )
        context.change(widget, raw)
}
function commit(raw: unknown) {
    if (design) return
    const next = String(raw ?? '')
    if (next.length > 8192 || (numeric.value && !validNumber(next))) return
    if (widget.kind === 'DATE_PICKER' && !validDate(next)) return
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
