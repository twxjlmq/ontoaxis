<template>
    <ont-management-dialog
        title="批量录入测试用例"
        :description="
            '粘贴 JSON 数组，最多追加 ' + remaining + ' 条。确认后加入草稿。'
        "
        @close="emit('close')">
        <el-input
            v-model="raw"
            type="textarea"
            :rows="9"
            aria-label="测试用例 JSON"
            :maxlength="65536"
            :placeholder="example"
            @input="error = ''" />
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <p>每条需提供 question 和 expected，默认检查答复是否包含预期文本。</p>
        <template #footer>
            <el-button @click="emit('close')">取消</el-button>
            <el-button
                type="primary"
                :disabled="!raw.trim()"
                @click="append">
                追加用例
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import { ElInput, ElButton, ElAlert } from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { record } from '@ontoaxis/web'
import { parseEvalCase, type EvalCase } from './eval-api'
import { caseIssue } from './eval-case'
const { remaining } = defineProps<{ remaining: number }>()
const emit = defineEmits<{ append: [cases: EvalCase[]]; close: [] }>()
const raw = ref(''),
    error = ref('')
const example = '[{"question":"如何申请退货？","expected":"提交申请"}]'
const fields = Object.keys(parseEvalCase({ question: '' }))
function append() {
    let index = 0
    try {
        const data: unknown = JSON.parse(raw.value)
        if (!Array.isArray(data) || !data.length || data.length > remaining) {
            error.value = '请输入 1 至 ' + remaining + ' 条测试用例。'
            return
        }
        const cases: EvalCase[] = []
        for (const value of data) {
            index++
            const row = record(value)
            if (
                row.source != null ||
                Object.keys(row).some((k) => !fields.includes(k))
            )
                throw new Error('Unknown field')
            const item = parseEvalCase(row)
            if (item.citationId) item.requireCitation = true
            const issue = caseIssue(item)
            if (issue) {
                error.value = '第 ' + index + ' 条用例，' + issue
                return
            }
            cases.push(item)
        }
        emit('append', cases)
    } catch {
        error.value = index
            ? '请检查第 ' + index + ' 条用例的字段和类型。'
            : '请检查 JSON 格式。'
    }
}
</script>
