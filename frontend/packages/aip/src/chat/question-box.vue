<template>
    <section class="ont-composer">
        <el-alert
            v-if="issue"
            :title="issue"
            type="warning"
            :closable="false">
            <el-button
                link
                @click="loadModels">
                重试
            </el-button>
        </el-alert>
        <div class="ont-controls">
            <el-select
                v-model="choice"
                filterable
                aria-label="回答方式"
                :loading="loading"
                :disabled="busy"
                placeholder="选择模型">
                <el-option
                    v-if="canSearch"
                    label="仅检索知识库"
                    value="local" />
                <el-option
                    v-for="item in models"
                    :key="item.key"
                    :value="item.key"
                    :label="item.label" />
            </el-select>
            <el-input
                v-if="local && !sources.length"
                v-model="keyword"
                :maxlength="128"
                :disabled="busy"
                aria-label="知识检索词"
                clearable
                placeholder="检索词，默认使用问题内容" />
            <el-button
                v-if="canSearch"
                :disabled="busy || sources.length >= 3"
                text
                bg
                @click="choosing = true">
                <template #icon><ont-icon name="lucide:book-open" /></template>
                添加知识
            </el-button>
            <el-tag
                v-for="item in sources"
                :key="item.id"
                :closable="!busy"
                @close="remove(item.id)">
                {{ item.title }} · V{{ item.release }}
            </el-tag>
        </div>
        <el-input
            v-model="question"
            type="textarea"
            aria-label="问题"
            :disabled="busy"
            :autosize="{ minRows: 2, maxRows: 6 }"
            :maxlength="2000"
            resize="none"
            placeholder="输入本轮问题，Ctrl + Enter 发送"
            @keydown.ctrl.enter.prevent="send" />
        <div class="ont-controls">
            <small>
                {{
                    local
                        ? '仅检索当前生效的知识，不调用模型。'
                        : '每次只发送本轮问题及所选资料，不向模型提供会话历史。'
                }}
            </small>
            <el-button
                type="primary"
                :disabled="!question.trim() || (!local && !model)"
                :loading="busy"
                @click="send">
                <template #icon><ont-icon name="lucide:send" /></template>
                发送
            </el-button>
        </div>
        <ont-management-dialog
            v-if="choosing"
            title="选择知识"
            description="只显示当前生效的发布版本，最多添加 3 条。"
            @close="choosing = false">
            <search-pane
                v-slot="{ row }"
                :read="fetchSources"
                name="词条"
                class="ont-source-list">
                <el-button
                    text
                    bg
                    :disabled="sources.some((s) => s.id === row.id)"
                    @click="select(row)">
                    {{ row.topic }} / {{ row.title }} · V{{ row.release }}
                </el-button>
            </search-pane>
            <template #footer>
                <el-button @click="choosing = false">关闭</el-button>
            </template>
        </ont-management-dialog>
        <ont-management-dialog
            v-if="confirming && model"
            title="确认发送给模型"
            :description="model.label"
            save-text="确认发送"
            @close="confirming = false"
            @save="submit">
            <el-alert
                type="warning"
                :closable="false"
                title="以下问题和所选词条的标题、正文摘录将发送到模型服务，可能产生费用。请确认不含敏感信息。" />
            <h4>本轮问题</h4>
            <p>{{ question }}</p>
            <h4>外发知识</h4>
            <p v-if="!sources.length">不发送知识内容</p>
            <p
                v-for="source in sources"
                :key="source.id">
                {{ source.title }} · V{{ source.release }}
            </p>
        </ont-management-dialog>
    </section>
</template>
<script lang="ts" setup>
import { ref, computed, onScopeDispose, watch } from 'vue'
import {
    ElAlert,
    ElButton,
    ElInput,
    ElOption,
    ElSelect,
    ElTag,
} from 'element-plus'
import { OntManagementDialog, OntIcon, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { fetchModels, fetchSources, type Source, type Ask } from './api'
import SearchPane from './search-pane.vue'
const props = defineProps<{ version: number; busy: boolean }>()
const emit = defineEmits<{ submit: [input: Ask] }>()
const { can } = usePermissions()
const canSearch = computed(() => can('wiki:article:read'))
const canRun = computed(() => can('system:llm-provider:execute'))
const question = ref(''),
    keyword = ref(''),
    sources = ref<Source[]>([])
const choice = ref(canSearch.value ? 'local' : ''),
    loading = ref(false),
    issue = ref('')
const models = ref<Awaited<ReturnType<typeof fetchModels>>>([])
const local = computed(() => canSearch.value && choice.value === 'local')
const model = computed(() =>
    models.value.find((item) => item.key === choice.value)
)
const choosing = ref(false),
    confirming = ref(false)
let active: AbortController | undefined
async function loadModels() {
    active?.abort()
    models.value = []
    issue.value = ''
    if (!canRun.value) {
        loading.value = false
        return
    }
    const controller = (active = new AbortController())
    loading.value = true
    try {
        const next = await fetchModels(controller.signal)
        if (controller.signal.aborted) return
        models.value = next
        if (!next.length && !canSearch.value) issue.value = '暂无可用模型。'
    } catch (e) {
        if (!controller.signal.aborted)
            issue.value = '模型列表不可用。' + failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
watch(canRun, loadModels, { immediate: true })
watch(canSearch, (allowed) => {
    if (!allowed) {
        sources.value = []
        choosing.value = false
    }
})
watch(
    () => props.version,
    () => {
        question.value = ''
        sources.value = []
        keyword.value = ''
    }
)
onScopeDispose(() => active?.abort())
function select(source: Source) {
    if (sources.value.length < 3) sources.value.push(source)
    choosing.value = false
}
function remove(id: string) {
    sources.value = sources.value.filter((row) => row.id !== id)
}
function send() {
    if (props.busy || !question.value.trim() || confirming.value) return
    if (local.value) submit()
    else if (model.value) confirming.value = true
}
function submit() {
    if (props.busy || !question.value.trim()) return
    const using = model.value
    if (!local.value && (!using || !confirming.value || !canRun.value)) return
    confirming.value = false
    emit('submit', {
        version: props.version,
        question: question.value.trim(),
        keyword:
            local.value && !sources.value.length ? keyword.value.trim() : '',
        references: sources.value.map(({ id, release }) => ({ id, release })),
        providerId: using?.providerId ?? '',
        providerVersion: using?.providerVersion ?? 0,
        model: using?.model ?? '',
        confirmed: !!using,
    })
}
</script>
<style scoped>
.ont-composer {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
    padding: 14px;
    border-top: 1px solid var(--el-border-color-lighter);
}
.ont-controls {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
}
.ont-controls .el-select {
    width: min(100%, 250px);
}
.ont-controls .el-input {
    flex: 1;
    min-width: min(220px, 100%);
}
small {
    flex: 1;
    min-width: 140px;
    color: var(--el-text-color-secondary);
}
.el-tag {
    max-width: 100%;
    white-space: normal;
    height: auto;
    min-height: 24px;
    overflow-wrap: anywhere;
}
.ont-source-list {
    max-height: 55vh;
}
.ont-source-list .el-button {
    justify-content: start;
    margin: 0;
    height: auto;
    min-height: 36px;
    white-space: normal;
    overflow-wrap: anywhere;
    text-align: left;
}
p {
    overflow-wrap: anywhere;
    white-space: pre-wrap;
}
</style>
