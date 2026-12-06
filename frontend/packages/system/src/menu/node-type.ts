import type { Menu } from './api'

/** 菜单编辑视图的类型，持久化继续使用 kind 与 parentId 的明确组合。 */
export type MenuNodeType = 'APPLICATION' | 'GROUP' | 'PAGE'

export function getMenuNodeType(
    menu: Pick<Menu, 'kind' | 'parentId'>
): MenuNodeType {
    if (menu.kind === 'ENTRY') return 'PAGE'
    return menu.parentId === null ? 'APPLICATION' : 'GROUP'
}

export const menuNodeLabels: Record<MenuNodeType, string> = {
    APPLICATION: '应用',
    GROUP: '分组',
    PAGE: '页面',
}
