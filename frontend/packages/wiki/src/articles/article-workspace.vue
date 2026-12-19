<template>
    <section class="ont-workspace">
        <header class="ont-actions">
            <el-button
                text
                :disabled="busy"
                @click="emit('back')">
                <template #icon><ont-icon name="lucide:arrow-left" /></template>
                知识库
            </el-button>
            <el-tag
                v-if="summary"
                type="info">
                {{
                    release ? '历史版本 V' + release : statuses[summary.status]
                }}
            </el-tag>
            <el-tag
                v-else-if="!id"
                type="info">
                新建词条
            </el-tag>
            <span class="ont-spacer" />
            <template v-if="editing">
                <el-button
                    v-if="summary"
                    :disabled="busy"
                    @click="cancel">
                    取消编辑
                </el-button>
                <el-button
                    type="primary"
                    :loading="busy"
                    @click="saveArticleDraft">
                    保存草稿
                </el-button>
            </template>
            <template v-else-if="summary">
                <template
                    v-if="
                        live && permissions.can('system:llm-provider:execute')
                    ">
                    <el-button
                        v-if="can('update')"
                        @click="retrieval = 'index'">
                        建立索引
                    </el-button>
                    <el-button @click="retrieval = 'compare'">
                        核对冲突
                    </el-button>
                </template>
                <el-button
                    v-if="summary.release"
                    @click="history = true">
                    发布历史
                </el-button>
                <el-button
                    v-if="release"
                    @click="openArticleVersion(0)">
                    返回工作版本
                </el-button>
                <template v-else>
                    <el-button
                        v-if="can('update') && summary.status !== 'PENDING'"
                        @click="start">
                        编辑
                    </el-button>
                    <el-button
                        v-for="action in available"
                        :key="action"
                        :type="buttonType(action)"
                        @click="confirm(action)">
                        {{ transitions[action] }}
                    </el-button>
                </template>
            </template>
        </header>
        <knowledge-retrieval
            v-if="retrieval && article"
            :mode="retrieval"
            :article="article"
            :fetch-models="fetchModels"
            @close="retrieval = undefined" />
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                link
                @click="load">
                重试
            </el-button>
        </el-alert>
        <el-alert
            v-if="liveError"
            type="warning"
            :closable="false"
            title="无法核对生效版本，暂不能建立索引或核对冲突。">
            <el-button
                link
                @click="verify">
                重试
            </el-button>
        </el-alert>
        <div v-if="loading">正在读取词条…</div>
        <el-alert
            v-if="problem && !command"
            type="error"
            :title="problem"
            :closable="false" />
        <el-form
            v-if="d"
            class="ont-article"
            label-position="top"
            :disabled="busy"
            @submit.prevent>
            <el-card class="ont-document">
                <template v-if="editing">
                    <el-form-item
                        label="词条标题"
                        required>
                        <el-input
                            v-model="d.title"
                            placeholder="输入词条标题"
                            :maxlength="120" />
                    </el-form-item>
                    <pdf-import
                        v-if="
                            permissions.can('dataconnection:file:read') &&
                            permissions.can('dataconnection:file:export')
                        "
                        v-model="d.body" />
                    <article-editor v-model="d.body" />
                </template>
                <template v-else>
                    <small>{{ d.topic }} / {{ categories[d.category] }}</small>
                    <h1>{{ d.title }}</h1>
                    <pdf-viewer
                        v-if="
                            pdfId &&
                            pdfPages.length &&
                            permissions.can('dataconnection:file:export')
                        "
                        :key="pdfId"
                        :id="pdfId"
                        :pages="pdfPages"
                        :initial="Number(route.query.pdfPage)" />
                    <article-content
                        :body="displayBody(d.body) || '未填写正文'" />
                </template>
            </el-card>
            <el-card class="ont-properties">
                <template #header>词条信息</template>
                <el-alert
                    v-if="summary?.comment"
                    :title="summary.comment"
                    type="info"
                    :closable="false" />
                <template v-if="editing">
                    <el-form-item
                        label="主题"
                        required>
                        <el-select
                            v-model="d.topic"
                            filterable
                            allow-create
                            default-first-option
                            placeholder="选择主题，输入新主题后回车">
                            <el-option
                                v-for="t in topics"
                                :key="t"
                                :label="t"
                                :value="t" />
                        </el-select>
                    </el-form-item>
                    <el-form-item
                        label="知识类别"
                        required>
                        <el-select v-model="d.category">
                            <el-option
                                v-for="(title, key) in categories"
                                :key="key"
                                :value="key"
                                :label="title" />
                        </el-select>
                    </el-form-item>
                    <el-form-item label="别名">
                        <el-select
                            v-model="d.aliases"
                            multiple
                            filterable
                            allow-create
                            default-first-option
                            :multiple-limit="20"
                            placeholder="输入别名后回车" />
                    </el-form-item>
                    <el-form-item label="适用范围">
                        <el-input
                            v-model="d.scope"
                            type="textarea"
                            :maxlength="1000"
                            placeholder="说明适用的业务场景和前提" />
                    </el-form-item>
                    <el-form-item label="来源">
                        <el-input
                            v-model="d.source"
                            type="textarea"
                            :maxlength="2000"
                            placeholder="审核前请填写来源及依据" />
                    </el-form-item>
                    <el-form-item
                        v-for="(label, key) in dates"
                        :key="key"
                        :label="label">
                        <el-date-picker
                            v-model="d[key]"
                            type="date"
                            value-format="YYYY-MM-DD"
                            value-on-clear=""
                            placeholder="不限" />
                    </el-form-item>
                </template>
                <template v-else>
                    <h4>别名</h4>
                    <p>{{ d.aliases.join('、') || '无' }}</p>
                    <h4>适用范围</h4>
                    <p>{{ d.scope || '未填写' }}</p>
                    <h4>有效期</h4>
                    <p>
                        {{ d.validFrom || '不限' }} 至
                        {{ d.validUntil || '不限' }}
                    </p>
                    <h4>来源</h4>
                    <p>{{ d.source || '未填写' }}</p>
                </template>
                <details v-if="article?.origin">
                    <summary>提炼记录</summary>
                    <p>
                        {{
                            originNames[
                                article.origin.kind as keyof typeof originNames
                            ]
                        }}
                        · {{ article.origin.model || '人工整理' }}
                    </p>
                    <p v-if="article.origin.sourceId">
                        来源 {{ article.origin.sourceId }} · V{{
                            article.origin.sourceVersion
                        }}
                    </p>
                    <p>提炼批次 {{ article.origin.batchId }}</p>
                    <p v-if="article.origin.model">
                        配置 V{{ article.origin.providerVersion }} · 提示词 V{{
                            article.origin.promptVersion
                        }}
                    </p>
                    <p>{{ formatRecordTime(article.origin.createdAt) }}</p>
                </details>
                <h4>关联资源</h4>
                <p v-if="!d.references.length && !editing">暂无关联</p>
                <div
                    v-for="item in d.references"
                    :key="referenceKey(item)"
                    class="ont-resource">
                    <reference-link
                        :value="item"
                        :related="!editing" />
                    <el-button
                        v-if="editing"
                        type="danger"
                        link
                        @click="
                            d.references = d.references.filter(
                                (r) => r !== item
                            )
                        ">
                        移除
                    </el-button>
                </div>
                <el-button
                    v-if="editing"
                    :disabled="d.references.length >= 20"
                    @click="choosing = true">
                    关联资源
                </el-button>
                <ont-record-details
                    v-if="summary"
                    :record="summary" />
            </el-card>
        </el-form>
        <reference-picker
            v-if="choosing"
            @add="add"
            @close="choosing = false" />
        <ont-management-dialog
            v-if="conflict && d"
            title="核对词条差异"
            width="min(94vw,860px)"
            @close="conflict = undefined">
            <article-comparison
                :left="conflict.definition"
                :right="d"
                :left-label="
                    conflict.summary.id === id ? '最近保存版本' : '已有同名词条'
                "
                right-label="本次修改" />
            <template #footer>
                <el-button @click="conflict = undefined">返回词条</el-button>
            </template>
        </ont-management-dialog>
        <article-history
            v-if="history && article"
            :current="article"
            :release="release"
            :id="id"
            @close="history = false"
            @open="openArticleVersion" />
        <ont-management-dialog
            v-if="command"
            :title="transitions[command]"
            :description="summary?.title"
            :busy="busy"
            :save-text="transitions[command]"
            @close="clear"
            @save="submitTransition">
            <el-alert
                v-if="command === 'delete'"
                type="warning"
                title="删除词条后无法撤销。"
                :closable="false" />
            <el-alert
                v-if="command === 'retire'"
                type="warning"
                title="废止后不再作为生效知识检索。"
                :closable="false" />
            <el-form
                v-if="command !== 'delete'"
                label-position="top">
                <el-form-item
                    label="处理意见"
                    :required="command === 'reject'">
                    <el-input
                        v-model="comment"
                        type="textarea"
                        :maxlength="500"
                        :rows="3"
                        placeholder="填写处理意见" />
                </el-form-item>
            </el-form>
            <el-alert
                v-if="problem"
                type="error"
                :title="problem"
                :closable="false" />
        </ont-management-dialog>
        <ont-confirm-dialog
            v-if="discard"
            title="放弃修改？"
            message="离开后将丢失未保存的内容。"
            confirm-text="放弃修改"
            confirm-icon="lucide:trash-2"
            @close="resolve(false)"
            @confirm="resolve(true)" />
    </section>
</template>
<script setup lang="ts">
import { ref, computed, watch, onScopeDispose, shallowRef } from 'vue'
import {
    onBeforeRouteLeave,
    onBeforeRouteUpdate,
    useRoute,
    useRouter,
} from 'vue-router'
import {
    ElAlert,
    ElButton,
    ElCard,
    ElTag,
    ElInput,
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElDatePicker,
} from 'element-plus'
import {
    OntManagementDialog,
    formatRecordTime,
    OntRecordDetails,
    OntConfirmDialog,
    OntIcon,
    usePermissions,
    useUnsavedChanges,
} from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import {
    path,
    originNames,
    categories,
    statuses,
    transitions,
    changeArticle,
    saveArticle,
    fetchArticle,
    fetchArticles,
    findSameTitle,
    type Definition,
    type Reference,
    type Detail,
    type ModelReader,
} from './api'
import { useQuery } from './use-query'
import ReferencePicker from './reference-picker.vue'
import ReferenceLink from './reference-link.vue'
import ArticleEditor from './article-editor.vue'
import PdfImport from './pdf-import.vue'
import PdfViewer from './pdf-viewer.vue'
import { original, displayBody, pagesOf } from './pdf-document'
import ArticleContent from './article-content.vue'
import KnowledgeRetrieval from './knowledge-retrieval.vue'
import ArticleHistory from './article-history.vue'
import ArticleComparison from './article-comparison.vue'
const retrieval = ref<'index' | 'compare'>()
const props = defineProps<{
    fetchModels: ModelReader
    id: string
    release: number
    topic: string
    topics: string[]
    related?: Reference
}>()
const emit = defineEmits<{ back: []; changed: [] }>()
const dates = { validFrom: '生效日期', validUntil: '到期日期' }
const route = useRoute(),
    router = useRouter()
const permissions = usePermissions()
const can = (action: string) => permissions.canOperate(path, action)
const {
    data: article,
    error,
    loading,
    load,
} = useQuery(
    () => props.id,
    async (signal) => {
        if (props.id) return fetchArticle(props.id, props.release, signal)
    }
)
const summary = computed(() => article.value?.summary)
// 历史快照也标注为已发布，检索操作只适用于当前生效的那一版。
const {
    data: live,
    error: liveError,
    load: verify,
} = useQuery(
    () => [summary.value, permissions.can('system:llm-provider:execute')],
    async (signal) => {
        const row = summary.value
        if (
            !row?.release ||
            row.status !== 'PUBLISHED' ||
            !permissions.can('system:llm-provider:execute')
        )
            return false
        const { items } = await fetchArticles(
            { published: 'true', q: row.title },
            1,
            signal
        )
        return items.some(
            (item) => item.id === row.id && item.release === row.release
        )
    }
)
const conflict = shallowRef<Detail>()
const controller = new AbortController()
onScopeDispose(() => controller.abort())
const initial: Definition = {
    title: '',
    body: '',
    topic: props.topic,
    category: 'TERM',
    aliases: [],
    scope: '',
    source: '',
    validFrom: '',
    validUntil: '',
    references: props.related ? [props.related] : [],
}
const d = ref<Definition>()
const pdfId = computed(() => original(d.value?.body ?? ''))
const pdfPages = computed(() => pagesOf(d.value?.body ?? ''))
const editing = ref(!props.id),
    history = ref(false),
    choosing = ref(false),
    busy = ref(false)
const comment = ref(''),
    problem = ref('')
const dirty = computed(
    () =>
        editing.value &&
        JSON.stringify(d.value) !==
            JSON.stringify(article.value?.definition ?? initial)
)
const { discard, canLeave, resolve } = useUnsavedChanges(
    dirty,
    busy,
    (guard) => {
        onBeforeRouteLeave(guard)
        onBeforeRouteUpdate(guard)
    }
)
function reset() {
    d.value = article.value
        ? structuredClone(article.value.definition)
        : props.id
          ? undefined
          : structuredClone(initial)
}
watch(article, reset, { immediate: true })
function start() {
    reset()
    clear()
    editing.value = true
}
async function cancel() {
    if (!(await canLeave())) return
    editing.value = false
    clear()
    reset()
}
function openArticleVersion(release: number) {
    history.value = false
    void router.push({
        path,
        query: {
            ...route.query,
            release: release ? String(release) : undefined,
            pdfPage: undefined,
        },
    })
}
type Command = keyof typeof transitions
const command = ref<Command>()
const available = computed(() => {
    const row = summary.value
    const items: Command[] = []
    if (!row) return items
    if (row.status === 'PENDING') {
        if (can('approve')) {
            items.push('reject')
            if (can('publish')) items.push('publish')
        }
    } else {
        if (can('delete') && (!row.release || row.status === 'RETIRED'))
            items.push('delete')
        if (can('publish') && row.release && row.status !== 'RETIRED')
            items.push('retire')
        if (can('update') && row.status === 'DRAFT') items.push('submit')
    }
    return items
})
function buttonType(action: Command) {
    if (action === 'submit' || action === 'publish') return 'primary'
    return 'danger'
}
function referenceKey(row: Reference) {
    return [row.kind, row.refId, row.property].join('/')
}
function add(item: Reference) {
    choosing.value = false
    if (
        d.value &&
        !d.value.references.some((r) => referenceKey(r) === referenceKey(item))
    )
        d.value.references.push(item)
}
function clear() {
    command.value = undefined
    problem.value = comment.value = ''
}
function confirm(action: Command) {
    clear()
    if (
        action === 'submit' &&
        (!d.value?.source.trim() || !d.value?.body.trim())
    ) {
        problem.value = '请先编辑词条并补充正文和来源。'
        return
    }
    command.value = action
}
async function write(run: () => Promise<Detail | undefined>) {
    if (busy.value) return
    busy.value = true
    problem.value = ''
    try {
        const next = await run()
        editing.value = false
        clear()
        busy.value = false
        emit('changed')
        if (!next) emit('back')
        else if (!props.id)
            await router.replace({
                path,
                query: { ...route.query, new: undefined, id: next.summary.id },
            })
        else article.value = next
    } catch (e) {
        problem.value = failureMessage(e)
        if (
            (editing.value ||
                command.value === 'submit' ||
                command.value === 'publish') &&
            d.value &&
            e instanceof HttpError &&
            e.status === 409
        ) {
            try {
                const same = editing.value
                    ? undefined
                    : await findSameTitle(
                          d.value.title,
                          props.id,
                          controller.signal
                      )
                if (same) {
                    conflict.value = same.article
                    problem.value = '已有同名的待审核或生效词条，请核对差异。'
                } else if (props.id) {
                    conflict.value = await fetchArticle(
                        props.id,
                        0,
                        controller.signal
                    )
                    problem.value = '内容可能已变化，请核对最近保存版本。'
                }
                if (conflict.value) command.value = undefined
            } catch (reason) {
                problem.value += '读取差异失败。' + failureMessage(reason)
            }
        }
    } finally {
        busy.value = false
    }
}
function submitTransition() {
    const row = summary.value,
        action = command.value
    if (!action || !row) return
    if (action === 'reject' && !comment.value.trim()) {
        problem.value = '请填写驳回意见'
        return
    }
    void write(() => changeArticle(row, action, comment.value.trim()))
}
function saveArticleDraft() {
    const data = d.value
    if (!data) return
    if (!data.title.trim() || !data.topic.trim() || data.topic.length > 100) {
        problem.value = '请填写标题和主题，主题不超过 100 个字符。'
        return
    }
    if (data.aliases.some((alias) => !alias.trim() || alias.length > 80)) {
        problem.value = '别名不能为空或超过 80 个字符。'
        return
    }
    if (data.validFrom && data.validUntil && data.validFrom > data.validUntil) {
        problem.value = '到期日期不能早于生效日期。'
        return
    }
    void write(() => saveArticle(data, summary.value))
}
</script>
<style scoped>
.ont-workspace {
    display: grid;
    gap: 16px;
    min-width: 0;
    grid-template-columns: minmax(0, 1fr);
}
.ont-actions,
.ont-resource {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
}
.ont-actions .el-button,
.ont-resource .el-button {
    margin: 0;
}
.ont-spacer {
    flex: 1;
}
.ont-article {
    display: grid;
    grid-template-columns: minmax(0, 1fr) clamp(290px, 25vw, 370px);
    gap: 20px;
    align-items: start;
}
.ont-article .el-card {
    min-width: 0;
    overflow-wrap: anywhere;
}
.ont-properties {
    font-size: var(--el-font-size-base);
}
.ont-document {
    min-height: 60vh;
}
h1 {
    margin: 10px 0 20px;
}
h4 {
    margin: 16px 0 6px;
}
p {
    margin: 0;
    white-space: pre-wrap;
    color: var(--el-text-color-regular);
}
.ont-resource,
.el-alert {
    margin-bottom: 12px;
}
@media (max-width: 900px) {
    .ont-article {
        grid-template-columns: minmax(0, 1fr);
    }
}
</style>
