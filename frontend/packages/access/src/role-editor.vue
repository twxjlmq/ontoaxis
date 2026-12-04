<template>
    <el-dialog
        :model-value="true"
        :title="role ? '编辑角色' : '新增角色'"
        width="min(92vw, 520px)"
        @close="$emit('close')"
    >
        <el-form
            label-position="top"
            @submit.prevent="save"
        >
            <el-form-item
                label="角色编码"
                required
                ><el-input
                    v-model="code"
                    :disabled="!!role"
                    maxlength="64"
            /></el-form-item>
            <el-form-item
                label="角色名称"
                required
                ><el-input
                    v-model="name"
                    maxlength="128"
            /></el-form-item>
            <el-form-item label="启用"
                ><el-switch v-model="enabled"
            /></el-form-item>
        </el-form>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false"
        />
        <template #footer
            ><el-button
                :disabled="busy"
                @click="$emit('close')"
                >取消</el-button
            ><el-button
                type="primary"
                :loading="busy"
                @click="save"
                >保存</el-button
            ></template
        >
    </el-dialog>
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import {
    ElDialog,
    ElForm,
    ElFormItem,
    ElInput,
    ElSwitch,
    ElButton,
    ElAlert,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/kernel'
import { createRole, updateRole, type Role } from './api/management'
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
            await updateRole(props.role.code, {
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
