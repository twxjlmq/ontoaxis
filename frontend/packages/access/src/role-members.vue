<template>
    <el-dialog
        :model-value="true"
        :title="`角色成员 · ${role.name}`"
        width="min(94vw, 760px)"
        @close="$emit('close')"
    >
        <p>通过已登记身份选择成员。新用户首次尝试登录后可在此检索。</p>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false"
        />
        <el-button
            :disabled="busy"
            @click="load"
            >刷新成员</el-button
        >
        <p
            v-if="loading"
            role="status"
        >
            正在加载成员…
        </p>
        <el-table
            v-else
            :data="members"
            empty-text="暂无角色成员"
            ><el-table-column
                prop="username"
                label="用户名"
            /><el-table-column
                prop="issuer"
                label="身份来源"
            /><el-table-column
                prop="subject"
                label="身份标识"
                min-width="180"
            /><el-table-column label="操作"
                ><template #default="scope"
                    ><el-button
                        :disabled="busy"
                        @click="change(identity(scope.row), 'revoke')"
                        >撤销</el-button
                    ></template
                ></el-table-column
            ></el-table
        >
        <el-form
            label-position="top"
            @submit.prevent="search"
            ><el-form-item label="检索已登记身份"
                ><el-input
                    v-model="q"
                    placeholder="输入用户名检索"
                    @keyup.enter="search" /></el-form-item
            ><el-button
                :loading="searching"
                @click="search"
                >搜索身份</el-button
            ></el-form
        >
        <el-select
            v-model="selected"
            placeholder="选择检索结果"
            value-key="key"
            :disabled="searching || busy"
            style="width: 100%"
            ><el-option
                v-for="option in identities.map((identity) => ({
                    key: JSON.stringify([identity.issuer, identity.subject]),
                    identity,
                }))"
                :key="option.key"
                :label="
                    option.identity.username +
                    ' · ' +
                    option.identity.issuer +
                    ' · ' +
                    option.identity.subject
                "
                :value="option"
        /></el-select>
        <p v-if="searched && !identities.length">没有匹配的已登记身份。</p>
        <template #footer
            ><el-button
                :disabled="busy"
                @click="$emit('close')"
                >关闭</el-button
            ><el-button
                type="primary"
                :loading="busy"
                :disabled="!selected"
                @click="selected && change(selected.identity, 'assign')"
                >分配成员</el-button
            ></template
        >
    </el-dialog>
</template>
<script lang="ts" setup>
import { identity } from './api/management'
import { ref, onMounted } from 'vue'
import {
    ElDialog,
    ElAlert,
    ElButton,
    ElTable,
    ElTableColumn,
    ElForm,
    ElFormItem,
    ElInput,
    ElSelect,
    ElOption,
} from 'element-plus'
import { failureMessage } from '@ontoaxis/kernel'
import {
    fetchMembers,
    fetchIdentities,
    changeMember,
    type Role,
    type Identity,
} from './api/management'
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
        members.value = await fetchMembers(current.value.code)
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
    if (busy.value) return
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
