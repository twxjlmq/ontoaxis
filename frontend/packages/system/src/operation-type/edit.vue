<template>
    <ont-management-dialog
        :title="value ? '编辑操作类型' : '新增操作类型'"
        description="稳定编码用于识别实现的操作，新增目录项不会自动生成业务按钮。"
        :busy="busy"
        width="min(94vw, 600px)"
        @close="$emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-form
            label-position="top"
            :disabled="busy || !canSave()"
            @submit.prevent="save">
            <el-form-item
                label="编码"
                required>
                <template #label>
                    <ont-form-label
                        label="编码"
                        description="编码创建后不可修改，用于关联实现的按钮，例如export。" />
                </template>
                <el-input
                    v-model="draft.code"
                    aria-label="编码"
                    :disabled="!!value"
                    placeholder="请输入稳定英文编码"
                    maxlength="64" />
            </el-form-item>
            <el-form-item
                label="名称"
                required>
                <el-input
                    v-model="draft.name"
                    aria-label="名称"
                    placeholder="请输入操作类型名称，例如：导出"
                    maxlength="80" />
            </el-form-item>
            <el-form-item label="说明">
                <el-input
                    v-model="draft.description"
                    type="textarea"
                    aria-label="说明"
                    placeholder="请输入操作类型用途说明"
                    maxlength="500" />
            </el-form-item>
            <el-form-item label="排序">
                <el-input-number
                    v-model="draft.sortOrder"
                    aria-label="排序"
                    :min="0"
                    :max="100000" />
            </el-form-item>
            <el-form-item label="启用">
                <template #label>
                    <ont-form-label
                        label="启用"
                        description="停用后不能新增引用，已有菜单绑定继续有效。" />
                </template>
                <el-switch
                    v-model="draft.enabled"
                    aria-label="启用" />
            </el-form-item>
        </el-form>
        <template #footer>
            <el-button
                :disabled="busy"
                @click="$emit('close')">
                取消
            </el-button>
            <el-button
                type="primary"
                :loading="busy"
                :disabled="!canSave()"
                @click="save">
                保存操作类型
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { reactive, ref } from 'vue'
import {
    ElAlert,
    ElForm,
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElSwitch,
    ElButton,
} from 'element-plus'
import { OntManagementDialog, OntFormLabel, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/platform'
import { saveOperationType, type OperationType } from './api'
const props = defineProps<{ value: OperationType | null }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const { canOperate } = usePermissions()
const canSave = () =>
    canOperate('/system/operation-types', props.value ? 'update' : 'create')
const draft = reactive({
    code: props.value?.code ?? '',
    name: props.value?.name ?? '',
    description: props.value?.description ?? '',
    enabled: props.value?.enabled ?? true,
    sortOrder: props.value?.sortOrder ?? 0,
})
const busy = ref(false),
    error = ref('')
async function save() {
    if (busy.value || !canSave()) return
    if (!/^[a-z][a-z0-9_-]{0,63}$/.test(draft.code) || !draft.name.trim()) {
        error.value = '请填写有效编码和名称'
        return
    }
    busy.value = true
    error.value = ''
    try {
        await saveOperationType(
            props.value?.id ?? null,
            props.value
                ? {
                      ...draft,
                      name: draft.name.trim(),
                      version: props.value.version,
                  }
                : { ...draft, name: draft.name.trim() }
        )
        emit('saved')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>
