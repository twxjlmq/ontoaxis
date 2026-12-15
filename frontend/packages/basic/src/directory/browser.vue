<template>
    <el-form
        class="ont-dialog-form"
        :class="{ 'directory-list': usage === 'directory' }"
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
import {
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElTreeSelect,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchMemberCandidates } from '../role/api'
import { useDepartmentTree } from '../role/use-department-tree'
const props = defineProps<{ usage: 'member' | 'directory'; busy?: boolean }>()
const candidates =
    defineModel<Awaited<ReturnType<typeof fetchMemberCandidates>>>()
const searching = defineModel<boolean>('searching', { default: false })
const emit = defineEmits<{ issuerChange: [] }>()
const departmentId = ref<string>(),
    page = ref(1),
    candidateError = ref(''),
    q = ref('')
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

onMounted(() => loadCandidates(1))
</script>
<style scoped>
.directory-list :deep(.ont-form-grid) {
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
