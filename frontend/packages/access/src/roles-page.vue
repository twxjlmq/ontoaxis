<template>
    <section>
        <h2>角色管理</h2>
        <el-form
            inline
            @submit.prevent="search"
            ><el-form-item label="搜索角色"
                ><el-input
                    v-model="q"
                    clearable
                    @keyup.enter="search" /></el-form-item
            ><el-button
                :loading="loading"
                @click="search"
                >搜索</el-button
            ><el-button
                type="primary"
                :disabled="loading || busy"
                @click="
                    () => {
                        editing = null
                        showEditor = true
                    }
                "
                >新增角色</el-button
            ></el-form
        >
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false"
        /><el-button
            v-if="error"
            @click="load"
            >重试</el-button
        >
        <p
            v-if="loading"
            role="status"
        >
            正在加载角色…
        </p>
        <el-table
            v-else
            :data="roles"
            empty-text="暂无角色"
            ><el-table-column
                prop="code"
                label="编码"
            /><el-table-column
                prop="name"
                label="名称"
            /><el-table-column label="状态"
                ><template #default="scope"
                    >{{ role(scope.row).enabled ? '启用' : '停用'
                    }}{{ role(scope.row).builtin ? ' · 内置' : '' }}</template
                ></el-table-column
            ><el-table-column
                label="操作"
                min-width="270"
                ><template #default="scope"
                    ><el-button
                        :disabled="role(scope.row).builtin || busy"
                        @click="
                            () => {
                                editing = role(scope.row)
                                showEditor = true
                            }
                        "
                        >编辑</el-button
                    ><el-button @click="authorizing = role(scope.row)"
                        >授权</el-button
                    ><el-button @click="memberRole = role(scope.row)"
                        >成员</el-button
                    ><el-button
                        type="danger"
                        :disabled="role(scope.row).builtin || busy"
                        @click="remove(role(scope.row))"
                        >删除</el-button
                    ></template
                ></el-table-column
            ></el-table
        >
        <el-pagination
            v-model:current-page="page"
            :total="total"
            :page-size="20"
            layout="prev, pager, next, total"
            @current-change="load"
        />
        <role-editor
            v-if="showEditor"
            :role="editing"
            @close="showEditor = false"
            @saved="
                () => {
                    showEditor = false
                    load()
                    emit('capabilities-changed')
                }
            "
        />
        <role-authorization
            v-if="authorizing"
            :role="authorizing"
            @close="authorizing = null"
            @saved="
                () => {
                    authorizing = null
                    load()
                    $emit('capabilities-changed')
                }
            "
        />
        <role-members
            v-if="memberRole"
            :role="memberRole"
            @close="
                () => {
                    memberRole = null
                    load()
                }
            "
            @changed="$emit('capabilities-changed')"
        />
    </section>
</template>
<script lang="ts" setup>
import { role } from './api/management'
import { ref, onMounted } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElInput,
    ElButton,
    ElAlert,
    ElTable,
    ElTableColumn,
    ElPagination,
    ElMessageBox,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/kernel'
import { fetchRoles, deleteRole, type Role } from './api/management'
import RoleEditor from './role-editor.vue'
import RoleAuthorization from './role-authorization.vue'
import RoleMembers from './role-members.vue'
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
function search() {
    page.value = 1
    load()
}
async function remove(role: Role) {
    try {
        await ElMessageBox.confirm(`确认删除角色“${role.name}”？`, '删除角色', {
            type: 'warning',
            confirmButtonText: '确定',
            cancelButtonText: '取消',
        })
    } catch {
        return
    }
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
