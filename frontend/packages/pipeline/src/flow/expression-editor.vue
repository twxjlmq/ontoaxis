<template>
    <div class="ont-expression">
        <label>{{ label }}</label>
        <div class="ont-expression-row">
            <el-select-v2
                :model-value="expression.op"
                :aria-label="label + '运算'"
                filterable
                :options="options"
                @change="replaceOperation" />
            <el-checkbox
                v-if="canNest"
                v-model="reuse">
                沿用参数
            </el-checkbox>
        </div>
        <field-select
            v-if="values"
            :options="values"
            :model-value="expression.value"
            :aria-label="label + '取值'"
            filterable
            placeholder="请选择"
            @change="replaceValue" />
        <el-input
            v-else-if="['STRING', 'NUMBER'].includes(expression.op)"
            :model-value="expression.value"
            maxlength="256"
            :aria-label="label + '常量'"
            :placeholder="expression.op === 'NUMBER' ? '输入数字' : '输入文本'"
            @update:model-value="replaceValue" />
        <template v-else-if="signature(expression.op) && canNest">
            <expression-editor
                v-for="(arg, i) in expression.args"
                :key="expression.op + i"
                :label="argumentLabel(i)"
                :depth="depth + 1"
                :columns
                :parameters
                :references
                :model-value="arg"
                @update:model-value="replaceArgument(i, $event)" />
            <div v-if="expression.op === 'CASE'">
                <el-button
                    v-if="(expression.args?.length ?? 0) < 7"
                    link
                    type="primary"
                    @click="editCase(true)">
                    <template #icon><ont-icon name="lucide:plus" /></template>
                    添加条件分支
                </el-button>
                <el-button
                    v-if="(expression.args?.length ?? 0) > 3"
                    link
                    @click="editCase(false)">
                    <template #icon><ont-icon name="lucide:minus" /></template>
                    移除最后一个分支
                </el-button>
            </div>
        </template>
        <el-text
            v-else
            type="danger">
            不支持的表达式或已超出嵌套层数。
        </el-text>
    </div>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import { OntIcon } from '@ontoaxis/ui'
import { ElButton, ElSelectV2, ElCheckbox, ElInput, ElText } from 'element-plus'
import FieldSelect from './field-select.vue'
import {
    functions,
    makeExpression,
    signature,
    type Expression,
    type Option,
} from './transform-functions'

const {
    columns,
    parameters,
    references,
    label,
    depth = 1,
} = defineProps<{
    columns: Option[]
    parameters: Option[]
    references: Option[]
    label: string
    depth?: number
}>()
const expression = defineModel<Expression>({ required: true })
const reuse = ref(false)
const canNest = computed(() => depth < 10)
const options = computed(() =>
    (canNest.value ? functions : functions.slice(0, 1)).map((group) => ({
        label: group.title,
        value: group.title,
        options: group.items.map((f) => ({
            label: f.name + ' · ' + f.op,
            value: f.op,
        })),
    }))
)
const values = computed(() => {
    switch (expression.value.op) {
        case 'COLUMN':
            return columns
        case 'BOOLEAN':
            return [
                { label: '真', value: 'true' },
                { label: '假', value: 'false' },
            ]
        case 'PARAMETER':
            return parameters
        case 'REUSE':
            return references
    }
})
function argumentLabel(index: number) {
    const { op, args } = expression.value
    if (op !== 'CASE') return signature(op)?.args[index] ?? '参数'
    if (args && index === args.length - 1) return '其他情况'
    return (index % 2 ? '结果 ' : '条件 ') + (Math.floor(index / 2) + 1)
}
function editCase(add: boolean) {
    const args = [...(expression.value.args ?? [])]
    // 末项始终是未命中任何分支时的返回值。
    if (add) args.splice(-1, 0, makeExpression('EQ'), makeExpression('COLUMN'))
    else args.splice(-3, 2)
    expression.value = { op: 'CASE', args }
}
function replaceOperation(op: string) {
    if (op !== expression.value.op)
        expression.value = makeExpression(
            op,
            reuse.value ? expression.value : undefined
        )
}
function replaceValue(value: string) {
    expression.value = { op: expression.value.op, value }
}
function replaceArgument(index: number, value: Expression) {
    const args = [...(expression.value.args ?? [])]
    args[index] = value
    expression.value = { op: expression.value.op, args }
}
</script>
<style scoped>
.ont-expression {
    display: grid;
    gap: 4px;
    grid-template-columns: minmax(0, 1fr);
    min-width: 0;
}
.ont-expression .ont-expression {
    padding-left: clamp(5px, 1.2vw, 12px);
    border-left: 2px solid var(--el-color-primary-light-7);
    margin-block: 2px;
}
.ont-expression-row {
    display: flex;
    gap: 6px;
    align-items: center;
    flex-wrap: wrap;
}
.ont-expression-row > :first-child {
    flex: 1 1 150px;
    min-width: 0;
}
label {
    font-size: 12px;
    font-weight: 500;
    color: var(--el-text-color-regular);
}
</style>
