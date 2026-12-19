<template>
    <div class="ont-operation">
        <el-button
            v-if="widget.kind === 'FUNCTION'"
            type="primary"
            plain
            :disabled="!!issue"
            :loading="loading"
            @click="compute">
            <template #icon>
                <ont-icon name="lucide:square-function" />
            </template>
            运行函数
        </el-button>
        <el-button
            v-else
            type="primary"
            :disabled="!!issue"
            :loading="loading"
            @click="open">
            <template #icon><ont-icon name="lucide:zap" /></template>
            {{ widget.name }}
        </el-button>
        <span v-if="issue">{{ issue }}</span>
        <el-alert
            v-if="error"
            type="error"
            :closable="false"
            :title="error" />
        <output v-if="result">
            {{ result.value === '' ? '空字符串' : result.value }}
        </output>
        <component
            v-if="action && source?.model && !issue"
            :is="api.ActionForm"
            :action="action"
            :origin="origin(widget.id)"
            :model="source.model"
            :policy="source.policy"
            :instance="
                action.definition.effect === 'CREATE'
                    ? undefined
                    : source.selected
            "
            @back="close(false)"
            @close="close" />
    </div>
</template>
<script lang="ts" setup>
import { computed, onBeforeUnmount, ref, shallowRef, watch } from 'vue'
import { ElButton, ElAlert } from 'element-plus'
import { OntIcon, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { executeFunction, useFunctionAccess } from './api'
import { useWidgetContext, type ObjectSet } from './use-workshop-state'
import type { Widget } from '../applications/api'
const { widget, source } = defineProps<{ widget: Widget; source?: ObjectSet }>()
const {
    mode,
    api,
    origin,
    current,
    refresh,
    execute,
    functionSets,
    completeFunction,
} = useWidgetContext()
const { canOperate } = usePermissions()
const functionAccess = useFunctionAccess()
const error = ref(''),
    loading = ref(false)
const action = shallowRef<Awaited<ReturnType<typeof api.fetchAction>>>()
const result = shallowRef<Awaited<ReturnType<typeof executeFunction>>>()
const sets = computed(() => functionSets(widget.bindings))
const issue = computed(() => {
    if (!widget.refId || !widget.version) return '请绑定已发布版本'
    if (mode === 'design') return '编辑模式'
    if (widget.kind === 'FUNCTION') {
        const denied = functionAccess()
        if (denied) return denied
        if (sets.value.issue) return sets.value.issue
        if (current().unsaved || !current().appId) return '保存草稿后可试算函数'
        if (
            !source?.selected &&
            Object.values(widget.bindings).some((binding) =>
                binding.startsWith('$field.')
            )
        )
            return '请先选择对象'
    } else {
        if (mode !== 'run') return '预览时无法提交动作'
        if (!canOperate('/object/actions', 'execute')) return '无动作执行权限'
        if (!source?.model) return '请先加载对象集合'
    }
    if (source?.loading) return '正在加载对象'
    return ''
})
let active: AbortController | undefined
function discard() {
    active?.abort()
    loading.value = false
    error.value = ''
    action.value = undefined
    result.value = undefined
}
watch(
    [
        () => widget.refId,
        () => widget.version,
        () => widget.resultVariable,
        () => sets.value.key,
        () => source?.selected,
        () => source?.typeId,
        issue,
    ],
    discard
)
onBeforeUnmount(discard)
async function runWidgetRequest(task: (signal: AbortSignal) => Promise<void>) {
    if (loading.value || issue.value) return
    discard()
    const controller = (active = new AbortController())
    loading.value = true
    try {
        await task(controller.signal)
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
function compute() {
    const { appId, release, version } = current()
    return runWidgetRequest(async (signal) => {
        const value = await executeFunction(
            appId,
            {
                release,
                version,
                widgetId: widget.id,
                objectSets: sets.value.objectSets,
                objectId: source?.selected?.id ?? '',
            },
            signal
        )
        if (signal.aborted) return
        if (!completeFunction(widget, value)) {
            error.value = '函数结果和可写变量不匹配，未执行后续事件。'
            return
        }
        result.value = value
    })
}
function open() {
    return runWidgetRequest(async (signal) => {
        const value = await api.fetchAction(
            widget.refId,
            widget.version,
            signal
        )
        if (signal.aborted) return
        if (
            value.id !== widget.refId ||
            value.version !== widget.version ||
            value.definition.typeId !== source?.typeId ||
            value.definition.status === 'DEPRECATED'
        ) {
            error.value = '动作版本或对象类型已变更，请检查应用绑定。'
            return
        }
        if (value.definition.effect !== 'CREATE' && !source.selected) {
            error.value = '请先选择要操作的对象。'
            return
        }
        action.value = value
    })
}
function close(success: boolean) {
    action.value = undefined
    if (success) {
        refresh()
        execute(widget)
    }
}
</script>
<style scoped>
.ont-operation {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    align-items: center;
}
.ont-operation span {
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
output {
    font-weight: 600;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    max-height: 240px;
    overflow: auto;
}
</style>
