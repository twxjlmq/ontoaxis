<template>
    <section class="ont-editor">
        <header>
            <el-button
                text
                aria-label="返回 AI 函数列表"
                :disabled="busy"
                @click="close">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <template v-if="row && draft">
                <el-button
                    text
                    :disabled="!editable || busy"
                    @click="settings = true">
                    {{ draft.name || '函数名称' }}
                    <ont-icon
                        v-if="editable"
                        name="lucide:square-pen" />
                </el-button>
                <el-tag
                    :type="
                        dirty ? 'warning' : row.published ? 'success' : 'info'
                    ">
                    {{
                        dirty
                            ? '未保存'
                            : (row.published ? '已发布 V' : '已保存 V') +
                              row.version
                    }}
                </el-tag>
                <div class="ont-actions">
                    <el-button
                        text
                        :disabled="busy"
                        @click="versions()">
                        查看版本
                    </el-button>
                    <el-button
                        v-if="historical"
                        :disabled="busy"
                        @click="load(0)">
                        返回工作稿
                    </el-button>
                    <el-button
                        v-if="editable"
                        :disabled="
                            busy ||
                            unresolvedSet ||
                            !dirty ||
                            !draft.name.trim()
                        "
                        @click="saveDialog = true">
                        保存
                    </el-button>
                    <el-button
                        v-if="!historical && canOperate(path, 'publish')"
                        type="primary"
                        :disabled="busy || dirty || row.published || !!problem"
                        @click="publishing = true">
                        发布
                    </el-button>
                </div>
            </template>
        </header>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                v-if="!row"
                link
                @click="load(version)">
                重试
            </el-button>
        </el-alert>
        <el-alert
            v-if="modelError"
            title="无法读取已注册的模型。"
            type="warning"
            :closable="false">
            <el-button
                link
                @click="modelsForUser">
                重试
            </el-button>
        </el-alert>
        <template v-if="row && draft">
            <el-radio-group
                class="ont-tabs"
                aria-label="编辑器面板"
                v-model="tab">
                <el-radio-button value="board">编排</el-radio-button>
                <el-radio-button value="debug">调试器</el-radio-button>
                <el-radio-button value="run">运行</el-radio-button>
            </el-radio-group>
            <div
                :key="epoch"
                class="ont-layout"
                :data-tab="tab">
                <logic-board
                    v-model="draft"
                    ref="board"
                    :disabled="busy || !editable"
                    :evaluate="!busy && canOperate(path, 'update')"
                    @evaluate="(name) => runner?.addTest(name)"
                    :models="models"
                    @status="status"
                    @renamed="renamed" />
                <run-panel
                    ref="runner"
                    :id="id"
                    :draft="draft"
                    :release="historical && row.published ? row.version : 0"
                    :historical="historical"
                    :published="row.published && !dirty ? row.version : 0"
                    @eval-busy="evaluating = $event"
                    @eval-dirty="evalDirty = $event"
                    @panel="tab = 'run'"
                    :disabled="saving"
                    :problem="problem"
                    :resources="resources"
                    @running="running = $event"
                    @locate="locate"
                    @complete="tab = 'run'" />
            </div>
            <ont-management-dialog
                v-if="settings"
                title="函数设置"
                save-text="完成"
                :save-disabled="!draft.name.trim()"
                @close="settings = false"
                @save="settings = false">
                <el-form
                    label-position="top"
                    @submit.prevent>
                    <el-form-item
                        label="函数名称"
                        required>
                        <el-input
                            v-model="draft.name"
                            maxlength="100"
                            placeholder="输入函数名称" />
                    </el-form-item>
                    <el-form-item label="说明">
                        <el-input
                            v-model="draft.description"
                            maxlength="1000"
                            type="textarea"
                            placeholder="输入说明" />
                    </el-form-item>
                </el-form>
            </ont-management-dialog>
            <ont-management-dialog
                v-if="saveDialog"
                title="保存修订"
                save-text="保存修订"
                :busy="saving"
                @save="save"
                @close="saveDialog = false">
                <el-form
                    label-position="top"
                    @submit.prevent="save">
                    <el-form-item label="版本说明">
                        <el-input
                            v-model="note"
                            type="textarea"
                            maxlength="200"
                            placeholder="可选，说明本次更改" />
                    </el-form-item>
                </el-form>
                <el-alert
                    v-if="error"
                    type="error"
                    :title="error"
                    :closable="false" />
            </ont-management-dialog>
            <ont-confirm-dialog
                v-if="publishing"
                title="发布 AI 函数"
                :message="
                    '确认发布已保存的 V' +
                    row.version +
                    ' 吗？发布后该版本将只读。'
                "
                confirm-text="确认发布"
                confirm-icon="lucide:upload"
                @confirm="publish"
                @close="publishing = false" />
            <ont-management-dialog
                v-if="history"
                title="查看版本"
                :busy="saving"
                @close="history = false">
                <div
                    v-for="v in rows"
                    :key="v.version"
                    class="ont-revision">
                    <el-button
                        link
                        type="primary"
                        @click="load(v.version)">
                        查看 V{{ v.version }}
                    </el-button>
                    <el-tag :type="v.published ? 'success' : 'info'">
                        {{ v.published ? '已发布' : '草稿' }}
                    </el-tag>
                    <span>{{ v.note || v.name }}</span>
                    <small>
                        {{ latestRecord(v).name }} {{ latestRecord(v).time }}
                    </small>
                </div>
                <el-pagination
                    :page-size="20"
                    :current-page="page"
                    :total="total"
                    layout="prev,pager,next"
                    @current-change="versions" />
                <el-alert
                    v-if="error"
                    type="error"
                    :title="error"
                    :closable="false" />
                <template #footer>
                    <el-button
                        :disabled="saving"
                        @click="history = false">
                        关闭
                    </el-button>
                </template>
            </ont-management-dialog>
        </template>
        <el-skeleton
            v-else-if="saving"
            animated />
        <ont-confirm-dialog
            v-if="discard"
            title="放弃更改"
            :message="
                evalDirty
                    ? '评估集有未保存的修改，确定放弃吗？'
                    : '当前函数尚未保存，确定放弃更改吗？'
            "
            confirm-icon="lucide:trash-2"
            confirm-text="放弃更改"
            @close="resolve(false)"
            @confirm="resolve(true)" />
    </section>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose } from 'vue'
import {
    ElTag,
    ElButton,
    ElRadioButton,
    ElRadioGroup,
    ElForm,
    ElFormItem,
    ElInput,
    ElAlert,
    ElPagination,
    ElSkeleton,
} from 'element-plus'
import {
    OntIcon,
    OntManagementDialog,
    OntConfirmDialog,
    notifyListChange,
    usePermissions,
    useUnsavedChanges,
    latestRecord,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    readFunction,
    listFunctions,
    publishFunction,
    saveFunction,
    path,
    type Detail,
    type Definition,
    type Summary,
} from './api'
import { validate, type ResourceStatus } from './rules'
import { fetchModels } from '../chat/api'
import LogicBoard from './logic-board.vue'
import RunPanel from './run-panel.vue'
const { id, version, registerLeaveGuard } = defineProps<{
    id: string
    version: number
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const emit = defineEmits<{ close: [] }>()
const { can, canOperate } = usePermissions()
const controller = new AbortController()
const models = shallowRef<Awaited<ReturnType<typeof fetchModels>>>([])
const row = shallowRef<Summary>(),
    draft = ref<Definition>(),
    baseline = ref(''),
    error = ref(''),
    modelError = ref(false)
const historical = ref(false),
    settings = ref(false),
    history = ref(false),
    saveDialog = ref(false),
    publishing = ref(false),
    note = ref('')
const rows = shallowRef<Summary[]>([]),
    page = ref(1),
    total = ref(0),
    epoch = ref(0)
const tab = ref('board'),
    running = ref(false),
    saving = ref(false)
const evaluating = ref(false),
    evalDirty = ref(false)
const busy = computed(() => running.value || saving.value || evaluating.value)
const editable = computed(() => !historical.value && canOperate(path, 'update'))
const dirty = computed(
    () =>
        editable.value &&
        !!draft.value &&
        JSON.stringify(draft.value) !== baseline.value
)
const { canLeave, discard, resolve } = useUnsavedChanges(
    computed(() => dirty.value || evalDirty.value),
    busy,
    registerLeaveGuard
)
const board = ref<InstanceType<typeof LogicBoard>>(),
    runner = ref<InstanceType<typeof RunPanel>>()
const resources = ref(new Map<string, ResourceStatus>())
// 切换集合时仅在版本读取成功后更新参数，期间不保存旧绑定。
const unresolvedSet = computed(() =>
    draft.value?.blocks.some((b) => resources.value.get(b.name)?.unresolvedSet)
)
const problem = computed(() => {
    if (!draft.value) return '尚未加载。'
    const invalid = validate(draft.value)
    if (invalid) return invalid
    for (const b of draft.value.blocks) {
        const state = resources.value.get(b.name)
        if (!state || state.issue)
            return b.name + ' · ' + (state?.issue || '正在核对配置。')
    }
    return ''
})
function status(name: string, state: ResourceStatus) {
    resources.value.set(name, state)
}
function locate(name: string) {
    tab.value = 'board'
    void board.value?.reveal(name)
}
function renamed(old: string, name: string) {
    runner.value?.renamed(old, name)
}
async function close() {
    if (await canLeave()) emit('close')
}
async function change(work: () => Promise<void>) {
    if (busy.value) return
    error.value = ''
    saving.value = true
    try {
        await work()
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        saving.value = false
    }
}
function apply(detail: Detail) {
    row.value = detail.summary
    draft.value = detail.definition
    baseline.value = JSON.stringify(detail.definition)
    note.value = ''
}
async function load(v: number) {
    if (row.value && !(await canLeave())) return
    void change(async () => {
        const data = await readFunction(id, v, controller.signal)
        resources.value.clear()
        epoch.value++
        apply(data)
        historical.value = !!v
        history.value = false
        tab.value = v && data.summary.published ? 'run' : 'board'
    })
}
function versions(next = 1) {
    void change(async () => {
        history.value = true
        const data = await listFunctions('', next, controller.signal, id)
        rows.value = data.items
        total.value = data.total
        page.value = next
    })
}
function save() {
    const d = draft.value,
        s = row.value
    if (!d?.name.trim() || !s || unresolvedSet.value || !dirty.value) return
    void change(async () => {
        const saved = await saveFunction(s, d, note.value)
        apply(saved)
        saveDialog.value = false
        notifyListChange(path)
    })
}
function publish() {
    publishing.value = false
    const s = row.value
    if (
        !s ||
        s.published ||
        historical.value ||
        dirty.value ||
        problem.value ||
        !canOperate(path, 'publish')
    )
        return
    void change(async () => {
        const published = await publishFunction(s)
        apply(published)
        notifyListChange(path)
    })
}
async function modelsForUser() {
    if (!can('system:llm-provider:execute')) return
    modelError.value = false
    try {
        models.value = await fetchModels(controller.signal)
    } catch {
        modelError.value = true
    }
}
onScopeDispose(() => controller.abort())
void load(version)
void modelsForUser()
</script>
<style scoped>
.ont-editor {
    height: 100%;
    display: flex;
    flex-direction: column;
    min-height: 0;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color);
    container-type: inline-size;
}
header,
.ont-actions,
.ont-revision {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
}
header,
.ont-revision {
    padding: 8px 12px;
    border-bottom: 1px solid var(--el-border-color);
}
.ont-actions {
    margin-left: auto;
}
.ont-revision span {
    flex: 1;
    overflow-wrap: anywhere;
}
.ont-layout {
    display: grid;
    grid-template-columns: minmax(364px, 1.8fr) minmax(190px, 1fr) minmax(
            220px,
            1.05fr
        );
    min-height: 0;
    flex: 1;
}
.ont-tabs {
    display: none;
}
@container (max-width:800px) {
    .ont-tabs {
        display: flex;
        justify-content: center;
        margin: 8px 0;
    }
    .ont-layout {
        display: flex;
    }
    .ont-layout > * {
        flex: 1;
        min-width: 0;
    }
    .ont-layout:not([data-tab='board']) > .ont-board,
    .ont-layout:not([data-tab='debug']) > :deep(.ont-debugger),
    .ont-layout:not([data-tab='run']) > :deep(.ont-run-panel) {
        display: none;
    }
}
</style>
