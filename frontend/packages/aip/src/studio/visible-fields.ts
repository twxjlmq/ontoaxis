import type { useTools } from '../tools/bindings'

/** 仅呈现当前可见且已发布的属性，禁止回退至任意历史定义。 */
export async function visibleFields(
    tools: ReturnType<typeof useTools>,
    typeId: string,
    signal: AbortSignal
) {
    const current = await tools.fetchDetail(typeId, 0, signal)
    const version = current.summary.publishedVersion
    if (!version) return []
    const visible = new Set(
        current.definition.properties
            .filter((p) => p.display !== 'HIDDEN')
            .map((p) => p.code)
    )
    const source =
        version === current.release
            ? current
            : await tools.fetchDetail(typeId, version, signal)
    return source.definition.properties.filter(
        (p) => p.display !== 'HIDDEN' && visible.has(p.code)
    )
}
