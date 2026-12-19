<template>
    <ont-list-page
        title="MCP 动作确认"
        description="核对通过个人访问令牌发起的动作。请求 10 分钟后失效，需要审批的动作仍会进入审批流程。"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <el-button
                :loading="loading"
                @click="load(page)">
                <template #icon><ont-icon name="lucide:refresh-cw" /></template>
                刷新
            </el-button>
        </template>
        <ont-data-table
            :data="items"
            empty-text="没有待确认的动作">
            <column
                label="动作"
                min-width="175"
                show-overflow-tooltip>
                <template #default="{ row }">
                    {{ row.name }} · V{{ row.version }}
                </template>
            </column>
            <column
                label="变更"
                min-width="116">
                <template #default="{ row }">
                    {{ effects[row.effect] }}
                </template>
            </column>
            <column
                label="确认后"
                min-width="120">
                <template #default="{ row }">
                    {{ row.approvalRequired ? '提交审批' : '执行动作' }}
                </template>
            </column>
            <column
                label="发起时间"
                min-width="175">
                <template #default="{ row }">
                    {{ time(row.createdAt) }}
                </template>
            </column>
            <column
                label="截止时间"
                min-width="175">
                <template #default="{ row }">
                    {{ time(row.expiresAt) }}
                </template>
            </column>
            <column
                fixed="right"
                label="操作"
                width="122">
                <template #default="{ row }">
                    <el-button
                        type="primary"
                        link
                        @click="open(row.id)">
                        核对变更
                    </el-button>
                </template>
            </column>
        </ont-data-table>
        <template #overlays>
            <ont-management-dialog
                v-if="selected"
                title="核对 MCP 动作"
                description="请核对发起来源与全部变更。若不是本人授权的请求，请拒绝并撤销相关令牌。"
                :busy="busy"
                width="min(780px,96vw)"
                @close="close">
                <el-alert
                    v-if="issue"
                    type="error"
                    :title="issue"
                    :closable="false" />
                <p v-if="!detail && !checking && entry">
                    {{ entry.name }} · V{{ entry.version }} ·
                    {{ effects[entry.effect] }} · 截止
                    {{ time(entry.expiresAt) }}
                </p>
                <el-skeleton
                    v-if="checking"
                    animated />
                <template v-else-if="detail && entry">
                    <el-alert
                        :type="entry.effect === 'DELETE' ? 'error' : 'warning'"
                        :closable="false"
                        :title="
                            entry.name +
                            ' · V' +
                            entry.version +
                            ' · ' +
                            effects[entry.effect]
                        "
                        :description="
                            entry.approvalRequired
                                ? '确认后重新校验操作和属性权限并提交审批，审批通过后执行。'
                                : '确认后重新校验操作和属性权限，校验通过后立即执行，可能无法撤销。'
                        " />
                    <el-descriptions
                        :column="1"
                        border>
                        <el-descriptions-item label="令牌标识">
                            {{ entry.credentialId }}
                        </el-descriptions-item>
                        <el-descriptions-item label="截止时间">
                            {{ time(entry.expiresAt) }}
                        </el-descriptions-item>
                        <el-descriptions-item
                            v-if="detail.request.objectId"
                            label="来源对象">
                            {{ detail.request.objectId }} · V{{
                                detail.request.objectVersion
                            }}
                        </el-descriptions-item>
                        <el-descriptions-item
                            v-if="detail.request.targetId"
                            label="目标对象">
                            {{ detail.request.targetId }} · V{{
                                detail.request.targetVersion
                            }}
                        </el-descriptions-item>
                        <el-descriptions-item
                            v-if="detail.request.linkId"
                            label="关联">
                            {{ detail.request.linkId }} · V{{
                                detail.request.linkVersion
                            }}
                        </el-descriptions-item>
                        <el-descriptions-item
                            v-for="(v, k) in detail.request.values"
                            :key="k"
                            :label="'参数 · ' + k">
                            <span>{{ v }}</span>
                        </el-descriptions-item>
                    </el-descriptions>
                    <ont-data-table
                        v-if="changes.length"
                        :data="changes"
                        max-height="245"
                        size="small">
                        <change-column
                            label="属性"
                            prop="key" />
                        <change-column
                            label="当前值"
                            prop="before" />
                        <change-column
                            label="变更后"
                            prop="after" />
                    </ont-data-table>
                    <el-alert
                        v-if="expired"
                        title="请求已过期，请关闭并刷新。"
                        type="warning"
                        :closable="false" />
                </template>
                <template #footer>
                    <el-button
                        :disabled="busy"
                        @click="close">
                        关闭
                    </el-button>
                    <el-button
                        v-if="entry"
                        type="danger"
                        plain
                        :disabled="
                            checking || busy || expired || outcomeUnknown
                        "
                        @click="submit('reject')">
                        拒绝请求
                    </el-button>
                    <el-button
                        v-if="detail"
                        type="primary"
                        :disabled="busy || expired || outcomeUnknown"
                        @click="submit('confirm')">
                        {{
                            entry?.approvalRequired
                                ? '确认并提交审批'
                                : '确认执行'
                        }}
                    </el-button>
                </template>
            </ont-management-dialog>
        </template>
    </ont-list-page>
</template>
<script setup lang="ts">
import { ref, computed, watch, onMounted, onScopeDispose } from 'vue'
import {
    ElTableColumn,
    ElAlert,
    ElButton,
    ElSkeleton,
    ElDescriptions,
    ElDescriptionsItem,
    ElMessage,
} from 'element-plus'
import {
    OntListPage,
    OntDataTable,
    OntIcon,
    OntManagementDialog,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { pending, inspect, decide, type Confirmation, type Detail } from './api'
const { id } = defineProps<{ id: string }>()
const Column = ElTableColumn<Confirmation>
const ChangeColumn = ElTableColumn<{
    key: string
    before: string
    after: string
}>
const effects: Record<string, string> = {
    EDIT: '编辑对象',
    CREATE: '创建对象',
    DELETE: '删除对象',
    LINK: '建立关联',
    UNLINK: '解除关联',
}
const statuses: Record<string, string> = {
    PENDING: '已提交审批',
    REJECTED: '已拒绝请求',
    SUCCEEDED: '动作执行成功',
    FAILED: '动作执行失败',
    EXPIRED: '请求已过期',
}
const time = (s: string) => new Date(s).toLocaleString('zh-CN')
const page = ref(1),
    total = ref(0),
    items = ref<Confirmation[]>([]),
    loading = ref(false),
    error = ref('')
const selected = ref(''),
    detail = ref<Detail>(),
    issue = ref(''),
    checking = ref(false),
    busy = ref(false),
    outcomeUnknown = ref(false)
const now = ref(Date.now())
const entry = computed(
    () =>
        detail.value?.confirmation ??
        items.value.find((item) => item.id === selected.value)
)
const expired = computed(
    () => !entry.value || !(Date.parse(entry.value.expiresAt) > now.value)
)
const changes = computed(() => {
    if (!detail.value) return []
    const { before, after } = detail.value.preview
    return [...new Set([...Object.keys(before), ...Object.keys(after)])].map(
        (key) => ({
            key,
            before: Object.hasOwn(before, key) ? before[key] : '—',
            after: Object.hasOwn(after, key) ? after[key] : '—',
        })
    )
})
let request: AbortController | undefined, preview: AbortController | undefined
async function load(target: number) {
    request?.abort()
    const { signal } = (request = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const result = await pending(target, signal)
        if (signal.aborted) return
        if (target > 1 && !result.items.length) {
            void load(1)
            return
        }
        page.value = target
        items.value = result.items
        total.value = result.total
    } catch (e) {
        if (!signal.aborted) {
            items.value = []
            error.value = failureMessage(e)
        }
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
function close() {
    if (busy.value) return
    preview?.abort()
    detail.value = undefined
    selected.value = ''
    issue.value = ''
    outcomeUnknown.value = false
}
async function open(key: string) {
    if (busy.value) return
    close()
    if (!key || !/^[a-zA-Z0-9_-]{1,100}$/.test(key)) return
    selected.value = key
    const { signal } = (preview = new AbortController())
    checking.value = true
    try {
        const result = await inspect(key, signal)
        if (!signal.aborted) detail.value = result
    } catch (e) {
        if (!signal.aborted)
            issue.value = '暂时无法预检此动作。' + failureMessage(e)
    } finally {
        if (!signal.aborted) checking.value = false
    }
}
async function submit(action: 'confirm' | 'reject') {
    if (
        !entry.value ||
        busy.value ||
        checking.value ||
        expired.value ||
        outcomeUnknown.value ||
        (action === 'confirm' && !detail.value)
    )
        return
    busy.value = true
    try {
        const { status } = await decide(entry.value.id, action)
        ElMessage({
            type:
                status === 'FAILED' || status === 'EXPIRED' ? 'error' : 'info',
            message: statuses[status] ?? '请求已处理，请查看动作记录。',
        })
        busy.value = false
        close()
        void load(page.value)
    } catch {
        outcomeUnknown.value = true
        issue.value = '未取得处理结果，请关闭并刷新列表，核对动作记录后再操作。'
    } finally {
        busy.value = false
    }
}
const timer = window.setInterval(() => {
    now.value = Date.now()
}, 1000)
watch(() => id, open, { immediate: true })
onMounted(() => load(1))
onScopeDispose(() => {
    request?.abort()
    preview?.abort()
    window.clearInterval(timer)
})
</script>
<style scoped>
.el-descriptions {
    margin: 14px 0;
    overflow-wrap: anywhere;
}
span {
    white-space: pre-wrap;
}
</style>
