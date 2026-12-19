<template>
    <ont-management-dialog
        title="历史会话"
        :description="
            '正式版 V' +
            release +
            ' · 仅显示本人的会话。未保留或已失效的内容无法恢复。'
        "
        :busy="busy"
        @close="emit('close')">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                link
                @click="load()">
                重试
            </el-button>
        </el-alert>
        <el-skeleton
            v-if="loading"
            animated />
        <template v-else-if="selected">
            <article
                v-for="t in turns"
                :key="t.requestId">
                <small>
                    {{ formatRecordTime(t.createdAt) }} ·
                    {{
                        t.status === 'SUCCEEDED'
                            ? '已完成'
                            : t.status === 'FAILED'
                              ? '失败'
                              : '运行中'
                    }}
                </small>
                <template v-if="t.retained">
                    <p>{{ t.question }}</p>
                    <p>{{ t.answer }}</p>
                </template>
                <p v-else>正文未保留或已不可用</p>
            </article>
        </template>
        <template v-else>
            <article
                class="ont-entry"
                v-for="s in sessions"
                :key="s.sessionId">
                <div>
                    <el-button
                        link
                        type="primary"
                        :disabled="!canResume"
                        @click="choose(s.sessionId)">
                        {{ formatRecordTime(s.lastTime) }}
                    </el-button>
                    <p>{{ s.runs }} 轮 · 已保留 {{ s.retained }} 轮</p>
                </div>
                <el-button
                    v-if="s.retained && canOperate(path, 'update')"
                    link
                    type="danger"
                    @click="remove = s.sessionId">
                    清除正文
                </el-button>
            </article>
            <p v-if="!sessions.length && !error">还没有历史会话。</p>
        </template>
        <el-pagination
            v-if="total > 20"
            :page-size="20"
            :current-page="page"
            :total="total"
            layout="prev,pager,next"
            @current-change="load" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="emit('close')">
                关闭
            </el-button>
            <template v-if="selected">
                <el-button @click="choose('')">返回会话列表</el-button>
                <el-button
                    type="primary"
                    :disabled="
                        loading ||
                        !!error ||
                        page !== 1 ||
                        !turns.some((t) => t.retained)
                    "
                    @click="resume">
                    恢复最近对话
                </el-button>
            </template>
        </template>
    </ont-management-dialog>
    <ont-confirm-dialog
        v-if="remove"
        title="清除会话正文"
        message="确认清除该会话已保留的问答正文吗？统计和运行记录仍将保留，此操作无法撤销。"
        confirm-icon="lucide:trash-2"
        confirm-text="确认清除"
        @confirm="clear"
        @close="remove = ''" />
</template>
<script setup lang="ts">
import { ref, shallowRef, computed, onScopeDispose } from 'vue'
import { ElAlert, ElButton, ElPagination, ElSkeleton } from 'element-plus'
import {
    OntManagementDialog,
    OntConfirmDialog,
    usePermissions,
    formatRecordTime,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { path } from './api'
import {
    listSessions,
    readSession,
    forget,
    type Session,
    type SessionTurn,
    type Restored,
} from './sessions'
const { id, release } = defineProps<{ id: string; release: number }>()
const emit = defineEmits<{
    close: []
    resume: [restored: Restored]
    forgot: [sessionId: string]
}>()
const { canOperate, can } = usePermissions()
const canResume = computed(
    () => canOperate(path, 'execute') && can('system:llm-provider:execute')
)
const sessions = shallowRef<Session[]>([]),
    turns = shallowRef<SessionTurn[]>([])
const loading = ref(false),
    busy = ref(false),
    page = ref(1),
    total = ref(0),
    error = ref(''),
    selected = ref(''),
    remove = ref('')
let active: AbortController | undefined
function choose(sessionId: string) {
    selected.value = sessionId
    void load()
}
function resume() {
    emit('resume', {
        sessionId: selected.value,
        turns: turns.value
            .filter(
                (t) =>
                    t.retained &&
                    t.status === 'SUCCEEDED' &&
                    t.question &&
                    t.answer
            )
            .reverse(),
    })
}
async function load(next = 1) {
    active?.abort()
    const controller = (active = new AbortController())
    loading.value = true
    error.value = ''
    turns.value = []
    sessions.value = []
    try {
        if (selected.value) {
            const data = await readSession(
                id,
                release,
                selected.value,
                next,
                controller.signal
            )
            if (!controller.signal.aborted) {
                turns.value = data.items
                total.value = data.total
            }
        } else {
            const data = await listSessions(
                id,
                release,
                next,
                controller.signal
            )
            if (!controller.signal.aborted) {
                sessions.value = data.items
                total.value = data.total
            }
        }
        if (!controller.signal.aborted) page.value = next
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
async function clear() {
    if (busy.value || !remove.value || !canOperate(path, 'update')) return
    const sessionId = remove.value
    remove.value = ''
    busy.value = true
    try {
        await forget(id, release, sessionId)
        emit('forgot', sessionId)
        await load(page.value)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onScopeDispose(() => active?.abort())
void load()
</script>
<style scoped>
article {
    padding: 10px 0;
    overflow-wrap: anywhere;
    white-space: pre-wrap;
    border-top: 1px solid var(--el-border-color-lighter);
}
.ont-entry {
    display: flex;
    align-items: center;
    justify-content: space-between;
}
p {
    margin: 8px 0;
}
small {
    color: var(--el-text-color-secondary);
}
</style>
