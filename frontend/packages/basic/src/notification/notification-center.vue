<template>
    <el-badge
        :value="unread"
        :max="99"
        :hidden="!unread">
        <el-button
            text
            circle
            :aria-label="unread ? `站内消息，${unread} 条未读` : '站内消息'"
            title="站内消息"
            @click="openInbox">
            <template #icon><ont-icon name="lucide:bell" /></template>
        </el-button>
    </el-badge>
    <el-drawer
        v-model="open"
        title="站内消息"
        size="min(100%, 460px)"
        append-to-body
        destroy-on-close
        @close="reset">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            show-icon
            :closable="false" />
        <el-space
            v-if="view === 'list'"
            direction="vertical"
            fill
            class="inbox-panel">
            <div class="inbox-tools">
                <el-radio-group
                    v-model="unreadOnly"
                    aria-label="筛选站内消息"
                    :disabled="busy"
                    @change="changePage(1)">
                    <el-radio-button :value="false">全部</el-radio-button>
                    <el-radio-button :value="true">未读</el-radio-button>
                </el-radio-group>
                <el-button
                    text
                    circle
                    aria-label="刷新消息"
                    title="刷新消息"
                    :disabled="busy"
                    @click="loadList">
                    <template #icon>
                        <ont-icon name="lucide:refresh-cw" />
                    </template>
                </el-button>
                <el-button
                    text
                    circle
                    aria-label="通知偏好"
                    title="通知偏好"
                    :disabled="busy"
                    @click="editPreferences">
                    <template #icon>
                        <ont-icon name="lucide:settings-2" />
                    </template>
                </el-button>
            </div>
            <el-button
                text
                :disabled="!unread || busy"
                @click="markAll">
                <template #icon>
                    <ont-icon name="lucide:check-check" />
                </template>
                全部标为已读
            </el-button>
            <el-skeleton
                v-if="busy && !items.length"
                :rows="3"
                animated />
            <el-empty
                v-else-if="!items.length && !error"
                :description="unreadOnly ? '没有未读消息' : '暂无站内消息'" />
            <el-card
                v-for="item in items"
                :key="item.id"
                shadow="never">
                <el-button
                    link
                    :type="item.read ? 'info' : 'primary'"
                    :disabled="busy"
                    @click="showMessage(item.id)">
                    <template #icon>
                        <ont-icon
                            :name="
                                item.read ? 'lucide:mail-open' : 'lucide:mail'
                            " />
                    </template>
                    {{ item.title }}
                </el-button>
                <small>
                    {{ formatTime(item.sentAt) }} ·
                    {{ item.read ? '已读' : '未读' }}
                </small>
            </el-card>
            <el-pagination
                v-if="total > pageSize"
                :current-page="page"
                :page-size="pageSize"
                :total="total"
                layout="prev, pager, next"
                :disabled="busy"
                @current-change="changePage" />
        </el-space>
        <template v-else>
            <el-button
                text
                :disabled="busy"
                @click="back">
                <template #icon><ont-icon name="lucide:arrow-left" /></template>
                返回消息列表
            </el-button>
            <el-card
                v-if="view === 'detail' && detail"
                shadow="never">
                <template #header>{{ detail.title }}</template>
                <small>{{ formatTime(detail.sentAt) }}</small>
                <p>{{ detail.content }}</p>
                <el-button
                    v-if="detail.personalToken"
                    :disabled="busy"
                    @click="openTokens">
                    <template #icon>
                        <ont-icon name="lucide:key-round" />
                    </template>
                    查看个人令牌
                </el-button>
            </el-card>
            <el-form
                v-if="view === 'preferences'"
                label-position="left"
                label-width="auto">
                <h3>通知偏好</h3>
                <el-form-item label="角色变动">
                    <el-switch
                        v-model="preferences.roles"
                        aria-label="角色变动" />
                </el-form-item>
                <el-form-item label="个人令牌变动">
                    <el-switch
                        v-model="preferences.tokens"
                        aria-label="个人令牌变动" />
                </el-form-item>
                <el-form-item label="自动化通知">
                    <el-switch
                        v-model="preferences.automation"
                        aria-label="自动化通知" />
                </el-form-item>
                <el-button
                    type="primary"
                    :loading="busy"
                    @click="save">
                    <template #icon><ont-icon name="lucide:check" /></template>
                    保存偏好
                </el-button>
            </el-form>
        </template>
    </el-drawer>
</template>
<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref } from 'vue'
import {
    ElAlert,
    ElBadge,
    ElButton,
    ElCard,
    ElDrawer,
    ElEmpty,
    ElForm,
    ElFormItem,
    ElMessage,
    ElPagination,
    ElRadioButton,
    ElRadioGroup,
    ElSkeleton,
    ElSpace,
    ElSwitch,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import {
    fetchMessages,
    fetchPreferences,
    fetchUnreadCount,
    readAllMessages,
    readMessage,
    savePreferences,
    type InboxMessage,
} from './api'

const emit = defineEmits<{ openTokens: [] }>()
const open = ref(false)
const view = ref<'list' | 'detail' | 'preferences'>('list')
const unread = ref(0)
const unreadOnly = ref(false)
const page = ref(1)
const pageSize = 10
const items = ref<InboxMessage[]>([])
const total = ref(0)
const busy = ref(false)
const error = ref('')
const detail = ref<InboxMessage>()
const preferences = ref({ roles: true, tokens: true, automation: true })
const formatter = new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'short',
})
const formatTime = (value: string) => formatter.format(new Date(value))
let generation = 0
let countVersion = 0
let timer: number

async function refreshCount() {
    const version = ++countVersion
    try {
        const count = await fetchUnreadCount()
        if (version === countVersion) unread.value = count
    } catch {
        if (version === countVersion) unread.value = 0
    }
}
function refreshIfVisible() {
    if (!document.hidden) void refreshCount()
}
onMounted(() => {
    refreshIfVisible()
    document.addEventListener('visibilitychange', refreshIfVisible)
    timer = window.setInterval(refreshIfVisible, 60000)
})
onBeforeUnmount(() => {
    reset()
    countVersion++
    window.clearInterval(timer)
    document.removeEventListener('visibilitychange', refreshIfVisible)
})
function reset() {
    generation++
    busy.value = false
    error.value = ''
    detail.value = undefined
    items.value = []
}
async function perform(work: (current: () => boolean) => Promise<void>) {
    const version = ++generation
    const current = () => open.value && version === generation
    busy.value = true
    error.value = ''
    try {
        await work(current)
    } catch (cause) {
        if (current())
            error.value =
                cause instanceof HttpError && cause.status === 404
                    ? '消息已不可见，请刷新消息列表。'
                    : failureMessage(cause)
    } finally {
        if (current()) busy.value = false
    }
}
async function loadList() {
    return perform(async (current) => {
        items.value = []
        const result = await fetchMessages(
            page.value,
            pageSize,
            unreadOnly.value
        )
        if (!current()) return
        const last = Math.max(1, Math.ceil(result.total / pageSize))
        if (page.value > last) {
            page.value = last
            await loadList()
            return
        }
        items.value = result.items
        total.value = result.total
        await refreshCount()
    })
}
function openInbox() {
    open.value = true
    unreadOnly.value = false
    changePage(1)
}
function changePage(value: number) {
    page.value = value
    back()
}
function back() {
    view.value = 'list'
    detail.value = undefined
    void loadList()
}
function showMessage(id: string) {
    void perform(async (current) => {
        const message = await readMessage(id)
        if (!current()) return
        detail.value = message
        view.value = 'detail'
        await refreshCount()
    })
}
function openTokens() {
    const id = detail.value?.id
    if (!id) return
    void perform(async (current) => {
        const message = await readMessage(id)
        if (current() && message.personalToken) {
            open.value = false
            emit('openTokens')
        }
    })
}
function markAll() {
    void perform(async (current) => {
        await readAllMessages()
        if (current()) changePage(1)
    })
}
function editPreferences() {
    void perform(async (current) => {
        const value = await fetchPreferences()
        if (current()) {
            preferences.value = value
            view.value = 'preferences'
        }
    })
}
function save() {
    void perform(async (current) => {
        await savePreferences(preferences.value)
        if (current()) {
            ElMessage.success('通知偏好已保存')
            back()
        }
    })
}
</script>
<style scoped>
.inbox-panel {
    width: 100%;
}
.inbox-tools {
    display: flex;
    align-items: center;
}
.inbox-tools .el-radio-group {
    margin-inline-end: auto;
}
small {
    display: block;
    margin-block: 4px;
    color: var(--el-text-color-secondary);
}
</style>
