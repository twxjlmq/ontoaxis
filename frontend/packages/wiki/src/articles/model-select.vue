<template>
    <el-form-item
        :label="label"
        :required="!fallback">
        <el-select
            v-model="key"
            :loading="loading"
            :aria-label="label"
            filterable
            placeholder="选择已注册的模型">
            <el-option
                v-if="fallback"
                value="manual"
                :label="fallback" />
            <el-option
                v-for="item in models"
                :key="item.key"
                :value="item.key"
                :label="item.label" />
        </el-select>
        <small v-if="error">
            模型列表不可用。{{ fallback ? '仍可选择' + fallback + '。' : '' }}
            <el-button
                link
                type="primary"
                @click="load">
                重试
            </el-button>
        </small>
    </el-form-item>
</template>
<script lang="ts" setup>
import { watch } from 'vue'
import { ElSelect, ElOption, ElFormItem, ElButton } from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import type { ModelReader } from './api'
import { useQuery } from './use-query'
const props = defineProps<{
    fetchModels: ModelReader
    label: string
    fallback?: string
}>()
const key = defineModel<string>({ required: true })
const model = defineModel<Awaited<ReturnType<ModelReader>>[number]>('model')
const { can } = usePermissions()
const {
    data: models,
    error,
    loading,
    load,
} = useQuery(
    () => can('system:llm-provider:execute'),
    async (signal) =>
        can('system:llm-provider:execute') ? props.fetchModels(signal) : []
)
watch(
    [models, key],
    () => {
        model.value = models.value?.find((item) => item.key === key.value)
    },
    { immediate: true }
)
</script>
