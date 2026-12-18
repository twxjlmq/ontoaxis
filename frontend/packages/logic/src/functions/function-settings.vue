<template>
    <ont-management-dialog
        :title="current ? '函数详情' : '新建函数'"
        :save-text="editable ? (current ? '应用' : '创建') : undefined"
        :busy="busy"
        @save="submit"
        @close="emit('close')">
        <el-form
            label-position="top"
            :disabled="!editable || busy"
            @submit.prevent>
            <el-form-item
                label="函数名称"
                required>
                <el-input
                    v-model="form.name"
                    maxlength="100"
                    placeholder="如：计算订单金额" />
            </el-form-item>
            <el-form-item required>
                <template #label>
                    <ont-form-label
                        label="API 名称"
                        description="以字母开头，仅含字母、数字和下划线，最多 64 个字符。" />
                </template>
                <el-input
                    v-model="form.code"
                    aria-label="API 名称"
                    maxlength="64"
                    placeholder="calculateTotal"
                    :disabled="!!current?.release" />
            </el-form-item>
            <el-form-item label="说明">
                <el-input
                    type="textarea"
                    v-model="form.description"
                    maxlength="1000"
                    :rows="3" />
            </el-form-item>
        </el-form>
        <p v-if="current">负责人　{{ current.owner }}</p>
        <p v-if="current && release">
            发布人　{{ recordCreator(current) }}　{{
                formatRecordTime(current.audit.createTime)
            }}
        </p>
        <ont-record-details
            v-if="current"
            :record="current" />
        <el-alert
            v-if="issue || error"
            type="error"
            :title="issue || error"
            :closable="false" />
        <template
            v-if="!editable"
            #footer>
            <el-button @click="emit('close')">关闭</el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import { ElForm, ElFormItem, ElInput, ElAlert, ElButton } from 'element-plus'
import {
    OntFormLabel,
    OntManagementDialog,
    OntRecordDetails,
    recordCreator,
    formatRecordTime,
} from '@ontoaxis/ui'
import { type Summary, type Definition } from './api'
import { blank, validate } from './operators'
const { definition } = defineProps<{
    definition: Definition
    current?: Summary
    release: number
    editable: boolean
    busy: boolean
    error: string
}>()
const emit = defineEmits<{ close: []; submit: [draft: Definition] }>()
const form = ref({
        name: definition.name,
        code: definition.code,
        description: definition.description,
    }),
    issue = ref('')
function submit() {
    form.value.name = form.value.name.trim()
    form.value.code = form.value.code.trim()
    issue.value = validate({ ...blank(), ...form.value }, false)
    if (!issue.value) emit('submit', { ...definition, ...form.value })
}
</script>
