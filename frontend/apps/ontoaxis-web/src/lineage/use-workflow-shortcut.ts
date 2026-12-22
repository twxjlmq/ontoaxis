import { useEventListener } from '@vueuse/core'
import { ElMessage } from 'element-plus'
import { openInternalRouteInNewTab } from '@ontoaxis/web'
import type { Ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

// 这些路由的 id 始终代表当前资源。列表的临时查询参数可能已被消费，不能据此定位。
const resourceKinds = new Map([
    ['pipeline.designer', 'PIPELINE'],
    ['logic.designer', 'FUNCTION'],
    ['workshop.designer', 'WORKSHOP'],
    ['workshop.run', 'WORKSHOP'],
    ['automation.designer', 'AUTOMATION'],
])

function inEditor(event: KeyboardEvent) {
    if (
        event
            .composedPath()
            .some(
                (target) =>
                    target instanceof HTMLElement &&
                    (target.isContentEditable ||
                        target.matches(
                            'input,textarea,select,[role=textbox],[role=combobox],[role=dialog],[role=menu]'
                        ))
            )
    )
        return true
    return Array.from(
        document.querySelectorAll(
            'dialog[open],[role=dialog],[role=alertdialog]'
        )
    ).some((el) => el.getClientRects().length > 0)
}

/** 从已保存的设计稿或运行中的应用打开血缘页，保留原标签页和未保存的编辑。 */
export function useWorkflowShortcut(
    permissions: Readonly<Ref<readonly string[]>>,
    available: () => boolean
) {
    const route = useRoute()
    const router = useRouter()
    useEventListener(window, 'keydown', (event) => {
        if (
            event.defaultPrevented ||
            event.repeat ||
            event.isComposing ||
            event.ctrlKey === event.metaKey ||
            event.shiftKey ||
            event.altKey ||
            event.key.toLowerCase() !== 'i'
        )
            return
        const kind = resourceKinds.get(String(route.name))
        const id = route.params.id
        if (
            !kind ||
            typeof id !== 'string' ||
            !id.trim() ||
            !available() ||
            !permissions.value.includes('lineage:graph:read') ||
            (route.name === 'workshop.run' &&
                !permissions.value.includes('workshop:app:read')) ||
            inEditor(event)
        )
            return
        event.preventDefault()
        const { href } = router.resolve({
            name: 'workflow.lineage',
            query: { kind, id },
        })
        if (!openInternalRouteInNewTab(href))
            ElMessage.warning(
                '浏览器阻止了新标签页，请允许此网站打开弹窗后重试。'
            )
    })
}
