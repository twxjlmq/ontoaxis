<template>
    <el-form-item
        required
        label="输出变量">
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
                :value="v.id" />
        </el-select>
        <el-button
            v-if="definition.variables.length < 50"
            type="primary"
            link
            @click="emit('create')">
            <template #icon><ont-icon name="lucide:plus" /></template>
            新建{{ label }}变量
        </el-button>
    </el-form-item>
    <el-form-item
        v-if="widget.kind === 'DROPDOWN'"
        label="下拉选项"
        required>
        <el-input
            :model-value="options"
            type="textarea"
            :rows="5"
            placeholder="每行一个选项"
            @input="editOptions"
            @blur="tidyOptions" />
        <small>每行一个选项，最多 100 项。</small>
    </el-form-item>
    <el-form-item
        v-if="widget.kind !== 'CHECKBOX'"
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
    <p v-if="widget.kind === 'DATE_PICKER'">
        日期写入字符串变量，格式为 YYYY-MM-DD。
    </p>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import {
    ElButton,
    ElFormItem,
    ElSelect,
    ElOption,
    ElInput,
    ElCheckbox,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { variables, type Widget, type Definition, type Control } from './api'
import { controlType, variableOptions } from './widget-library'
const widget = defineModel<Widget>({ required: true })
const { definition } = defineProps<{ definition: Definition }>()
const emit = defineEmits<{ create: [] }>()
const choices = computed(() => variableOptions(definition, widget.value.kind))
const label = computed(
    () => variables[controlType(widget.value.kind) ?? 'STRING']
)
const control = computed<Control>(
    () =>
        widget.value.control ?? {
            variable: '',
            options: [],
            placeholder: '',
            multiline: false,
        }
)
function update(changes: Partial<Control>) {
    widget.value.control = { ...control.value, ...changes }
}
const options = ref(control.value.options.join('\n'))
function editOptions(value: string) {
    options.value = value
    widget.value.control = {
        ...control.value,
        options: value
            .split('\n')
            .map((item) => item.trim())
            .filter(Boolean),
    }
}
function tidyOptions() {
    options.value = control.value.options.join('\n')
}
</script>
<style scoped>
p,
small {
    color: var(--el-text-color-secondary);
}
</style>
