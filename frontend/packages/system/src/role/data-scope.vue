<template>
    <el-alert
        v-if="error"
        :title="error"
        type="error"
        :closable="false" />
    <el-button
        v-if="failed || (error && !busy)"
        @click="load">
        重新加载数据权限
    </el-button>
    <p
        v-if="loading"
        role="status">
        正在加载数据权限…
    </p>
    <el-form
        v-else-if="scope"
        label-position="top"
        :disabled="busy || !scope.editable || role.builtin">
        <el-form-item label="数据范围">
            <template #label>
                <ont-form-label
                    label="数据范围"
                    description="数据范围仅缩小功能权限允许的数据。部门来自身份平台；指定部门不包含下级。" />
            </template>
            <el-select
                v-model="mode"
                aria-label="数据范围"
                class="ont-scope-control">
                <el-option
                    v-for="item in modes"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value" />
            </el-select>
        </el-form-item>
        <el-alert
            v-if="mode === 'ALL'"
            title="全部范围允许访问功能权限内的全部业务数据，请谨慎配置。"
            type="warning"
            :closable="false" />
        <template v-if="mode === 'CUSTOM'">
            <el-form-item label="指定用户">
                <el-select
                    v-model="userIds"
                    multiple
                    filterable
                    remote
                    reserve-keyword
                    :remote-method="searchUsers"
                    :loading="usersLoading"
                    :multiple-limit="100"
                    aria-label="指定用户"
                    placeholder="搜索用户名或姓名"
                    class="ont-scope-control">
                    <el-option
                        v-for="user in userOptions"
                        :key="user.id"
                        :value="user.id"
                        :label="
                            user.displayName
                                ? `${user.displayName}（${user.username}）`
                                : user.username
                        "
                        :disabled="!user.enabled" />
                </el-select>
                <el-button
                    v-if="users.length < total"
                    :loading="usersLoading"
                    @click="loadUsers(false)">
                    查看更多用户
                </el-button>
                <el-button
                    v-if="userError"
                    @click="loadUsers(true)">
                    重试用户目录
                </el-button>
                <p
                    v-if="userError"
                    role="alert">
                    {{ userError }}
                </p>
            </el-form-item>
            <el-form-item label="指定部门">
                <template #label>
                    <ont-form-label
                        label="指定部门"
                        description="仅包含选中部门，不自动包含子部门；与指定用户取并集。" />
                </template>
                <el-tree-select
                    :key="treeVersion"
                    v-model="departmentIds"
                    :cache-data="departmentCache"
                    :props="treeProps"
                    node-key="id"
                    lazy
                    :load="loadDepartmentNodes"
                    multiple
                    show-checkbox
                    check-strictly
                    :multiple-limit="100"
                    aria-label="指定部门"
                    placeholder="选择部门"
                    class="ont-scope-control" />
                <el-button
                    v-if="departmentError"
                    @click="retryDepartments">
                    重试部门目录
                </el-button>
                <p
                    v-if="departmentError"
                    role="alert">
                    {{ departmentError }}
                </p>
            </el-form-item>
        </template>
        <p v-if="!scope.editable || role.builtin">此角色的数据权限仅供查看。</p>
        <el-button
            type="primary"
            :loading="busy"
            :disabled="
                !canOperate('/system/roles', 'authorize') ||
                !scope.editable ||
                role.builtin ||
                failed ||
                (mode === 'CUSTOM' && !!(userError || departmentError))
            "
            @click="save">
            保存数据权限
        </el-button>
        <p
            v-if="saved"
            role="status">
            数据权限已保存
        </p>
    </el-form>
</template>
<script lang="ts" setup>
import { computed, onMounted, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElTreeSelect,
} from 'element-plus'
import { usePermissions, OntFormLabel } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/platform'
import {
    fetchDataScope,
    saveDataScope,
    searchDirectoryUsers,
    fetchDepartments,
    type Role,
    type RoleDataScope,
    type DirectoryUser,
} from './api'
const { canOperate } = usePermissions()
const props = defineProps<{ role: Role }>()
const emit = defineEmits<{ busy: [value: boolean] }>()
const scope = ref<RoleDataScope>(),
    mode = ref<RoleDataScope['mode']>('SELF')
const userIds = ref<string[]>([]),
    departmentIds = ref<string[]>([])
const users = ref<DirectoryUser[]>([]),
    usersLoading = ref(false),
    total = ref(0)
const loading = ref(true),
    failed = ref(false),
    busy = ref(false),
    error = ref(''),
    saved = ref(false)
const userError = ref(''),
    departmentError = ref(''),
    treeVersion = ref(0)
let query = '',
    page = 1,
    sequence = 0
const modes = [
    { value: 'SELF', label: '个人' },
    { value: 'DEPARTMENT', label: '部门' },
    { value: 'DEPARTMENT_AND_DESCENDANTS', label: '部门及下级' },
    { value: 'ALL', label: '全部' },
    { value: 'CUSTOM', label: '指定用户/部门' },
]
const seenUsers = ref<DirectoryUser[]>([])
const userOptions = computed(() => [
    ...new Map(
        [
            ...(scope.value?.users ?? []),
            ...seenUsers.value.filter((user) =>
                userIds.value.includes(user.id)
            ),
            ...users.value,
        ].map((user) => [user.id, user])
    ).values(),
])
const departmentCache = computed(() =>
    (scope.value?.departments ?? []).map((item) => ({
        ...item,
        name: item.path || item.name,
        isLeaf: !item.hasChildren,
    }))
)
const treeProps = { label: 'name', children: 'children', isLeaf: 'isLeaf' }
async function load() {
    loading.value = true
    failed.value = false
    error.value = ''
    try {
        const value = await fetchDataScope(props.role.id)
        scope.value = value
        mode.value = value.mode
        userIds.value = [...value.userIds]
        departmentIds.value = [...value.departmentIds]
    } catch (e) {
        failed.value = true
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
function searchUsers(value: string) {
    query = value
    void loadUsers(true)
}
async function loadUsers(reset: boolean) {
    const ticket = ++sequence,
        requestedPage = reset ? 1 : page + 1
    usersLoading.value = true
    try {
        const result = await searchDirectoryUsers(query, requestedPage)
        if (ticket !== sequence) return
        seenUsers.value = [
            ...new Map(
                [...seenUsers.value, ...result.items].map((user) => [
                    user.id,
                    user,
                ])
            ).values(),
        ]
        users.value = reset ? result.items : [...users.value, ...result.items]
        total.value = result.total
        page = requestedPage
        userError.value = ''
    } catch (e) {
        if (ticket === sequence)
            userError.value = `用户目录不可用：${failureMessage(e)}`
    } finally {
        if (ticket === sequence) usersLoading.value = false
    }
}
async function loadDepartmentNodes(
    node: { level: number; data: Record<string, unknown> },
    resolve: (items: Record<string, unknown>[]) => void,
    reject?: () => void
) {
    try {
        const items = await fetchDepartments(
            node.level === 0 ? undefined : String(node.data.id)
        )
        departmentError.value = ''
        resolve(items.map((item) => ({ ...item, isLeaf: !item.hasChildren })))
    } catch (e) {
        departmentError.value = `部门目录不可用：${failureMessage(e)}`
        reject?.()
    }
}
function retryDepartments() {
    treeVersion.value++
}
async function save() {
    if (
        !canOperate('/system/roles', 'authorize') ||
        !scope.value?.editable ||
        props.role.builtin ||
        busy.value ||
        failed.value ||
        (mode.value === 'CUSTOM' && (userError.value || departmentError.value))
    )
        return
    if (userIds.value.length > 100 || departmentIds.value.length > 100) {
        error.value = '用户和部门各最多选择100项'
        return
    }
    busy.value = true
    emit('busy', true)
    saved.value = false
    error.value = ''
    try {
        scope.value = await saveDataScope(props.role.id, {
            mode: mode.value,
            userIds: mode.value === 'CUSTOM' ? userIds.value : [],
            departmentIds: mode.value === 'CUSTOM' ? departmentIds.value : [],
            version: scope.value.version,
        })
        saved.value = true
    } catch (e) {
        error.value = `${failureMessage(e)}；如数据已被其他人修改，请重新加载后再保存。`
    } finally {
        busy.value = false
        emit('busy', false)
    }
}
onMounted(load)
</script>
<style scoped>
.ont-scope-control {
    width: 100%;
}
p[role='alert'] {
    color: var(--el-color-danger);
    overflow-wrap: anywhere;
}
</style>
