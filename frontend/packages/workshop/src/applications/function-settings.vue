<template>
    <el-form-item
        label="Logic 函数"
        required>
        <resource-select
            kind="FUNCTION"
            label="Logic 函数"
            :selected="binding.refId"
            :selected-version="binding.version"
            :current="
                resource
                    ? resource.name + ' · V' + binding.version
                    : error
                      ? '资源不可用'
                      : ''
            "
            @choose="choose" />
    </el-form-item>
    <el-alert
        v-if="error"
        type="error"
        :title="error"
        :closable="false">
        <el-button
            text
            @click="refresh">
            重试
        </el-button>
    </el-alert>
    <el-alert
        v-if="aggregation && resource && !dimensions"
        type="warning"
        title="请选择返回二维或三维聚合的已发布函数"
        :closable="false" />
    <p v-else-if="aggregation && dimensions">
        {{ dimensions }} ·
        {{ dimensions === '三维聚合' ? '横轴、分段和数值' : '横轴和数值' }}
    </p>
    <el-form-item
        v-if="
            source ||
            resource?.inputs.some((input) => input.type !== 'OBJECT_SET')
        "
        label="所选对象的属性来源（可选）">
        <source-picker
            :source="source"
            :sets="sets"
            clearable
            :allow-create="
                allowCreate !== false && definition.variables.length < 50
            "
            @change="emit('source', $event)"
            @create="emit('create')" />
    </el-form-item>
    <template v-if="resource">
        <el-form-item
            v-if="
                !aggregation &&
                ['STRING', 'NUMBER', 'BOOLEAN'].includes(resource.outputType)
            "
            label="结果写入变量">
            <el-select
                v-model="resultVariable"
                clearable
                filterable
                aria-label="结果写入变量"
                placeholder="选择同类型可写变量"
                no-data-text="暂无同类型可写变量">
                <el-option
                    v-for="v in outputs"
                    :key="v.id"
                    :value="v.id"
                    :label="v.name" />
            </el-select>
            <small>函数成功后先写入变量，再依次执行事件。</small>
        </el-form-item>
        <div
            v-for="input in resource.inputs"
            :key="input.name"
            class="ont-binding">
            <function-set-input
                v-if="input.type === 'OBJECT_SET'"
                :input="input"
                :variables="definition.variables"
                :value="binding.bindings[input.name]"
                @add-set="emit('addSet', $event)"
                @change="updateBinding(input.name, $event)" />
            <template v-else>
                <b>{{ input.name }} · {{ input.type }}</b>
                <el-select
                    :aria-label="input.name + ' 参数来源'"
                    :model-value="mode(input.name)"
                    @change="changeMode(input.name, $event)">
                    <el-option
                        label="固定值"
                        value="fixed" />
                    <el-option
                        label="变量"
                        value="variable"
                        :disabled="!scalars.length" />
                    <el-option
                        label="对象属性"
                        value="field"
                        :disabled="!fields.length" />
                </el-select>
                <el-select
                    v-if="mode(input.name) === 'field'"
                    :model-value="binding.bindings[input.name]"
                    @update:model-value="updateBinding(input.name, $event)"
                    :aria-label="input.name + ' 绑定属性'"
                    filterable>
                    <el-option
                        v-for="f in fields"
                        :key="f.code"
                        :label="f.name"
                        :value="'$field.' + f.code" />
                </el-select>
                <el-select
                    v-else-if="mode(input.name) === 'variable'"
                    :model-value="binding.bindings[input.name]"
                    @update:model-value="updateBinding(input.name, $event)"
                    :aria-label="input.name + ' 绑定变量'"
                    filterable>
                    <el-option
                        v-for="v in scalars"
                        :key="v.id"
                        :label="v.name"
                        :value="'$var.' + v.id" />
                </el-select>
                <el-input
                    v-else
                    :aria-label="input.name + ' 固定值'"
                    placeholder="输入固定值"
                    maxlength="8191"
                    :model-value="literal(input.name)"
                    @update:model-value="
                        updateLiteralBinding(input.name, $event)
                    " />
            </template>
        </div>
    </template>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import {
    ElAlert,
    ElButton,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
} from 'element-plus'
import { useWidgetContext } from '../runtime/use-workshop-state'
import type { Property } from '../runtime'
import FunctionSetInput from './function-set-input.vue'
import SourcePicker from './source-picker.vue'
import type { Definition, LayerFunction, Variable } from './api'
import ResourceSelect from './resource-select.vue'
import { useLoad } from './use-load'
import { isStatic, isWritable } from './transforms'
const resultVariable = defineModel<string>('resultVariable')

const { binding, definition, fields } = defineProps<{
    binding: LayerFunction
    definition: Definition
    fields: Property[]
    aggregation?: boolean
    source: string
    allowCreate?: boolean
}>()
const emit = defineEmits<{
    name: [name: string]
    addSet: [variable: Variable]
    create: []
    source: [id: string]
    'update:binding': [binding: LayerFunction]
}>()
const { api } = useWidgetContext()
const sets = computed(() =>
    definition.variables.filter((v) => v.kind === 'OBJECT_SET')
)
const scalars = computed(() =>
    definition.variables.filter(
        (v) =>
            v.kind !== 'OBJECT_SET' &&
            v.kind !== 'STRING_ARRAY' &&
            isStatic(definition, v)
    )
)
const {
    data: resource,
    error,
    refresh,
} = useLoad((signal) =>
    binding.refId
        ? api
              .fetchFunction(binding.refId, binding.version, signal)
              .then((r) => r.definition)
        : undefined
)
const dimensions = computed(() => {
    switch (resource.value?.outputType) {
        case 'AGGREGATION_2D':
            return '二维聚合'
        case 'AGGREGATION_3D':
            return '三维聚合'
        default:
            return ''
    }
})
const outputs = computed(() =>
    definition.variables.filter(
        (v) =>
            v.kind === resource.value?.outputType && isWritable(definition, v)
    )
)
function choose(id: string, version: number, name: string) {
    if (binding.refId === id && binding.version === version) return
    if (!binding.refId) emit('name', name)
    resultVariable.value = undefined
    emit('update:binding', { refId: id, version, bindings: {} })
}
function updateBinding(key: string, value: string) {
    emit('update:binding', {
        refId: binding.refId,
        version: binding.version,
        bindings: { ...binding.bindings, [key]: value },
    })
}
function mode(key: string) {
    const v = Object.hasOwn(binding.bindings, key) ? binding.bindings[key] : ''
    return v.startsWith('$field.')
        ? 'field'
        : v.startsWith('$var.')
          ? 'variable'
          : 'fixed'
}
function changeMode(key: string, value: string) {
    const first = fields[0],
        variable = scalars.value[0]
    updateBinding(
        key,
        value === 'field' && first
            ? '$field.' + first.code
            : value === 'variable' && variable
              ? '$var.' + variable.id
              : ''
    )
}
function literal(key: string) {
    const v = Object.hasOwn(binding.bindings, key) ? binding.bindings[key] : ''
    return v.startsWith('$$') ? v.slice(1) : v
}
function updateLiteralBinding(key: string, value: string) {
    const escaped = value.startsWith('$') ? '$' + value : value
    updateBinding(key, escaped)
}
</script>
<style scoped>
.ont-binding {
    display: grid;
    gap: 8px;
    margin-bottom: 16px;
}
p {
    color: var(--el-text-color-secondary);
    margin-bottom: 12px;
}
</style>
