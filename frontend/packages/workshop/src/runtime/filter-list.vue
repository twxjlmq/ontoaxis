<template>
    <el-form
        class="ont-filter-list"
        label-position="top"
        :disabled="source.loading"
        @submit.prevent="apply">
        <el-input
            v-model="search"
            placeholder="搜索对象"
            aria-label="搜索对象"
            maxlength="128"
            clearable>
            <template #prefix><ont-icon name="lucide:search" /></template>
        </el-input>
        <el-form-item
            v-for="item in inputs"
            :key="item.field.code"
            :label="item.field.name">
            <div class="ont-field">
                <el-select
                    v-model="item.operator"
                    :aria-label="item.field.name + '比较方式'">
                    <el-option
                        v-for="op in operators(item.field)"
                        :key="op"
                        :value="op"
                        :label="labels[op]" />
                </el-select>
                <component
                    v-if="item.operator !== 'EMPTY'"
                    :is="ParameterInput"
                    :property="item.field"
                    v-model="item.value" />
            </div>
        </el-form-item>
        <el-alert
            v-if="tooMany"
            type="warning"
            title="最多同时使用 10 项属性筛选"
            :closable="false" />
        <div>
            <el-button
                type="primary"
                native-type="submit"
                :disabled="tooMany">
                应用筛选
            </el-button>
            <el-button @click="source.clear()">清除</el-button>
        </div>
    </el-form>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import {
    ElInput,
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElButton,
    ElAlert,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Property } from './index'
import { useWidgetContext, type ObjectSet } from './use-workshop-state'
const { source, fields } = defineProps<{
    source: ObjectSet
    fields: Property[]
}>()
const {
    api: { ParameterInput },
} = useWidgetContext()
const labels: Record<string, string> = {
    EQ: '等于',
    CONTAINS: '包含',
    GT: '大于',
    LT: '小于',
    EMPTY: '为空',
}
function operators(field: Property) {
    switch (field.type) {
        case 'ENUM':
        case 'BOOLEAN':
        case 'REFERENCE':
            return ['EQ', 'EMPTY']
        case 'STRING':
            return ['EQ', 'CONTAINS', 'EMPTY']
        default:
            return ['EQ', 'GT', 'LT', 'EMPTY']
    }
}
const search = ref('')
const inputs = ref<{ field: Property; operator: string; value: string }[]>([])
watch(
    [() => source.query.filters, () => fields],
    () => {
        search.value = source.query.search
        inputs.value = fields.map((field) => {
            const current = source.query.filters.find(
                (f) => f.property === field.code
            )
            return {
                field,
                operator: current?.operator ?? 'EQ',
                value: current?.value ?? '',
            }
        })
    },
    { immediate: true }
)
const filters = computed(() => [
    ...source.query.filters.filter(
        (filter) => !fields.some((f) => f.code === filter.property)
    ),
    ...inputs.value
        .filter((i) => i.operator === 'EMPTY' || i.value?.trim())
        .map((i) => ({
            property: i.field.code,
            operator: i.operator,
            value: i.operator === 'EMPTY' ? '' : i.value.trim(),
        })),
])
const tooMany = computed(() => filters.value.length > 10)
function apply() {
    if (!source.loading && !tooMany.value)
        void source.load({
            page: 1,
            search: search.value.trim(),
            filters: filters.value,
        })
}
</script>
<style scoped>
.ont-filter-list {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 14px;
}
.el-form-item {
    margin-bottom: 0;
}
.ont-field {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    align-items: center;
    width: 100%;
}
.ont-field > :first-child {
    flex: 0 1 92px;
}
.ont-field > :nth-child(2) {
    flex: 1 1 148px;
    min-width: 0;
    max-width: 100%;
}
</style>
