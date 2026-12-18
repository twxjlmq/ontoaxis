import type { Folder, SourceFile } from './api'

export type EditAction =
    | { type: 'create' }
    | { type: 'renameFolder' | 'moveFolder'; folder: Folder }
    | { type: 'renameFile'; file: SourceFile }
    | { type: 'moveFiles'; files: SourceFile[] }

export interface FolderNode {
    id: string
    name: string
    folder?: Folder
    children: FolderNode[]
}

/** 空字符串仅供选择器表示根目录，提交请求时转换为空值。 */
export function directoryTree(folders: Folder[]) {
    const root: FolderNode = { id: '', name: '根目录', children: [] }
    const nodes = new Map<string, FolderNode>([['', root]])
    for (const folder of folders)
        nodes.set(folder.id, {
            id: folder.id,
            name: folder.name,
            folder,
            children: [],
        })
    const parents = new Map<string, string>()
    for (const folder of folders) {
        const parent = folder.parentId ?? ''
        parents.set(folder.id, parent)
        nodes.get(parent)?.children.push(nodes.get(folder.id)!)
    }
    function trail(id: string) {
        const result: FolderNode[] = []
        let node = nodes.get(id)
        while (node && result.length <= folders.length) {
            result.unshift(node)
            if (!node.id) break
            node = nodes.get(parents.get(node.id) ?? '')
        }
        return result
    }
    return {
        root,
        trail,
        path: (id?: string | null) =>
            trail(id ?? '')
                .map((row) => row.name)
                .join(' / '),
    }
}

/** 与文件管理的目录和显示名共用路径字符限制。 */
export function invalidEntryName(text: string) {
    return (
        !text ||
        text !== text.trim() ||
        text.startsWith('.') ||
        /[\\/:*?"<>|\p{Cc}\p{Cf}]/u.test(text)
    )
}
