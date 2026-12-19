<template>
    <el-form-item
        :label="required ? '选项集合' : '联动筛选集合'"
        :required="required">
        <el-select
            :model-value="source || undefined"
            filterable
            :clearable="!required"
            :placeholder="required ? '选择对象集合' : '不联动'"
            @change="emit('update', $event || undefined, undefined)">
            <el-option
                v-for="item in sets"
                :key="item.id"
                :value="item.id"
                :label="item.name" />
        </el-select>
    </el-form-item>
    <el-form-item
        v-if="source"
        :label="required ? '选项属性' : '筛选属性'"
        required>
        <el-select
            :model-value="property || undefined"
            filterable
            :loading="state?.loading"
            :no-data-text="'没有可用的' + label + '属性'"
            :placeholder="'选择' + label + '属性'"
            @change="emit('update', source, $event)">
            <el-option
                v-for="item in fields"
                :key="item.code"
                :value="item.code"
                :label="item.name" />
        </el-select>
        <el-button
            v-if="state?.error"
            link
            type="primary"
            @click="state.load()">
            重新加载属性
        </el-button>
    </el-form-item>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElButton, ElFormItem, ElOption, ElSelect } from 'element-plus'
import { useWidgetContext } from '../runtime/use-workshop-state'
import type { Variable } from './api'
const { sets, source, property, required, date, dateTime } = defineProps<{
    sets: Variable[]
    source?: string
    property?: string
    required?: boolean
    date?: boolean
    dateTime?: boolean
}>()
const emit = defineEmits<{ update: [source?: string, property?: string] }>()
const context = useWidgetContext()
const state = computed(() => (source ? context.source(source) : undefined))
const label = computed(() => (dateTime ? '日期时间' : date ? '日期' : '字符串'))
const fields = computed(
    () =>
        state.value?.fields.filter(
            (f) => f.type === (dateTime ? 'DATETIME' : date ? 'DATE' : 'STRING')
        ) ?? []
)
</script>
