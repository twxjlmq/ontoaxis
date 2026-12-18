<template>
    <el-form-item
        v-if="widget.kind !== 'PIVOT'"
        label="图表类型">
        <el-radio-group
            :model-value="analysis.display"
            @change="display">
            <el-radio-button
                v-for="item in displays"
                :key="item.value"
                :value="item.value">
                {{ item.label }}
            </el-radio-button>
        </el-radio-group>
    </el-form-item>
    <el-form-item
        :label="widget.kind === 'PIVOT' ? '行属性' : '分组属性'"
        required>
        <el-select
            :model-value="widget.fields[0]"
            :loading="loading"
            :disabled="!widget.source"
            filterable
            placeholder="选择分组属性"
            @change="row">
            <el-option
                v-for="field in fields"
                :key="field.code"
                :label="field.name"
                :value="field.code" />
        </el-select>
    </el-form-item>
    <el-form-item
        v-if="widget.kind === 'PIVOT'"
        label="列属性">
        <el-select
            :model-value="widget.fields[1]"
            :loading="loading"
            :disabled="!widget.fields.length"
            filterable
            clearable
            placeholder="可选，按列交叉统计"
            @change="column">
            <el-option
                v-for="field in fields"
                :key="field.code"
                :label="field.name"
                :value="field.code"
                :disabled="field.code === widget.fields[0]" />
        </el-select>
    </el-form-item>
    <el-form-item
        label="聚合方式"
        required>
        <el-select
            :model-value="analysis.operator"
            @change="aggregate">
            <el-option
                v-for="(label, key) in operators"
                :key="key"
                :value="key"
                :label="label"
                :disabled="key !== 'COUNT' && !numbers.length" />
        </el-select>
    </el-form-item>
    <el-form-item
        v-if="analysis.operator !== 'COUNT'"
        label="数值属性"
        required>
        <el-select
            :model-value="analysis.measure || undefined"
            filterable
            placeholder="选择数值属性"
            @change="measure">
            <el-option
                v-for="field in numbers"
                :key="field.code"
                :label="field.name"
                :value="field.code" />
        </el-select>
    </el-form-item>
    <p>统计整个筛选结果，翻页不改变统计范围。</p>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import {
    ElFormItem,
    ElSelect,
    ElOption,
    ElRadioGroup,
    ElRadioButton,
} from 'element-plus'
import type { Widget, Analysis } from './api'
import type { Property } from '../runtime'
import { widgetOptions } from './widget-library'
const widget = defineModel<Widget>({ required: true })
const { fields, loading } = defineProps<{
    fields: Property[]
    loading?: boolean
}>()
const analysis = computed<Analysis>(
    () =>
        widget.value.analysis ??
        widgetOptions(widget.value.kind).analysis ?? {
            display: 'TABLE',
            measure: '',
            operator: 'COUNT',
        }
)
const operators = {
    COUNT: '对象数',
    SUM: '求和',
    AVG: '平均值',
    MIN: '最小值',
    MAX: '最大值',
} satisfies Record<Analysis['operator'], string>
const numbers = computed(() =>
    fields.filter((f) => f.type === 'INTEGER' || f.type === 'DECIMAL')
)
const displays = computed<{ value: Analysis['display']; label: string }[]>(
    () =>
        widget.value.kind === 'XY'
            ? [
                  { value: 'BAR', label: '柱状图' },
                  { value: 'LINE', label: '折线图' },
                  { value: 'AREA', label: '面积图' },
              ]
            : [
                  { value: 'PIE', label: '饼图' },
                  { value: 'DONUT', label: '环形图' },
              ]
)
function display(value: unknown) {
    const item = displays.value.find((i) => i.value === value)
    if (item) widget.value.analysis = { ...analysis.value, display: item.value }
}
function row(code: string) {
    widget.value.analysis ??= analysis.value
    const col = widget.value.fields[1]
    widget.value.fields = col && col !== code ? [code, col] : [code]
}
function column(code?: string) {
    widget.value.fields = code
        ? [widget.value.fields[0], code]
        : widget.value.fields.slice(0, 1)
}
function aggregate(operator: Analysis['operator']) {
    widget.value.analysis = {
        ...analysis.value,
        operator,
        measure: operator === 'COUNT' ? '' : analysis.value.measure,
    }
}
function measure(code: string) {
    widget.value.analysis = { ...analysis.value, measure: code }
}
</script>
<style scoped>
p {
    color: var(--el-text-color-secondary);
}
</style>
