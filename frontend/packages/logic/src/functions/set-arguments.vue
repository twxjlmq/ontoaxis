<template>
    <div class="ont-set">
        <el-form-item
            class="ont-set-field"
            label="对象集合输入"
            required>
            <el-select
                :model-value="args[0]?.value"
                filterable
                placeholder="选择对象集合"
                no-data-text="请先添加对象集合输入"
                @change="changeInput">
                <el-option
                    v-for="input in inputs"
                    :key="input.name"
                    :label="input.name"
                    :value="input.name" />
            </el-select>
        </el-form-item>
        <p v-if="!inputs.length">在「输入」中添加对象集合并指定对象类型。</p>
        <template v-if="operator !== 'SET_COUNT'">
            <el-form-item
                class="ont-set-field"
                v-for="(label, i) in dimensions"
                :key="label"
                :label="label"
                required>
                <el-select
                    :model-value="args[i + 1]?.value"
                    :disabled="!fields.length"
                    filterable
                    placeholder="选择对象属性"
                    @change="change(i + 1, $event)">
                    <el-option
                        v-for="field in fields"
                        :key="field.code"
                        :label="field.name"
                        :value="field.code"
                        :disabled="
                            field.code === args[2 - i]?.value &&
                            dimensions.length === 2
                        " />
                </el-select>
            </el-form-item>
            <el-form-item
                class="ont-set-field"
                label="聚合方式"
                required>
                <el-select
                    :model-value="method"
                    @change="changeMethod">
                    <el-option
                        v-for="(label, op) in methods"
                        :key="op"
                        :label="label"
                        :value="op"
                        :disabled="op !== 'COUNT' && !measures.length" />
                </el-select>
            </el-form-item>
            <el-form-item
                class="ont-set-field"
                v-if="method !== 'COUNT'"
                label="数值属性"
                required>
                <el-select
                    :model-value="args.at(-1)?.value"
                    filterable
                    placeholder="选择数值属性"
                    :disabled="!measures.length"
                    @change="change(args.length - 1, $event)">
                    <el-option
                        v-for="field in measures"
                        :key="field.code"
                        :label="field.name"
                        :value="field.code" />
                </el-select>
            </el-form-item>
            <p v-if="invalid">所选属性不可用，请重新选择。</p>
        </template>
    </div>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElFormItem, ElSelect, ElOption } from 'element-plus'
import type { components } from '@ontoaxis/contract/management'
import type { Block, Definition } from './api'
import type { Field } from './use-object-types'
import { setArguments } from './operators'

const { inputs, operator, fields } = defineProps<{
    inputs: Definition['inputs']
    operator: Block['operator']
    fields: Field[]
}>()
const args = defineModel<Block['arguments']>({ required: true })
const dimensions = computed(() =>
    operator === 'SET_AGGREGATE_3D' ? ['分组属性', '分段属性'] : ['分组属性']
)
const methods = {
    COUNT: '对象数',
    SUM: '求和',
    AVG: '平均值',
    MAX: '最大值',
    MIN: '最小值',
} satisfies Record<
    components['schemas']['ObjectAggregateVO']['operator'],
    string
>
const method = computed(() => args.value.at(-2)?.value)
const measures = computed(() =>
    fields.filter((p) => p.type === 'INTEGER' || p.type === 'DECIMAL')
)
const invalid = computed(
    () =>
        fields.length &&
        args.value.some((arg, i) => {
            if (!i || i === args.value.length - 2 || !arg.value) return false
            const options =
                i === args.value.length - 1 ? measures.value : fields
            return !options.some((p) => p.code === arg.value)
        })
)

function changeInput(name: string) {
    args.value = setArguments(operator, name)
}
function change(index: number, value: string) {
    args.value[index].value = value
}
function changeMethod(op: string) {
    change(args.value.length - 2, op)
    if (op === 'COUNT') change(args.value.length - 1, '')
}
</script>
<style scoped>
.ont-set {
    display: grid;
    gap: 12px;
    margin-top: 12px;
}
.ont-set-field {
    margin-bottom: 0;
}
p {
    font-size: 13px;
    color: var(--el-text-color-secondary);
    margin: 0;
}
</style>
