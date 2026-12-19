<template>
    <el-alert
        v-if="error || source?.error"
        type="error"
        :title="error || source?.error"
        :closable="false">
        <el-button
            link
            @click="source?.error ? source.load() : refresh()">
            重试
        </el-button>
    </el-alert>
    <el-skeleton
        v-else-if="loading || source?.loading"
        animated
        :rows="1" />
    <template v-else>
        <span
            v-if="!options.length"
            class="ont-muted">
            暂无可选项
        </span>
        <el-select
            v-else-if="control.presentation !== 'INLINE'"
            :key="String(!!control.multiple)"
            :aria-label="widget.name"
            :multiple="!!control.multiple"
            :multiple-limit="100"
            :model-value="control.multiple ? selected : single"
            :placeholder="control.placeholder || '请选择'"
            :disabled="disabled"
            clearable
            filterable
            collapse-tags
            collapse-tags-tooltip
            :max-collapse-tags="3"
            @change="commit">
            <el-option
                v-for="item in options"
                :key="item"
                :label="item"
                :disabled="item.length > 256"
                :value="item" />
        </el-select>
        <el-checkbox-group
            v-else-if="control.multiple"
            class="ont-options"
            :aria-label="widget.name"
            :model-value="selected"
            :max="100"
            :disabled="disabled"
            @change="commit">
            <el-checkbox
                v-for="item in options"
                :key="item"
                :disabled="item.length > 256"
                :value="item">
                {{ item }}
            </el-checkbox>
        </el-checkbox-group>
        <el-radio-group
            v-else
            class="ont-options"
            :aria-label="widget.name"
            :model-value="single"
            :disabled="disabled"
            @change="commit">
            <el-radio
                v-for="item in options"
                :key="item"
                :disabled="item.length > 256"
                :value="item">
                {{ item }}
            </el-radio>
        </el-radio-group>
        <small
            v-if="options.some((item) => item.length > 256)"
            role="alert">
            超过 256 个字符的选项不可选择
        </small>
        <small
            v-if="invalid"
            role="alert">
            当前值不在候选项中
        </small>
        <el-button
            v-if="
                (invalid || control.presentation === 'INLINE') &&
                values.length &&
                !disabled
            "
            class="ont-clear"
            type="primary"
            link
            :aria-label="'清空' + widget.name"
            @click="commit(control.multiple ? [] : '')">
            清空
        </el-button>
    </template>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCheckbox,
    ElCheckboxGroup,
    ElOption,
    ElRadio,
    ElRadioGroup,
    ElSelect,
    ElSkeleton,
} from 'element-plus'
import type { Control, Widget } from '../applications/api'
import { useLoad } from '../applications/use-load'
import { useWidgetContext } from './use-workshop-state'
const { widget, control } = defineProps<{ widget: Widget; control: Control }>()
const context = useWidgetContext()
const disabled = context.mode === 'design'
const source = computed(() =>
    control.optionsSource ? context.source(control.optionsSource) : undefined
)
// 按可见属性对完整筛选结果分组，明细翻页不改变候选项。
const { data, error, loading, refresh } = useLoad((signal) => {
    const state = source.value
    const property = control.optionsProperty
    if (!state?.aggregateQuery || !property) return
    return context.api.aggregateObjects(
        state.typeId,
        {
            query: state.aggregateQuery,
            dimensions: [property],
            operator: 'COUNT',
            measure: '',
        },
        signal
    )
})
const options = computed(() => {
    if (control.optionsVariable)
        return context.arrayValue(control.optionsVariable)
    if (!control.optionsSource) return control.options
    return (data.value ?? [])
        .map((item) => item.keys[0])
        .filter((item) => item?.trim())
        .sort((a, b) => a.localeCompare(b, 'zh-CN', { numeric: true }))
})
const values = computed(() => {
    if (control.multiple) return context.arrayValue(control.variable)
    const current = context.values.value[control.variable]
    return current ? [current] : []
})
const selected = computed(() =>
    values.value.filter((value) => options.value.includes(value))
)
const single = computed(() => selected.value[0])
const invalid = computed(() => selected.value.length !== values.value.length)
function commit(raw: unknown) {
    if (disabled) return
    if (control.multiple) {
        if (
            !Array.isArray(raw) ||
            raw.length > 100 ||
            !raw.every(
                (v): v is string =>
                    typeof v === 'string' &&
                    v.length <= 256 &&
                    options.value.includes(v)
            )
        )
            return
        context.change(widget, raw)
    } else if (
        !raw ||
        (typeof raw === 'string' &&
            raw.length <= 256 &&
            options.value.includes(raw))
    ) {
        context.change(widget, typeof raw === 'string' ? raw : '')
    }
}
</script>
<style scoped>
.ont-options {
    display: flex;
    flex-wrap: wrap;
    gap: 6px 16px;
    max-height: 240px;
    overflow: auto;
}
.ont-options .el-checkbox,
.ont-options .el-radio {
    margin: 0;
    max-width: 100%;
    height: auto;
    min-height: var(--el-component-size);
    white-space: normal;
    overflow-wrap: anywhere;
}
.ont-clear {
    justify-self: start;
}
small {
    color: var(--el-color-danger);
}
</style>
