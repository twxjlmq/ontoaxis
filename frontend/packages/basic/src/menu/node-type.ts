import type { Menu } from './api'

/** 类型直接读取服务端枚举，不再根据parentId推导应用。 */
export type MenuNodeType = Menu['menuType']
export function getMenuNodeType(menu: Pick<Menu, 'menuType'>): MenuNodeType {
    return menu.menuType
}
