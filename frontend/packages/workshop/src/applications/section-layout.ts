import type { Section, SectionLayout } from './api'

export const maxDepth = 4

export function defaultLayout(): SectionLayout {
    return {
        parent: '',
        mode: 'INLINE',
        width: 0,
        height: 0,
        side: 'RIGHT',
        collapsible: false,
        collapsed: false,
        visibleWhen: '',
        stateVariable: '',
    }
}

export function isOverlay(s: Section) {
    return s.layout?.mode === 'DRAWER' || s.layout?.mode === 'MODAL'
}

export interface SectionNode {
    section: Section
    depth: number
    children: SectionNode[]
}

// 保留原有平铺顺序作为同级顺序，避免移动分区时改写事件和组件引用。
export function sectionTree(sections: Section[]) {
    const remaining = new Set(sections.map((section) => section.id))
    const roots: SectionNode[] = []
    const rows: SectionNode[] = []
    function append(parent: string, depth: number, target: SectionNode[]) {
        if (depth > maxDepth) return
        for (const section of sections) {
            if (
                (section.layout?.parent || '') !== parent ||
                !remaining.delete(section.id)
            )
                continue
            const row: SectionNode = { section, depth, children: [] }
            target.push(row)
            rows.push(row)
            append(section.id, depth + 1, row.children)
        }
    }
    append('', 1, roots)
    return { roots, rows }
}

// 移动子树时要给它已有的所有后代保留足够的嵌套层数。
export function parentChoices(rows: SectionNode[], section: Section) {
    const start = rows.findIndex((row) => row.section === section)
    if (start < 0) return []
    const depth = rows[start].depth
    let end = start + 1
    let height = 1
    while (end < rows.length && rows[end].depth > depth) {
        height = Math.max(height, rows[end].depth - depth + 1)
        end++
    }
    return rows.filter(
        (row, i) => (i < start || i >= end) && row.depth + height <= maxDepth
    )
}

export function sectionSize(section: Section) {
    const { width, height } = section.layout ?? defaultLayout()
    return {
        width: width ? width + 'px' : undefined,
        height: height ? height + 'px' : undefined,
    }
}
