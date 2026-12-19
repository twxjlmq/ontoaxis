import { computed, ref, shallowRef } from 'vue'
import {
    modelError,
    previewRelease,
    previewRules,
    type Preview,
    type Rule,
} from './api'
import { formatIssue, issueNode, usesModel } from './rules'
import { useFlowRequest } from './use-flow-request'

export type PreviewAction = 'preview' | 'inspect' | 'apply'

interface PreviewRequest {
    nodes: Rule[]
    nodeId?: string
    action: PreviewAction
    release?: { id: string; version: number; outputId: string }
    rejectCompileIssues?: boolean
}

export function useNodePreview() {
    const { loading, error, requestLatest, cancel } = useFlowRequest()
    const action = ref<PreviewAction>()
    const previewing = computed(() => loading.value && action.value !== 'apply')
    const applying = computed(() => loading.value && action.value === 'apply')
    const result = shallowRef<Preview>()
    const executed = ref(false)
    const invalidNode = ref<string>()

    // 停止刷新保留上一次结果，编辑规则或切换目标时才清空。
    function clearPreview() {
        cancel()
        result.value = undefined
        executed.value = false
        invalidNode.value = undefined
    }

    async function runPreview(request: PreviewRequest) {
        if (loading.value) return
        const { nodes, nodeId, release } = request
        action.value = request.action
        invalidNode.value = undefined
        const execute = request.action === 'preview'
        const data = await requestLatest(
            (signal) =>
                execute && release
                    ? previewRelease(
                          release.id,
                          release.version,
                          signal,
                          release.outputId
                      )
                    : previewRules(nodes, nodeId, execute, signal),
            usesModel(
                nodes,
                nodes.find((node) => node.id === nodeId)
            )
                ? modelError
                : undefined
        )
        if (!data) return
        const issues = data.issues.map((text) => formatIssue(nodes, text))
        if (
            !data.fields.length ||
            (!execute && request.rejectCompileIssues && issues.length)
        ) {
            clearPreview()
            invalidNode.value = data.issues
                .map(issueNode)
                .find((id) => nodes.some((node) => node.id === id))
            error.value = issues.join('，') || '没有可用输出字段'
            return
        }
        // 应用前只检查草稿，不能用编译结果覆盖正在查看的样例。
        if (request.action !== 'apply') {
            executed.value = execute
            result.value = { ...data, issues }
        }
        return data
    }

    return {
        result,
        executed,
        error,
        invalidNode,
        previewing,
        applying,
        runPreview,
        cancelPreview: cancel,
        clearPreview,
    }
}
