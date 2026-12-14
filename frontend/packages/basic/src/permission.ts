import type { components } from '@ontoaxis/contract/management'
import { record, string } from '@ontoaxis/web'

export type Permission = components['schemas']['PermissionDefinition']

/** 菜单绑定与角色授权使用同一权限结构，各自从对应的授权入口读取。 */
export function parsePermission(value: unknown): Permission {
    const permission = record(value)
    return {
        code: string(permission.code),
        name: string(permission.name),
        module: string(permission.module),
    }
}
