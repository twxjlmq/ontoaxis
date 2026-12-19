<template>
    <section class="ont-views">
        <div class="ont-heading">
            <el-button
                text
                :aria-expanded="open"
                @click="toggle">
                <ont-icon
                    :name="
                        open ? 'lucide:chevron-down' : 'lucide:chevron-right'
                    " />
                服务端视图
            </el-button>
            <el-button
                v-if="open"
                text
                aria-label="刷新服务端视图"
                :disabled="busy"
                @click="load()">
                <ont-icon name="lucide:refresh-cw" />
            </el-button>
            <el-button
                v-if="write"
                text
                type="primary"
                :disabled="busy || !workflow.visible.value.size"
                @click="edit('create')">
                新建视图
            </el-button>
        </div>
        <template v-if="open">
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false" />
            <el-skeleton
                v-if="busy"
                animated
                :rows="2" />
            <small v-else-if="!rows.length && !error">
                {{ page > 1 ? '没有更多视图' : '还没有个人或共享视图' }}
            </small>
            <article
                v-for="row in rows"
                :key="row.id">
                <button
                    class="ont-name"
                    :disabled="busy || !row.layout"
                    @click="show(row)">
                    {{ row.title }} · V{{ row.version }}
                </button>
                <small>
                    {{
                        !row.layout
                            ? '当前资源权限不足'
                            : row.owned
                              ? row.recipient
                                  ? '共享给 ' + row.recipient
                                  : '仅本人'
                              : '来自 ' + row.creator + ' · 只读'
                    }}
                </small>
                <div
                    v-if="row.owned"
                    class="ont-tools">
                    <el-button
                        link
                        :disabled="busy"
                        @click="versions(row)">
                        历史版本
                    </el-button>
                    <template v-if="write">
                        <el-button
                            link
                            :disabled="
                                busy ||
                                !workflow.visible.value.size ||
                                !row.layout
                            "
                            @click="edit('update', row)">
                            保存新版
                        </el-button>
                        <el-button
                            link
                            :disabled="busy || !row.layout"
                            @click="edit('share', row)">
                            共享
                        </el-button>
                        <el-button
                            link
                            type="danger"
                            :disabled="busy"
                            @click="edit('delete', row)">
                            删除
                        </el-button>
                    </template>
                </div>
            </article>
            <div
                v-if="page > 1 || rows.length === 20"
                class="ont-tools">
                <el-button
                    link
                    :disabled="page === 1 || busy"
                    @click="load(undefined, 'current', page - 1)">
                    上一页
                </el-button>
                <small>第 {{ page }} 页</small>
                <el-button
                    link
                    :disabled="rows.length < 20 || busy"
                    @click="load(undefined, 'current', page + 1)">
                    下一页
                </el-button>
            </div>
        </template>
    </section>
    <ont-management-dialog
        v-if="history"
        title="视图历史版本"
        width="min(94vw,530px)"
        @close="closeHistory">
        <small v-if="!history.length">没有更多历史版本</small>
        <article
            v-for="row in history"
            :key="row.version">
            <div class="ont-tools">
                <button
                    class="ont-name"
                    :disabled="busy || !row.layout"
                    @click="show(row, true)">
                    {{ row.title }} · V{{ row.version }}
                </button>
                <small>
                    {{ new Date(row.createdAt).toLocaleString('zh-CN') }}
                </small>
                <el-button
                    v-if="
                        write &&
                        current?.layout &&
                        row.layout &&
                        row.version !== current.version
                    "
                    link
                    type="primary"
                    :disabled="busy"
                    @click="edit('restore', current, row)">
                    恢复为新版
                </el-button>
            </div>
        </article>
        <template
            #footer
            v-if="historyPage > 1 || history.length === 20">
            <el-button
                :disabled="historyPage === 1 || busy"
                @click="load(current, 'versions', historyPage - 1)">
                上一页
            </el-button>
            <small>第 {{ historyPage }} 页</small>
            <el-button
                :disabled="history.length < 20 || busy"
                @click="load(current, 'versions', historyPage + 1)">
                下一页
            </el-button>
        </template>
    </ont-management-dialog>
    <ont-management-dialog
        v-if="operation"
        :title="titles[operation]"
        width="min(94vw,480px)"
        @close="cancel">
        <el-form
            label-position="top"
            :disabled="saving"
            @submit.prevent>
            <el-form-item
                v-if="operation === 'create' || operation === 'update'"
                label="视图名称">
                <el-input
                    v-model="title"
                    aria-label="视图名称"
                    maxlength="50"
                    show-word-limit />
            </el-form-item>
            <p v-if="operation === 'delete'">
                删除「{{ title }}」及历史版本？共享用户将无法再打开。
            </p>
            <p v-else-if="operation === 'restore'">
                将 V{{ source?.version }}
                的布局和标题恢复为新版，保留当前共享设置。
            </p>
            <template v-else-if="operation === 'share'">
                <p>
                    共享「{{
                        title
                    }}」的最新保存版本。同一身份源的用户需要能查看全部资源才能打开。清空接收人将撤回共享。
                </p>
                <el-form-item label="只读接收人">
                    <el-select
                        v-if="can('system:directory:read') && !manual"
                        v-model="recipient"
                        aria-label="搜索接收人"
                        filterable
                        remote
                        clearable
                        :remote-method="search"
                        :loading="searching"
                        placeholder="按姓名或账号搜索">
                        <el-option
                            v-for="user in users"
                            :key="user.id"
                            :value="user.id"
                            :disabled="!user.enabled"
                            :label="
                                (user.displayName || user.username) +
                                ' · ' +
                                user.username
                            " />
                    </el-select>
                    <el-input
                        v-else
                        v-model="recipient"
                        aria-label="接收人主体标识"
                        maxlength="255"
                        clearable
                        placeholder="输入主体标识（subject）" />
                </el-form-item>
                <el-button
                    v-if="can('system:directory:read')"
                    link
                    @click="manual = !manual">
                    {{ manual ? '搜索用户' : '手工输入主体标识' }}
                </el-button>
                <el-button
                    v-if="base?.recipient"
                    link
                    type="danger"
                    @click="recipient = ''">
                    撤回共享
                </el-button>
            </template>
            <p v-else>
                保存当前画布的资源位置、配色、缩放和批注。请勿填写敏感内容。
            </p>
            <el-alert
                v-if="recipient && operation !== 'delete'"
                :title="'保存后此版本将共享给 ' + recipient"
                type="warning"
                :closable="false" />
            <el-alert
                v-if="failure"
                :title="failure"
                type="error"
                :closable="false" />
        </el-form>
        <template #footer>
            <el-button
                :disabled="saving"
                @click="cancel">
                取消
            </el-button>
            <el-button
                :loading="saving"
                :disabled="!valid"
                :type="operation === 'delete' ? 'danger' : 'primary'"
                @click="submit">
                {{
                    operation === 'delete'
                        ? '确认删除'
                        : operation === 'share' && !recipient
                          ? '确认撤回'
                          : '确认保存'
                }}
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose } from 'vue'
import {
    ElAlert,
    ElButton,
    ElSkeleton,
    ElInput,
    ElSelect,
    ElOption,
    ElForm,
    ElFormItem,
    ElMessage,
} from 'element-plus'
import { OntIcon, OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { failureMessage, type DirectoryUser } from '@ontoaxis/web'
import { fetchMemberCandidates } from '@ontoaxis/basic'
import { type View, readViews, saveView, deleteView } from './lineage-views'
import type { Workflow } from './use-workflow'

const { workflow } = defineProps<{ workflow: Workflow }>()
const { can } = usePermissions()
const write = computed(() => can('lineage:view:write'))
const page = ref(1),
    historyPage = ref(1),
    current = shallowRef<View>()
const rows = shallowRef<View[]>([]),
    history = shallowRef<View[]>()
const busy = ref(false),
    open = ref(false),
    error = ref('')
let request: AbortController | undefined
let searchId = 0
let disposed = false
onScopeDispose(() => {
    disposed = true
    request?.abort()
    searchId++
})

function toggle() {
    open.value = !open.value
    if (open.value) void load()
    else {
        request?.abort()
        busy.value = false
        rows.value = []
    }
}
async function load(
    row?: View,
    action: 'current' | 'older' | 'versions' = 'current',
    next = 1
) {
    request?.abort()
    const { signal } = (request = new AbortController())
    error.value = ''
    busy.value = true
    try {
        const result = await readViews(
            workflow.source.value,
            signal,
            next,
            action !== 'current' ? row?.id : ''
        )
        if (signal.aborted) return
        if (action === 'versions') {
            const list = result
                .filter((item) => item.owned && item.id === row?.id)
                .sort((a, b) => b.version - a.version)
            if (!list.length && next === 1) throw new Error('Missing view')
            historyPage.value = next
            if (next === 1) current.value = list[0]
            history.value = list
            return
        }
        if (action === 'current') {
            rows.value = result
            page.value = next
        }
        if (!row) return
        history.value = undefined
        const fresh = result.find(
            (item) => item.id === row.id && item.version === row.version
        )
        if (!fresh?.layout) {
            error.value = '视图已变更或无权打开，请重新读取。'
            return
        }
        workflow.showFrame(fresh.layout)
    } catch (e) {
        if (signal.aborted) return
        rows.value = []
        history.value = undefined
        error.value = failureMessage(e)
    } finally {
        if (!signal.aborted) busy.value = false
    }
}
function show(row: View, older = false) {
    void load(
        row,
        older ? 'older' : 'current',
        older ? historyPage.value : page.value
    )
}
function closeHistory() {
    request?.abort()
    history.value = undefined
    busy.value = false
}
function versions(row: View) {
    void load(row, 'versions')
}
const titles = {
    create: '新建视图',
    update: '保存为新版本',
    share: '共享视图',
    restore: '恢复为新版',
    delete: '删除视图',
}
const operation = ref<keyof typeof titles>()
const base = shallowRef<View>(),
    source = shallowRef<View>()
const title = ref(''),
    recipient = ref(''),
    manual = ref(false)
const saving = ref(false),
    failure = ref(''),
    searching = ref(false)
const users = shallowRef<DirectoryUser[]>([])
const valid = computed(
    () =>
        write.value &&
        !!title.value.trim() &&
        (operation.value !== 'share' ||
            (recipient.value?.trim() ?? '') !== base.value?.recipient)
)
function edit(action: keyof typeof titles, row?: View, old?: View) {
    if (!write.value || row?.owned === false) return
    base.value = row
    source.value = old ?? row
    title.value = source.value?.title ?? ''
    recipient.value = row?.recipient ?? ''
    operation.value = action
    manual.value = false
    users.value = []
    failure.value = ''
    searching.value = false
    history.value = undefined
}
function cancel() {
    if (saving.value) return
    searchId++
    operation.value = undefined
}
async function search(q: string) {
    const serial = ++searchId
    searching.value = true
    failure.value = ''
    try {
        const response = await fetchMemberCandidates(
            q,
            1,
            undefined,
            'directory'
        )
        if (searchId === serial) users.value = response.users
    } catch (e) {
        if (searchId === serial) failure.value = failureMessage(e)
    } finally {
        if (searchId === serial) searching.value = false
    }
}
async function submit() {
    if (!valid.value || !operation.value || saving.value) return
    saving.value = true
    failure.value = ''
    searchId++
    try {
        if (operation.value === 'delete' && base.value)
            await deleteView(base.value)
        else {
            const state = ['share', 'restore'].includes(operation.value)
                ? source.value?.layout
                : {
                      ...workflow.board.value,
                      viewport: workflow.canvas.value?.viewport(),
                  }
            if (!state?.entries.length) {
                failure.value = '没有可保存的节点。'
                return
            }
            await saveView(
                base.value,
                title.value.trim(),
                recipient.value?.trim() ?? '',
                state
            )
        }
        if (disposed) return
        ElMessage.success(
            operation.value === 'delete' ? '视图已删除' : '视图已保存'
        )
        operation.value = undefined
        open.value = true
        await load()
    } catch (e) {
        if (!disposed) failure.value = failureMessage(e)
    } finally {
        saving.value = false
    }
}
</script>
<style scoped>
.ont-views {
    padding: 8px 0 14px;
    margin-bottom: 14px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.ont-heading,
.ont-tools {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
}
.ont-heading .el-button {
    margin: 0;
    padding: 6px;
}
.ont-heading .el-button:first-child {
    margin-right: auto;
}
article {
    overflow-wrap: anywhere;
    padding: 10px 2px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
article:last-child {
    border-bottom: none;
}
small {
    display: block;
    color: var(--el-text-color-secondary);
    margin: 6px 0;
}
.ont-name {
    font: inherit;
    font-weight: 600;
    background: none;
    border: 0;
    color: var(--el-color-primary);
    padding: 0;
    cursor: pointer;
    text-align: left;
    overflow-wrap: anywhere;
}
.ont-name:disabled {
    color: var(--el-text-color-secondary);
    cursor: default;
}
.ont-tools .el-button {
    font-size: 13px;
    margin: 0;
}
</style>
