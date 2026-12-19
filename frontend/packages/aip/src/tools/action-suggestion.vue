<template>
    <ont-management-dialog
        v-if="!policy || !selected"
        title="发起动作建议"
        description="选择动作并填写参数。预览影响范围后，只有你确认才会提交。"
        :busy="loading"
        save-text="填写参数"
        :save-disabled="!selected"
        @close="emit('close')"
        @save="configure">
        <h4>本轮问题</h4>
        <p>{{ message.question }}</p>
        <template v-if="canReadWiki">
            <h4>知识依据 · {{ sources.length }} / 3</h4>
            <div class="ont-sources">
                <el-tag
                    v-for="source in sources"
                    :key="source.id"
                    :closable="!initialAction && !loading"
                    @close="remove(source.id)">
                    {{ source.title }} · V{{ source.release }}
                </el-tag>
                <el-button
                    v-if="!initialAction && sources.length < 3"
                    text
                    bg
                    :disabled="loading"
                    @click="choosing = !choosing">
                    {{ choosing ? '收起搜索' : '添加依据' }}
                </el-button>
            </div>
            <search-pane
                v-if="choosing"
                v-slot="{ row }"
                class="ont-choices"
                name="知识依据"
                :read="fetchSources">
                <el-button
                    :disabled="loading || sources.some((s) => s.id === row.id)"
                    text
                    @click="add(row)">
                    {{ row.topic }} / {{ row.title }} · V{{ row.release }}
                </el-button>
            </search-pane>
        </template>
        <h4>选择动作</h4>
        <search-pane
            v-if="!selected && !initialAction"
            v-slot="{ row }"
            class="ont-choices"
            name="动作"
            :read="tools.fetchActions">
            <el-button
                text
                :disabled="row.definition.status === 'DEPRECATED'"
                @click="selected = row">
                {{ row.definition.name }} · {{ row.typeName }} · V{{
                    row.version
                }}{{
                    row.definition.status === 'DEPRECATED' ? '（已弃用）' : ''
                }}
            </el-button>
        </search-pane>
        <template v-else-if="selected">
            <el-button
                text
                bg
                :disabled="loading || !!initialAction"
                @click="selected = undefined">
                {{ selected.definition.name }} · {{ selected.typeName }} · V{{
                    selected.version
                }}
                {{ initialAction ? '' : ' · 更换' }}
            </el-button>
            <p>{{ selected.definition.description }}</p>
        </template>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
    </ont-management-dialog>
    <component
        v-else
        :is="tools.ActionForm"
        :model="policy.definition"
        :policy="policy"
        :action="selected"
        :suggestion="suggestion || undefined"
        :transport="{ preview, execute, expired }"
        @back="back"
        @close="emit('close')">
        <template #completed="{ run }">
            <save-knowledge
                kind="ACTION"
                :source-id="run.id"
                :title="run.name" />
        </template>
        <template #context="{ previewing }">
            <p>
                知识依据 ·
                {{
                    sources.map((s) => s.title + ' V' + s.release).join('、') ||
                    '未选择'
                }}
            </p>
            <el-alert
                v-if="previewing && pending"
                :closable="false"
                :type="expired ? 'warning' : 'info'"
                :title="
                    expired
                        ? '预览已失效，请返回上一步重新预览。'
                        : '请核对变更后再提交。预览有效至 ' +
                          formatRecordTime(
                              new Date(pending.expiresAt).toISOString()
                          )
                " />
        </template>
    </component>
</template>
<script lang="ts" setup>
import {
    computed,
    ref,
    onScopeDispose,
    shallowRef,
    watch,
    onMounted,
} from 'vue'
import { ElAlert, ElButton, ElTag } from 'element-plus'
import {
    OntManagementDialog,
    usePermissions,
    formatRecordTime,
} from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import SearchPane from '../chat/search-pane.vue'
import SaveKnowledge from './save-knowledge.vue'
import { fetchSources, type Source, type Message } from '../chat/api'
import { useTools, type Action, type ActionRequest } from './bindings'
import { confirmAction, previewAction, type Proposal } from './api'
import type { Answer } from '../studio/run-api'
const props = defineProps<{
    session: string
    message: Pick<Message, 'question' | 'answer' | 'citations'>
    initialAction?: Answer
}>()
const suggestion = computed(() =>
    props.initialAction
        ? Object.entries(props.initialAction.parameters)
              .filter(([k, v]) => !/[=\r\n]/.test(k) && !/[\r\n]/.test(v))
              .map(([k, v]) => k + '=' + v)
              .join('\n')
        : props.message.answer
)
const emit = defineEmits<{ close: [] }>()
const tools = useTools()
const { can } = usePermissions()
const canReadWiki = computed(() => can('wiki:article:read'))
const sources = ref<Pick<Source, 'id' | 'release' | 'title'>[]>(
    canReadWiki.value ? [...props.message.citations] : []
)
const choosing = ref(false)
const selected = shallowRef<Action>(),
    policy = shallowRef<Awaited<ReturnType<typeof tools.fetchDetail>>>()
const loading = ref(false),
    error = ref(''),
    expired = ref(false)
const controller = new AbortController()
onMounted(async () => {
    const proposed = props.initialAction
    if (!proposed) return
    loading.value = true
    try {
        const action = await tools.fetchAction(
            proposed.actionId,
            proposed.actionVersion,
            controller.signal
        )
        if (
            action.version !== proposed.actionVersion ||
            action.id !== proposed.actionId ||
            action.definition.status === 'DEPRECATED'
        ) {
            error.value = '建议的动作版本已不可用。'
            return
        }
        selected.value = action
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
})
const pending = shallowRef<{
    token: string
    expiresAt: number
    proposal: Proposal
}>()
let timer: ReturnType<typeof setTimeout> | undefined
function clearPreview() {
    clearTimeout(timer)
    pending.value = undefined
    expired.value = false
}
onScopeDispose(() => {
    controller.abort()
    clearPreview()
})
watch(canReadWiki, (allowed) => {
    if (!allowed && sources.value.length) emit('close')
})
function add(row: Source) {
    if (loading.value || sources.value.length >= 3) return
    sources.value.push(row)
    choosing.value = false
}
function remove(id: string) {
    sources.value = sources.value.filter((s) => s.id !== id)
}
function back() {
    clearPreview()
    policy.value = undefined
    error.value = ''
}
async function configure() {
    if (loading.value || !selected.value) return
    loading.value = true
    error.value = ''
    choosing.value = false
    try {
        const typeId = selected.value.definition.typeId
        const current = await tools.fetchDetail(typeId, 0, controller.signal)
        const version = current.summary.publishedVersion
        if (version < 1) {
            error.value = '该对象类型尚未发布。'
            return
        }
        const published =
            version === current.release
                ? current
                : await tools.fetchDetail(typeId, version, controller.signal)
        if (!controller.signal.aborted) policy.value = published
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
async function preview(id: string, request: ActionRequest) {
    clearPreview()
    const proposal: Proposal = {
        request,
        references: sources.value.map(({ id, release }) => ({ id, release })),
    }
    const data = await previewAction(
        props.session,
        id,
        proposal,
        controller.signal
    )
    const result = tools.parseActionResult(data.result)
    if (controller.signal.aborted) throw new HttpError(409)
    pending.value = { proposal, expiresAt: data.expiresAt, token: data.token }
    timer = setTimeout(
        () => {
            expired.value = true
        },
        Math.max(0, data.expiresAt - Date.now())
    )
    return result
}
async function execute(id: string, request: ActionRequest) {
    // 确认时只发送原始预检快照，不从可编辑表单或模型文本重建动作。
    const snapshot = pending.value
    clearPreview()
    if (
        !snapshot ||
        id !== selected.value?.id ||
        snapshot.proposal.request.requestId !== request.requestId ||
        Date.now() >= snapshot.expiresAt
    )
        throw new HttpError(409)
    return tools.parseActionRun(
        await confirmAction(
            props.session,
            id,
            snapshot.proposal,
            snapshot.token
        )
    )
}
</script>
<style scoped>
h4 {
    margin: 14px 0 8px;
}
p {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
}
.ont-sources {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
}
.el-tag,
.el-button {
    max-width: 100%;
    white-space: normal;
    overflow-wrap: anywhere;
    height: auto;
    min-height: 28px;
    line-height: 1.5;
}
.ont-choices {
    max-height: 30vh;
    margin-top: 10px;
}
.ont-choices .el-button {
    justify-content: start;
    margin: 0;
    text-align: left;
}
.el-alert {
    margin-bottom: 12px;
}
</style>
