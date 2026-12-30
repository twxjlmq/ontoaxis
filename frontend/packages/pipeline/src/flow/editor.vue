<template>
    <section
        class="ont-builder"
        @keydown="shortcut"
        tabindex="-1">
        <component
            :is="boardComponent(board.kind)"
            v-if="board"
            :key="board.id"
            :rule="board"
            :nodes="boardNodes"
            :can-read-source="canReadSource"
            :can-execute="canRun"
            :editable="editable"
            @apply="applyBoard"
            @cancel="board = undefined" />
        <template v-else>
            <div class="ont-top">
                <el-button
                    text
                    aria-label="返回管道列表"
                    :disabled="busy"
                    @click="emit('close')">
                    <ont-icon name="lucide:arrow-left" />
                </el-button>
                <ont-icon name="lucide:workflow" />
                <el-input
                    v-if="canEdit && !release"
                    class="ont-name"
                    :disabled="busy"
                    :model-value="view.name"
                    placeholder="管道名称"
                    aria-label="管道名称"
                    maxlength="80"
                    @update:model-value="info({ name: $event })" />
                <strong
                    v-else
                    class="ont-name">
                    {{ view.name }}
                </strong>
                <div class="ont-tabs">
                    <el-button
                        text
                        :type="!release ? 'primary' : 'default'"
                        :disabled="busy"
                        @click="switchRelease(0)">
                        {{ canEdit ? '编辑' : '查看' }}
                    </el-button>
                    <el-button
                        v-if="draft.publishedVersion"
                        text
                        :type="release ? 'primary' : 'default'"
                        :disabled="busy"
                        @click="
                            release
                                ? (panel = 'history')
                                : switchRelease(draft.publishedVersion)
                        ">
                        历史
                    </el-button>
                    <span v-if="release">v{{ release }} · 只读</span>
                </div>
                <div class="ont-actions">
                    <template v-if="canEdit && !release">
                        <el-button
                            text
                            title="撤销"
                            aria-label="撤销"
                            :disabled="busy || !past.length"
                            @click="undo">
                            <ont-icon name="lucide:undo-2" />
                        </el-button>
                        <el-button
                            text
                            title="重做"
                            aria-label="重做"
                            :disabled="busy || !future.length"
                            @click="redo">
                            <ont-icon name="lucide:redo-2" />
                        </el-button>
                        <el-button
                            :disabled="busy || !dirty"
                            @click="saveFlowDraft">
                            <template #icon>
                                <ont-icon
                                    :name="
                                        dirty ? 'lucide:save' : 'lucide:check'
                                    " />
                            </template>
                            {{ dirty ? '保存' : '已保存' }}
                        </el-button>
                    </template>
                    <el-button
                        v-if="canReadSource"
                        text
                        title="检查管道"
                        aria-label="检查管道"
                        :disabled="busy || !view.nodes.length"
                        @click="previewFlow(false)">
                        <template #icon>
                            <ont-icon name="lucide:shield-check" />
                        </template>
                        {{ checked ? '检查通过' : '检查' }}
                    </el-button>
                    <el-button
                        v-if="canDeploy"
                        type="primary"
                        :disabled="busy || !draft.id || dirty"
                        :title="dirty ? '请先保存更改' : '部署管道'"
                        @click="prepareDeployment">
                        <template #icon>
                            <ont-icon name="lucide:rocket" />
                        </template>
                        部署
                    </el-button>
                    <el-button
                        text
                        :bg="panel === 'details'"
                        :aria-expanded="panel === 'details'"
                        title="管道详情"
                        aria-label="管道详情"
                        @click="toggle('details')">
                        <ont-icon name="lucide:panel-right-open" />
                    </el-button>
                </div>
            </div>
            <graph-tools
                v-model:box-select="boxSelect"
                v-model:dragging="dragging"
                :show-tools="canEdit && !release"
                :can-use-model="canUseModel"
                :editable="editable"
                :can-read-source="canReadSource"
                :selected="!!selected || !!group.length"
                :count="view.nodes.length"
                :can-add-input="canAdd('SOURCE')"
                :can-add-output="canAdd('OUTPUT')"
                :output-open="panel === 'outputs'"
                @add="add"
                @all="selectGroup(view.nodes.map((n) => n.id))"
                @remove="remove"
                @layout="arrange"
                @outputs="toggle('outputs')" />
            <preview-splitter
                :expanded="expanded"
                :visible="canReadSource">
                <div class="ont-workbench">
                    <el-alert
                        v-if="message"
                        class="ont-feedback"
                        :title="message"
                        :type="failed ? 'error' : 'success'"
                        show-icon
                        @close="message = ''" />
                    <div
                        v-if="status"
                        role="status"
                        class="ont-busy">
                        {{ status }}
                        <el-button
                            v-if="loading"
                            link
                            @click="cancelLoad">
                            停止等待
                        </el-button>
                    </div>
                    <flow-canvas
                        :key="release"
                        ref="canvas"
                        :rules="view.nodes"
                        :selected="selected"
                        :group="group"
                        :editable="editable"
                        :can-add-input="canAdd('SOURCE')"
                        :box-select="boxSelect"
                        @change="replaceFlowNodes"
                        @select="select"
                        @group="selectGroup"
                        @add="add('SOURCE')"
                        @place="place"
                        @warn="warn">
                        <template
                            v-if="editable && canReadSource && actions.length"
                            #actions>
                            <div
                                class="ont-context"
                                role="toolbar"
                                aria-label="节点操作">
                                <el-button
                                    v-for="action in actions"
                                    :key="action"
                                    text
                                    :aria-label="'执行' + meta(action).name"
                                    :disabled="!canAdd(action)"
                                    @click="add(action)">
                                    <template #icon>
                                        <ont-icon
                                            :name="
                                                'lucide:' + meta(action).icon
                                            " />
                                    </template>
                                    {{ meta(action).name }}
                                </el-button>
                            </div>
                        </template>
                        <template
                            v-if="canViewOutput"
                            #outputs="{ outputId }">
                            <strong>当前已部署的输出</strong>
                            <output-list
                                :key="draft.publishedVersion"
                                :id="draft.id"
                                :output-id="outputId"
                                :dirty="dirty || busy"
                                @open="emit('dataset', $event)" />
                        </template>
                    </flow-canvas>
                    <aside v-if="panel">
                        <header>
                            <strong>
                                {{
                                    panel === 'details'
                                        ? '管道详情'
                                        : panel === 'history'
                                          ? '部署历史'
                                          : panel === 'outputs'
                                            ? '输出'
                                            : current && meta(current.kind).name
                                }}
                            </strong>
                            <el-button
                                text
                                aria-label="关闭侧栏"
                                @click="closePanel">
                                <ont-icon name="lucide:x" />
                            </el-button>
                        </header>
                        <template
                            v-if="
                                release &&
                                (panel === 'history' || panel === 'details')
                            ">
                            <p>
                                部署人 ·
                                {{ recordCreator(view) }}
                            </p>
                            <p>
                                部署时间 ·
                                {{
                                    view.audit?.createTime
                                        ? dateTime.format(
                                              new Date(view.audit.createTime)
                                          )
                                        : '—'
                                }}
                            </p>
                        </template>
                        <template v-if="panel === 'node' && current">
                            <el-form
                                v-if="isBoard(current.kind)"
                                label-position="top"
                                class="ont-node-name"
                                :disabled="!editable">
                                <el-form-item label="显示名称">
                                    <el-input
                                        :model-value="current.label ?? ''"
                                        maxlength="512"
                                        aria-label="显示名称"
                                        placeholder="默认显示节点类型"
                                        @update:model-value="
                                            renameBoard($event)
                                        " />
                                </el-form-item>
                            </el-form>
                            <template v-if="isBoard(current.kind)">
                                <p>{{ hint(current) }}</p>
                                <el-button
                                    v-if="canReadSource"
                                    type="primary"
                                    plain
                                    :disabled="busy"
                                    @click="board = current">
                                    <template #icon>
                                        <ont-icon
                                            :name="
                                                editable
                                                    ? 'lucide:pencil'
                                                    : 'lucide:eye'
                                            " />
                                    </template>
                                    {{ editable ? '编辑' : '查看'
                                    }}{{ meta(current.kind).name }}
                                </el-button>
                                <p v-else>
                                    缺少来源查看权限，仅显示已保存的规则配置。
                                </p>
                            </template>
                            <rule-form
                                v-else
                                :key="current.id"
                                :rule="current"
                                :nodes="view.nodes"
                                :can-read-source="canReadSource"
                                :editable="editable"
                                @change="edit" />
                        </template>
                        <template v-else-if="panel === 'outputs'">
                            <h4>数据集</h4>
                            <el-button
                                v-for="output in outputs"
                                :key="output.id"
                                link
                                type="primary"
                                @click="select(output.id)">
                                {{ output.label || view.name || '输出数据集' }}
                            </el-button>
                            <p v-if="!outputs.length">暂无输出</p>
                            <el-button
                                v-if="editable && canAdd('OUTPUT')"
                                @click="add('OUTPUT')">
                                添加输出
                            </el-button>
                            <template v-if="canViewOutput">
                                <h4>当前已部署的输出</h4>
                                <output-list
                                    :key="draft.publishedVersion"
                                    :id="draft.id"
                                    :dirty="dirty || busy"
                                    @open="emit('dataset', $event)" />
                            </template>
                        </template>
                        <template v-else-if="panel === 'history'">
                            <el-select
                                :model-value="release"
                                :disabled="busy"
                                aria-label="选择部署版本"
                                @change="switchRelease">
                                <el-option
                                    v-for="n in draft.publishedVersion"
                                    :key="n"
                                    :label="
                                        '部署 v' +
                                        (draft.publishedVersion - n + 1)
                                    "
                                    :value="draft.publishedVersion - n + 1" />
                            </el-select>
                            <h4>当前管道相对此版本的更改</h4>
                            <p>
                                {{ differences.join('，') || '节点配置相同' }}
                            </p>
                            <el-button
                                text
                                type="primary"
                                @click="comparing = true">
                                查看更改
                            </el-button>
                            <el-button
                                text
                                @click="issues = true">
                                检查记录
                            </el-button>
                        </template>
                        <template v-else-if="panel === 'details'">
                            <el-form
                                label-position="top"
                                :disabled="!editable">
                                <el-form-item label="说明">
                                    <el-input
                                        :model-value="view.description"
                                        type="textarea"
                                        :rows="3"
                                        maxlength="500"
                                        placeholder="添加管道说明"
                                        @update:model-value="
                                            info({ description: $event })
                                        " />
                                </el-form-item>
                            </el-form>
                            <ont-record-details
                                v-if="view.id && !release"
                                :record="view" />
                            <p>
                                {{
                                    draft.publishedVersion
                                        ? '最近部署 · v' +
                                          draft.publishedVersion
                                        : '未部署'
                                }}
                            </p>
                            <h4>节点 · {{ view.nodes.length }}</h4>
                            <button
                                v-for="node in view.nodes"
                                :key="node.id"
                                class="ont-jump"
                                @click="select(node.id)">
                                <ont-icon
                                    :name="'lucide:' + meta(node.kind).icon" />
                                {{ nodeTitle(node) }}
                            </button>
                        </template>
                    </aside>
                </div>
                <template #preview>
                    <node-preview
                        v-model:expanded="expanded"
                        v-model:sample="sample"
                        :result="result"
                        :executed="executed"
                        :can-run="canRun && (!modelPreview || canUseModel)"
                        :model-preview="modelPreview"
                        :busy="!!status"
                        :loading="previewing"
                        :disabled="!current && outputs.length !== 1"
                        :title="current && nodeTitle(current)"
                        @run="previewFlow($event, current)"
                        @cancel="cancelPreview">
                        <el-select
                            v-if="!current && outputs.length > 1"
                            aria-label="选择预览输出"
                            placeholder="选择预览输出"
                            :disabled="busy"
                            style="width: 170px"
                            @change="select">
                            <el-option
                                v-for="(output, index) in outputs"
                                :key="output.id"
                                :label="
                                    index +
                                    1 +
                                    ' · ' +
                                    (output.label || view.name)
                                "
                                :value="output.id" />
                        </el-select>
                        <el-radio-group
                            v-if="current?.kind === 'SPLIT'"
                            v-model="branch"
                            :disabled="busy"
                            aria-label="拆分端口"
                            @change="clearPreview">
                            <el-radio-button value="true">True</el-radio-button>
                            <el-radio-button value="false">
                                False
                            </el-radio-button>
                        </el-radio-group>
                        <el-button
                            v-if="current"
                            text
                            size="small"
                            aria-label="取消选择"
                            @click="select('')">
                            <ont-icon name="lucide:x" />
                        </el-button>
                    </node-preview>
                </template>
            </preview-splitter>
            <ont-confirm-dialog
                v-if="leaving"
                title="放弃未保存的更改"
                message="返回列表后，未保存的更改将丢失。"
                confirm-icon="lucide:arrow-left"
                confirm-text="放弃并返回"
                @close="resolve(false)"
                @confirm="resolve(true)" />
            <ont-management-dialog
                v-if="deployment && canDeploy"
                title="部署管道"
                :description="draft.name"
                :busy="busy"
                save-text="确认部署"
                @close="deployment = undefined"
                @save="deploy">
                <el-alert
                    type="success"
                    title="部署检查通过"
                    show-icon
                    :closable="false" />

                <p>
                    部署后将更新输出数据集的定义。已绑定的对象类型仍使用原有数据集版本。
                </p>
                <template
                    v-for="item in deployment"
                    :key="item.nodeId">
                    <h4>
                        输出数据集 · {{ item.name }} ·
                        {{ item.fields.length }} 列
                    </h4>
                    <ont-data-table
                        :data="item.fields"
                        row-key="name"
                        size="small"
                        max-height="220">
                        <el-table-column
                            label="列名"
                            min-width="120">
                            <template #default="{ row }">
                                <ont-field-type-icon
                                    :type="row.type"
                                    decorative />
                                {{ row.name }}
                            </template>
                        </el-table-column>
                        <el-table-column
                            prop="type"
                            label="类型"
                            min-width="120" />
                    </ont-data-table>
                </template>
            </ont-management-dialog>
            <ont-management-dialog
                v-if="comparing && historical"
                title="查看更改"
                width="min(94vw, 1380px)"
                @close="comparing = false">
                <div class="ont-comparison">
                    <div
                        v-for="snapshot in [historical, draft]"
                        :key="snapshot === historical ? 'old' : 'current'">
                        <h4>
                            {{
                                snapshot === historical
                                    ? '部署 v' + release
                                    : '当前管道'
                            }}
                            · {{ snapshot.name }}
                        </h4>
                        <flow-canvas
                            :rules="snapshot.nodes"
                            :selected="''"
                            :group="[]"
                            :editable="false"
                            :can-add-input="false"
                            :box-select="false" />
                    </div>
                </div>
                <p>{{ differences.join('，') || '节点配置相同' }}</p>
                <template #footer>
                    <el-button @click="comparing = false">关闭</el-button>
                </template>
            </ont-management-dialog>
            <issue-dialog
                v-if="issues"
                :flow="view"
                @close="issues = false" />
        </template>
    </section>
</template>
<script lang="ts" setup>
import {
    computed,
    onBeforeUnmount,
    onMounted,
    ref,
    shallowRef,
    nextTick,
    useTemplateRef,
    watch,
} from 'vue'
import {
    ElButton,
    ElSelect,
    ElOption,
    ElForm,
    ElFormItem,
    ElInput,
    ElAlert,
    ElTableColumn,
    ElRadioGroup,
    ElRadioButton,
} from 'element-plus'
import {
    recordCreator,
    OntRecordDetails,
    OntConfirmDialog,
    OntDataTable,
    OntFieldTypeIcon,
    OntManagementDialog,
    OntIcon,
    useUnsavedChanges,
    usePermissions,
} from '@ontoaxis/ui'
import {
    type Flow,
    type Rule,
    fetchFlow,
    deployFlow,
    checkDeployment,
    dateTime,
    saveFlow,
    flowError,
} from './api'
import {
    layoutRules,
    freePosition,
    replaceRule,
    isBoard,
    usesModel,
    boardKinds,
    sourceId,
    port,
    hint,
    meta,
    problem,
    createRule,
    ruleDifferences,
    nodeTitle,
    MAX_SOURCES,
    MAX_OUTPUTS,
    MAX_NODES,
} from './rules'
import { copyRules } from './copy-rules'
import CombineBoard from './combine-board.vue'
import TransformBoard from './transform-board.vue'
import LlmBoard from './llm-board.vue'
import OutputList from './output-list.vue'
import GraphTools from './graph-tools.vue'
import FlowCanvas from './flow-canvas.vue'
import RuleForm from './rule-form.vue'
import PreviewSplitter from './preview-splitter.vue'
import NodePreview from './node-preview.vue'
import { useNodePreview } from './use-node-preview'
import { useFlowRequest } from './use-flow-request'
import IssueDialog from './issue-dialog.vue'

const { initial, registerLeaveGuard } = defineProps<{
    initial: Flow
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const emit = defineEmits<{
    close: []
    saved: [id: string]
    dataset: [id: string]
}>()
const { canOperate, can } = usePermissions()
const allowed = (op: string) => canOperate('/pipeline/flows', op)
const draft = shallowRef(initial),
    historical = shallowRef<Flow>()
const view = computed(() => historical.value ?? draft.value)
const release = ref(0),
    selected = ref(''),
    writeStatus = ref(''),
    message = ref(''),
    failed = ref(false)
const {
    result,
    executed,
    previewing,
    invalidNode,
    error: previewError,
    runPreview,
    clearPreview,
    cancelPreview,
} = useNodePreview()
const {
    loading,
    error: loadError,
    requestLatest: request,
    cancel: cancelLoad,
} = useFlowRequest()
const loadTitle = ref('')
const status = computed(() =>
    loading.value ? loadTitle.value : writeStatus.value
)
const busy = computed(() => !!status.value || previewing.value)
const current = computed(() =>
    view.value.nodes.find((n) => n.id === selected.value)
)
const canUseModel = computed(() => can('system:llm-provider:execute'))
const modelPreview = computed(() => usesModel(view.value.nodes, current.value))
const canEdit = computed(() => allowed(draft.value.id ? 'update' : 'create'))
const canReadSource = computed(() => can('dataconnection:data-source:read'))
const canViewOutput = computed(
    () => draft.value.publishedVersion > 0 && can('dataset:definition:read')
)
const editable = computed(() => !release.value && canEdit.value && !busy.value)
const canRun = computed(
    () =>
        canReadSource.value &&
        allowed('execute') &&
        can('dataconnection:data-source:execute')
)
const canDeploy = computed(
    () =>
        !release.value &&
        allowed('publish') &&
        canReadSource.value &&
        can('pipeline:flow:read') &&
        can('dataset:definition:read') &&
        canOperate('/dataset/definitions', 'publish') &&
        canOperate('/dataset/definitions', 'create')
)
const outputs = computed(() =>
    view.value.nodes.filter((n) => n.kind === 'OUTPUT')
)
const branch = ref('true')
function boardComponent(kind: string) {
    if (kind === 'USE_LLM') return LlmBoard
    return kind === 'JOIN' || kind === 'UNION' ? CombineBoard : TransformBoard
}
const board = shallowRef<Rule>()
const boardNodes = computed(() => {
    const nodes = view.value.nodes
    const current = board.value
    return current && !nodes.some((n) => n.id === current.id)
        ? [...nodes, current]
        : nodes
})
function applyBoard(rule: Rule) {
    if (!editable.value || !canReadSource.value || rule.id !== board.value?.id)
        return
    replaceFlowNodes(replaceRule(boardNodes.value, rule))
    board.value = undefined
    select(rule.id)
}

const canvas = useTemplateRef('canvas')
const checked = ref(false),
    expanded = ref(true),
    sample = ref(canRun.value),
    boxSelect = ref(false)
const panel = ref<'' | 'details' | 'node' | 'outputs' | 'history'>(
    initial.id ? '' : 'details'
)
// 选中节点会临时打开配置，只有用户主动关闭侧栏才阻止恢复详情。
let panelClosedByUser = false
const group = ref<string[]>([])
const deployment = shallowRef<Awaited<ReturnType<typeof checkDeployment>>>()
const selectedRules = computed(() =>
    group.value.length
        ? view.value.nodes.filter((n) => group.value.includes(n.id))
        : current.value
          ? [current.value]
          : []
)
const actions = computed(() => {
    const items = selectedRules.value
    if (!items.length || items.some((item) => item.kind === 'OUTPUT')) return []
    if (items.some((item) => item.kind === 'USE_LLM'))
        return items.length === 1 ? ['OUTPUT'] : []
    if (items.length === 1) return [...boardKinds(canUseModel.value), 'OUTPUT']
    if (items.length === 2) return ['JOIN', 'UNION']
    return items.length <= 4 ? ['UNION'] : []
})

const saved = shallowRef(initial)
const dirty = computed(
    () =>
        !draft.value.id ||
        JSON.stringify(content(draft.value)) !==
            JSON.stringify(content(saved.value))
)
function content({ name, description, nodes }: Flow) {
    return { name, description, nodes }
}
const past = shallowRef<Flow[]>([]),
    future = shallowRef<Flow[]>([])
function undo() {
    const previous = past.value.at(-1)
    if (!previous || !editable.value) return
    future.value = [...future.value, draft.value]
    past.value = past.value.slice(0, -1)
    restore(previous)
}
function redo() {
    const next = future.value.at(-1)
    if (!next || !editable.value) return
    past.value = [...past.value, draft.value]
    future.value = future.value.slice(0, -1)
    restore(next)
}
function restore(item: Flow) {
    draft.value = { ...draft.value, ...content(item) }
    select('')
    clearPreview()
    message.value = ''
    checked.value = false
}
function closePanel() {
    panelClosedByUser = true
    panel.value = ''
}
function toggle(value: 'details' | 'outputs') {
    if (panel.value === value) return closePanel()
    panelClosedByUser = false
    panel.value = value
}
async function arrange() {
    replaceFlowNodes(layoutRules(draft.value.nodes))
    await nextTick()
    canvas.value?.fit()
}
const comparing = ref(false)
const issues = ref(false)
const { discard: leaving, resolve } = useUnsavedChanges(
    computed(() => dirty.value || !!board.value),
    computed(() => !!writeStatus.value),
    registerLeaveGuard
)
watch(canUseModel, (allowed) => {
    if (!allowed && modelPreview.value) clearPreview()
})
watch([canReadSource, canRun], ([read, execute], [, previousExecute]) => {
    if (!read || !execute) {
        if (loading.value) cancelLoad()
        clearPreview()
    }
    if (execute !== previousExecute) sample.value = execute
    if (!read) {
        copied = []
        board.value = undefined
        deployment.value = undefined
    }
})
const differences = computed(() =>
    ruleDifferences(historical.value?.nodes ?? [], draft.value.nodes)
)
function select(id: string) {
    if (writeStatus.value) return
    if (id !== selected.value) {
        if (loading.value) cancelLoad()
        branch.value = 'true'
        selected.value = id
        clearPreview()
    }
    group.value = []
    if (id) panel.value = 'node'
    else if (panel.value === 'node')
        panel.value = panelClosedByUser ? '' : 'details'
}
function selectGroup(ids: string[]) {
    select('')
    group.value = ids
}
function info(values: Partial<Flow>) {
    if (!editable.value) return
    past.value = [...past.value.slice(-49), draft.value]
    future.value = []
    checked.value = false
    draft.value = { ...draft.value, ...values }
    message.value = ''
}
function replaceFlowNodes(nodes: Rule[]) {
    if (!editable.value) return
    info({ nodes })
    clearPreview()
}
function edit(rule: Rule) {
    replaceFlowNodes(replaceRule(draft.value.nodes, rule))
}
function renameBoard(label: string) {
    if (!current.value) return
    edit({ ...current.value, label: label || undefined })
}
function canAdd(kind: string) {
    const nodes = draft.value.nodes
    if (nodes.length >= MAX_NODES || (kind === 'USE_LLM' && !canUseModel.value))
        return false
    if (kind === 'SOURCE')
        return (
            canReadSource.value &&
            nodes.filter((n) => n.kind === 'SOURCE').length < MAX_SOURCES
        )
    if (isBoard(kind) && !canReadSource.value) return false
    return kind !== 'OUTPUT' || outputs.value.length < MAX_OUTPUTS
}
const dragging = ref('')
function place(x: number, y: number) {
    if (dragging.value) add(dragging.value, { x, y })
    dragging.value = ''
}
function add(kind: string, position?: { x: number; y: number }) {
    if (!editable.value || !canAdd(kind)) return
    const inputs = selectedRules.value.filter((item) => item.kind !== 'OUTPUT')
    if (
        kind !== 'OUTPUT' &&
        kind !== 'SOURCE' &&
        inputs.some((n) => n.kind === 'USE_LLM')
    ) {
        warn('Use LLM 后可直接连接输出，其他处理请放在模型前。')
        return
    }
    if (
        isBoard(kind) &&
        inputs.length > (kind === 'JOIN' ? 2 : kind === 'UNION' ? 4 : 1)
    ) {
        warn('请减少选择的输入数量。')
        return
    }
    const parent = inputs.length === 1 || isBoard(kind) ? inputs[0] : undefined
    const preferred =
        position ?? (parent ? { x: parent.x + 222, y: parent.y } : undefined)
    const anchor = position
        ? undefined
        : (canvas.value?.visiblePosition(preferred) ?? preferred)
    const spot = anchor
        ? freePosition(draft.value.nodes, anchor.x, anchor.y)
        : undefined
    const node = {
        ...createRule(kind, draft.value.nodes, parent),
        ...spot,
        ...position,
    }
    if (kind !== 'SOURCE' && parent)
        node.inputs = inputs.map((item) => port(item, branch.value))
    if (isBoard(kind)) {
        board.value = node
        return
    }
    if (kind === 'OUTPUT' && outputs.value.length) {
        const prefix = draft.value.name || '输出'
        let number = 2
        while (
            outputs.value.some(
                (output) => output.label === prefix + ' ' + number
            )
        )
            number++
        node.label = prefix + ' ' + number
    }
    replaceFlowNodes([...draft.value.nodes, node])
    select(node.id)
}
function remove() {
    const removed = new Set([...group.value, selected.value])
    replaceFlowNodes(
        draft.value.nodes
            .filter((n) => !removed.has(n.id))
            .map((n) => ({
                ...n,
                inputs: n.inputs.filter((id) => !removed.has(sourceId(id))),
            }))
    )
    select('')
}
function deleteKey(event: KeyboardEvent) {
    if (event.key !== 'Delete' || event.repeat || event.defaultPrevented) return
    if (
        !editable.value ||
        board.value ||
        deployment.value ||
        leaving.value ||
        comparing.value ||
        issues.value
    )
        return
    if (
        event.target instanceof Element &&
        event.target.closest(
            'input,textarea,select,[contenteditable=true],[role=combobox]'
        )
    )
        return
    if (canvas.value?.deleteSelectedEdges()) {
        event.preventDefault()
        return
    }
    if (!selected.value && !group.value.length) return
    event.preventDefault()
    remove()
}
// 剪贴内容只随当前编辑器存活，重建内部连线，外部输入仅在原节点仍存在时保留。
let copied: Rule[] = []
function shortcut(event: KeyboardEvent) {
    if (
        !editable.value ||
        board.value ||
        deployment.value ||
        leaving.value ||
        comparing.value ||
        issues.value ||
        event.repeat
    )
        return
    if (
        event.target instanceof Element &&
        event.target.closest(
            'input,textarea,select,[contenteditable=true],[role=combobox]'
        )
    )
        return
    if (!event.ctrlKey && !event.metaKey) return
    const key = event.key.toLowerCase()
    if (
        key === 'c' &&
        selectedRules.value.length &&
        !window.getSelection()?.toString()
    ) {
        event.preventDefault()
        copied = selectedRules.value
    } else if (key === 'v' && copied.length && canReadSource.value) {
        event.preventDefault()
        const nodes = draft.value.nodes
        const combined = [...nodes, ...copied]
        if (
            combined.length > MAX_NODES ||
            combined.filter((item) => item.kind === 'OUTPUT').length >
                MAX_OUTPUTS ||
            combined.filter((item) => item.kind === 'SOURCE').length >
                MAX_SOURCES
        ) {
            warn('粘贴后超出管道节点、来源或输出数量上限。')
            return
        }
        const clones = copyRules(nodes, copied)
        replaceFlowNodes([...nodes, ...clones])
        selectGroup(clones.map((n) => n.id))
    } else if (key === 'z') {
        event.preventDefault()
        if (event.shiftKey) redo()
        else undo()
    }
}
function warn(reason: string) {
    failed.value = true
    message.value = reason
}
function success(text: string) {
    failed.value = false
    message.value = text
}
async function load<T>(
    title: string,
    operation: (signal: AbortSignal) => Promise<T>
) {
    if (busy.value) return
    loadTitle.value = title
    message.value = ''
    const data = await request(operation)
    if (loadError.value) warn(loadError.value)
    return data
}
async function switchRelease(version: number) {
    if (busy.value) return
    if (!version && !release.value) return
    const data = version
        ? await load('读取历史版本…', (signal) =>
              fetchFlow(draft.value.id, signal, version)
          )
        : undefined
    if (version && !data) return
    historical.value = data
    release.value = version
    select('')
    checked.value = false
    if (version) panel.value = 'history'
    else if (panel.value === 'history') panel.value = ''
    message.value = ''
    clearPreview()
}
function validate(nodes: Rule[]) {
    for (const node of nodes) {
        const detail = problem(node)
        if (detail) {
            select(node.id)
            warn(meta(node.kind).name + ' · ' + detail)
            return false
        }
    }
    return true
}
async function previewFlow(execute: boolean, rule?: Rule) {
    const { id, nodes } = view.value
    if (busy.value || !canReadSource.value || (execute && !canRun.value)) return
    if (usesModel(nodes, rule) && !canUseModel.value)
        return warn('缺少使用已注册模型的权限。')
    if (!rule) {
        select('')
        checked.value = false
    }
    if (!validate(rule ? [rule] : nodes)) return
    expanded.value = true
    sample.value = execute
    message.value = ''
    const output =
        rule ?? (outputs.value.length === 1 ? outputs.value[0] : undefined)
    const data = await runPreview({
        nodes,
        nodeId: rule ? port(rule, branch.value) : undefined,
        action: execute ? 'preview' : 'inspect',
        release:
            release.value && output?.kind === 'OUTPUT'
                ? { id, version: release.value, outputId: output.id }
                : undefined,
    })
    if (previewError.value) {
        const reason = previewError.value
        if (invalidNode.value) select(invalidNode.value)
        warn(reason)
    }
    if (data && !execute && !rule) checked.value = !data.issues.length
}
async function saveFlowDraft() {
    if (!draft.value.name.trim()) {
        select('')
        warn('请填写管道名称。')
        return
    }
    if (!editable.value) return
    writeStatus.value = '正在保存…'
    message.value = ''
    try {
        draft.value = await saveFlow(draft.value)
        emit('saved', draft.value.id)
        clearPreview()
        saved.value = draft.value
    } catch (e) {
        warn(flowError(e))
    } finally {
        writeStatus.value = ''
    }
}
async function prepareDeployment() {
    if (
        busy.value ||
        dirty.value ||
        !canDeploy.value ||
        !validate(draft.value.nodes)
    )
        return
    if (!outputs.value.length) {
        warn('请添加输出。')
        return
    }
    checked.value = false
    const data = await load('正在检查部署…', (signal) =>
        checkDeployment(draft.value, signal)
    )
    if (!data) return
    if (!data.length || data.some((item) => !item.fields.length)) {
        warn('没有可用输出列')
        return
    }
    checked.value = true
    deployment.value = data
}
const lifetime = new AbortController()
async function deploy() {
    if (busy.value || dirty.value || !canDeploy.value || !deployment.value)
        return
    writeStatus.value = '正在部署…'
    message.value = ''
    try {
        const datasets = await deployFlow(draft.value)
        emit('saved', draft.value.id)
        try {
            const flow = await fetchFlow(draft.value.id, lifetime.signal)
            draft.value = flow
            saved.value = flow
            selected.value = ''
            group.value = []
            clearPreview()
            panel.value = 'outputs'
            checked.value = false
            success(
                datasets.length === 1
                    ? '已部署 · ' +
                          datasets[0].name +
                          ' v' +
                          datasets[0].currentVersion
                    : '已部署 · ' + datasets.length + ' 个数据集'
            )
        } catch {
            warn('部署已成功，但未能读取最新管道。请重新打开管道。')
        }
    } catch (e) {
        checked.value = false
        warn(flowError(e))
    } finally {
        deployment.value = undefined
        writeStatus.value = ''
    }
}
onMounted(() => window.addEventListener('keydown', deleteKey))
onBeforeUnmount(() => {
    lifetime.abort()
    window.removeEventListener('keydown', deleteKey)
})
</script>
<style scoped src="./editor.css"></style>
