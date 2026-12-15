<template>
    <ont-management-dialog
        :title="`角色成员 · ${role.name}`"
        description="可按姓名、用户名搜索或按部门筛选（含下级）。切换部门、搜索或翻页会保留已选用户。"
        width="min(94vw, 840px)"
        :busy="busy"
        @close="$emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-card
            class="ont-dialog-section"
            header-class="ont-dialog-section-heading"
            body-class="ont-card-table">
            <template #header>
                <h3>当前成员</h3>
                <el-button
                    :disabled="busy || !canOperate('/system/roles', 'members')"
                    :loading="loading"
                    @click="load">
                    <template #icon>
                        <ont-icon name="lucide:refresh-cw" />
                    </template>
                    刷新成员
                </el-button>
            </template>
            <p
                v-if="loading"
                class="ont-member-status"
                role="status">
                正在加载成员…
            </p>
            <ont-data-table
                v-else
                :data="members"
                empty-text="暂无角色成员">
                <identity-column
                    label="姓名/昵称"
                    min-width="150">
                    <template #default="{ row }">
                        {{ getIdentityDisplayName(row) }}
                    </template>
                </identity-column>
                <identity-column
                    prop="username"
                    label="用户名"
                    min-width="110"
                    show-overflow-tooltip />
                <identity-column
                    prop="issuer"
                    label="身份来源"
                    min-width="180"
                    show-overflow-tooltip />
                <identity-column
                    prop="subject"
                    label="身份标识"
                    show-overflow-tooltip
                    min-width="180" />
                <identity-column
                    label="操作"
                    width="80">
                    <template #default="{ row }">
                        <ont-row-actions>
                            <el-button
                                link
                                type="danger"
                                :disabled="
                                    busy ||
                                    !canOperate('/system/roles', 'members')
                                "
                                @click="revoke(row)">
                                <template #icon>
                                    <ont-icon name="lucide:user-round-minus" />
                                </template>
                                撤销
                            </el-button>
                        </ont-row-actions>
                    </template>
                </identity-column>
            </ont-data-table>
        </el-card>
        <el-card
            class="ont-dialog-section"
            header-class="ont-dialog-section-heading">
            <template #header>
                <h3>添加成员</h3>
                <span>
                    已选 {{ selectedIds.length }} / {{ memberLimit }} 人
                </span>
            </template>
            <el-form
                class="ont-dialog-form"
                label-position="top"
                @submit.prevent="search">
                <div class="ont-form-grid">
                    <el-form-item label="筛选部门">
                        <el-tree-select
                            :key="treeVersion"
                            v-model="departmentId"
                            :props="treeProps"
                            node-key="id"
                            lazy
                            check-strictly
                            clearable
                            :load="loadDepartmentNodes"
                            :disabled="busy"
                            aria-label="筛选部门"
                            placeholder="全部用户"
                            class="ont-field-control"
                            @change="browseDepartment" />
                        <p
                            v-if="departmentError"
                            role="alert">
                            {{ departmentError }}
                            <el-button @click="retryTree">
                                <template #icon>
                                    <ont-icon name="lucide:rotate-cw" />
                                </template>
                                重试部门目录
                            </el-button>
                        </p>
                    </el-form-item>
                    <el-form-item label="全局搜索">
                        <el-input
                            v-model="q"
                            class="ont-field-control"
                            maxlength="128"
                            placeholder="输入姓名或用户名"
                            :disabled="busy"
                            clearable
                            @clear="search">
                            <template #append>
                                <el-button
                                    native-type="submit"
                                    :loading="searching"
                                    :disabled="busy">
                                    <template #icon>
                                        <ont-icon name="lucide:search" />
                                    </template>
                                    搜索用户
                                </el-button>
                            </template>
                        </el-input>
                    </el-form-item>
                </div>
                <el-form-item
                    class="ont-form-field"
                    label="选择用户">
                    <template #label>
                        <ont-form-label
                            label="选择用户"
                            description="可以多选，也可选择尚未登录本枢的用户。已有成员和停用账号不可选。" />
                    </template>
                    <el-select
                        v-model="selectedIds"
                        multiple
                        clearable
                        collapse-tags
                        collapse-tags-tooltip
                        :max-collapse-tags="3"
                        :multiple-limit="memberLimit"
                        aria-label="选择用户"
                        placeholder="请选择要分配的用户（可多选）"
                        :loading="searching"
                        :disabled="busy"
                        class="ont-field-control">
                        <el-option
                            v-for="user in userOptions"
                            :key="user.id"
                            :label="user.label"
                            :value="user.id"
                            :disabled="user.disabled" />
                    </el-select>
                </el-form-item>
            </el-form>
            <p
                v-if="candidateError"
                role="alert">
                {{ candidateError }}
                <el-button @click="loadCandidates(page)">
                    <template #icon>
                        <ont-icon name="lucide:rotate-cw" />
                    </template>
                    重试用户目录
                </el-button>
            </p>
            <p
                v-else-if="candidates && !candidates.users.length"
                class="ont-field-help">
                {{
                    departmentId
                        ? '该部门及下级部门暂无成员。'
                        : '没有匹配的用户。'
                }}
            </p>
            <div
                v-if="page > 1 || candidates?.hasMore"
                class="ont-member-pages">
                <el-button
                    :disabled="busy || searching || page === 1"
                    @click="loadCandidates(page - 1)">
                    <template #icon>
                        <ont-icon name="lucide:chevron-left" />
                    </template>
                    上一页
                </el-button>
                <span>第 {{ page }} 页</span>
                <el-button
                    :disabled="busy || searching || !candidates?.hasMore"
                    @click="loadCandidates(page + 1)">
                    下一页
                    <ont-icon
                        name="lucide:chevron-right"
                        class="el-icon--right" />
                </el-button>
            </div>
        </el-card>
        <template #footer>
            <el-button
                :disabled="busy || !canOperate('/system/roles', 'members')"
                @click="$emit('close')">
                <template #icon><ont-icon name="lucide:x" /></template>
                关闭
            </el-button>
            <el-button
                type="primary"
                :loading="busy"
                :disabled="
                    !selectedIds.length ||
                    searching ||
                    !candidates ||
                    !canOperate('/system/roles', 'members')
                "
                @click="assign">
                <template #icon>
                    <ont-icon name="lucide:user-round-plus" />
                </template>
                分配成员
            </el-button>
        </template>
    </ont-management-dialog>
    <ont-confirm-dialog
        v-if="pendingRevoke"
        title="撤销成员"
        :message="`撤销“${getIdentityOptionLabel(pendingRevoke)}”的角色会关闭弹窗，已选的 ${selectedIds.length} 人将不会被添加。是否继续？`"
        confirm-text="继续撤销"
        confirm-icon="lucide:user-round-minus"
        cancel-text="返回选人"
        cancel-icon="lucide:arrow-left"
        @close="pendingRevoke = null"
        @confirm="confirmRevoke" />
</template>
<script lang="ts" setup>
import {
    usePermissions,
    OntIcon,
    OntDataTable,
    OntRowActions,
    OntConfirmDialog,
    OntManagementDialog,
    OntFormLabel,
} from '@ontoaxis/ui'
import { computed, ref, onMounted } from 'vue'
import { useDepartmentTree } from './use-department-tree'
import {
    ElAlert,
    ElButton,
    ElCard,
    ElTableColumn,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElTreeSelect,
    ElOption,
} from 'element-plus'
import {
    failureMessage,
    getIdentityDisplayName,
    getIdentityOptionLabel,
} from '@ontoaxis/web'
import {
    fetchMembers,
    fetchMemberCandidates,
    assignMembers,
    revokeMember,
    type Role,
    type Identity,
} from './api'

const IdentityColumn = ElTableColumn<Identity>

defineOptions({ name: 'OntRoleMembers' })

const { canOperate } = usePermissions()
const props = defineProps<{ role: Role }>()
const emit = defineEmits<{ close: []; changed: [] }>()
const memberLimit = 100
const pendingRevoke = ref<Identity | null>(null)
const members = ref<Identity[]>([]),
    candidates = ref<Awaited<ReturnType<typeof fetchMemberCandidates>>>(),
    selectedIds = ref<string[]>([]),
    departmentId = ref<string>(),
    page = ref(1),
    candidateError = ref(''),
    q = ref(''),
    error = ref(''),
    busy = ref(false),
    loading = ref(false),
    searching = ref(false)
const {
    departmentError,
    treeVersion,
    treeProps,
    loadDepartmentNodes,
    retryDepartments,
} = useDepartmentTree('member')
const userOptions = computed(() => {
    const result = candidates.value
    if (!result) return []
    const assigned = new Set(
        members.value
            .filter((member) => member.issuer === result.issuer)
            .map((member) => member.subject)
    )
    return result.users.map((user) => {
        const label = getIdentityOptionLabel(user)
        if (!user.enabled)
            return { id: user.id, label: label + '（已停用）', disabled: true }
        if (assigned.has(user.id))
            return {
                id: user.id,
                label: label + '（已是成员）',
                disabled: true,
            }
        return { id: user.id, label, disabled: false }
    })
})
let issuer = ''
let searchSequence = 0
let query = ''
async function load() {
    loading.value = true
    error.value = ''
    try {
        members.value = await fetchMembers(props.role.id)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
function browseDepartment() {
    q.value = ''
    query = ''
    void loadCandidates(1)
}
function retryTree() {
    departmentId.value = undefined
    retryDepartments()
    browseDepartment()
}
function search() {
    departmentId.value = undefined
    query = q.value.trim()
    void loadCandidates(1)
}
async function loadCandidates(requestedPage: number) {
    const sequence = ++searchSequence
    searching.value = true
    candidates.value = undefined
    candidateError.value = ''
    page.value = requestedPage
    try {
        const found = await fetchMemberCandidates(
            query,
            requestedPage,
            departmentId.value
        )
        if (sequence !== searchSequence) return
        // 主体标识仅在同一签发者下唯一。
        if (issuer && issuer !== found.issuer) selectedIds.value = []
        issuer = found.issuer
        candidates.value = found
    } catch (e) {
        if (sequence === searchSequence)
            candidateError.value = `用户目录不可用：${failureMessage(e)}`
    } finally {
        if (sequence === searchSequence) searching.value = false
    }
}
function assign() {
    if (!candidates.value || !selectedIds.value.length) return
    void change(() =>
        assignMembers(props.role.id, { issuer, subjects: selectedIds.value })
    )
}
function revoke(member: Identity) {
    // 撤销成功后会刷新权限并关闭弹窗，先提示尚未提交的选择。
    pendingRevoke.value = member
    if (!selectedIds.value.length) confirmRevoke()
}
function confirmRevoke() {
    const member = pendingRevoke.value
    pendingRevoke.value = null
    if (member) void change(() => revokeMember(props.role.id, member))
}
async function change(save: () => Promise<Role>) {
    if (!canOperate('/system/roles', 'members') || busy.value) return
    busy.value = true
    error.value = ''
    try {
        await save()
        selectedIds.value = []
        emit('changed')
        await load()
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(() => {
    void load()
    void loadCandidates(1)
})
</script>

<style scoped>
.ont-member-pages {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: flex-end;
    gap: 12px;
    margin-top: 16px;
}
p[role='alert'] {
    color: var(--el-color-danger);
    overflow-wrap: anywhere;
}
.ont-member-status {
    padding: 16px;
    color: var(--el-text-color-secondary);
}
</style>
