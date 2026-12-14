<template>
    <ont-management-dialog
        :title="`角色授权 · ${role.name}`"
        description="按菜单配置页面访问与操作权限；共用权限同时生效，数据权限独立保存。"
        width="min(94vw, 720px)"
        :busy="busy || scopeBusy"
        @close="$emit('close')">
        <el-alert
            v-if="role.builtin"
            title="内置管理员角色的权限由系统维护，此处仅供查看。"
            type="info"
            :closable="false" />
        <el-tabs
            v-model="activeTab"
            :before-leave="() => !busy && !scopeBusy">
            <el-tab-pane
                label="菜单与操作"
                name="menus" />
            <el-tab-pane
                label="数据权限"
                name="scope" />
        </el-tabs>
        <div v-show="activeTab === 'scope'">
            <role-data-scope
                :role="role"
                @busy="scopeBusy = $event" />
        </div>
        <div v-show="activeTab !== 'scope'">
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
            <menu-permissions
                v-if="!loading && !failed && activeTab === 'menus'"
                v-model="selected"
                :menus="menus"
                :disabled="busy || role.builtin" />
            <section
                v-if="!loading && !failed && unboundPermissions.length"
                class="ont-dialog-section">
                <h3>未绑定到当前菜单的已有授权</h3>
                <p>
                    菜单配置移除后，已有权限仍然有效，直到手动撤销。这里只列出该角色原有授权，不新增其它权限。
                </p>
                <el-checkbox-group
                    v-model="selected"
                    :disabled="busy || role.builtin">
                    <el-checkbox
                        v-for="permission in unboundPermissions"
                        :key="permission.code"
                        :value="permission.code">
                        {{ permission.name }}（{{ permission.code }}）
                    </el-checkbox>
                </el-checkbox-group>
            </section>
        </div>
        <template #footer>
            <el-button
                :disabled="busy || scopeBusy"
                @click="$emit('close')">
                取消
            </el-button>
            <el-button
                v-if="activeTab !== 'scope'"
                type="primary"
                :disabled="
                    !canOperate('/system/roles', 'authorize') ||
                    loading ||
                    failed ||
                    role.builtin
                "
                :loading="busy"
                @click="save">
                保存授权
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import type { Permission } from '../permission'
import { ref, computed, onMounted } from 'vue'
import {
    ElTabs,
    ElTabPane,
    ElTag,
    ElAlert,
    ElButton,
    ElEmpty,
    ElCheckboxGroup,
    ElCheckbox,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import { usePermissions, OntManagementDialog } from '@ontoaxis/ui'
import RoleDataScope from './data-scope.vue'
import MenuPermissions from './menu-permissions.vue'
import {
    fetchAuthorizationMenus,
    type AuthorizationMenu,
    fetchPermissions,
    fetchRolePermissions,
    changePermissions,
    type Role,
} from './api'

defineOptions({ name: 'OntRoleAuthorization' })

const { canOperate } = usePermissions()
const props = defineProps<{ role: Role }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const activeTab = ref('menus'),
    scopeBusy = ref(false),
    menus = ref<AuthorizationMenu[]>([])
const catalog = ref<Permission[]>([]),
    selected = ref<string[]>([]),
    initialCodes = ref<string[]>([]),
    loading = ref(true),
    busy = ref(false),
    failed = ref(false),
    error = ref('')
const unboundPermissions = computed(() => {
    const bound = new Set(
        menus.value.flatMap((menu) => [
            ...menu.requiredPermissions,
            ...menu.operations.map((operation) => operation.permissionCode),
        ])
    )
    return catalog.value.filter(
        (permission) =>
            initialCodes.value.includes(permission.code) &&
            !bound.has(permission.code)
    )
})
async function load() {
    loading.value = true
    initialCodes.value = []
    selected.value = []
    failed.value = false
    error.value = ''
    try {
        const [permissions, codes, menuItems] = await Promise.all([
            fetchPermissions(),
            fetchRolePermissions(props.role.id),
            fetchAuthorizationMenus(),
        ])
        const known = new Set(permissions.map((item) => item.code))
        if (
            codes.some((code) => !known.has(code)) ||
            menuItems.some((item) =>
                [
                    ...item.requiredPermissions,
                    ...item.operations.map(
                        (operation) => operation.permissionCode
                    ),
                ].some((code) => !known.has(code))
            )
        )
            throw new Error('权限目录包含未知权限，请联系管理员修复后重新加载')
        const ids = new Set(menuItems.map((item) => item.id))
        if (
            menuItems.some(
                (item) => item.parentId !== null && !ids.has(item.parentId)
            )
        )
            throw new Error('菜单目录结构无效')
        if (ids.size !== menuItems.length) throw new Error('菜单目录包含重复项')
        for (const menu of menuItems) {
            const visited = new Set<string>()
            let current: AuthorizationMenu | undefined = menu
            while (current) {
                if (visited.has(current.id))
                    throw new Error('菜单目录包含循环分组')
                visited.add(current.id)
                current = menuItems.find(
                    (item) => item.id === current?.parentId
                )
            }
        }
        menus.value = menuItems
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
    if (
        !canOperate('/system/roles', 'authorize') ||
        busy.value ||
        loading.value ||
        failed.value ||
        props.role.builtin
    )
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
