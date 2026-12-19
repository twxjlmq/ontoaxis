<template>
    <ont-management-dialog
        :title="def.name"
        :description="restricted ? '' : def.description"
        :busy="pending"
        @close="close">
        <el-tag effect="plain">
            {{ effects[def.effect] }} · {{ action.typeName }} · V{{
                action.version
            }}
        </el-tag>
        <p v-if="restricted && !result && !run && !unknownResult">
            仅可通过此动作提交变更。预检将核对所选对象、可写属性和提交条件。
        </p>
        <slot
            name="context"
            :previewing="!!result && !run && !unknownResult" />
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <template v-if="run">
            <el-result
                :icon="
                    run.status === 'SUCCEEDED'
                        ? 'success'
                        : run.status === 'PENDING'
                          ? 'info'
                          : 'error'
                "
                :title="outcomes[run.status]"
                :sub-title="run.message" />
            <p>请求编号　{{ run.id }}</p>
            <slot
                v-if="run.status === 'SUCCEEDED'"
                name="completed"
                :run="run" />
            <action-diff
                v-if="run.result"
                :result="run.result"
                :properties="model.properties" />
        </template>
        <template v-else-if="unknownResult && request">
            <p>
                提交结果暂时无法确认。可用同一请求编号查询，或稍后查看动作历史。
            </p>
            <p>{{ request.requestId }}</p>
        </template>
        <template v-else-if="result">
            <h3>变更预览</h3>
            <p>
                {{ identify(source) }}
                {{ link?.forwardName }} {{ identify(target) }}
            </p>
            <el-alert
                v-if="def.effect === 'DELETE'"
                type="warning"
                title="确认后将删除此对象。"
                :closable="false" />
            <action-diff
                :result="result"
                :properties="model.properties" />
            <p v-if="def.reviewer">
                本次变更需要审批，审批通过后才会尝试执行。
            </p>
        </template>
        <el-form
            v-else
            label-position="top"
            :disabled="pending">
            <el-form-item
                v-if="source && instance"
                label="当前对象">
                {{ source.title || source.businessKey }} · V{{ source.version }}
            </el-form-item>
            <el-form-item
                v-else-if="def.effect !== 'CREATE'"
                :label="action.typeName"
                required>
                <resource-select
                    :query="instanceChoices(def.typeId)"
                    :value="source?.id || ''"
                    :label="source?.title"
                    placeholder="选择要操作的对象"
                    @change="chooseSource" />
            </el-form-item>
            <el-alert
                v-if="!restricted && def.conditionField"
                type="info"
                :closable="false"
                :title="
                    '提交条件 · ' +
                    (model.properties.find((p) => p.code === def.conditionField)
                        ?.name || def.conditionField) +
                    ' 等于 ' +
                    def.conditionValue
                " />
            <template v-if="source || def.effect === 'CREATE'">
                <el-form-item
                    v-if="suggested.length"
                    label="答复中的建议值">
                    <div>
                        <p
                            v-for="item in suggested"
                            :key="item.code">
                            {{ item.name }} · {{ item.value }}
                            <el-button
                                text
                                type="primary"
                                :disabled="values[item.code] === item.value"
                                @click="values[item.code] = item.value">
                                填入并核对
                            </el-button>
                        </p>
                    </div>
                </el-form-item>
                <el-form-item
                    v-for="p in fixed"
                    :key="p.code"
                    :label="p.name + ' · 固定值'">
                    {{ def.defaults[p.code] }}
                </el-form-item>
                <el-form-item
                    v-for="p in parameters"
                    :key="p.code"
                    :label="p.name"
                    :required="required(p)">
                    <parameter-input
                        :property="p"
                        v-model="values[p.code]" />
                    <small>{{ p.description }}</small>
                </el-form-item>
                <el-form-item
                    v-if="link && def.effect === 'LINK'"
                    :label="
                        link.forwardName +
                        (link.targetTypeName ? ' · ' + link.targetTypeName : '')
                    "
                    required>
                    <resource-select
                        :query="instanceChoices(link.targetTypeId)"
                        :value="target?.id || ''"
                        :label="target?.title"
                        placeholder="选择目标对象"
                        @change="target = $event" />
                </el-form-item>
                <el-form-item
                    v-if="source && link && def.effect === 'UNLINK'"
                    :label="link.forwardName"
                    required>
                    <resource-select
                        :key="source.id"
                        :query="existing"
                        paged-only
                        :value="edge?.id || ''"
                        :label="edge?.targetTitle"
                        placeholder="选择要解除的关联"
                        @change="chooseEdge" />
                </el-form-item>
            </template>
        </el-form>
        <template #footer>
            <el-button
                v-if="run || unknownResult"
                @click="close">
                关闭
            </el-button>
            <el-button
                v-if="unknownResult || run?.status === 'PENDING'"
                :loading="pending"
                type="primary"
                @click="lookup">
                查询结果
            </el-button>
            <template v-else-if="!run">
                <el-button
                    :disabled="pending"
                    @click="back">
                    上一步
                </el-button>
                <el-button
                    v-if="!result"
                    type="primary"
                    :loading="pending"
                    @click="check">
                    预览变更
                </el-button>
                <el-button
                    v-else
                    :type="def.effect === 'DELETE' ? 'danger' : 'primary'"
                    :loading="pending"
                    :disabled="props.transport?.expired"
                    @click="submit">
                    {{ def.reviewer ? '提交审批' : '确认执行' }}
                </el-button>
            </template>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref, onMounted, onBeforeUnmount } from 'vue'
import {
    ElButton,
    ElTag,
    ElResult,
    ElMessage,
    ElAlert,
    ElForm,
    ElFormItem,
} from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import {
    fetchObject,
    type Instance,
    type ExplorerSchema,
} from '../explorer/api'
import {
    fetchInstances,
    fetchLink,
    type LinkType,
    type Link,
} from '../links/api'
import type { Definition, Property } from '../types/api'
import {
    type Action,
    type Request,
    type Result,
    type Run,
    preview,
    execute,
    fetchRun,
    effects,
    outcomes,
} from './api'
import { instanceChoices } from './choices'
import ResourceSelect from './resource-select.vue'
import ActionDiff from './action-diff.vue'
import ParameterInput from './parameter-input.vue'
const props = defineProps<{
    suggestion?: string
    origin?: Request['origin']
    transport?: {
        preview: typeof preview
        execute: typeof execute
        expired?: boolean
    }
    action: Action
    instance?: Instance
    model: Definition
    policy: ExplorerSchema
}>()
const { action, instance, model } = props
// 一次表单始终使用同一组预检和提交入口，避免确认时退回普通动作请求。
const transport = props.transport ?? { preview, execute }
const emit = defineEmits<{ close: [success: boolean]; back: [] }>()
const def = action.definition
const restricted = props.policy.protectedType
const fixed = model.properties.filter(
    (p) =>
        !restricted &&
        p.display !== 'HIDDEN' &&
        Object.hasOwn(def.defaults, p.code) &&
        !def.parameters.includes(p.code)
)
const parameters = def.parameters.flatMap((code) =>
    model.properties.filter((p) => p.code === code && p.display !== 'HIDDEN')
)
const error = ref(''),
    pending = ref(false),
    unknownResult = ref(false)
const link = ref<
        Pick<LinkType['definition'], 'targetTypeId' | 'forwardName'> & {
            targetTypeName?: string
        }
    >(),
    source = ref<Instance>(),
    target = ref<Instance>(),
    edge = ref<Link>()
const values = ref<Record<string, string>>({})
// 只识别用户可填写的简单属性。重复、含糊或非文本/数字的建议不进入表单。
const suggested = computed(() => {
    if (!props.suggestion) return []
    const lines = props.suggestion.split(/\r?\n/).map((line) => line.trim())
    return parameters.flatMap(({ code, name, type }) => {
        if (!['STRING', 'INTEGER', 'DECIMAL', 'NUMBER'].includes(type))
            return []
        const matches = lines.filter((line) => line.startsWith(code + '='))
        if (matches.length !== 1) return []
        const value = matches[0].slice(code.length + 1).trim()
        if (!value || value.length > 256) return []
        if (type !== 'STRING' && !/^-?\d+(\.\d+)?$/.test(value)) return []
        return [{ code, name, value }]
    })
})
const result = ref<Result>(),
    request = ref<Request>(),
    run = ref<Run>()
const controller = new AbortController()
onBeforeUnmount(() => controller.abort())
onMounted(async () => {
    chooseSource(instance)
    if (!def.linkTypeId) return
    if (action.targetTypeId && action.forwardName) {
        link.value = {
            targetTypeId: action.targetTypeId,
            forwardName: action.forwardName,
        }
        return
    }
    if (restricted) {
        error.value = '无法读取关联目标，请重新加载可用动作。'
        return
    }
    pending.value = true
    try {
        const type = await fetchLink(def.linkTypeId, 0, controller.signal)
        link.value = { ...type.definition, targetTypeName: type.targetTypeName }
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        pending.value = false
    }
})
function chooseSource(item?: Instance) {
    source.value = item
    target.value = undefined
    edge.value = undefined
    // 受限属性会随行命中不同规则。只回填始终可明文检索的字段，避免把遮盖符写回。
    values.value = {}
    for (const p of parameters) {
        if (restricted) {
            if (
                props.policy.searchable.includes(p.code) &&
                item &&
                Object.hasOwn(item.properties, p.code)
            ) {
                values.value[p.code] = item.properties[p.code]
            }
            continue
        }
        values.value[p.code] =
            def.defaults[p.code] ??
            item?.properties[p.code] ??
            (def.effect === 'CREATE' ? p.defaultValue : '')
    }
}
async function existing(_text: string, page: number, signal: AbortSignal) {
    const data = await fetchInstances(
        {
            objectId: source.value?.id,
            typeId: def.linkTypeId,
            outgoingOnly: 'true',
        },
        false,
        page,
        signal
    )
    return {
        ...data,
        items: data.items
            .filter((r) => r.sourceId === source.value?.id)
            .map((r) => ({ ...r, name: r.targetTitle })),
    }
}
async function chooseEdge(item?: Link) {
    edge.value = item
    target.value = undefined
    if (!item) return
    pending.value = true
    error.value = ''
    try {
        const next = (
            await fetchObject(
                item.targetTypeId,
                item.targetId,
                controller.signal
            )
        ).instance
        if (
            !controller.signal.aborted &&
            edge.value?.id === item.id &&
            source.value?.id === item.sourceId
        )
            target.value = next
    } catch (e) {
        edge.value = undefined
        error.value = failureMessage(e)
    } finally {
        pending.value = false
    }
}
function identify(item?: Instance) {
    if (!item) return ''
    return [
        item.title !== item.businessKey && item.title,
        item.businessKey,
        'V' + item.version,
    ]
        .filter(Boolean)
        .join(' · ')
}
function required(p: Property) {
    return p.required || def.required.includes(p.code)
}
function validate() {
    if (def.effect !== 'CREATE' && !source.value) return '请先选择要操作的对象'
    if (def.linkTypeId && !target.value) return '请选择目标对象或关联'
    if (parameters.length !== def.parameters.length)
        return '属性已变更，请重新加载动作定义'
    const missing = parameters.find(
        (p) => required(p) && !values.value[p.code]?.trim()
    )
    return missing ? '请填写' + missing.name : ''
}
async function check() {
    if (pending.value) return
    error.value = validate()
    if (error.value) return
    const body: Request = {
        origin: props.origin,
        requestId: crypto.randomUUID(),
        version: action.version,
        objectId: source.value?.id ?? '',
        objectVersion: source.value?.version ?? 0,
        targetId: target.value?.id ?? '',
        targetVersion: target.value?.version ?? 0,
        linkId: edge.value?.id ?? '',
        linkVersion: edge.value?.version ?? 0,
        values: { ...values.value },
    }
    pending.value = true
    try {
        result.value = await transport.preview(action.id, body)
        request.value = body
    } catch (e) {
        if (
            restricted &&
            e instanceof HttpError &&
            [403, 404].includes(e.status)
        ) {
            error.value = '权限预检未通过，请核对操作、对象范围和可写属性。'
            // 403 会触发工作台刷新，弹窗关闭后仍需保留拒绝原因。
            if (e.status === 403) ElMessage.warning(error.value)
        } else {
            error.value =
                e instanceof HttpError && e.status === 422
                    ? '预检未通过，请检查参数、提交条件和关联约束。'
                    : failureMessage(e)
        }
    } finally {
        pending.value = false
    }
}
async function submit() {
    const body = request.value
    if (!body || pending.value || props.transport?.expired) return
    pending.value = true
    error.value = ''
    try {
        run.value = await transport.execute(action.id, body)
    } catch (e) {
        error.value = failureMessage(e)
        if (
            (props.transport || restricted) &&
            e instanceof HttpError &&
            [400, 403, 404, 409, 410, 422].includes(e.status)
        ) {
            request.value = undefined
            result.value = undefined
            return
        }
        unknownResult.value = true
        await lookup()
    } finally {
        pending.value = false
    }
}
async function lookup() {
    if (!request.value) return
    pending.value = true
    try {
        run.value = await fetchRun(request.value.requestId)
        unknownResult.value = false
        error.value = ''
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        pending.value = false
    }
}
function back() {
    if (result.value) {
        result.value = undefined
        request.value = undefined
        error.value = ''
    } else emit('back')
}
function close() {
    if (!pending.value) emit('close', run.value?.status === 'SUCCEEDED')
}
</script>
<style scoped>
p {
    overflow-wrap: anywhere;
}
small {
    color: var(--el-text-color-secondary);
}
</style>
