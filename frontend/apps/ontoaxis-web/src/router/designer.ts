import { ElMessage } from 'element-plus'
import { openInternalRouteInNewTab } from '@ontoaxis/web'
import type { Router } from 'vue-router'

const designerTab = 'ontoaxis-designer'

/** 仅从已注册的内部路由打开设计器，保留原标签页的列表上下文。 */
export function openDesigner(router: Router, name: string, id?: string) {
    const { href } = router.resolve({ name, params: { id: id || null } })
    if (!openInternalRouteInNewTab(href, { name: designerTab })) {
        ElMessage.warning('浏览器阻止了新标签页，请允许此网站打开弹窗后重试。')
    }
}

export async function closeDesigner(router: Router, listPath: string) {
    // 先由路由守卫确认放弃更改。直接访问的设计页在当前标签回到列表。
    const failure = await router.replace(listPath)
    if (!failure && window.name === designerTab) window.close()
}
