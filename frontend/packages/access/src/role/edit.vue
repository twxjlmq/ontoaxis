<template>
    <ont-management-dialog
        :title="role ? '编辑角色' : '新增角色'"
        description="设置角色名称和状态，保存后可配置功能权限与成员。"
        width="min(94vw, 540px)"
        :busy="busy"
        @close="$emit('close')">
        <el-form
            class="ont-dialog-form"
            label-position="top"
            :disabled="busy"
            @submit.prevent="save">
            <el-form-item
                class="ont-form-field"
                label="角色编码"
                required>
                <el-input
                    v-model="code"
                    aria-label="角色编码"
                    :disabled="!!role"
                    maxlength="64"
                    placeholder="例如：data_editor，以小写字母开头" />
                <p class="ont-field-help">
                    唯一编码，创建后不可修改；支持小写字母、数字、下划线和短横线。
                </p>
            </el-form-item>
            <el-form-item
                class="ont-form-field"
                label="角色名称"
                required>
                <el-input
                    v-model="name"
                    aria-label="角色名称"
                    maxlength="128"
                    placeholder="请输入角色名称，例如：数据编辑员" />
            </el-form-item>
            <el-form-item
                class="ont-form-field"
                label="启用">
                <el-switch v-model="enabled" />
                <span class="ont-role-state-help">
                    停用后，该角色不再提供访问权限。
                </span>
            </el-form-item>
        </el-form>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="$emit('close')">
                取消
            </el-button>
            <el-button
                type="primary"
                :loading="busy"
                @click="save">
                保存
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElInput,
    ElSwitch,
    ElButton,
    ElAlert,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/platform'
import { OntManagementDialog } from '@ontoaxis/ui'
import { createRole, updateRole, type Role } from './api'

defineOptions({ name: 'OntRoleEditor' })

const props = defineProps<{ role: Role | null }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const code = ref(props.role?.code ?? '')
const name = ref(props.role?.name ?? '')
const enabled = ref(props.role?.enabled ?? true)
const busy = ref(false)
const error = ref('')
async function save() {
    if (busy.value) return
    if (!/^[a-z][a-z0-9_-]{0,63}$/.test(code.value) || !name.value.trim()) {
        error.value =
            '编码须以小写字母开头，仅含小写字母、数字、下划线或短横线，最多64位；请填写角色名称。'
        return
    }
    busy.value = true
    error.value = ''
    try {
        if (props.role)
            await updateRole(props.role.id, {
                name: name.value.trim(),
                enabled: enabled.value,
                version: props.role.version,
            })
        else
            await createRole({
                code: code.value,
                name: name.value.trim(),
                enabled: enabled.value,
            })
        emit('saved')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>

<style scoped>
.ont-role-state-help {
    margin-left: 12px;
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
}
</style>
