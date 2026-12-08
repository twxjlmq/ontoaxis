import { inject, provide, type InjectionKey, type Ref } from 'vue'

const permissionContext: InjectionKey<Readonly<Ref<readonly string[]>>> =
    Symbol('ontoaxis-permissions')

/** 由工作区提供服务端当前权限，业务组件共用同一响应式快照。 */
export function providePermissions(
    permissions: Readonly<Ref<readonly string[]>>
) {
    provide(permissionContext, permissions)
}
export function usePermissions() {
    const permissions = inject(permissionContext)
    const menus = inject(operationContext)
    const can = (code: string) => permissions?.value.includes(code) === true
    const canOperate = (routePath: string, operationCode: string) => {
        const bindings =
            menus?.value.filter(
                (menu) => menu.enabled && menu.routePath === routePath
            ) ?? []
        if (bindings.length !== 1) return false
        const operations = bindings[0].operations.filter(
            (operation) => operation.operationCode === operationCode
        )
        return (
            operations.length === 1 &&
            operations[0].enabled &&
            can(operations[0].permissionCode)
        )
    }
    return { can, canOperate }
}

/** UI只消费应用提供的有效菜单操作绑定，不推断管理角色。 */
export interface MenuOperationBinding {
    routePath: string | null
    enabled: boolean
    operations: readonly {
        operationCode: string
        permissionCode: string
        enabled: boolean
    }[]
}
const operationContext: InjectionKey<
    Readonly<Ref<readonly MenuOperationBinding[]>>
> = Symbol('ontoaxis-menu-operations')
export function provideMenuOperations(
    menus: Readonly<Ref<readonly MenuOperationBinding[]>>
) {
    provide(operationContext, menus)
}
