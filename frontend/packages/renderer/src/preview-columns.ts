/** 仅解释服务端明确支持的扁平属性，不解析脚本、外部引用和嵌套控件。 */
const keywords = new Set([
    'type',
    'title',
    'description',
    'enum',
    'default',
    'format',
    'multipleOf',
    'x-type',
    'x-display',
    'x-unit',
    'x-indexed',
    'x-precision',
    'x-scale',
    'x-reference',
    'x-default-text',
])
const rootKeys = new Set([
    '$schema',
    'title',
    'description',
    'type',
    'properties',
    'required',
    'additionalProperties',
])
const kinds = new Set([
    'STRING',
    'INTEGER',
    'DECIMAL',
    'DATETIME',
    'DATE',
    'BOOLEAN',
    'ENUM',
    'REFERENCE',
])
function record(value: unknown): value is Record<string, unknown> {
    return !!value && typeof value === 'object' && !Array.isArray(value)
}
export function previewColumns(schema: string, fields: string[]) {
    try {
        const root: unknown = JSON.parse(schema)
        if (
            !record(root) ||
            Object.keys(root).some((k) => !rootKeys.has(k)) ||
            root.type !== 'object' ||
            root.additionalProperties !== false ||
            !record(root.properties) ||
            !Array.isArray(root.required)
        )
            return
        const { properties, required } = root
        if (
            fields.length !== Object.keys(properties).length ||
            new Set(fields).size !== fields.length ||
            required.some((k) => !fields.includes(k))
        )
            return
        const columns = []
        for (const [index, code] of fields.entries()) {
            const p = properties[code]
            if (
                !Object.hasOwn(properties, code) ||
                !record(p) ||
                Object.keys(p).some((k) => !keywords.has(k))
            )
                return
            const kind = p['x-type'],
                display = p['x-display']
            if (
                typeof kind !== 'string' ||
                !kinds.has(kind) ||
                typeof p.title !== 'string' ||
                typeof display !== 'string' ||
                !['TEXT', 'DATE', 'NUMBER', 'BADGE', 'HIDDEN'].includes(display)
            )
                return
            const expected =
                kind === 'DECIMAL'
                    ? 'number'
                    : kind === 'BOOLEAN'
                      ? 'boolean'
                      : kind === 'INTEGER'
                        ? 'integer'
                        : 'string'
            if (
                p.type !== expected ||
                (p.format !== undefined &&
                    (kind !== 'DATE' || p.format !== 'date'))
            )
                return
            if (display === 'HIDDEN') continue
            let choices: string[] | undefined
            if (kind === 'ENUM') {
                if (
                    !Array.isArray(p.enum) ||
                    !p.enum.every((value) => typeof value === 'string')
                )
                    return
                choices = p.enum
            }
            if (kind === 'BOOLEAN') choices = ['true', 'false']
            const unit = typeof p['x-unit'] === 'string' ? p['x-unit'] : ''
            columns.push({
                index,
                code,
                kind,
                display,
                label: unit ? p.title + '（' + unit + '）' : p.title,
                required: required.includes(code),
                choices,
                help: typeof p.description === 'string' ? p.description : '',
                fallback: String(p['x-default-text'] ?? p.default ?? ''),
            })
        }
        return columns
    } catch {
        return
    }
}
