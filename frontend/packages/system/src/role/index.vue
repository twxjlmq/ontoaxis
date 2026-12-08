<template>
    <ont-list-page
        v-model="q"
        title="角色管理"
        description="管理角色的功能权限与成员。"
        search-label="搜索角色"
        search-placeholder="输入角色编码或名称"
        :loading="loading"
        loading-text="正在加载角色…"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @retry="load"
        @page-change="handlePageChange">
        <template #actions>
            <el-button
                v-if="canOperate('/system/roles', 'create')"
                type="primary"
                :disabled="loading || busy"
                @click="
                    () => {
                        editing = null
                        showEditor = true
                    }
                ">
                新增角色
            </el-button>
        </template>
        <ont-data-table
            :data="roles"
            empty-text="暂无角色">
            <el-table-column
                prop="code"
                label="编码"
                min-width="180"
                show-overflow-tooltip>
                <template #default="scope">
                    <span class="ont-role-code">
                        {{ role(scope.row).code }}
                    </span>
                </template>
            </el-table-column>
            <el-table-column
                prop="name"
                label="名称"
                min-width="200"
                show-overflow-tooltip>
                <template #default="scope">
                    <div class="ont-role-name">
                        <span>{{ role(scope.row).name }}</span>
                        <el-tag
                            v-if="role(scope.row).builtin"
                            type="info"
                            effect="plain">
                            内置
                        </el-tag>
                    </div>
                </template>
            </el-table-column>
            <el-table-column
                label="状态"
                width="110">
                <template #default="scope">
                    <ont-status-tag :enabled="role(scope.row).enabled" />
                </template>
            </el-table-column>
            <el-table-column
                label="操作"
                width="240">
                <template #default="scope">
                    <ont-row-actions>
                        <el-button
                            v-if="canOperate('/system/roles', 'update')"
                            link
                            type="primary"
                            :disabled="role(scope.row).builtin || busy"
                            @click="
                                () => {
                                    editing = role(scope.row)
                                    showEditor = true
                                }
                            ">
                            编辑
                        </el-button>
                        <el-button
                            link
                            type="primary"
                            v-if="canOperate('/system/roles', 'authorize')"
                            @click="authorizing = role(scope.row)">
                            授权
                        </el-button>
                        <el-button
                            link
                            type="primary"
                            v-if="canOperate('/system/roles', 'members')"
                            @click="memberRole = role(scope.row)">
                            成员
                        </el-button>
                        <el-button
                            v-if="canOperate('/system/roles', 'delete')"
                            link
                            type="danger"
                            :disabled="role(scope.row).builtin || busy"
                            @click="remove(role(scope.row))">
                            删除
                        </el-button>
                    </ont-row-actions>
                </template>
            </el-table-column>
        </ont-data-table>
        <template #overlays>
            <role-editor
                v-if="
                    showEditor &&
                    canOperate('/system/roles', editing ? 'update' : 'create')
                "
                :role="editing"
                @close="showEditor = false"
                @saved="
                    () => {
                        showEditor = false
                        load()
                        emit('capabilities-changed')
                    }
                " />
            <role-authorization
                v-if="authorizing && canOperate('/system/roles', 'authorize')"
                :role="authorizing"
                @close="authorizing = null"
                @saved="
                    () => {
                        authorizing = null
                        load()
                        $emit('capabilities-changed')
                    }
                " />
            <role-members
                v-if="memberRole && canOperate('/system/roles', 'members')"
                :role="memberRole"
                @close="
                    () => {
                        memberRole = null
                        load()
                    }
                "
                @changed="$emit('capabilities-changed')" />
        </template>
    </ont-list-page>
</template>
<script lang="ts" setup>
import { role } from './api'
import { ref, onMounted } from 'vue'
import { ElButton, ElTag, ElTableColumn, ElMessageBox } from 'element-plus'
import { failureMessage } from '@ontoaxis/platform'
import {
    usePermissions,
    OntListPage,
    OntDataTable,
    OntRowActions,
    OntStatusTag,
} from '@ontoaxis/ui'
import { fetchRoles, deleteRole, type Role } from './api'
import RoleEditor from './edit.vue'
import RoleAuthorization from './authorization.vue'
import RoleMembers from './members.vue'

defineOptions({ name: 'OntRolePage' })

const { canOperate } = usePermissions()
const emit = defineEmits<{ 'capabilities-changed': [] }>()
const q = ref(''),
    page = ref(1),
    total = ref(0),
    roles = ref<Role[]>([]),
    loading = ref(false),
    busy = ref(false),
    error = ref(''),
    showEditor = ref(false),
    editing = ref<Role | null>(null),
    authorizing = ref<Role | null>(null),
    memberRole = ref<Role | null>(null)
let sequence = 0
async function load() {
    const request = ++sequence
    loading.value = true
    error.value = ''
    try {
        const data = await fetchRoles(q.value, page.value)
        if (request === sequence) {
            roles.value = data.items
            total.value = data.total
        }
    } catch (e) {
        if (request === sequence) {
            roles.value = []
            error.value = failureMessage(e)
        }
    } finally {
        if (request === sequence) loading.value = false
    }
}
function handlePageChange(nextPage: number) {
    page.value = nextPage
    void load()
}
function search() {
    page.value = 1
    load()
}
async function remove(role: Role) {
    if (!canOperate('/system/roles', 'delete')) return
    try {
        await ElMessageBox.confirm(`确认删除角色“${role.name}”？`, '删除角色', {
            type: 'warning',
            closeOnClickModal: false,
            confirmButtonText: '确定',
            cancelButtonText: '取消',
        })
    } catch {
        return
    }
    if (!canOperate('/system/roles', 'delete')) return
    busy.value = true
    try {
        await deleteRole(role)
        await load()
        emit('capabilities-changed')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(load)
</script>

<style scoped src="./role-list.css"></style>
