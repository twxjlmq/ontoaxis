<template>
    <div
        :class="{ 'directory-list': usage === 'directory' }"
        class="directory-search">
        <ont-list-search
            v-model="filters"
            :fields="fields"
            :loading="searching"
            :disabled="busy"
            @search="search"
            v-slot="{ field, filters: values }">
            <el-input
                v-if="field === 'query'"
                v-model="values.query"
                maxlength="128"
                aria-label="全局搜索"
                placeholder="输入姓名或用户名"
                :disabled="busy"
                clearable
                @input="values.departmentId = undefined" />
            <el-tree-select
                v-else
                :key="treeVersion"
                v-model="values.departmentId"
                :props="treeProps"
                node-key="id"
                lazy
                check-strictly
                clearable
                :load="loadDepartmentNodes"
                :disabled="busy"
                aria-label="筛选部门"
                placeholder="筛选部门"
                @change="values.query = ''" />
        </ont-list-search>
        <p
            v-if="departmentError"
            role="alert">
            {{ departmentError }}
            <el-button @click="retryTree">
                <template #icon><ont-icon name="lucide:rotate-cw" /></template>
                重试部门目录
            </el-button>
        </p>
    </div>
    <el-form
        class="ont-dialog-form"
        label-position="top"
        @submit.prevent>
        <slot :users="candidates?.users ?? []" />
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
        v-else-if="usage === 'member' && candidates && !candidates.users.length"
        class="ont-field-help">
        {{ departmentId ? '该部门及下级部门暂无成员。' : '没有匹配的用户。' }}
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
</template>
<script lang="ts" setup>
import { onMounted, ref } from 'vue'
import { ElButton, ElForm, ElInput, ElTreeSelect } from 'element-plus'
import { OntIcon, OntListSearch } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchMemberCandidates } from '../role/api'
import { useDepartmentTree } from '../role/use-department-tree'
const props = defineProps<{ usage: 'member' | 'directory'; busy?: boolean }>()
const candidates =
    defineModel<Awaited<ReturnType<typeof fetchMemberCandidates>>>()
const searching = defineModel<boolean>('searching', { default: false })
const emit = defineEmits<{ issuerChange: [] }>()
const fields = [
    { key: 'query', label: '全局搜索' },
    { key: 'departmentId', label: '筛选部门' },
] as const
const filters = ref({
    query: '',
    departmentId: undefined as string | undefined,
})
const departmentId = ref<string>(),
    page = ref(1),
    candidateError = ref('')
const {
    departmentError,
    treeVersion,
    treeProps,
    loadDepartmentNodes,
    retryDepartments,
} = useDepartmentTree(props.usage)

let issuer = ''
let searchSequence = 0
let query = ''
function retryTree() {
    filters.value.departmentId = undefined
    retryDepartments()
}
function search() {
    departmentId.value = filters.value.departmentId
    query = filters.value.query.trim()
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
            departmentId.value,
            props.usage
        )
        if (sequence !== searchSequence) return
        // 主体标识仅在同一签发者下唯一。
        if (issuer && issuer !== found.issuer) emit('issuerChange')
        issuer = found.issuer
        candidates.value = found
    } catch (e) {
        if (sequence === searchSequence)
            candidateError.value = `用户目录不可用：${failureMessage(e)}`
    } finally {
        if (sequence === searchSequence) searching.value = false
    }
}

defineExpose({ refresh: () => loadCandidates(page.value) })
onMounted(() => loadCandidates(1))
</script>
<style scoped>
.directory-search {
    margin-bottom: 18px;
}
.directory-list {
    padding: 16px 20px 0;
}
.directory-list ~ .ont-member-pages,
.directory-list ~ p {
    padding: 0 20px 16px;
}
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
</style>
