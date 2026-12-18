<template>
    <el-popover
        v-model:visible="show"
        trigger="click"
        width="min(330px, 90vw)"
        @before-enter="reset">
        <template #reference>
            <el-button :disabled="filters.length >= 10">
                <template #icon>
                    <ont-icon name="lucide:list-filter" />
                </template>
                添加筛选
            </el-button>
        </template>
        <el-form
            label-position="top"
            @submit.prevent="add">
            <el-form-item label="属性">
                <el-select
                    v-model="property"
                    placeholder="搜索属性"
                    filterable
                    @change="reset">
                    <el-option
                        v-for="p in properties"
                        :key="p.code"
                        :value="p.code"
                        :label="p.name" />
                </el-select>
            </el-form-item>
            <el-form-item label="条件">
                <el-select
                    v-model="operator"
                    placeholder="选择条件">
                    <el-option
                        v-for="key in operators"
                        :key="key"
                        :label="labels[key]"
                        :value="key" />
                </el-select>
            </el-form-item>
            <el-form-item
                v-if="operator !== 'EMPTY'"
                label="属性值">
                <el-select
                    v-if="choices"
                    v-model="value"
                    placeholder="选择属性值"
                    filterable>
                    <el-option
                        v-for="item in choices"
                        :key="item"
                        :value="item"
                        :label="
                            current?.type === 'BOOLEAN'
                                ? item === 'true'
                                    ? '是'
                                    : '否'
                                : item
                        " />
                </el-select>
                <el-input
                    v-else
                    v-model="value"
                    :type="current?.type === 'DATE' ? 'date' : 'text'"
                    :placeholder="
                        current?.type === 'DATETIME'
                            ? '如 2026-01-01T12:00:00Z'
                            : '输入属性值'
                    "
                    maxlength="256" />
            </el-form-item>
            <el-button
                native-type="submit"
                type="primary"
                :disabled="!valid">
                应用筛选
            </el-button>
        </el-form>
    </el-popover>
    <div
        v-if="filters.length"
        class="ont-filter-list">
        <el-tag
            v-for="f in filters"
            :key="JSON.stringify(f)"
            closable
            @close="
                emit(
                    'change',
                    filters.filter((item) => item !== f)
                )
            ">
            {{ properties.find((p) => p.code === f.property)?.name }}
            {{ labels[f.operator] }} {{ f.value }}
        </el-tag>
        <el-button
            link
            type="primary"
            @click="emit('change', [])">
            清除筛选
        </el-button>
    </div>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import {
    ElButton,
    ElOption,
    ElSelect,
    ElInput,
    ElForm,
    ElFormItem,
    ElPopover,
    ElTag,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Property } from '../types/api'
import type { Filter } from './api'
const { properties, filters } = defineProps<{
    properties: Property[]
    filters: Filter[]
}>()
const emit = defineEmits<{ change: [filters: Filter[]] }>()
const labels: Record<string, string> = {
    EQ: '等于',
    CONTAINS: '包含',
    GT: '大于',
    LT: '小于',
    EMPTY: '为空',
}
const show = ref(false),
    property = ref(properties[0]?.code ?? ''),
    operator = ref('EQ'),
    value = ref('')
const current = computed(() =>
    properties.find((p) => p.code === property.value)
)
const choices = computed(() =>
    current.value?.type === 'BOOLEAN'
        ? ['true', 'false']
        : current.value?.type === 'ENUM'
          ? current.value.options
          : undefined
)
const operators = computed(() =>
    choices.value
        ? ['EQ', 'EMPTY']
        : ['STRING', 'REFERENCE'].includes(current.value?.type ?? '')
          ? ['EQ', 'CONTAINS', 'EMPTY']
          : ['EQ', 'GT', 'LT', 'EMPTY']
)
const filter = computed<Filter>(() => ({
    property: property.value,
    operator: operator.value,
    value: operator.value === 'EMPTY' ? '' : value.value.trim(),
}))
const valid = computed(
    () =>
        current.value &&
        filters.length < 10 &&
        (operator.value === 'EMPTY' || filter.value.value) &&
        !filters.some(
            (f) =>
                f.property === property.value &&
                f.operator === operator.value &&
                f.value === filter.value.value
        )
)
function reset() {
    operator.value = 'EQ'
    value.value = ''
}
function add() {
    if (!valid.value) return
    emit('change', [...filters, filter.value])
    show.value = false
}
</script>
<style scoped>
.ont-filter-list {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    order: 10;
    width: 100%;
    overflow: auto;
}
</style>
