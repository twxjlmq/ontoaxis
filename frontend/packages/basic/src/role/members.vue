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
                <ont-record-columns action="授权" />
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
            <directory-browser
                v-model="candidates"
                v-model:searching="searching"
                usage="member"
                :busy="busy"
                @issuer-change="selectedIds = []">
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
            </directory-browser>
        </el-card>
        <role-groups
            v-if="!role.builtin && canOperate('/system/roles', 'members')"
            :role="role"
            v-model:busy="busy"
            @changed="emit('changed')" />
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
    OntRecordColumns,
    OntRowActions,
    OntConfirmDialog,
    OntManagementDialog,
    OntFormLabel,
} from '@ontoaxis/ui'
import { computed, ref, onMounted } from 'vue'
import DirectoryBrowser from '../directory/browser.vue'
import RoleGroups from './groups.vue'
import {
    ElAlert,
    ElButton,
    ElCard,
    ElTableColumn,
    ElFormItem,
    ElSelect,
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
    error = ref(''),
    busy = ref(false),
    loading = ref(false),
    searching = ref(false)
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
function assign() {
    const issuer = candidates.value?.issuer
    if (!issuer) return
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
})
</script>

<style scoped>
.ont-member-status {
    padding: 16px;
    color: var(--el-text-color-secondary);
}
</style>
