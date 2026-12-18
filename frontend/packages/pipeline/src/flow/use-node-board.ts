import { computed, watch } from 'vue'
import type { Rule } from './api'
import { replaceRule } from './rules'
import { useNodePreview, type PreviewAction } from './use-node-preview'

export interface NodeBoardProps {
    rule: Rule
    nodes: Rule[]
    editable: boolean
    canReadSource: boolean
    canExecute: boolean
}

export type NodeBoardEmits = { apply: [rule: Rule]; cancel: [] }

export function useNodeBoard(
    props: NodeBoardProps,
    onApply: (rule: Rule) => void
) {
    const preview = useNodePreview()
    const blocked = computed(
        () => !props.editable || !props.canReadSource || preview.applying.value
    )
    watch(
        [
            () => props.canReadSource,
            () => props.canExecute,
            () => props.editable,
        ],
        preview.clearPreview
    )

    async function runBoard(
        action: PreviewAction,
        rule: Rule,
        nodeId = rule.id
    ) {
        if (
            !props.canReadSource ||
            (action === 'apply' && !props.editable) ||
            (action === 'preview' && !props.canExecute)
        )
            return
        const data = await preview.runPreview({
            nodes: replaceRule(props.nodes, rule),
            nodeId,
            action,
            // 关联和合并的结构问题会导致列冲突，需在应用前拒绝。
            rejectCompileIssues: rule.kind === 'JOIN' || rule.kind === 'UNION',
        })
        if (data && action === 'apply') onApply(rule)
    }

    return { ...preview, blocked, runBoard }
}
