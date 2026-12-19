<template>
    <el-select
        :model-value="source || undefined"
        filterable
        :clearable="clearable"
        placeholder="选择对象集合变量"
        @change="emit('change', $event)">
        <el-option
            v-for="item in sets"
            :key="item.id"
            :value="item.id"
            :label="item.name" />
    </el-select>
    <el-button
        v-if="allowCreate"
        link
        type="primary"
        @click="emit('create')">
        <template #icon><ont-icon name="lucide:plus" /></template>
        新建对象集合
    </el-button>
</template>
<script lang="ts" setup>
import { ElSelect, ElOption, ElButton } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Variable } from './api'
defineProps<{
    source: string
    sets: Variable[]
    allowCreate: boolean
    clearable?: boolean
}>()
const emit = defineEmits<{ change: [id: string]; create: [] }>()
</script>
