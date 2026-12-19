import type { Action, useTools } from '../tools/bindings'

export type Parameter = {
    name: string
    label: string
    required: boolean
    versionOf?: string
}

export function actionParameters(action: Action): Parameter[] {
    const { effect, parameters, required, defaults } = action.definition
    const fields: Parameter[] = []
    function reference(key: string, label: string) {
        fields.push(
            { name: key + 'Id', label: label + '标识', required: true },
            {
                name: key + 'Version',
                label: label + '版本',
                required: true,
                versionOf: key + 'Id',
            }
        )
    }
    if (effect !== 'CREATE') reference('$object', '来源对象')
    if (effect === 'LINK' || effect === 'UNLINK')
        reference('$target', '目标对象')
    if (effect === 'UNLINK') reference('$link', '关联')
    for (const name of parameters) {
        const preset = Object.hasOwn(defaults, name)
        fields.push({
            name,
            label: preset ? name + ' · 默认值 ' + defaults[name] : name,
            required: required.includes(name) && !preset,
        })
    }
    return fields
}

/** 校验已发布版本，同时以当前定义收窄可选属性。 */
export async function readObjectFields(
    tools: ReturnType<typeof useTools>,
    id: string,
    version: number,
    signal: AbortSignal
) {
    const current = await tools.fetchDetail(id, 0, signal)
    if (
        current.summary.id !== id ||
        current.summary.publishedVersion !== version
    )
        return
    const published =
        current.release === version
            ? current
            : await tools.fetchDetail(id, version, signal)
    if (published.summary.id !== id || published.release !== version) return
    const visible = new Set(
        current.definition.properties
            .filter((f) => f.display !== 'HIDDEN')
            .map((f) => f.code)
    )
    return {
        title: published.definition.name,
        properties: published.definition.properties.filter(
            (f) => f.display !== 'HIDDEN' && visible.has(f.code)
        ),
    }
}
