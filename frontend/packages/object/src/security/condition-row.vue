<template>
    <div class="ont-condition">
        <el-select
            filterable
            :model-value="model.property"
            aria-label="条件属性"
            placeholder="选择属性"
            @change="select">
            <el-option
                v-for="p in properties"
                :key="p.code"
                :value="p.code"
                :label="p.name + ' · ' + p.code" />
        </el-select>
        <el-select
            :model-value="model.source"
            aria-label="比较来源"
            placeholder="选择来源"
            @change="switchSource">
            <el-option
                v-for="(name, key) in sources"
                :key="key"
                :value="key"
                :label="name"
                :disabled="key !== 'CONSTANT' && property?.type !== 'STRING'" />
        </el-select>
        <el-select
            :model-value="model.operator"
            :disabled="model.source !== 'CONSTANT'"
            aria-label="比较方式"
            @change="changeOperator">
            <el-option
                v-for="op in options"
                :key="op"
                :label="operations[op]"
                :value="op" />
        </el-select>
        <span v-if="model.source !== 'CONSTANT'">按访问身份动态匹配</span>
        <el-select
            v-else-if="model.operator === 'IN'"
            multiple
            :model-value="model.values"
            :multiple-limit="32"
            collapse-tags
            collapse-tags-tooltip
            :allow-create="!choices.length"
            filterable
            default-first-option
            :reserve-keyword="false"
            aria-label="候选值"
            :placeholder="choices.length ? '选择值' : '输入后按回车'"
            @change="setValues">
            <el-option
                v-for="item in choices"
                :key="item.value"
                :label="item.name"
                :value="item.value" />
        </el-select>
        <parameter-input
            v-else-if="property"
            :key="model.property"
            :property="property"
            :model-value="model.values[0] ?? ''"
            @update:model-value="setValues($event ? [$event] : [])" />
        <span v-else>请先选择属性</span>
        <el-button
            text
            :disabled="!removable"
            aria-label="删除条件"
            @click="emit('remove')">
            <ont-icon name="lucide:trash-2" />
        </el-button>
    </div>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElSelect, ElOption, ElButton } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import ParameterInput from '../actions/parameter-input.vue'
import type { Property } from '../types/api'
import { condition, operations, sources } from './rules'
import type { Condition } from './api'
const model = defineModel<Condition>({ required: true })
const { properties } = defineProps<{
    properties: Property[]
    removable: boolean
}>()
const emit = defineEmits<{ remove: [] }>()
const property = computed(() =>
    properties.find((p) => p.code === model.value.property)
)
const options = computed(() =>
    ['INTEGER', 'DECIMAL', 'DATE', 'DATETIME'].includes(
        property.value?.type ?? ''
    )
        ? Object.keys(operations)
        : ['EQ', 'NE', 'IN']
)
const choices = computed(() =>
    property.value?.type === 'BOOLEAN'
        ? [
              { name: '是', value: 'true' },
              { name: '否', value: 'false' },
          ]
        : (property.value?.options.map((value) => ({ name: value, value })) ??
          [])
)
function select(code: string) {
    model.value = { ...condition(), property: code }
}
function switchSource(source: string) {
    model.value = {
        ...model.value,
        source,
        operator:
            source === 'DEPARTMENTS' || source === 'DESCENDANTS' ? 'IN' : 'EQ',
        values: [],
    }
}
function changeOperator(operator: string) {
    model.value = { ...model.value, operator, values: [] }
}
function setValues(values: string[]) {
    model.value = { ...model.value, values }
}
</script>
<style scoped>
.ont-condition {
    display: grid;
    grid-template-columns:
        minmax(0, 1.2fr) minmax(0, 1.2fr) minmax(112px, 0.7fr)
        minmax(0, 1.25fr) 42px;
    gap: 10px;
    align-items: center;
}
span {
    font-size: 12px;
    color: var(--el-text-color-secondary);
}
@media (max-width: 760px) {
    .ont-condition {
        grid-template-columns: repeat(2, minmax(0, 1fr));
        padding-block: 10px;
        border-top: 1px solid var(--el-border-color-light);
    }
}
</style>
