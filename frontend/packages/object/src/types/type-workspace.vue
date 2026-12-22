<template>
    <div class="ont-types">
        <header>
            <el-button
                text
                circle
                aria-label="返回类型列表"
                :disabled="saving"
                @click="leave">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <span class="ont-symbol-group">
                <span
                    class="ont-symbol"
                    :style="{
                        color: form.color || 'var(--el-color-primary)',
                    }">
                    <ont-icon :name="form.icon || 'lucide:box'" />
                </span>
                <sync-icon :active="syncing" />
            </span>
            <div class="ont-heading">
                <strong>{{ displayName(form) || '新建对象类型' }}</strong>
                <small>{{ form.code || '配置属性、来源与主键' }}</small>
            </div>
            <el-tag effect="plain">{{ statuses[form.status] }}</el-tag>
            <el-tag
                v-if="detail"
                type="info">
                {{ historical ? '历史版本' : '当前版本' }} V{{ detail.release }}
            </el-tag>
            <el-button
                v-if="historical && !loading"
                @click="load(0)">
                返回当前版本
            </el-button>
            <section
                v-if="
                    (editable || canDelete) &&
                    !loading &&
                    !loadError &&
                    (tab !== 'security' || dirty)
                "
                class="ont-commands">
                <el-button
                    v-if="dirty"
                    :disabled="saving"
                    @click="discard = 'reset'">
                    放弃更改
                </el-button>
                <el-button
                    v-if="editable || stagedDelete"
                    type="primary"
                    :disabled="!dirty || busy || saving"
                    @click="review = true">
                    查看更改
                </el-button>
                <el-dropdown
                    v-if="canDelete && !stagedDelete"
                    trigger="click"
                    @command="confirmDelete = true">
                    <el-button
                        circle
                        text
                        aria-label="更多操作">
                        <ont-icon name="lucide:ellipsis" />
                    </el-button>
                    <template #dropdown>
                        <el-dropdown-menu>
                            <el-dropdown-item
                                command="delete"
                                :disabled="!!deleteBlock">
                                <div class="ont-delete">
                                    删除对象类型
                                    <small v-if="deleteBlock">
                                        {{ deleteBlock }}
                                    </small>
                                </div>
                            </el-dropdown-item>
                        </el-dropdown-menu>
                    </template>
                </el-dropdown>
            </section>
        </header>
        <p
            v-if="loading"
            role="status">
            正在加载对象类型…
        </p>
        <el-alert
            v-if="loadError"
            :title="loadError"
            type="error"
            :closable="false">
            <el-button
                link
                @click="load(requested)">
                重试
            </el-button>
        </el-alert>
        <template v-if="!loading && !loadError">
            <el-alert
                v-if="success"
                type="success"
                :title="success"
                show-icon
                @close="success = ''" />
            <el-alert
                v-if="autoSyncError"
                type="error"
                :title="autoSyncError"
                show-icon
                @close="autoSyncError = ''" />
            <el-alert
                v-if="sourceError"
                type="warning"
                :title="sourceError"
                :closable="false">
                <el-button
                    link
                    @click="retrySource">
                    重试
                </el-button>
            </el-alert>
            <el-alert
                v-if="stagedDelete"
                title="已暂存删除。查看更改并保存至本体后才会删除此类型。"
                type="warning"
                show-icon
                :closable="false" />
            <el-tabs
                v-else
                v-model="tab"
                :before-leave="beforeTabChange">
                <el-tab-pane
                    label="概述"
                    name="overview">
                    <type-overview
                        v-model="form"
                        :detail="detail"
                        :editable="editable"
                        :dataset="dataset"
                        @mapping="tab = 'source'" />
                </el-tab-pane>
                <el-tab-pane
                    label="数据来源"
                    name="source">
                    <p
                        v-if="busy"
                        role="status">
                        正在加载数据集结构…
                    </p>
                    <mapping-editor
                        v-model="form"
                        :dataset="dataset"
                        :busy="busy"
                        :can-read="canRead"
                        :fixed-source="fixedSource"
                        :editable="editable && !busy"
                        @select="bind"
                        @revision="loadSource(form.datasetId, $event)" />
                </el-tab-pane>
                <el-tab-pane
                    :label="'属性 (' + form.properties.length + ')'"
                    name="properties">
                    <property-list
                        @knowledge="
                            (id, property) => emit('knowledge', id, property)
                        "
                        v-model="form"
                        :locked-properties="
                            fixedSource ? original.properties : []
                        "
                        :editable="editable"
                        :dataset="dataset"
                        :id="objectId" />
                </el-tab-pane>
                <el-tab-pane
                    label="主键与标题键"
                    name="keys">
                    <el-form
                        class="ont-keys"
                        label-position="top"
                        :disabled="!editable">
                        <el-form-item
                            label="主键"
                            required>
                            <el-select
                                filterable
                                clearable
                                :disabled="fixedSource"
                                aria-label="主键"
                                :model-value="form.identity[0]"
                                placeholder="选择唯一标识对象的属性"
                                @change="setKey">
                                <el-option
                                    v-for="p in candidates"
                                    :key="p.code"
                                    :label="p.name + ' · ' + p.code"
                                    :value="p.code" />
                            </el-select>
                        </el-form-item>
                        <p v-if="fixedSource">
                            只有未被引用且始终处于实验状态的类型支持更换主键。
                        </p>
                        <p v-else>
                            主键使用一个{{
                                form.datasetId ? '数据集' : '动作'
                            }}属性，选中后自动设为必填。隐藏属性、小数、对象引用和含默认值的属性不可用。
                        </p>
                        <el-form-item
                            label="标题键"
                            required>
                            <el-select
                                v-model="form.titleProperty"
                                filterable
                                aria-label="标题键"
                                placeholder="选择用于显示对象标题的属性">
                                <el-option
                                    v-for="p in visible"
                                    :key="p.code"
                                    :label="p.name + ' · ' + p.code"
                                    :value="p.code" />
                            </el-select>
                        </el-form-item>
                    </el-form>
                </el-tab-pane>
                <el-tab-pane
                    label="预览"
                    name="preview">
                    <p>
                        {{
                            form.datasetId
                                ? '按当前映射读取最多 20 行样例，仅供检查。保存时将再次校验。'
                                : '根据当前定义生成对象界面预览。'
                        }}
                    </p>
                    <el-button
                        v-if="canPreview"
                        type="primary"
                        :disabled="busy"
                        :loading="running"
                        @click="preview">
                        预览映射
                    </el-button>
                    <p v-else>当前账号缺少预览所需权限。</p>
                    <el-alert
                        v-if="previewError"
                        :title="previewError"
                        :closable="false"
                        type="error" />
                    <template v-if="sample && canPreview">
                        <p>
                            读取时间
                            {{ date.format(new Date(sample.readAt)) }} ·
                            {{ sample.rows.length }} 行{{
                                sample.truncated ? ' · 样例已截断' : ''
                            }}
                        </p>
                        <el-alert
                            v-if="!sample.issues.length && form.datasetId"
                            type="success"
                            :closable="false"
                            title="本次样例未发现质量问题。" />
                        <p v-if="sample.issues.length">
                            发现 {{ sample.issues.length }} 个问题{{
                                sample.issues.length > 20
                                    ? '，仅展示前 20 项'
                                    : ''
                            }}
                        </p>
                        <el-alert
                            v-for="issue in [...new Set(sample.issues)].slice(
                                0,
                                20
                            )"
                            :key="issue"
                            type="warning"
                            :title="issue"
                            :closable="false" />
                        <ont-object-preview
                            v-if="sample.schema"
                            :schema="sample.schema"
                            :fields="sample.fields"
                            :rows="sample.rows"
                            :title-property="form.titleProperty" />
                    </template>
                </el-tab-pane>
                <el-tab-pane
                    v-if="
                        detail &&
                        !historical &&
                        original.datasetId &&
                        can('object:sync:read')
                    "
                    name="sync"
                    label="对象同步">
                    <el-alert
                        v-if="dirty"
                        type="warning"
                        :closable="false"
                        title="保存或放弃当前更改后可同步对象。" />
                    <sync-panel
                        v-else-if="tab === 'sync'"
                        :detail="detail"
                        :dataset-name="dataset?.name"
                        @syncing="setSyncingState" />
                </el-tab-pane>
                <el-tab-pane
                    v-if="detail && !historical && can('object:type:security')"
                    name="security"
                    label="安全">
                    <el-alert
                        v-if="dirty"
                        type="warning"
                        title="保存或放弃当前类型更改后可配置安全策略。"
                        :closable="false" />
                    <security-panel
                        v-else-if="tab === 'security'"
                        :detail="detail"
                        @state="policyState" />
                </el-tab-pane>
                <el-tab-pane
                    v-if="detail"
                    label="版本与引用"
                    name="history">
                    <h3>引用此类型的资源</h3>
                    <p v-if="!detail.references.length">暂无引用</p>
                    <p
                        v-for="item in detail.references"
                        :key="item">
                        {{ item }}
                    </p>
                    <h3>版本记录</h3>
                    <ont-data-table
                        row-key="release"
                        :data="detail.versions">
                        <column
                            label="版本"
                            width="100">
                            <template #default="{ row }">
                                V{{ row.release }}
                            </template>
                        </column>
                        <column
                            label="保存人"
                            min-width="112"
                            show-overflow-tooltip>
                            <template #default="{ row }">
                                {{ recordCreator(row) }}
                            </template>
                        </column>
                        <column
                            label="保存时间"
                            min-width="190">
                            <template #default="{ row }">
                                {{ date.format(new Date(row.publishedAt)) }}
                            </template>
                        </column>
                        <column
                            label="数据集版本"
                            min-width="118">
                            <template #default="{ row }">
                                {{
                                    row.datasetId
                                        ? 'V' + row.revision
                                        : '无来源'
                                }}
                            </template>
                        </column>
                        <column
                            width="100"
                            fixed="right">
                            <template #default="{ row }">
                                <el-button
                                    link
                                    type="primary"
                                    :disabled="
                                        dirty || row.release === detail.release
                                    "
                                    @click="load(row.release)">
                                    {{
                                        row.release === detail.release
                                            ? '查看中'
                                            : '查看'
                                    }}
                                </el-button>
                            </template>
                        </column>
                    </ont-data-table>
                    <p v-if="dirty">保存或放弃当前更改后可查看历史版本。</p>
                </el-tab-pane>
            </el-tabs>
            <footer v-if="!objectId && editable">
                <el-button
                    v-if="step > 0"
                    @click="tab = steps[step - 1]">
                    上一步
                </el-button>
                <el-button
                    v-if="step < steps.length - 1"
                    type="primary"
                    :disabled="busy"
                    @click="tab = steps[step + 1]">
                    下一步 · {{ labels[step + 1] }}
                </el-button>
                <el-button
                    v-else
                    type="primary"
                    :disabled="!dirty || busy || saving || !maySave"
                    @click="review = true">
                    保存至本体
                </el-button>
            </footer>
        </template>
        <ont-confirm-dialog
            v-if="confirmDelete && canDelete && !deleteBlock"
            title="删除对象类型"
            :message="
                '确定暂存删除「' +
                displayName(form) +
                '」？保存至本体前可放弃更改。'
            "
            confirm-text="暂存删除"
            confirm-icon="lucide:trash-2"
            @close="confirmDelete = false"
            @confirm="stageDelete" />
        <ont-confirm-dialog
            v-if="discard"
            title="放弃更改"
            message="未保存的更改将丢失。"
            confirm-text="确认放弃"
            confirm-icon="lucide:undo-2"
            @close="discard = undefined"
            @confirm="reset" />
        <ont-management-dialog
            v-if="review && (stagedDelete ? canDelete : editable)"
            title="查看更改"
            :description="
                (stagedDelete ? '删除' : objectId ? '更新' : '创建') +
                '对象类型 · ' +
                displayName(form)
            "
            save-text="保存至本体"
            :busy="saving"
            :save-disabled="!!problems.length || !maySave || !dirty"
            @close="closeReview"
            @save="save">
            <el-alert
                v-if="!stagedDelete && !maySave"
                title="保存数据集映射还需要对象预览、数据集、管道和来源相关权限。"
                type="warning"
                :closable="false" />
            <el-alert
                v-if="saveError"
                :title="saveError"
                type="error"
                :closable="false" />
            <el-alert
                v-if="problems.length"
                :title="problems.join('。')"
                type="error"
                :closable="false" />
            <el-alert
                v-if="breaking"
                title="更换主键或数据来源可能改变对象身份。只有未被引用且始终处于实验状态的类型支持此变更。"
                type="warning"
                :closable="false" />
            <el-alert
                v-if="stagedDelete"
                type="warning"
                title="保存后将删除该对象类型及其属性映射，保留源数据集。仍被引用的对象类型无法删除。"
                :closable="false" />
            <ul v-else>
                <li
                    v-for="change in changes"
                    :key="change">
                    {{ change }}
                </li>
            </ul>
            <p v-if="detail?.references.length">
                涉及引用 · {{ detail.references.join('、') }}
            </p>
            <p v-if="!stagedDelete">
                保存后立即生效。{{
                    form.datasetId
                        ? '将打开对象类型详情页，并自动同步对象数据。'
                        : '将打开对象类型详情页。'
                }}
            </p>
        </ont-management-dialog>
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import {
    ElTabs,
    ElTabPane,
    ElButton,
    ElDropdown,
    ElDropdownMenu,
    ElDropdownItem,
    ElTag,
    ElAlert,
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElTableColumn,
} from 'element-plus'
import {
    recordCreator,
    OntIcon,
    OntDataTable,
    OntManagementDialog,
    OntConfirmDialog,
    usePermissions,
} from '@ontoaxis/ui'
import { OntObjectPreview } from '@ontoaxis/renderer'
import {
    failureMessage,
    prepareInternalRouteInNewTab,
    requestKey,
} from '@ontoaxis/web'
import {
    fetchDetail,
    fetchDataset,
    deleteType,
    saveType,
    previewMapping,
    message,
    date,
    path,
    type Detail,
    type Definition,
    type Dataset,
    type Preview,
} from './api'
import {
    blank,
    mapped,
    mappingCheck,
    statuses,
    displayName,
    effectiveCode,
} from './rules'
import PropertyList from './property-list.vue'
import MappingEditor from './mapping-editor.vue'
import TypeOverview from './type-overview.vue'
import { describeChanges } from './describe-changes'
import SyncPanel from '../sync/sync-panel.vue'
import SyncIcon from '../sync/sync-icon.vue'
import { startSync } from '../sync/api'
import SecurityPanel from '../security/security-panel.vue'
import { ElMessageBox } from 'element-plus'
const { id, datasetId, revision, autoSync } = defineProps<{
    id?: string
    datasetId?: string
    revision?: number
    autoSync?: boolean
}>()
const emit = defineEmits<{
    close: []
    autoSyncConsumed: []
    knowledge: [id: string, property: string]
}>()
const { can, canOperate } = usePermissions()
const objectId = ref(id ?? ''),
    detail = ref<Detail>(),
    form = ref<Definition>(blank()),
    dataset = ref<Dataset>(),
    sample = ref<Preview>()
const steps = ['overview', 'source', 'properties', 'keys', 'preview'],
    labels = ['概述', '数据来源', '属性', '主键与标题键', '预览']
const tab = ref(steps[0]),
    step = computed(() => steps.indexOf(tab.value))
const requested = ref(0),
    saving = ref(false),
    busy = ref(false),
    running = ref(false),
    loading = ref(false)
const loadError = ref(''),
    previewError = ref(''),
    sourceError = ref(''),
    success = ref(''),
    saveError = ref(''),
    autoSyncing = ref(false),
    autoSyncError = ref(''),
    panelSyncing = ref(false)
const syncing = computed(
    () =>
        autoSyncing.value ||
        panelSyncing.value ||
        detail.value?.summary.syncing === true
)
const review = ref(false),
    confirmDelete = ref(false),
    stagedDelete = ref(false),
    discard = ref<'exit' | 'reset'>()
const Column = ElTableColumn<Detail['versions'][number]>
const original = computed(() => detail.value?.definition ?? blank())
const historical = computed(
    () =>
        detail.value &&
        detail.value.release !== detail.value.summary.publishedVersion
)
const editable = computed(
    () =>
        !historical.value &&
        canOperate(path, objectId.value ? 'update' : 'create')
)
const fixedSource = computed(
    () =>
        !!detail.value &&
        (detail.value.definition.status !== 'EXPERIMENTAL' ||
            detail.value.references.length > 0)
)
const canDelete = computed(
    () => !!detail.value && !historical.value && canOperate(path, 'delete')
)
const deleteBlock = computed(() => {
    if (original.value.status === 'ACTIVE') return '活跃的对象类型无法删除'
    if (dirty.value) return '请先保存或放弃当前更改'
    return ''
})
const canRead = computed(() => can('dataset:definition:read'))
const hasSourceAccess = computed(
    () =>
        canRead.value &&
        can('dataset:definition:execute') &&
        can('pipeline:flow:read') &&
        can('dataconnection:data-source:read') &&
        can('dataconnection:data-source:execute') &&
        can('object:type:execute')
)
const canPreview = computed(
    () =>
        canOperate(path, 'execute') &&
        (!form.value.datasetId || hasSourceAccess.value)
)
const maySave = computed(() =>
    stagedDelete.value
        ? canDelete.value
        : editable.value &&
          (!(form.value.datasetId || original.value.datasetId) ||
              hasSourceAccess.value)
)
const snapshot = computed(() => JSON.stringify(form.value))
const dirty = computed(
    () =>
        stagedDelete.value || snapshot.value !== JSON.stringify(original.value)
)
const breaking = computed(
    () =>
        detail.value &&
        (original.value.datasetId !== form.value.datasetId ||
            original.value.identity[0] !== form.value.identity[0])
)
const changes = computed(() =>
    describeChanges(original.value, form.value, dataset.value?.name)
)
const problems = computed(() =>
    stagedDelete.value ? [] : mappingCheck(form.value, dataset.value)
)
const visible = computed(() =>
    form.value.properties.filter((p) => p.display !== 'HIDDEN')
)
const candidates = computed(() =>
    visible.value.filter(
        (p) =>
            !p.defaultValue &&
            p.type !== 'DECIMAL' &&
            p.type !== 'REFERENCE' &&
            p.source === (form.value.datasetId ? 'DATASET' : 'ACTION')
    )
)
function setKey(code?: string) {
    form.value.identity = code ? [code] : []
    const key = form.value.properties.find((p) => p.code === code)
    if (key) key.required = true
}
let source: AbortController | undefined, trial: AbortController | undefined
const controller = new AbortController()
const body = () => ({
    version: detail.value?.summary.version ?? 0,
    definition: { ...form.value, code: effectiveCode(form.value) },
})
function invalidatePreview() {
    trial?.abort()
    sample.value = undefined
    previewError.value = ''
    success.value = ''
}
watch(snapshot, invalidatePreview)
watch(canPreview, (allowed) => {
    if (!allowed) invalidatePreview()
})
function bind(value?: Dataset, remap = false) {
    dataset.value = value
    sourceError.value = ''
    const d = form.value
    // 无来源时主键由动作维护，首次绑定后必须重新选择数据集属性作为主键。
    if (!d.datasetId && value) d.identity = []
    if (d.datasetId && d.datasetId !== value?.id && !remap) {
        for (const p of d.properties)
            if (p.source === 'DATASET') {
                p.field = ''
                if (!value) p.source = 'ACTION'
            }
    }
    d.datasetId = value?.id ?? ''
    d.revision = value?.revision ?? 0
    if (value && !d.properties.length && value.fields.length <= 100)
        form.value = mapped(d, value.fields)
}
let retrySource = () => {}
async function loadSource(key: string, version: number, existing = false) {
    source?.abort()
    const current = (source = new AbortController())
    busy.value = true
    sourceError.value = ''
    retrySource = () => void loadSource(key, version, existing)
    try {
        const value = await fetchDataset(key, version, current.signal)
        if (current.signal.aborted) return
        if (existing) dataset.value = value
        else bind(value)
    } catch (e) {
        if (!current.signal.aborted) sourceError.value = message(e)
    } finally {
        if (source === current) busy.value = false
    }
}
function display(value: Detail) {
    invalidatePreview()
    detail.value = value
    form.value = structuredClone(value.definition)
    objectId.value = value.summary.id
    tab.value = 'overview'
}
async function load(release: number) {
    if (loading.value) return
    invalidatePreview()
    requested.value = release
    loading.value = true
    loadError.value = ''
    source?.abort()
    try {
        const result = await fetchDetail(
            objectId.value,
            release,
            controller.signal
        )
        if (controller.signal.aborted) return
        display(result)
        dataset.value = undefined
        sourceError.value = ''
        if (canRead.value && result.definition.datasetId)
            void loadSource(
                result.definition.datasetId,
                result.definition.revision,
                true
            )
        runInitialAutoSync()
    } catch (e) {
        loadError.value = message(e)
    } finally {
        loading.value = false
    }
}
async function preview() {
    if (running.value || !canPreview.value) return
    previewError.value = problems.value.join('。')
    if (previewError.value) return
    running.value = true
    sample.value = undefined
    const run = (trial = new AbortController())
    try {
        const result = await previewMapping(body(), run.signal)
        if (!run.signal.aborted) sample.value = result
    } catch (e) {
        if (!run.signal.aborted) previewError.value = message(e)
    } finally {
        running.value = false
    }
}
let autoSyncHandled = false
function objectDetailHref(id: string, sync: boolean) {
    const query = new URLSearchParams({ id })
    if (sync) query.set('sync', '1')
    return path + '?' + query
}
function runInitialAutoSync() {
    if (!autoSync || autoSyncHandled || !detail.value) return
    autoSyncHandled = true
    emit('autoSyncConsumed')
    if (!detail.value.definition.datasetId || historical.value) return
    void runAutoSync()
}
function setSyncingState(value: boolean) {
    panelSyncing.value = value
    if (detail.value) detail.value.summary.syncing = value
}
async function runAutoSync() {
    const current = detail.value
    if (!current || !current.definition.datasetId || historical.value) return
    if (
        autoSyncing.value ||
        current.summary.syncing ||
        !can('object:sync:read') ||
        !can('object:sync:execute') ||
        !hasSourceAccess.value
    )
        return
    autoSyncing.value = true
    autoSyncError.value = ''
    try {
        const result = await startSync(current.summary.id, {
            release: current.release,
            preview: false,
            retryOf: '',
            cursorField: '',
            runId: requestKey(),
        })
        if (controller.signal.aborted) return
        if (result.status === 'SUCCEEDED') {
            success.value =
                '已自动同步对象数据：新增 ' +
                result.created +
                '、更新 ' +
                result.updated +
                '、未变化 ' +
                result.unchanged +
                (result.missing ? '、待删除 ' + result.missing : '')
        } else {
            const reason = result.issues.join('；')
            autoSyncError.value =
                '自动同步未完成' +
                (reason ? '：' + reason : '，请在「对象同步」中查看记录。')
        }
    } catch (e) {
        if (!controller.signal.aborted)
            autoSyncError.value = '自动同步未完成：' + failureMessage(e)
    } finally {
        autoSyncing.value = false
        if (detail.value) detail.value.summary.syncing = false
    }
}
function closeReview() {
    review.value = false
    saveError.value = ''
}
function stageDelete() {
    if (!canDelete.value || deleteBlock.value) return
    confirmDelete.value = false
    stagedDelete.value = true
    invalidatePreview()
}
async function save() {
    if (saving.value || !maySave.value || !dirty.value || problems.value.length)
        return
    const creating = !objectId.value && !stagedDelete.value
    const detailTab = creating ? prepareInternalRouteInNewTab() : null
    saving.value = true
    saveError.value = ''
    try {
        if (stagedDelete.value) {
            if (!detail.value || original.value.status === 'ACTIVE') return
            await deleteType(detail.value.summary)
            if (!controller.signal.aborted) emit('close')
            return
        }
        const result = await saveType(
            objectId.value,
            body(),
            !!original.value.datasetId
        )
        if (controller.signal.aborted) {
            detailTab?.close()
            return
        }
        review.value = false
        if (creating && detailTab) {
            void detailTab.navigate(
                objectDetailHref(
                    result.summary.id,
                    Boolean(result.definition.datasetId)
                )
            )
            emit('close')
            return
        }
        detailTab?.close()
        display(result)
        await nextTick()
        success.value = '已保存至本体 · V' + result.summary.publishedVersion
        if (creating && result.definition.datasetId) void runAutoSync()
    } catch (e) {
        detailTab?.close()
        saveError.value = message(e)
    } finally {
        saving.value = false
    }
}
let policyDirty = false,
    policyBusy = false
function policyState(changed: boolean, pending: boolean) {
    policyDirty = changed
    policyBusy = pending
}
async function beforeTabChange() {
    if (policyBusy) return false
    if (!policyDirty) return true
    try {
        await ElMessageBox.confirm(
            '安全策略尚未保存。确定放弃当前修改吗？',
            '离开安全页',
            {
                confirmButtonText: '放弃修改',
                cancelButtonText: '继续编辑',
                closeOnClickModal: false,
            }
        )
        return true
    } catch {
        return false
    }
}
async function leave() {
    if (!(await beforeTabChange())) return
    if (dirty.value) discard.value = 'exit'
    else emit('close')
}
function reset() {
    if (discard.value === 'exit' || !objectId.value) emit('close')
    else if (stagedDelete.value) stagedDelete.value = false
    else void load(0)
    discard.value = undefined
}
onMounted(() => {
    if (id) void load(0)
    else if (datasetId && canRead.value) {
        tab.value = 'source'
        void loadSource(
            datasetId,
            Number.isSafeInteger(revision) && Number(revision) > 0
                ? Number(revision)
                : 0
        )
    }
})
onBeforeUnmount(() => {
    source?.abort()
    controller.abort()
    trial?.abort()
})
</script>
<style scoped>
.ont-types {
    display: grid;
    gap: 16px;
    grid-template-columns: minmax(0, 1fr);
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color-light);
    border-radius: 14px;
    padding: clamp(12px, 2vw, 26px);
}
header,
.ont-commands,
footer {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 12px;
}
.ont-heading {
    display: grid;
    gap: 4px;
    min-width: 0;
    overflow-wrap: anywhere;
}
.ont-symbol-group {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    flex: 0 0 auto;
}
.ont-symbol {
    font-size: 30px;
}
.ont-heading strong {
    font-size: 20px;
}
.ont-heading small,
p {
    color: var(--el-text-color-secondary);
}
.ont-delete {
    display: grid;
}
.ont-commands {
    margin-left: auto;
}
.ont-commands button,
footer button {
    margin: 0;
}
footer {
    justify-content: flex-end;
    padding-top: 16px;
    border-top: 1px solid var(--el-border-color-light);
}
.ont-keys {
    max-width: 520px;
}
li,
p {
    line-height: 1.6;
    overflow-wrap: anywhere;
}
</style>
