<template>
    <section class="ont-editor">
        <header>
            <el-button
                text
                aria-label="返回助手列表"
                :disabled="busy"
                @click="leave">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <strong v-if="current">{{ draft.avatar }} {{ draft.name }}</strong>
            <el-tag
                v-if="current"
                :type="historical ? 'warning' : 'info'">
                {{
                    release
                        ? '发布版 V' + release
                        : historical
                          ? '历史版本 V' + current.version
                          : dirty
                            ? '未保存'
                            : '已保存 V' + current.version
                }}
            </el-tag>
            <el-button
                v-if="current?.release"
                text
                :disabled="busy || running"
                @click="functionRelease = current.release">
                作为函数发布
            </el-button>
            <el-button
                v-if="current && release"
                text
                :disabled="busy || running"
                @click="evalRelease = release">
                评估
            </el-button>
            <div
                v-if="current && !release"
                class="ont-actions">
                <el-button
                    text
                    :disabled="busy"
                    @click="showHistory()">
                    查看版本
                </el-button>
                <el-button
                    v-if="historical"
                    @click="load()">
                    返回工作稿
                </el-button>
                <el-button
                    v-if="editable"
                    :disabled="busy || running || !dirty || invalid"
                    @click="saveDialog = true">
                    保存
                </el-button>
                <el-button
                    v-if="!historical && canOperate(path, 'publish')"
                    type="primary"
                    :disabled="
                        busy || running || dirty || !current.changed || !ready
                    "
                    @click="publishDialog = true">
                    发布
                </el-button>
            </div>
        </header>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                v-if="!current"
                link
                @click="load()">
                重试
            </el-button>
        </el-alert>
        <el-alert
            v-if="modelError"
            :title="modelError"
            type="warning"
            :closable="false">
            <el-button
                link
                @click="loadModels">
                重新加载模型
            </el-button>
        </el-alert>
        <div
            v-if="current"
            class="ont-layout"
            :class="{ 'ont-collapsed': !panel }">
            <nav v-if="!release">
                <el-button
                    v-for="tab in tabs"
                    :key="tab.key"
                    text
                    :bg="panel === tab.key"
                    :title="tab.label"
                    :aria-label="tab.label"
                    :aria-pressed="panel === tab.key"
                    @click="panel = panel === tab.key ? '' : tab.key">
                    <ont-icon :name="tab.icon" />
                </el-button>
                <el-button
                    v-if="current.release"
                    text
                    title="评估"
                    aria-label="评估"
                    :disabled="busy || running"
                    @click="evalRelease = current.release">
                    <ont-icon name="lucide:clipboard-check" />
                </el-button>
            </nav>
            <aside v-if="panel">
                <header>
                    <strong>
                        {{ tabs.find((t) => t.key === panel)?.label }}
                    </strong>
                    <el-button
                        text
                        aria-label="收起侧栏"
                        @click="panel = ''">
                        <ont-icon name="lucide:chevrons-left" />
                    </el-button>
                </header>
                <div class="ont-panel">
                    <agent-config
                        v-if="panel === 'config'"
                        v-model="draft"
                        :titles="titles"
                        :models="models"
                        :disabled="!editable || busy || running"
                        @citation="citation" />
                    <conversation-settings
                        v-else-if="panel === 'settings'"
                        v-model="draft"
                        :disabled="!editable || busy || running" />
                    <agent-monitor
                        v-else
                        :key="panel"
                        :id="id"
                        :usage="panel === 'usage'" />
                </div>
            </aside>
            <agent-conversation
                :key="epoch"
                :id="id"
                :release="release"
                :titles="titles"
                :definition="draft"
                :disabled="
                    !ready ||
                    busy ||
                    historical ||
                    (!release && !editable) ||
                    !canOperate(path, 'execute')
                "
                @citation="citation"
                @handoff="emit('handoff', $event)"
                @running="running = $event" />
        </div>
        <el-skeleton
            v-else-if="busy"
            animated />
        <agent-evals
            v-if="evalRelease"
            :id="id"
            :release="evalRelease"
            @dirty="evalDirty = $event"
            @close="closeEval"
            @busy="running = $event" />
        <function-publishing
            v-if="functionRelease"
            :id="id"
            :release="functionRelease"
            @close="functionRelease = 0"
            @citation="citation"
            @busy="running = $event" />
        <ont-management-dialog
            v-if="saveDialog"
            title="保存版本"
            save-text="保存"
            :busy="busy"
            @close="saveDialog = false"
            @save="save">
            <el-form label-position="top">
                <el-form-item label="版本说明">
                    <el-input
                        v-model="note"
                        maxlength="500"
                        type="textarea"
                        placeholder="可选，说明本次更改" />
                </el-form-item>
            </el-form>
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false" />
        </ont-management-dialog>
        <ont-confirm-dialog
            v-if="publishDialog && current"
            title="发布助手"
            :message="
                '确认发布已保存的 V' +
                current.version +
                ' 吗？已开始的会话仍使用原发布版本。'
            "
            confirm-icon="lucide:upload"
            confirm-text="确认发布"
            @close="publishDialog = false"
            @confirm="publish" />
        <ont-confirm-dialog
            v-if="discard"
            title="放弃更改"
            message="当前更改尚未保存，确定放弃吗？"
            confirm-icon="lucide:trash-2"
            confirm-text="放弃更改"
            @close="resolve(false)"
            @confirm="resolve(true)" />
        <ont-management-dialog
            v-if="history"
            title="查看版本"
            :busy="busy"
            @close="history = false">
            <div
                v-for="r in versions"
                :key="r.version"
                class="ont-version">
                <el-button
                    link
                    type="primary"
                    @click="load(r.version)">
                    查看 V{{ r.version }}
                </el-button>
                <span>
                    {{ r.note || r.name }}
                    {{ r.release === r.version ? ' · 已发布' : '' }}
                </span>
                <el-button
                    v-if="r.release === r.version"
                    link
                    type="primary"
                    @click="launch(r.release)">
                    打开正式版
                </el-button>
                <small>
                    {{ latestRecord(r).name }} {{ latestRecord(r).time }}
                </small>
            </div>
            <el-pagination
                :total="total"
                :current-page="page"
                :page-size="20"
                layout="prev, pager, next"
                @current-change="showHistory" />
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false" />
            <template #footer>
                <el-button
                    :disabled="busy"
                    @click="history = false">
                    关闭
                </el-button>
            </template>
        </ont-management-dialog>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose } from 'vue'
import {
    ElButton,
    ElAlert,
    ElTag,
    ElSkeleton,
    ElInput,
    ElForm,
    ElFormItem,
    ElPagination,
} from 'element-plus'
import {
    OntConfirmDialog,
    OntIcon,
    OntManagementDialog,
    latestRecord,
    usePermissions,
    useUnsavedChanges,
    notifyListChange,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchModels } from '../chat/api'
import {
    path,
    createDraft,
    readAgent,
    listAgents,
    publishAgent,
    saveAgent,
    type Summary,
    type Detail,
} from './api'
import type { Handoff } from './run-api'
import { useSourceTitles } from './use-source-titles'
import AgentConfig from './agent-config.vue'
import ConversationSettings from './conversation-settings.vue'
import AgentConversation from './agent-conversation.vue'
import AgentMonitor from './agent-monitor.vue'
import AgentEvals from './agent-evals.vue'
import FunctionPublishing from './function-publishing.vue'
const { id, release, registerLeaveGuard } = defineProps<{
    id: string
    release: number
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const emit = defineEmits<{
    close: []
    launch: [release: number]
    citation: [id: string, release: number, page?: number]
    handoff: [data: Handoff]
}>()
function citation(id: string, version: number, page?: number) {
    emit('citation', id, version, page)
}
const { canOperate, can } = usePermissions()
const current = shallowRef<Summary>(),
    draft = ref(createDraft()),
    baseline = ref(''),
    historical = ref(false),
    epoch = ref(0)
const tabs = [
    { key: 'monitor', icon: 'lucide:activity', label: '监控' },
    { key: 'config', icon: 'lucide:sliders-horizontal', label: '助手配置' },
    { key: 'settings', icon: 'lucide:messages-square', label: '会话设置' },
    { key: 'usage', icon: 'lucide:chart-column', label: '使用情况' },
]
const panel = ref(release ? '' : 'config'),
    busy = ref(false),
    running = ref(false),
    error = ref(''),
    modelError = ref('')
const models = shallowRef<Awaited<ReturnType<typeof fetchModels>>>([])
const versions = shallowRef<Summary[]>([]),
    page = ref(1),
    total = ref(0),
    history = ref(false)
const note = ref(''),
    functionRelease = ref(0),
    evalRelease = ref(0),
    evalDirty = ref(false),
    saveDialog = ref(false),
    publishDialog = ref(false)
const editable = computed(
    () => !release && !historical.value && canOperate(path, 'update')
)
const invalid = computed(
    () =>
        !draft.value.name.trim() || draft.value.starters.some((s) => !s.trim())
)
const dirty = computed(
    () =>
        editable.value &&
        !!current.value &&
        baseline.value !== JSON.stringify(draft.value)
)
const ready = computed(
    () =>
        !invalid.value &&
        !!draft.value.instructions.trim() &&
        can('system:llm-provider:execute') &&
        models.value.some(
            (m) =>
                m.providerId === draft.value.providerId &&
                m.providerVersion === draft.value.providerVersion &&
                m.model === draft.value.model
        )
)
const { canLeave, discard, resolve } = useUnsavedChanges(
    computed(() => dirty.value || (evalRelease.value > 0 && evalDirty.value)),
    computed(() => busy.value || running.value),
    registerLeaveGuard
)
const controller = new AbortController()
onScopeDispose(() => controller.abort())
function closeEval() {
    evalDirty.value = false
    evalRelease.value = 0
}
async function leave() {
    if (await canLeave()) emit('close')
}
async function launch(version: number) {
    if (await canLeave()) emit('launch', version)
}
function sync(detail: Detail) {
    current.value = detail.summary
    draft.value = detail.definition
    baseline.value = JSON.stringify(detail.definition)
    note.value = ''
}
async function change(work: () => Promise<void>) {
    if (busy.value || running.value) return
    busy.value = true
    error.value = ''
    try {
        await work()
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
async function load(version = 0) {
    if (current.value && !(await canLeave())) return
    await change(async () => {
        const detail = await readAgent(id, controller.signal, version, release)
        sync(detail)
        history.value = false
        historical.value = !!version
        epoch.value++
    })
}
async function loadModels() {
    if (!can('system:llm-provider:execute')) return
    modelError.value = ''
    try {
        models.value = await fetchModels(controller.signal)
    } catch {
        modelError.value = '暂时无法加载可用模型。'
    }
}
function showHistory(next = 1) {
    void change(async () => {
        history.value = true
        const res = await listAgents('', false, next, controller.signal, id)
        versions.value = res.items
        total.value = res.total
        page.value = next
    })
}
function save() {
    if (!editable.value || !dirty.value || invalid.value) return
    void change(async () => {
        const saved = await saveAgent(draft.value, note.value, current.value)
        sync(saved)
        saveDialog.value = false
        notifyListChange(path)
    })
}
function publish() {
    publishDialog.value = false
    const row = current.value
    if (
        !row ||
        dirty.value ||
        historical.value ||
        !ready.value ||
        !canOperate(path, 'publish')
    )
        return
    void change(async () => {
        const published = await publishAgent(row)
        sync(published)
        notifyListChange(path)
    })
}
void load()
void loadModels()
const titles = useSourceTitles(() => draft.value.references)
</script>
<style scoped>
.ont-editor,
.ont-panel {
    display: flex;
    flex-direction: column;
    min-height: 0;
}
.ont-editor {
    height: 100%;
    background: var(--el-bg-color);
    color: var(--el-text-color-primary);
    container-type: inline-size;
}
header,
.ont-actions,
.ont-version {
    display: flex;
    gap: 8px;
    align-items: center;
    flex-wrap: wrap;
}
header,
.ont-version {
    min-height: 48px;
    padding: 6px 12px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
header strong {
    max-width: min(45vw, 520px);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}
.ont-actions,
aside header .el-button {
    margin-left: auto;
}
.ont-layout {
    display: flex;
    flex: 1;
    min-height: 0;
    position: relative;
    background: var(--el-fill-color-lighter);
}
nav,
aside {
    display: flex;
    flex-direction: column;
    border-right: 1px solid var(--el-border-color);
    background: var(--el-bg-color);
}
nav {
    padding: 6px 4px;
    gap: 6px;
}
nav .el-button {
    margin: 0;
    width: 38px;
    height: 38px;
    font-size: 18px;
}
aside {
    width: clamp(320px, 34%, 460px);
}
.ont-panel {
    padding: 16px;
    overflow: auto;
}
.ont-version span {
    overflow-wrap: anywhere;
    flex: 1;
}
@container (max-width:760px) {
    aside {
        position: absolute;
        inset: 0 0 0 47px;
        width: auto;
        z-index: 2;
    }
    .ont-actions {
        margin-left: 0;
    }
}
</style>
