<template>
    <el-form-item
        v-if="date"
        label="输入内容">
        <el-radio-group
            :model-value="!!control.dateTime"
            @change="timeMode($event === true)">
            <el-radio-button :value="false">日期</el-radio-button>
            <el-radio-button :value="true">日期和时间</el-radio-button>
        </el-radio-group>
    </el-form-item>
    <el-form-item
        v-if="date"
        label="选择类型">
        <el-radio-group
            :model-value="!!control.range"
            @change="
                update({ range: $event === true, endVariable: undefined })
            ">
            <el-radio-button :value="false">单个日期</el-radio-button>
            <el-radio-button :value="true">日期范围</el-radio-button>
        </el-radio-group>
    </el-form-item>
    <template v-if="date && control.dateTime">
        <el-form-item label="时间精度">
            <el-radio-group
                :model-value="control.dateTime.precision"
                @change="setPrecision">
                <el-radio-button value="MINUTE">分钟</el-radio-button>
                <el-radio-button value="SECOND">秒</el-radio-button>
                <el-radio-button value="MILLISECOND">毫秒</el-radio-button>
            </el-radio-group>
        </el-form-item>
        <el-form-item label="时间格式">
            <el-radio-group
                :model-value="control.dateTime.hour12"
                @change="updateTime({ hour12: $event === true })">
                <el-radio-button :value="false">24 小时</el-radio-button>
                <el-radio-button :value="true">12 小时</el-radio-button>
            </el-radio-group>
        </el-form-item>
        <el-form-item label="默认时区">
            <el-select-v2
                filterable
                aria-label="默认时区"
                :options="zoneOptions"
                :model-value="control.dateTime.zone || 'local'"
                @change="
                    updateTime({ zone: $event === 'local' ? '' : $event })
                " />
            <el-checkbox
                :model-value="control.dateTime.editable"
                @change="updateTime({ editable: $event === true })">
                允许运行时切换时区
            </el-checkbox>
        </el-form-item>
    </template>
    <template v-if="dropdown">
        <el-form-item label="选项来源">
            <el-radio-group
                :model-value="generation"
                @change="changeGeneration">
                <el-radio-button value="static">固定</el-radio-button>
                <el-radio-button value="variable">变量</el-radio-button>
                <el-radio-button value="objects">对象属性</el-radio-button>
            </el-radio-group>
        </el-form-item>
        <el-form-item
            v-if="generation === 'static'"
            label="下拉选项"
            required>
            <el-input
                :model-value="options"
                type="textarea"
                :rows="4"
                placeholder="每行一个选项"
                @input="editOptions"
                @blur="tidyOptions" />
            <small>每行一个选项，最多 100 项。</small>
        </el-form-item>
        <el-form-item
            v-else-if="generation === 'variable'"
            label="选项变量"
            required>
            <el-select
                :model-value="control.optionsVariable || undefined"
                filterable
                placeholder="选择字符串数组"
                no-data-text="请先添加字符串数组变量"
                @change="update({ optionsVariable: $event })">
                <el-option
                    v-for="v in arrays"
                    :key="v.id"
                    :label="v.name"
                    :value="v.id" />
            </el-select>
        </el-form-item>
        <control-field
            v-else
            required
            :sets="availableSources"
            :source="control.optionsSource"
            :property="control.optionsProperty"
            @update="setSource" />
        <el-form-item label="选择方式">
            <el-radio-group
                :model-value="!!control.multiple"
                @change="update({ multiple: $event === true, variable: '' })">
                <el-radio-button :value="false">单选</el-radio-button>
                <el-radio-button :value="true">多选</el-radio-button>
            </el-radio-group>
        </el-form-item>
        <el-form-item label="显示方式">
            <el-radio-group
                :model-value="control.presentation || 'DROPDOWN'"
                @change="
                    update({
                        presentation:
                            $event === 'INLINE' ? 'INLINE' : 'DROPDOWN',
                    })
                ">
                <el-radio-button value="DROPDOWN">下拉框</el-radio-button>
                <el-radio-button value="INLINE">
                    {{ control.multiple ? '复选框' : '单选按钮' }}
                </el-radio-button>
            </el-radio-group>
        </el-form-item>
    </template>
    <el-form-item
        required
        :label="control.range ? '开始日期变量' : '输出变量'">
        <el-select
            :model-value="
                choices.some((v) => v.id === control.variable)
                    ? control.variable
                    : undefined
            "
            filterable
            :placeholder="'选择' + label + '变量'"
            :no-data-text="'没有可写的' + label + '变量'"
            @update:model-value="update({ variable: $event })">
            <el-option
                v-for="v in choices"
                :key="v.id"
                :label="v.name"
                :value="v.id"
                :disabled="v.id === control.endVariable" />
        </el-select>
    </el-form-item>
    <el-form-item
        v-if="control.range"
        required
        label="结束日期变量">
        <el-select
            :model-value="control.endVariable || undefined"
            filterable
            placeholder="选择字符串变量"
            no-data-text="没有可写的字符串变量"
            @change="update({ endVariable: $event })">
            <el-option
                v-for="v in choices"
                :key="v.id"
                :label="v.name"
                :value="v.id"
                :disabled="v.id === control.variable" />
        </el-select>
    </el-form-item>
    <el-button
        v-if="
            definition.variables.length < 50 &&
            (!control.range || !control.variable || !control.endVariable)
        "
        class="ont-new-variable"
        type="primary"
        link
        @click="emit('create')">
        <template #icon><ont-icon name="lucide:plus" /></template>
        新建{{ label }}变量
    </el-button>
    <el-form-item
        v-if="widget.kind !== 'CHECKBOX' && control.presentation !== 'INLINE'"
        label="占位提示">
        <el-input
            :model-value="control.placeholder"
            @update:model-value="update({ placeholder: $event })"
            maxlength="128"
            placeholder="未输入时显示" />
    </el-form-item>
    <el-form-item v-if="widget.kind === 'TEXT_INPUT'">
        <el-checkbox
            :model-value="control.multiline"
            @update:model-value="update({ multiline: $event === true })">
            多行输入
        </el-checkbox>
    </el-form-item>
    <control-field
        v-if="date || dropdown"
        :sets="availableTargets"
        :source="control.filterSource"
        :property="control.filterProperty"
        :date="date"
        :date-time="!!control.dateTime"
        @update="setFilter" />
    <p v-if="control.dateTime">
        初始值应带时区，如 2026-12-18T09:00:00+08:00。选中后以 UTC 时间写入。
    </p>
    <p v-else-if="date">日期写入字符串变量，格式为 YYYY-MM-DD。</p>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import {
    ElButton,
    ElFormItem,
    ElSelect,
    ElSelectV2,
    ElOption,
    ElInput,
    ElCheckbox,
    ElRadioGroup,
    ElRadioButton,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { variables, type Widget, type Definition, type Control } from './api'
import { controlType, variableOptions, dependsOn } from './widget-library'
import ControlField from './control-field.vue'
import { zoneOptions } from './date-value'
const widget = defineModel<Widget>({ required: true })
const { definition } = defineProps<{ definition: Definition }>()
const emit = defineEmits<{ create: [] }>()
const dropdown = computed(() => widget.value.kind === 'DROPDOWN')
const date = computed(() => widget.value.kind === 'DATE_PICKER')
const control = computed<Control>(
    () =>
        widget.value.control ?? {
            variable: '',
            options: [],
            placeholder: '',
            multiline: false,
        }
)
const choices = computed(() =>
    variableOptions(
        definition,
        widget.value.kind,
        control.value.multiple
    ).filter((v) => {
        const input =
            control.value.optionsVariable || control.value.optionsSource
        return !input || !dependsOn(definition, input, v.id)
    })
)
const label = computed(
    () =>
        variables[
            controlType(widget.value.kind, control.value.multiple) ?? 'STRING'
        ]
)
const arrays = computed(() =>
    definition.variables.filter(
        (v) => v.kind === 'STRING_ARRAY' && availableInput(v.id)
    )
)
const sets = computed(() =>
    definition.variables.filter((v) => v.kind === 'OBJECT_SET' && v.typeId)
)
function availableInput(id: string) {
    const { variable, filterSource } = control.value
    return (
        (!variable || !dependsOn(definition, id, variable)) &&
        (!filterSource || !dependsOn(definition, id, filterSource))
    )
}
const availableSources = computed(() =>
    sets.value.filter((v) => availableInput(v.id))
)
const availableTargets = computed(() =>
    sets.value.filter(
        (v) =>
            ![
                control.value.variable,
                control.value.optionsVariable,
                control.value.optionsSource,
            ].some((source) => source && dependsOn(definition, source, v.id))
    )
)
function update(changes: Partial<Control>) {
    widget.value.control = { ...control.value, ...changes }
}
function timeMode(enabled: boolean) {
    update({
        dateTime: enabled
            ? { zone: '', editable: false, precision: 'SECOND', hour12: false }
            : undefined,
        filterProperty: undefined,
    })
}
function updateTime(changes: Partial<NonNullable<Control['dateTime']>>) {
    const current = control.value.dateTime
    if (current) update({ dateTime: { ...current, ...changes } })
}
function setPrecision(precision: unknown) {
    if (
        precision === 'MINUTE' ||
        precision === 'SECOND' ||
        precision === 'MILLISECOND'
    )
        updateTime({ precision })
}
const generation = ref(
    control.value.optionsSource
        ? 'objects'
        : control.value.optionsVariable
          ? 'variable'
          : 'static'
)
function changeGeneration(mode: string | boolean | number | undefined) {
    if (typeof mode !== 'string') return
    generation.value = mode
    update({
        optionsVariable: undefined,
        optionsSource: undefined,
        optionsProperty: undefined,
        options: [],
    })
    if (mode === 'static') editOptions(options.value)
}
function setSource(optionsSource?: string, optionsProperty?: string) {
    update({ optionsSource, optionsProperty })
}
function setFilter(filterSource?: string, filterProperty?: string) {
    update({ filterSource, filterProperty })
}
const options = ref(control.value.options.join('\n'))
function editOptions(value: string) {
    options.value = value
    update({
        options: value
            .split('\n')
            .map((item) => item.trim())
            .filter(Boolean),
    })
}
function tidyOptions() {
    options.value = control.value.options.join('\n')
}
</script>
<style scoped>
.ont-new-variable {
    margin-bottom: 12px;
}
p,
small {
    color: var(--el-text-color-secondary);
}
</style>
