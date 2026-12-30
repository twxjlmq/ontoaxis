<template>
    <section class="ont-parameters">
        <header>
            <strong>管道参数</strong>
            <el-button
                :disabled="parameters.length >= 16"
                @click="add">
                <template #icon><ont-icon name="lucide:plus" /></template>
                添加参数
            </el-button>
        </header>
        <p>在表达式中选择“参数”即可引用。参数随节点保存，其他转换也可使用。</p>
        <div
            v-for="item in parameters"
            :key="keyFor(item)"
            class="ont-parameter">
            <el-input
                :model-value="item.name"
                maxlength="64"
                placeholder="参数名称"
                aria-label="参数名称"
                @update:model-value="
                    (name: string) => change(item, { name })
                " />
            <el-select
                :model-value="item.type"
                aria-label="参数类型"
                @change="
                    (type: string) =>
                        change(item, {
                            type,
                            value: type === 'BOOLEAN' ? 'true' : '',
                        })
                ">
                <el-option
                    label="文本"
                    value="STRING" />
                <el-option
                    label="数字"
                    value="NUMBER" />
                <el-option
                    label="布尔"
                    value="BOOLEAN" />
            </el-select>
            <el-select
                v-if="item.type === 'BOOLEAN'"
                :model-value="item.value"
                aria-label="参数值"
                @change="(value: string) => change(item, { value })">
                <el-option
                    label="真"
                    value="true" />
                <el-option
                    label="假"
                    value="false" />
            </el-select>
            <el-input
                v-else
                :model-value="item.value"
                aria-label="参数值"
                placeholder="参数值"
                maxlength="256"
                @update:model-value="
                    (value: string) => change(item, { value })
                " />
            <el-button
                text
                type="danger"
                @click="parameters = parameters.filter((p) => p !== item)">
                <template #icon><ont-icon name="lucide:trash" /></template>
                移除
            </el-button>
        </div>
        <p v-if="others.length">其他节点定义的参数</p>
        <el-tag
            v-for="item in others"
            :key="item.name">
            {{ item.name }} · {{ item.type }}
        </el-tag>
    </section>
</template>
<script lang="ts" setup>
import { ElTag, ElInput, ElButton, ElSelect, ElOption } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Parameter } from './transform-functions'
import { toRaw } from 'vue'

const parameters = defineModel<Parameter[]>({ required: true })
const { others } = defineProps<{ others: Parameter[] }>()
const keys = new WeakMap<Parameter, number>()
let sequence = 0
function keyFor(item: Parameter) {
    const key = toRaw(item)
    if (!keys.has(key)) keys.set(key, ++sequence)
    return keys.get(key)
}
function change(item: Parameter, values: Partial<Parameter>) {
    const next = { ...item, ...values }
    keys.set(next, keyFor(item) ?? ++sequence)
    parameters.value = parameters.value.map((p) => (p === item ? next : p))
}
function add() {
    parameters.value = [
        ...parameters.value,
        { name: '', type: 'STRING', value: '' },
    ]
}
</script>
<style scoped>
header {
    display: flex;
    justify-content: space-between;
    align-items: center;
}
p {
    margin: 6px 0;
    color: var(--el-text-color-secondary);
    font-size: 12px;
    line-height: 1.5;
}
.ont-parameter {
    display: grid;
    grid-template-columns:
        minmax(90px, 1fr) minmax(80px, 105px) minmax(100px, 1fr)
        auto;
    gap: 8px;
    margin-top: 8px;
}
@media (max-width: 740px) {
    .ont-parameter {
        grid-template-columns: minmax(100px, 1fr) auto;
    }
}
</style>
