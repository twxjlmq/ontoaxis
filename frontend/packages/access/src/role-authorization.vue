<template>
    <el-dialog
        :model-value="true"
        :title="`角色授权 · ${role.name}`"
        width="min(94vw, 650px)"
        @close="$emit('close')"
    >
        <p>按模块逐项选择实际功能权限。保存不会修改导航布局。</p>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false"
        />
        <el-button
            v-if="failed"
            @click="load"
            >重新加载</el-button
        >
        <p
            v-if="loading"
            role="status"
        >
            正在加载权限…
        </p>
        <el-empty
            v-else-if="!catalog.length"
            description="暂无权限目录"
        />
        <el-checkbox-group
            v-else
            v-model="selected"
            :disabled="busy || role.builtin || failed"
        >
            <section
                v-for="group in groups"
                :key="group.module"
            >
                <h3>{{ group.module }}</h3>
                <el-checkbox
                    v-for="permission in group.permissions"
                    :key="permission.code"
                    :value="permission.code"
                    >{{ permission.name }}（{{ permission.code }}）</el-checkbox
                >
            </section>
        </el-checkbox-group>
        <template #footer
            ><el-button
                :disabled="busy"
                @click="$emit('close')"
                >取消</el-button
            ><el-button
                type="primary"
                :disabled="loading || failed || role.builtin"
                :loading="busy"
                @click="save"
                >保存授权</el-button
            ></template
        >
    </el-dialog>
</template>
<script lang="ts" setup>
import { ref, computed, onMounted } from 'vue'
import {
    ElDialog,
    ElAlert,
    ElButton,
    ElEmpty,
    ElCheckboxGroup,
    ElCheckbox,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/kernel'
import {
    fetchPermissions,
    fetchRolePermissions,
    changePermissions,
    type Role,
    type Permission,
} from './api/management'
const props = defineProps<{ role: Role }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const catalog = ref<Permission[]>([]),
    selected = ref<string[]>([]),
    initialCodes = ref<string[]>([]),
    loading = ref(true),
    busy = ref(false),
    failed = ref(false),
    error = ref('')
const groups = computed(() =>
    [...new Set(catalog.value.map((p) => p.module))].map((module) => ({
        module,
        permissions: catalog.value.filter((p) => p.module === module),
    }))
)
async function load() {
    loading.value = true
    initialCodes.value = []
    selected.value = []
    failed.value = false
    error.value = ''
    try {
        const [permissions, codes] = await Promise.all([
            fetchPermissions(),
            fetchRolePermissions(props.role.id),
        ])
        catalog.value = permissions
        initialCodes.value = [...codes]
        selected.value = [...codes]
    } catch (e) {
        failed.value = true
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
async function save() {
    if (busy.value || loading.value || failed.value || props.role.builtin)
        return
    const initial = new Set(initialCodes.value)
    const selectedCodes = new Set(selected.value)
    const grantedPermissionCodes = [...selectedCodes].filter(
        (code) => !initial.has(code)
    )
    const revokedPermissionCodes = [...initial].filter(
        (code) => !selectedCodes.has(code)
    )
    if (!grantedPermissionCodes.length && !revokedPermissionCodes.length) {
        emit('close')
        return
    }
    busy.value = true
    error.value = ''
    try {
        await changePermissions(props.role, {
            grantedPermissionCodes,
            revokedPermissionCodes,
        })
        emit('saved')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>
