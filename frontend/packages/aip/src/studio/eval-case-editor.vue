<template>
    <div class="ont-fields">
        <eval-source-note
            v-if="item.source"
            :source="item.source" />
        <el-form-item
            v-else
            label="测试问题"
            required>
            <el-input
                v-model="item.question"
                type="textarea"
                maxlength="2000"
                placeholder="输入将发送给助手的问题"
                :disabled="disabled" />
        </el-form-item>
        <eval-text-fields
            v-model="item"
            :disabled="disabled" />
        <el-form-item label="必须调用的工具">
            <el-input
                v-model.trim="item.requiredTool"
                maxlength="128"
                placeholder="完整工具名，留空不限"
                :disabled="disabled" />
        </el-form-item>
        <el-form-item label="禁止调用的工具">
            <el-input
                v-model.trim="item.forbiddenTool"
                maxlength="128"
                placeholder="完整工具名，留空不限"
                :disabled="disabled" />
        </el-form-item>
        <el-form-item label="完整调用顺序">
            <el-input
                :model-value="item.toolOrder?.join('\n')"
                type="textarea"
                :disabled="disabled"
                :maxlength="1289"
                placeholder="每行一个工具名，可重复，最多 10 步"
                @input="changeOrder" />
        </el-form-item>
        <div>
            <el-checkbox
                v-model="item.requireCitation"
                :disabled="disabled"
                @change="clearSource">
                必须含引用
            </el-checkbox>
            <template
                v-if="
                    item.requireCitation &&
                    (references.length || item.citationId)
                ">
                <el-form-item label="指定知识">
                    <el-select
                        v-model="item.citationId"
                        clearable
                        value-on-clear=""
                        :disabled="disabled"
                        placeholder="任意知识或对象引用"
                        @change="item.citationPage = 0">
                        <el-option
                            v-if="
                                item.citationId &&
                                !references.some(
                                    (r) => r.id === item.citationId
                                )
                            "
                            :value="item.citationId"
                            label="其他版本中的知识"
                            disabled />
                        <el-option
                            v-for="(source, i) in references"
                            :key="source.id"
                            :label="
                                (titles[source.id] || '知识 ' + (i + 1)) +
                                ' · V' +
                                source.release
                            "
                            :value="source.id" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    v-if="item.citationId"
                    label="PDF 页码（0 不限）">
                    <el-input-number
                        v-model="item.citationPage"
                        :min="0"
                        :max="999999"
                        :precision="0"
                        :disabled="disabled" />
                </el-form-item>
            </template>
        </div>
    </div>
    <el-alert
        v-if="issue"
        :title="issue"
        :closable="false"
        type="warning" />
</template>
<script setup lang="ts">
import { computed } from 'vue'
import {
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElCheckbox,
    ElSelect,
    ElOption,
    ElAlert,
} from 'element-plus'
import { type Reference } from './api'
import EvalSourceNote from './eval-source-note.vue'
import EvalTextFields from './eval-text-fields.vue'
import { type EvalCase } from './eval-api'
import { caseIssue } from './eval-case'
import { useSourceTitles } from './use-source-titles'

const { disabled, references } = defineProps<{
    disabled: boolean
    references: Reference[]
}>()
const item = defineModel<EvalCase>({ required: true })
const titles = useSourceTitles(() =>
    item.value.requireCitation ? references : []
)
const issue = computed(() => caseIssue(item.value))
function changeOrder(order: string) {
    item.value.toolOrder = order ? order.split('\n') : []
}
function clearSource() {
    item.value.citationId = ''
    item.value.citationPage = 0
}
</script>
<style scoped>
.ont-fields {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0 18px;
}
@media (max-width: 820px) {
    .ont-fields {
        grid-template-columns: minmax(0, 1fr);
    }
}
</style>
