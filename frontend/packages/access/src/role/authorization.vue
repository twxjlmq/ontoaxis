<template>
    <ont-management-dialog
        :title="`角色授权 · ${role.name}`"
        description="按模块选择该角色可使用的功能，保存仅提交本次权限变更。"
        width="min(94vw, 720px)"
        :busy="busy"
        @close="$emit('close')">
        <el-alert
            v-if="role.builtin"
            title="内置管理员角色的权限由系统维护，此处仅供查看。"
            type="info"
            :closable="false" />
        <div class="ont-authorization-summary">
            <span>功能权限</span>
            <el-tag
                type="info"
                effect="plain">
                已选择 {{ selected.length }} 项
            </el-tag>
        </div>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-button
            v-if="failed"
            @click="load">
            重新加载
        </el-button>
        <p
            v-if="loading"
            role="status">
            正在加载权限…
        </p>
        <el-empty
            v-else-if="!catalog.length"
            description="暂无权限目录" />
        <el-checkbox-group
            v-else
            v-model="selected"
            :disabled="busy || role.builtin || failed"
            class="ont-permission-groups">
            <section
                v-for="group in groups"
                :key="group.module"
                class="ont-dialog-section">
                <div class="ont-dialog-section-heading">
                    <h3>{{ moduleNames[group.module] || group.module }}</h3>
                    <span>{{ group.permissions.length }} 项权限</span>
                </div>
                <div class="ont-permission-options">
                    <el-checkbox
                        v-for="permission in group.permissions"
                        :key="permission.code"
                        :value="permission.code"
                        class="ont-permission-option">
                        <span class="ont-permission-label">
                            <span>{{ permission.name }}</span>
                            <small>{{ permission.code }}</small>
                        </span>
                    </el-checkbox>
                </div>
            </section>
        </el-checkbox-group>
        <template #footer>
            <el-button
                :disabled="busy"
                @click="$emit('close')">
                取消
            </el-button>
            <el-button
                type="primary"
                :disabled="loading || failed || role.builtin"
                :loading="busy"
                @click="save">
                保存授权
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, computed, onMounted } from 'vue'
import {
    ElTag,
    ElAlert,
    ElButton,
    ElEmpty,
    ElCheckboxGroup,
    ElCheckbox,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/platform'
import { OntManagementDialog } from '@ontoaxis/ui'
import {
    fetchPermissions,
    fetchRolePermissions,
    changePermissions,
    type Role,
    type Permission,
} from './api'

defineOptions({ name: 'OntRoleAuthorization' })

const moduleNames: Record<string, string> = {
    access: '访问管理',
    system: '系统管理',
}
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

<style scoped>
.ont-authorization-summary {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin: 18px 0 14px;
    font-size: var(--el-font-size-base);
}
.ont-permission-options {
    display: grid;
    gap: 8px;
    padding: 12px;
}
.ont-permission-option {
    margin: 0;
    padding: 10px 12px;
    height: auto;
    min-height: 56px;
    box-sizing: border-box;
    border: 1px solid var(--el-border-color-lighter);
    border-radius: var(--el-border-radius-base);
}
.ont-permission-label {
    display: flex;
    flex-direction: column;
    gap: 4px;
    line-height: 1.5;
    white-space: normal;
    overflow-wrap: anywhere;
}
.ont-permission-label small {
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
}
.ont-dialog-section-heading > span {
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
}
</style>
