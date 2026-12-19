<template>
    <div class="ont-set-label">
        <b>{{ input.name }}</b>
        <span>对象集合{{ type ? ' · ' + type.summary.name : '' }}</span>
    </div>
    <span
        v-if="input.description"
        class="ont-help">
        {{ input.description }}
    </span>
    <el-select
        :aria-label="input.name + ' 绑定对象集合'"
        :model-value="current?.id"
        :loading="loading"
        filterable
        placeholder="选择对象集合变量"
        no-data-text="没有类型匹配的对象集合"
        @change="bind">
        <el-option
            v-for="item in compatible"
            :key="item.id"
            :value="item.id"
            :label="item.name" />
    </el-select>
    <el-alert
        v-if="error"
        type="error"
        :closable="false"
        :title="error">
        <el-button
            link
            @click="refresh">
            重新加载类型
        </el-button>
    </el-alert>
    <span
        v-else-if="value && !current"
        class="ont-invalid">
        原集合不可用，请重新选择。
    </span>
    <el-button
        v-if="type && variables.length < 50"
        link
        type="primary"
        class="ont-add-set"
        @click="create">
        <template #icon><ont-icon name="lucide:plus" /></template>
        新建对象集合
    </el-button>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { ElSelect, ElOption, ElButton, ElAlert } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { components } from '@ontoaxis/contract/management'
import type { Variable } from './api'
import { newObjectSet } from './layout'
import { useLoad } from './use-load'
import { useWidgetContext } from '../runtime/use-workshop-state'

const { input, variables, value } = defineProps<{
    input: components['schemas']['LogicInputVO']
    variables: Variable[]
    value?: string
}>()
const emit = defineEmits<{
    change: [value: string]
    addSet: [variable: Variable]
}>()
const { api } = useWidgetContext()
const {
    data: type,
    loading,
    error,
    refresh,
} = useLoad((signal) =>
    input.typeId ? api.fetchDetail(input.typeId, 0, signal) : undefined
)
const compatible = computed(() =>
    variables.filter(
        (v) => v.kind === 'OBJECT_SET' && v.typeId && v.typeId === input.typeId
    )
)
const current = computed(() =>
    compatible.value.find((v) => value === '$set.' + v.id)
)
function bind(id: string) {
    emit('change', '$set.' + id)
}
function create() {
    if (!type.value || !input.typeId || variables.length >= 50) return
    const variable = newObjectSet(
        variables,
        input.typeId,
        type.value.summary.name
    )
    emit('addSet', variable)
    bind(variable.id)
}
</script>
<style scoped>
.ont-set-label {
    display: flex;
    align-items: baseline;
    flex-wrap: wrap;
    gap: 4px 8px;
    overflow-wrap: anywhere;
}
.ont-set-label span,
.ont-help {
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
.ont-invalid {
    color: var(--el-color-danger);
}
.ont-add-set {
    justify-self: start;
}
</style>
