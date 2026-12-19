<template>
    <ont-management-dialog
        :title="titles[mode]"
        :description="descriptions[mode]"
        width="min(94vw,740px)"
        :busy="busy"
        @close="emit('close')">
        <el-form
            label-position="top"
            :disabled="busy"
            @submit.prevent>
            <div
                v-if="mode === 'search'"
                class="ont-search-range">
                <el-form-item
                    label="检索内容"
                    required>
                    <el-input
                        v-model="query"
                        maxlength="128"
                        show-word-limit
                        placeholder="输入关键词或问题"
                        clearable
                        @keydown.enter.prevent="searchLocal" />
                </el-form-item>
                <el-form-item label="返回条数">
                    <el-input-number
                        v-model="topK"
                        aria-label="返回条数"
                        :precision="0"
                        :min="1"
                        :max="10"
                        controls-position="right" />
                </el-form-item>
            </div>
            <comparison-picker
                v-if="mode === 'compare' && article"
                v-model="other"
                :exclude="article.summary.id" />
            <model-select
                v-if="can('system:llm-provider:execute')"
                v-model="choice"
                v-model:model="model"
                :fetch-models="fetchModels"
                :label="mode === 'compare' ? '对话模型' : '嵌入模型'"
                :fallback="
                    mode === 'search' ? '仅关键词 · 不使用模型' : undefined
                " />
        </el-form>
        <el-alert
            v-if="model && !results && !comparison && !indexed"
            type="warning"
            :closable="false"
            :title="
                '将向 ' +
                model.label +
                '（注册版本 V' +
                model.providerVersion +
                '）发送' +
                (mode === 'search'
                    ? '检索内容。'
                    : mode === 'index'
                      ? '下方标题和完整正文。按页分块，每个片段单独调用模型，可能产生多次费用。'
                      : '下方列出的标题和正文前 2,000 字，请先核对。')
            " />
        <section
            v-if="article"
            class="ont-documents">
            <article
                v-for="item in documents"
                :key="item.summary.id">
                <strong>{{ item.title }} · V{{ item.summary.release }}</strong>
                <small
                    v-if="mode === 'index'"
                    class="ont-size">
                    全文 ·
                    {{ Array.from(item.body).length.toLocaleString() }}
                    字
                </small>
                <pre>{{
                    mode === 'index'
                        ? item.body
                        : Array.from(item.body).slice(0, 2000).join('')
                }}</pre>
            </article>
        </section>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-alert
            v-if="indexed"
            title="当前版本已建立索引。"
            type="success"
            :closable="false" />
        <section v-if="comparison">
            <h3>差异与潜在冲突</h3>
            <pre>{{ comparison }}</pre>
            <small>模型结果仅供审阅。两篇词条均未修改。</small>
        </section>
        <section
            v-if="results"
            class="ont-hits">
            <strong>
                {{
                    results.length
                        ? '检索结果 · ' + results.length
                        : '未命中生效词条，请尝试其他检索内容。'
                }}
            </strong>
            <article
                v-for="item in results"
                :key="item.id">
                <el-button
                    link
                    type="primary"
                    @click="open(item)">
                    {{ item.title }} · V{{ item.release }}
                </el-button>
                <small v-if="item.keywordRank">
                    关键词第 {{ item.keywordRank }} 位
                </small>
                <small v-if="item.vectorRank">
                    向量第 {{ item.vectorRank }} 位
                </small>
                <div class="ont-position">
                    <span v-if="item.page">PDF 第 {{ item.page }} 页</span>
                    <span v-if="item.chunk">片段 {{ item.chunk }}</span>
                    <span v-if="item.end > item.start">
                        正文第 {{ item.start + 1 }}–{{ item.end }} 字
                    </span>
                </div>
                <p>{{ item.excerpt }}</p>
            </article>
        </section>
        <template #footer>
            <el-button
                :disabled="busy"
                @click="emit('close')">
                关闭
            </el-button>
            <el-button
                type="primary"
                :loading="busy"
                :disabled="!ready || indexed || !!comparison"
                @click="runKnowledgeOperation">
                {{
                    mode === 'search'
                        ? model
                            ? '确认发送并混合检索'
                            : '关键词检索'
                        : mode === 'compare'
                          ? '确认发送并对照'
                          : '确认发送并建索引'
                }}
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
    ElAlert,
    ElButton,
    ElInput,
    ElInputNumber,
    ElForm,
    ElFormItem,
} from 'element-plus'
import { OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    searchKnowledge,
    indexKnowledge,
    compareKnowledge,
    path,
    type ModelReader,
    type Hit,
    type Detail,
} from './api'
import ModelSelect from './model-select.vue'
import ComparisonPicker from './comparison-picker.vue'
const props = defineProps<{
    mode: 'search' | 'index' | 'compare'
    fetchModels: ModelReader
    article?: Detail
    initialQuery?: string
}>()
const emit = defineEmits<{ close: [] }>()
const titles = {
    search: '检索生效知识',
    index: '建立向量索引',
    compare: '核对知识冲突',
}
const descriptions = {
    search: '按相关片段重排，每篇显示最相关的一处。选择嵌入模型后，合并关键词和同模型的向量排名。',
    index: '按页和段落切分全文。相邻片段保留部分重叠，发布新版本后需再次建立索引。',
    compare:
        '选择另一篇生效词条和对话模型，比较两个发布版本。只读核对，不会更改词条。',
}
const { can, canOperate } = usePermissions()
const router = useRouter(),
    route = useRoute()
const model = shallowRef<Awaited<ReturnType<ModelReader>>[number]>()
const other = shallowRef<Detail>()
const documents = computed(() =>
    [props.article, other.value]
        .filter((item): item is Detail => !!item)
        .map(({ summary, definition }) => ({
            summary,
            title: definition.title,
            body: definition.body.replace(
                /【PDF 原件 [^\r\n】]+】[ \t]*(?:\r?\n)?/g,
                ''
            ),
        }))
)
const choice = ref(props.mode === 'search' ? 'manual' : '')
const topK = ref(10)
const query = ref(props.initialQuery || ''),
    busy = ref(false),
    error = ref('')
const results = shallowRef<Hit[]>(),
    comparison = ref(''),
    indexed = ref(false)
const controller = new AbortController()
onScopeDispose(() => controller.abort())
const ready = computed(() => {
    if (
        props.mode === 'search' &&
        (!query.value.trim() ||
            query.value.length > 128 ||
            !Number.isInteger(topK.value) ||
            topK.value < 1 ||
            topK.value > 10)
    )
        return false
    if (props.mode === 'search' && choice.value === 'manual') return true
    if (
        !model.value ||
        model.value.key !== choice.value ||
        !can('system:llm-provider:execute')
    )
        return false
    if (props.mode === 'index')
        return !!props.article && canOperate(path, 'update')
    if (props.mode === 'compare') return !!props.article && !!other.value
    return true
})
function clear() {
    error.value = comparison.value = ''
    indexed.value = false
    results.value = undefined
}
watch([choice, query, other, topK], clear)
function searchLocal() {
    if (choice.value === 'manual') void runKnowledgeOperation()
}
async function runKnowledgeOperation() {
    if (busy.value || !ready.value) return
    clear()
    const selected = choice.value === 'manual' ? undefined : model.value
    const config = {
        providerId: selected?.providerId || '',
        version: selected?.providerVersion ?? 0,
        model: selected?.model || '',
        confirmed: !!selected,
    }
    const { signal } = controller
    busy.value = true
    try {
        if (props.mode === 'search') {
            results.value = await searchKnowledge(
                { ...config, query: query.value.trim(), topK: topK.value },
                signal
            )
        } else if (props.article) {
            const { id, release } = props.article.summary
            if (props.mode === 'index') {
                indexed.value = await indexKnowledge(
                    id,
                    { ...config, release, fullText: true },
                    signal
                )
                if (!indexed.value) error.value = '未完成索引，请重新核对版本。'
            } else if (other.value) {
                comparison.value = await compareKnowledge(
                    {
                        ...config,
                        id,
                        release,
                        otherId: other.value.summary.id,
                        otherRelease: other.value.summary.release,
                    },
                    signal
                )
            }
        }
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
function open(item: Hit) {
    emit('close')
    void router.push({
        path,
        query: {
            ...route.query,
            id: item.id,
            release: item.release,
            pdfPage: item.page || undefined,
        },
    })
}
</script>
<style scoped>
.ont-search-range {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 128px;
    gap: 12px;
}
.ont-size {
    margin-inline-start: 12px;
}
.ont-position {
    display: flex;
    flex-wrap: wrap;
    gap: 4px 12px;
    margin-block: 8px;
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-extra-small);
}
@media (max-width: 540px) {
    .ont-search-range {
        grid-template-columns: 1fr;
        gap: 0;
    }
}

.ont-documents {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(260px, 100%), 1fr));
    gap: 12px;
    margin: 12px 0;
}
article,
pre,
p {
    overflow-wrap: anywhere;
}
pre,
p {
    white-space: pre-wrap;
    line-height: 1.6;
}
pre {
    max-height: 24vh;
    overflow: auto;
    padding: 12px;
    background: var(--el-fill-color-light);
    border-radius: var(--el-border-radius-base);
    font: inherit;
}
small {
    color: var(--el-text-color-secondary);
}
.ont-hits {
    margin-top: 14px;
}
.ont-hits article {
    padding: 14px 0;
    border-top: 1px solid var(--el-border-color-lighter);
}
.ont-hits p {
    color: var(--el-text-color-regular);
    margin: 6px 0 0;
}
.ont-hits .el-button {
    white-space: normal;
    text-align: left;
    height: auto;
}
.ont-hits small {
    margin-left: 12px;
}
</style>
