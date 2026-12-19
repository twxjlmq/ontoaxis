<template>
    <section class="ont-conversations">
        <aside>
            <header>
                <h2>AIP 助手</h2>
                <el-button
                    v-if="canOperate(path, 'create')"
                    type="primary"
                    :disabled="busy"
                    @click="newChat">
                    <template #icon><ont-icon name="lucide:plus" /></template>
                    新建会话
                </el-button>
            </header>
            <search-pane
                ref="sidebar"
                v-slot="{ row }"
                name="会话"
                :read="fetchSessions">
                <el-button
                    class="ont-session"
                    text
                    :disabled="busy"
                    :aria-pressed="row.id === selected"
                    :bg="row.id === selected"
                    :type="row.id === selected ? 'primary' : 'default'"
                    @click="open(row.id)">
                    {{ row.title }}
                    <small>{{ latestRecord(row).time }}</small>
                </el-button>
            </search-pane>
        </aside>
        <section class="ont-dialogue">
            <header v-if="chat">
                <h3>{{ chat.summary.title }}</h3>
                <chat-tools
                    v-if="canOperate(path, 'execute')"
                    :key="chat.summary.id"
                    :session="chat.summary.id"
                    :busy="busy" />
                <el-button
                    text
                    @click="inspect = true">
                    会话详情
                </el-button>
                <el-button
                    v-if="canOperate(path, 'delete')"
                    text
                    type="danger"
                    :disabled="busy"
                    @click="remove = true">
                    删除会话
                </el-button>
            </header>
            <el-alert
                v-if="error"
                :closable="false"
                type="error"
                :title="error">
                <el-button
                    v-if="selected"
                    link
                    :disabled="busy"
                    @click="open(selected)">
                    重新加载
                </el-button>
            </el-alert>
            <div
                v-if="loading"
                class="ont-intro">
                正在读取会话…
            </div>
            <template v-else-if="chat">
                <chat-thread
                    :messages="chat.messages"
                    :session="chat.summary.id"
                    :version="chat.summary.version"
                    :hint="hint"
                    :busy="asking"
                    @citation="citation" />
                <question-box
                    v-if="canAsk && chat.messages.length < 50"
                    :key="chat.summary.id"
                    :version="chat.summary.version"
                    :busy="busy"
                    @submit="submit" />
                <el-alert
                    v-else
                    :title="
                        canAsk
                            ? '已达到本次会话的轮数上限，请新建会话。'
                            : '当前没有可用的问答权限。'
                    "
                    type="info"
                    :closable="false" />
            </template>
            <div
                v-else-if="!error"
                class="ont-intro">
                <ont-icon name="lucide:messages-square" />
                <h3>
                    选择会话{{ canOperate(path, 'create') ? '或新建会话' : '' }}
                </h3>
                <p>{{ hint }}</p>
                <el-button
                    v-if="canOperate(path, 'create')"
                    type="primary"
                    @click="newChat">
                    开始对话
                </el-button>
            </div>
        </section>
        <action-suggestion
            v-if="suggestion && chat && canOperate(path, 'execute')"
            :session="chat.summary.id"
            :initial-action="suggestion.result"
            :message="{
                question: suggestion.question,
                answer: suggestion.result.answer,
                citations: suggestion.result.references.map((r) => ({
                    ...r,
                    title: suggestion?.titles[r.id] || r.id,
                    source: '',
                })),
            }"
            @close="suggestion = undefined" />
        <ont-management-dialog
            v-if="creating"
            title="新建会话"
            save-text="创建"
            :save-disabled="!title.trim()"
            :busy="busy"
            @close="creating = false"
            @save="create">
            <el-form
                label-position="top"
                @submit.prevent="create">
                <el-form-item
                    label="会话标题"
                    required>
                    <el-input
                        v-model="title"
                        placeholder="输入会话标题"
                        :maxlength="100" />
                </el-form-item>
            </el-form>
            <el-alert
                v-if="issue"
                type="error"
                :title="issue"
                :closable="false" />
        </ont-management-dialog>
        <ont-management-dialog
            v-if="remove && chat"
            title="删除会话"
            :description="chat.summary.title"
            save-text="确认删除"
            :busy="busy"
            @close="closeDelete"
            @save="erase">
            <el-alert
                type="warning"
                :closable="false"
                title="会话及问答记录将从列表中移除。" />
            <el-alert
                v-if="issue"
                type="error"
                :title="issue"
                :closable="false" />
        </ont-management-dialog>
        <ont-management-dialog
            v-if="inspect && chat"
            title="会话详情"
            :description="chat.summary.title"
            @close="inspect = false">
            {{ chat.messages.length }} 轮问答
            <ont-record-details :record="chat.summary" />
            <template #footer>
                <el-button @click="inspect = false">关闭</el-button>
            </template>
        </ont-management-dialog>
    </section>
</template>
<script lang="ts" setup>
import { computed, ref, shallowRef, onScopeDispose, onMounted } from 'vue'
import { ElButton, ElAlert, ElInput, ElForm, ElFormItem } from 'element-plus'
import {
    OntManagementDialog,
    OntIcon,
    OntRecordDetails,
    usePermissions,
    latestRecord,
} from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import {
    ask,
    createSession,
    deleteSession,
    fetchSessions,
    fetchConversation,
    path,
    type Ask,
    type Conversation,
} from './api'
import SearchPane from './search-pane.vue'
import ChatThread from './chat-thread.vue'
import QuestionBox from './question-box.vue'
import ChatTools from '../tools/chat-tools.vue'
import ActionSuggestion from '../tools/action-suggestion.vue'
import type { Handoff } from '../studio/run-api'
defineOptions({ name: 'AipChat', inheritAttrs: false })
const props = defineProps<{ handoff?: Handoff }>()
const suggestion = shallowRef<Handoff>()
const emit = defineEmits<{
    citation: [id: string, release: number]
    consumed: []
}>()
function citation(id: string, release: number) {
    emit('citation', id, release)
}
const { canOperate, can } = usePermissions()
const canAsk = computed(
    () =>
        canOperate(path, 'execute') &&
        (can('wiki:article:read') || can('system:llm-provider:execute'))
)
const hint = computed(() =>
    !canAsk.value
        ? '从会话记录查看往期问答。'
        : can('wiki:article:read')
          ? '检索已发布的知识，查看回答的出处和版本。'
          : '选择可用模型并确认本轮发送范围。'
)
const chat = shallowRef<Conversation>(),
    selected = ref('')
const sidebar = ref<{ refresh: () => Promise<void> }>()
const title = ref(''),
    creating = ref(false),
    remove = ref(false),
    inspect = ref(false)
const error = ref(''),
    issue = ref(''),
    loading = ref(false),
    busy = ref(false),
    asking = ref(false)
let active: AbortController | undefined
async function open(id: string) {
    if (busy.value) return
    active?.abort()
    const controller = (active = new AbortController())
    selected.value = id
    chat.value = undefined
    error.value = ''
    loading.value = true
    try {
        const result = await fetchConversation(id, controller.signal)
        if (!controller.signal.aborted) chat.value = result
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
function newChat() {
    title.value = issue.value = ''
    creating.value = true
}
async function create() {
    if (busy.value || !title.value.trim()) return
    busy.value = true
    issue.value = ''
    try {
        const next = await createSession(title.value.trim())
        active?.abort()
        loading.value = false
        selected.value = next.summary.id
        chat.value = next
        creating.value = false
        error.value = ''
        void sidebar.value?.refresh()
    } catch (e) {
        issue.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
function closeDelete() {
    remove.value = false
    issue.value = ''
}
async function erase() {
    if (busy.value || !chat.value) return
    busy.value = true
    issue.value = ''
    try {
        await deleteSession(chat.value.summary)
        selected.value = ''
        chat.value = undefined
        remove.value = false
        error.value = ''
        void sidebar.value?.refresh()
    } catch (e) {
        issue.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
async function submit(input: Ask) {
    if (busy.value || !chat.value || !canAsk.value) return
    busy.value = asking.value = true
    error.value = ''
    try {
        chat.value = await ask(chat.value.summary.id, input)
        void sidebar.value?.refresh()
    } catch (e) {
        if (e instanceof HttpError && [403, 404, 401].includes(e.status))
            chat.value = undefined
        error.value = failureMessage(e)
    } finally {
        busy.value = asking.value = false
    }
}
onMounted(() => {
    if (!props.handoff) return
    chat.value = props.handoff.chat
    selected.value = chat.value.summary.id
    suggestion.value = props.handoff
    emit('consumed')
})
onScopeDispose(() => active?.abort())
</script>
<style scoped>
.ont-conversations {
    height: 100%;
    min-height: 530px;
    display: grid;
    grid-template-columns: clamp(220px, 19vw, 300px) minmax(0, 1fr);
    border: 1px solid var(--el-border-color);
    border-radius: var(--el-border-radius-base);
    overflow: hidden;
    background: var(--el-bg-color);
}
aside,
.ont-dialogue {
    display: flex;
    flex-direction: column;
    min-width: 0;
    min-height: 0;
}
aside {
    padding: 16px;
    background: var(--el-fill-color-lighter);
    border-right: 1px solid var(--el-border-color);
    gap: 16px;
}
header {
    display: flex;
    gap: 8px;
    align-items: center;
    flex-wrap: wrap;
}
.ont-dialogue header {
    padding: 12px 16px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
h2,
h3 {
    flex: 1;
    margin: 0;
    overflow-wrap: anywhere;
    font-size: var(--el-font-size-medium);
}
header .el-button,
.ont-session {
    margin: 0;
}
.ont-session {
    height: auto;
    padding: 10px 8px;
    text-align: left;
    justify-content: flex-start;
    white-space: normal;
    overflow-wrap: anywhere;
    line-height: 1.4;
}
.ont-session :deep(span) {
    display: grid;
    text-align: left;
    gap: 4px;
}
small,
.ont-intro p {
    color: var(--el-text-color-secondary);
}
.ont-intro {
    margin: auto;
    text-align: center;
    padding: 16px;
}
.ont-intro .el-icon {
    font-size: 36px;
    color: var(--el-color-primary);
    margin-bottom: 16px;
}
@media (max-width: 900px) {
    .ont-conversations {
        grid-template-columns: minmax(0, 1fr);
        grid-template-rows: auto minmax(0, 1fr);
        min-height: 690px;
    }
    aside {
        border-bottom: 1px solid var(--el-border-color);
        max-height: 190px;
        padding: 10px;
        gap: 8px;
    }
}
</style>
