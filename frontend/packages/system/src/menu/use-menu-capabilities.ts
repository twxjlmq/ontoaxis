import { computed } from 'vue'
import { usePermissions } from '@ontoaxis/ui'

/** 仅菜单管理提供显式修复入口；正常页面仍要求有效操作绑定。 */
export function useMenuCapabilities(recovery: () => boolean) {
    const { can, canOperate } = usePermissions()
    const canRecover = computed(
        () =>
            recovery() &&
            can('system:menu:read') &&
            ['create', 'update', 'delete'].some((operation) =>
                can(`system:menu:${operation}`)
            )
    )
    const canManageMenu = (operation: 'create' | 'update' | 'delete') =>
        recovery()
            ? canRecover.value && can(`system:menu:${operation}`)
            : canOperate('/system/menus', operation)
    return { canRecover, canManageMenu }
}
