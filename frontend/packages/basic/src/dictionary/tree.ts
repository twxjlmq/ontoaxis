import type { DictionaryInput } from './api'
type Item = DictionaryInput['items'][number]
type TreeItem = Item & { children: TreeItem[] }

/** 选择上级时移除当前节点所在的整棵子树，避免选择自身或后代。 */
export function itemTree(items: Item[], excluded?: Item) {
    const nodes = new Map<string, TreeItem>()
    for (const item of items) {
        if (
            item !== excluded &&
            item.code &&
            item.code !== excluded?.code &&
            item.name
        )
            nodes.set(item.code, { ...item, children: [] })
    }
    const roots: TreeItem[] = []
    for (const node of nodes.values()) {
        if (node.parentCode) nodes.get(node.parentCode)?.children.push(node)
        else roots.push(node)
    }
    return roots
}
