<template>
    <ont-management-dialog
        title="沉淀为知识"
        :description="
            originNames[kind] + ' · 保存为草稿，审核发布后才进入正式问答。'
        "
        width="min(94vw,780px)"
        :busy="busy"
        @close="emit('close')">
        <template v-if="result">
            <el-alert
                :title="
                    result.duplicate
                        ? '此来源已有词条，未重复创建。'
                        : '已生成知识草稿，请核对事实与来源。'
                "
                :type="result.duplicate ? 'warning' : 'success'"
                :closable="false" />
            <h3>{{ result.article.definition.title }}</h3>
            <p>
                {{ result.article.definition.topic }} ·
                {{ statuses[result.article.summary.status] }}
            </p>
            <article-content :body="result.article.definition.body" />
        </template>
        <template v-else-if="source">
            <el-alert
                :title="
                    model
                        ? '将向 ' +
                          model.label +
                          ' 发送以下标题、主题、类别、摘要及补充说明。请核对发送范围，移除敏感信息。'
                        : '人工整理不会调用模型。请核对以下内容。'
                "
                :type="model ? 'warning' : 'info'"
                :closable="false" />
            <h3>{{ title }}</h3>
            <p>{{ topic }} · {{ categories[category] }}</p>
            <h4>来源摘要</h4>
            <pre>{{ source.excerpt }}</pre>
            <template v-if="notes">
                <h4>补充说明</h4>
                <pre>{{ notes }}</pre>
            </template>
            <small v-if="model">
                模型输入按编码后长度限制为 8192
                字符。超长时请缩减资料或选择人工整理。
            </small>
            <article-comparison
                v-if="conflicting"
                left-label="已有词条"
                right-label="本次提交"
                :left="conflicting.article.definition"
                :right="{
                    title,
                    topic,
                    category,
                    body: [source.excerpt, notes].filter(Boolean).join('\n'),
                }" />
        </template>
        <el-form
            v-else
            :disabled="busy"
            label-position="top"
            @submit.prevent>
            <local-excerpt
                v-if="kind === 'TEXT'"
                v-model="text" />
            <el-form-item
                v-if="kind === 'TEXT'"
                label="粘贴资料"
                required>
                <el-input
                    v-model="text"
                    type="textarea"
                    placeholder="粘贴已有权限使用的资料，移除凭据和敏感内容"
                    :maxlength="12000"
                    show-word-limit
                    :rows="6" />
            </el-form-item>
            <el-form-item
                label="知识标题"
                required>
                <el-input
                    v-model="title"
                    placeholder="输入知识标题"
                    :maxlength="120" />
            </el-form-item>
            <div class="ont-fields">
                <el-form-item
                    label="主题"
                    required>
                    <el-select
                        v-model="topic"
                        filterable
                        allow-create
                        default-first-option
                        placeholder="选择或输入主题"
                        aria-label="知识主题">
                        <el-option
                            v-for="item in topics"
                            :key="item"
                            :value="item"
                            :label="item" />
                    </el-select>
                    <small v-if="topicError">
                        主题列表暂不可用，可输入新主题。
                    </small>
                </el-form-item>
                <el-form-item
                    label="类别"
                    required>
                    <el-select
                        v-model="category"
                        aria-label="提炼类别">
                        <el-option
                            v-for="(label, key) in categories"
                            :key="key"
                            :value="key"
                            :label="label" />
                    </el-select>
                </el-form-item>
            </div>
            <el-form-item label="补充说明">
                <el-input
                    v-model="notes"
                    type="textarea"
                    :rows="3"
                    :maxlength="4000"
                    placeholder="记录适用条件、事实依据及局限" />
            </el-form-item>
            <model-select
                label="提炼方式"
                fallback="人工整理"
                :fetch-models="fetchModels"
                v-model="choice"
                v-model:model="model" />
        </el-form>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false" />
        <template #footer>
            <el-button
                :disabled="busy"
                @click="emit('close')">
                关闭
            </el-button>
            <el-button
                v-if="result"
                type="primary"
                @click="open(result.article)">
                查看词条
            </el-button>
            <template v-else-if="source">
                <el-button
                    :disabled="busy"
                    @click="back">
                    上一步
                </el-button>
                <el-button
                    v-if="conflicting"
                    :disabled="busy"
                    @click="open(conflicting.article, conflicting.release)">
                    查看已有词条
                </el-button>
                <el-button
                    v-else
                    type="primary"
                    :loading="busy"
                    @click="save">
                    {{ model ? '确认发送并生成草稿' : '保存草稿' }}
                </el-button>
            </template>
            <el-button
                v-else
                type="primary"
                :loading="busy"
                :disabled="!ready"
                @click="preview">
                预览来源
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, shallowRef, computed, onScopeDispose, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import {
    ElSelect,
    ElOption,
    ElInput,
    ElButton,
    ElAlert,
    ElForm,
    ElFormItem,
} from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import {
    categories,
    statuses,
    originNames,
    fetchTopics,
    previewSource,
    createCandidate,
    findSameTitle,
    path,
    type Detail,
    type ModelReader,
    type Definition,
} from './api'
import { useQuery } from './use-query'
import ArticleComparison from './article-comparison.vue'
import ArticleContent from './article-content.vue'
import LocalExcerpt from './local-excerpt.vue'
import ModelSelect from './model-select.vue'
const props = defineProps<{
    kind: keyof typeof originNames
    sourceId: string
    initialTitle?: string
    fetchModels: ModelReader
}>()
const emit = defineEmits<{ close: []; created: [] }>()
const route = useRoute(),
    router = useRouter()
const text = ref(''),
    title = ref((props.initialTitle || '').slice(0, 120)),
    notes = ref(''),
    topic = ref(''),
    choice = ref('manual')
const category = ref<Definition['category']>(
    props.kind === 'CHAT'
        ? 'FAQ'
        : props.kind === 'ACTION'
          ? 'CASE'
          : props.kind === 'LOGIC'
            ? 'METRIC'
            : 'GUIDE'
)
const { data: topics, error: topicError } = useQuery(() => path, fetchTopics)
const model = shallowRef<Awaited<ReturnType<ModelReader>>[number]>()
const busy = ref(false),
    error = ref('')
const source = shallowRef<Awaited<ReturnType<typeof previewSource>>>()
const result = shallowRef<Awaited<ReturnType<typeof createCandidate>>>()
const conflicting = shallowRef<Awaited<ReturnType<typeof findSameTitle>>>()
const controller = new AbortController()
onScopeDispose(() => controller.abort())
const ready = computed(
    () =>
        !!title.value.trim() &&
        !!topic.value.trim() &&
        topic.value.length <= 100 &&
        (props.kind === 'TEXT' ? !!text.value.trim() : !!props.sourceId) &&
        (choice.value === 'manual' || !!model.value)
)
watch(model, () => {
    if (!result.value && !busy.value) back()
})
function input() {
    return { kind: props.kind, sourceId: props.sourceId, text: text.value }
}
function back() {
    error.value = ''
    source.value = undefined
    conflicting.value = undefined
}
async function preview() {
    if (!ready.value || busy.value) return
    busy.value = true
    error.value = ''
    try {
        source.value = await previewSource(input(), controller.signal)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
async function showConflict() {
    error.value = '标题冲突或来源版本已变化，请调整标题或重新预览。'
    try {
        conflicting.value = await findSameTitle(
            title.value,
            '',
            controller.signal
        )
        if (conflicting.value) {
            error.value = '已存在同名词条，请查看差异或返回更改标题。'
        }
    } catch (e) {
        error.value += '读取现有词条失败。' + failureMessage(e)
    }
}
async function save() {
    if (
        busy.value ||
        !ready.value ||
        !source.value ||
        result.value ||
        conflicting.value
    )
        return
    busy.value = true
    error.value = ''
    const using = model.value
    try {
        result.value = await createCandidate(
            {
                ...input(),
                sourceVersion: source.value.version,
                title: title.value.trim(),
                topic: topic.value.trim(),
                category: category.value,
                notes: notes.value,
                providerId: using?.providerId || '',
                providerVersion: using?.providerVersion ?? 0,
                model: using?.model || '',
                confirmed: !!using,
            },
            controller.signal
        )
        if (!result.value.duplicate) emit('created')
    } catch (e) {
        if (e instanceof HttpError && e.status === 409) await showConflict()
        else error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
function open(article: Detail, release = 0) {
    const target = {
        path,
        query: { id: article.summary.id, release: release || undefined },
    }
    if (route.path === path) {
        emit('close')
        void router.push(target)
    } else
        window.open(
            router.resolve(target).href,
            '_blank',
            'noopener,noreferrer'
        )
}
</script>
<style scoped>
.ont-fields {
    display: grid;
    gap: 12px;
    grid-template-columns: repeat(auto-fit, minmax(min(240px, 100%), 1fr));
}
pre,
p,
h3 {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
pre {
    max-height: 34vh;
    overflow: auto;
    font: inherit;
    background: var(--el-fill-color-light);
    padding: 12px;
}
.el-alert {
    margin: 12px 0;
}
small {
    color: var(--el-text-color-secondary);
}
</style>
