<template>
    <ont-management-dialog
        :title="def.name"
        :description="def.description"
        :busy="pending"
        @close="close">
        <el-tag effect="plain">
            {{ effects[def.effect] }} · {{ action.typeName }} · V{{
                action.version
            }}
        </el-tag>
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
                {{ source?.title || source?.businessKey }}
                {{ link?.definition.forwardName }} {{ target?.title }}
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
                v-if="def.conditionField"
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
                        link.definition.forwardName +
                        ' · ' +
                        link.targetTypeName
                    "
                    required>
                    <resource-select
                        :query="instanceChoices(link.definition.targetTypeId)"
                        :value="target?.id || ''"
                        :label="target?.title"
                        placeholder="选择目标对象"
                        @change="target = $event" />
                </el-form-item>
                <el-form-item
                    v-if="source && link && def.effect === 'UNLINK'"
                    :label="link.definition.forwardName"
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
                    @click="submit">
                    {{ def.reviewer ? '提交审批' : '确认执行' }}
                </el-button>
            </template>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import {
    ElButton,
    ElTag,
    ElResult,
    ElAlert,
    ElForm,
    ElFormItem,
} from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import { fetchObject, type Instance } from '../explorer/api'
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
const { action, instance, model } = defineProps<{
    action: Action
    instance?: Instance
    model: Definition
}>()
const emit = defineEmits<{ close: [success: boolean]; back: [] }>()
const def = action.definition
const fixed = model.properties.filter(
    (p) =>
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
const link = ref<LinkType>(),
    source = ref<Instance>(),
    target = ref<Instance>(),
    edge = ref<Link>()
const values = ref<Record<string, string>>({})
const result = ref<Result>(),
    request = ref<Request>(),
    run = ref<Run>()
const controller = new AbortController()
onBeforeUnmount(() => controller.abort())
onMounted(async () => {
    chooseSource(instance)
    if (!def.linkTypeId) return
    pending.value = true
    try {
        link.value = await fetchLink(def.linkTypeId, 0, controller.signal)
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
    values.value = Object.fromEntries(
        parameters.map((p) => [
            p.code,
            def.defaults[p.code] ??
                item?.properties[p.code] ??
                (def.effect === 'CREATE' ? p.defaultValue : ''),
        ])
    )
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
        result.value = await preview(action.id, body)
        request.value = body
    } catch (e) {
        error.value =
            e instanceof HttpError && e.status === 422
                ? '预检未通过，请检查参数、提交条件和关联约束。'
                : failureMessage(e)
    } finally {
        pending.value = false
    }
}
async function submit() {
    const body = request.value
    if (!body || pending.value) return
    pending.value = true
    error.value = ''
    try {
        run.value = await execute(action.id, body)
    } catch (e) {
        error.value = failureMessage(e)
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
