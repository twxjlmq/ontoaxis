<template>
    <ont-management-dialog
        :title="`角色成员 · ${role.name}`"
        description="查看当前成员，或通过姓名、昵称、用户名检索已登记用户后分配。"
        width="min(94vw, 840px)"
        :busy="busy"
        @close="$emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <section class="ont-dialog-section">
            <div class="ont-dialog-section-heading">
                <h3>当前成员</h3>
                <el-button
                    :disabled="busy || !canOperate('/system/roles', 'members')"
                    :loading="loading"
                    @click="load">
                    刷新成员
                </el-button>
            </div>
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
                <el-table-column
                    label="姓名/昵称"
                    min-width="150">
                    <template #default="scope">
                        {{ getIdentityDisplayName(identity(scope.row)) }}
                    </template>
                </el-table-column>
                <el-table-column
                    prop="username"
                    label="用户名"
                    min-width="110"
                    show-overflow-tooltip />
                <el-table-column
                    prop="issuer"
                    label="身份来源"
                    min-width="180"
                    show-overflow-tooltip />
                <el-table-column
                    prop="subject"
                    label="身份标识"
                    show-overflow-tooltip
                    min-width="180" />
                <el-table-column
                    label="操作"
                    width="80">
                    <template #default="scope">
                        <ont-row-actions>
                            <el-button
                                link
                                type="danger"
                                :disabled="
                                    busy ||
                                    !canOperate('/system/roles', 'members')
                                "
                                @click="change(identity(scope.row), 'revoke')">
                                撤销
                            </el-button>
                        </ont-row-actions>
                    </template>
                </el-table-column>
            </ont-data-table>
        </section>
        <section class="ont-dialog-section">
            <div class="ont-dialog-section-heading"><h3>添加成员</h3></div>
            <div class="ont-dialog-section-body">
                <el-form
                    class="ont-dialog-form"
                    label-position="top"
                    @submit.prevent="search">
                    <div class="ont-member-search-row">
                        <el-form-item
                            class="ont-member-query"
                            label="检索已登记身份">
                            <el-input
                                v-model="q"
                                maxlength="128"
                                placeholder="输入姓名、昵称或用户名检索"
                                clearable />
                        </el-form-item>
                        <el-button
                            native-type="submit"
                            :loading="searching">
                            搜索身份
                        </el-button>
                    </div>
                    <el-form-item
                        class="ont-form-field"
                        label="选择用户">
                        <template #label>
                            <ont-form-label
                                label="选择用户"
                                description="新用户完成身份验证后会登记到目录；登记本身不会授予角色。请先检索并确认用户，再分配当前角色。" />
                        </template>
                        <el-select
                            v-model="selected"
                            aria-label="选择用户"
                            placeholder="请先搜索，再选择要分配的用户"
                            value-key="key"
                            :disabled="searching || busy"
                            class="ont-field-control">
                            <el-option
                                v-for="option in identities.map((identity) => ({
                                    key: JSON.stringify([
                                        identity.issuer,
                                        identity.subject,
                                    ]),
                                    identity,
                                }))"
                                :key="option.key"
                                :label="
                                    getIdentityOptionLabel(option.identity) +
                                    ' · ' +
                                    option.identity.issuer +
                                    ' · ' +
                                    option.identity.subject
                                "
                                :value="option" />
                        </el-select>
                    </el-form-item>
                </el-form>
                <p
                    v-if="searched && !identities.length"
                    class="ont-field-help">
                    没有匹配的已登记身份。
                </p>
            </div>
        </section>
        <template #footer>
            <el-button
                :disabled="busy || !canOperate('/system/roles', 'members')"
                @click="$emit('close')">
                关闭
            </el-button>
            <el-button
                type="primary"
                :loading="busy"
                :disabled="!selected || !canOperate('/system/roles', 'members')"
                @click="selected && change(selected.identity, 'assign')">
                分配成员
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { identity } from './api'
import {
    usePermissions,
    OntDataTable,
    OntRowActions,
    OntManagementDialog,
    OntFormLabel,
} from '@ontoaxis/ui'
import { ref, onMounted } from 'vue'
import {
    ElAlert,
    ElButton,
    ElTableColumn,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
} from 'element-plus'
import {
    failureMessage,
    getIdentityDisplayName,
    getIdentityOptionLabel,
} from '@ontoaxis/platform'
import {
    fetchMembers,
    fetchIdentities,
    changeMember,
    type Role,
    type Identity,
} from './api'

defineOptions({ name: 'OntRoleMembers' })

const { canOperate } = usePermissions()
const props = defineProps<{ role: Role }>()
const emit = defineEmits<{ close: []; changed: [] }>()
const current = ref(props.role),
    members = ref<Identity[]>([]),
    identities = ref<Identity[]>([]),
    selected = ref<{ key: string; identity: Identity } | null>(null),
    q = ref(''),
    error = ref(''),
    busy = ref(false),
    loading = ref(false),
    searching = ref(false),
    searched = ref(false)
let searchSequence = 0
async function load() {
    loading.value = true
    error.value = ''
    try {
        members.value = await fetchMembers(current.value.id)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
async function search() {
    const sequence = ++searchSequence
    searching.value = true
    selected.value = null
    error.value = ''
    try {
        const found = await fetchIdentities(q.value)
        if (sequence === searchSequence) {
            identities.value = found
            searched.value = true
        }
    } catch (e) {
        if (sequence === searchSequence) error.value = failureMessage(e)
    } finally {
        if (sequence === searchSequence) searching.value = false
    }
}
async function change(member: Identity, action: 'assign' | 'revoke') {
    if (!canOperate('/system/roles', 'members') || busy.value) return
    busy.value = true
    error.value = ''
    try {
        current.value = await changeMember(current.value, member, action)
        emit('changed')
        selected.value = null
        await load()
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>

<style scoped>
.ont-member-search-row {
    display: flex;
    align-items: flex-end;
    gap: 12px;
    margin-bottom: 18px;
}
.ont-member-query {
    flex: 1;
    margin: 0;
    min-width: 0;
}
.ont-member-status {
    padding: 16px;
    color: var(--el-text-color-secondary);
}
@media (max-width: 600px) {
    .ont-member-search-row {
        flex-wrap: wrap;
    }
    .ont-member-query {
        flex-basis: 100%;
    }
}
</style>
