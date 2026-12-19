<template>
    <ont-management-dialog
        title="预览权限"
        width="min(800px,96vw)"
        description="按当前策略检查访问权限，包括未保存的更改。预览不会显示原始属性值。"
        @close="emit('close')">
        <el-form label-position="top">
            <el-form-item label="预览身份">
                <el-radio-group
                    v-model="mode"
                    @change="subject = undefined">
                    <el-radio value="SELF">本人</el-radio>
                    <el-radio
                        value="USER"
                        :disabled="!inspect">
                        其他用户
                    </el-radio>
                    <el-radio
                        value="APPLICATION"
                        :disabled="!inspect">
                        机器应用
                    </el-radio>
                </el-radio-group>
            </el-form-item>
            <el-form-item
                v-if="mode !== 'SELF'"
                :label="subjects[mode]"
                required>
                <subject-picker
                    :key="mode"
                    :kind="mode"
                    :selection="subject"
                    @change="subject = $event" />
            </el-form-item>
            <el-form-item
                v-if="can('object:instance:read')"
                label="样例对象">
                <resource-select
                    :value="sample?.id ?? ''"
                    :label="sample?.name"
                    :query="instances"
                    placeholder="可选，选择本人可见的对象"
                    @change="sample = $event" />
            </el-form-item>
        </el-form>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <template v-if="result">
            <el-alert
                :title="result.reason"
                :type="result.allowed ? 'success' : 'warning'"
                :closable="false"
                show-icon />
            <p>
                {{ sample ? '当前对象命中规则' : '可能适用的规则' }} ·
                {{ result.rules.join('、') || '无' }}
            </p>
            <p>可申请操作 · {{ operationLabels(result.operations) }}</p>
            <p v-if="result.operations.length">
                操作及可写属性为可能授权的范围。提交时还需动作执行权限，变更前后必须命中同一条规则。
            </p>
            <ont-data-table
                :data="properties"
                row-key="code"
                size="small"
                max-height="300px">
                <column
                    label="属性"
                    prop="name" />
                <column label="读取方式">
                    <template #default="{ row }">
                        {{ readMode(row.code) }}
                    </template>
                </column>
                <column label="允许检索">
                    <template #default="{ row }">
                        {{ result.searchable.includes(row.code) ? '是' : '否' }}
                    </template>
                </column>
                <column label="允许写入">
                    <template #default="{ row }">
                        {{ result.editable.includes(row.code) ? '是' : '否' }}
                    </template>
                </column>
            </ont-data-table>
        </template>
        <template #footer>
            <el-button @click="emit('close')">关闭</el-button>
            <el-button
                type="primary"
                :loading="busy"
                :disabled="mode !== 'SELF' && !subject"
                @click="previewPermissions">
                检查权限
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, computed, watch, onScopeDispose } from 'vue'
import {
    ElButton,
    ElForm,
    ElFormItem,
    ElAlert,
    ElRadioGroup,
    ElRadio,
    ElTableColumn,
} from 'element-plus'
import { OntManagementDialog, OntDataTable, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { instanceChoices } from '../actions/choices'
import ResourceSelect from '../actions/resource-select.vue'
import type { Property } from '../types/api'
import SubjectPicker from './subject-picker.vue'
import { subjects, operationLabels } from './rules'
import { previewSecurity, type Draft, type Preview, type Choice } from './api'
const { id, policy } = defineProps<{
    id: string
    policy: Draft
    properties: Property[]
}>()
const emit = defineEmits<{ close: [] }>()
const Column = ElTableColumn<Property>
const { can } = usePermissions()
const inspect = computed(
    () => can('system:role:authorize') && can('system:directory:read')
)
const mode = ref('SELF'),
    subject = ref<Choice>(),
    sample = ref<Choice>(),
    result = ref<Preview>(),
    error = ref(''),
    busy = ref(false)
function readMode(code: string) {
    const preview = result.value
    if (!preview?.allowed) return '隐藏'
    if (preview.plain.includes(code)) return '明文'
    if (preview.masked.includes(code)) return sample.value ? '脱敏' : '可能脱敏'
    // 未选样本时，部分规则允许明文的字段需根据具体对象判断。
    const possible =
        !sample.value &&
        policy.rules.some(
            (rule) =>
                preview.rules.includes(rule.name) && rule.plain.includes(code)
        )
    return possible ? '按对象判断' : '隐藏'
}
const instances = instanceChoices(id)
let request: AbortController | undefined
function reset() {
    request?.abort()
    result.value = undefined
    error.value = ''
    busy.value = false
}
watch([mode, subject, sample, inspect], reset, { flush: 'sync' })
onScopeDispose(reset)
async function previewPermissions() {
    if (
        busy.value ||
        (mode.value !== 'SELF' && (!inspect.value || !subject.value))
    )
        return
    reset()
    const { signal } = (request = new AbortController())
    busy.value = true
    try {
        const data = await previewSecurity(
            id,
            {
                policy,
                subjectKind:
                    mode.value === 'APPLICATION' ? 'APPLICATION' : 'USER',
                subject: mode.value === 'SELF' ? '' : (subject.value?.id ?? ''),
                objectId: sample.value?.id ?? '',
            },
            signal
        )
        if (!signal.aborted) result.value = data
    } catch (e) {
        if (!signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!signal.aborted) busy.value = false
    }
}
</script>
