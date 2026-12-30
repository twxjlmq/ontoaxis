export type FieldTypeKind =
    | 'string'
    | 'integer'
    | 'decimal'
    | 'boolean'
    | 'date'
    | 'time'
    | 'datetime'
    | 'binary'
    | 'uuid'
    | 'json'
    | 'array'
    | 'map'
    | 'struct'
    | 'enum'
    | 'reference'
    | 'object-set'
    | 'other'

export interface FieldTypeMeta {
    kind: FieldTypeKind
    icon: string
    label: string
}

const fallback: FieldTypeMeta = {
    kind: 'other',
    icon: 'lucide:circle-question-mark',
    label: '其他',
}

/**
 * 按 SQL 或对象属性类型名称归类，返回全系统统一使用的图标。
 * 参数只影响精度或长度，不改变图标类别。
 */
export function fieldTypeMeta(type?: string): FieldTypeMeta {
    const raw = (type ?? '').trim().toLowerCase()
    if (!raw) return fallback
    if (raw === 'object_set') return meta('object-set', 'boxes', '对象集合')
    if (raw === 'reference') return meta('reference', 'link', '对象引用')
    if (raw === 'enum') return meta('enum', 'list', '枚举')
    if (/^(row|struct|record)\b/.test(raw))
        return meta('struct', 'braces', '结构体')
    if (/^map\b/.test(raw)) return meta('map', 'layers', '映射')
    if (/^array\b|\[\]$/.test(raw)) return meta('array', 'brackets', '数组')
    if (/^(json|jsonb|variant)\b/.test(raw))
        return meta('json', 'file-json', 'JSON')
    if (/^(uuid|guid)\b/.test(raw)) return meta('uuid', 'key-round', '标识')
    if (/^(timestamp|datetime|timestamptz)\b/.test(raw))
        return meta('datetime', 'calendar-clock', '日期时间')
    if (/^time\b/.test(raw)) return meta('time', 'clock', '时间')
    if (/^date\b/.test(raw)) return meta('date', 'calendar', '日期')
    if (/^bool/.test(raw)) return meta('boolean', 'toggle-left', '布尔')
    if (
        /^(u?int(8|16|32|64)?|tinyint|smallint|mediumint|bigint|hugeint|integer|byteint|serial|bigserial)\b/.test(
            raw
        )
    )
        return meta('integer', 'numbers', '整数')
    if (
        /^(decimal|numeric|number|dec|real|float|double|money|fixed)\b/.test(
            raw
        )
    )
        return meta('decimal', 'sigma', '数值')
    if (
        /^(varchar|nvarchar|char|nchar|bpchar|character|text|string|clob|citext|name)\b/.test(
            raw
        )
    )
        return meta('string', 'case-sensitive', '字符串')
    if (/^(binary|varbinary|bytea|blob|bit)\b/.test(raw))
        return meta('binary', 'binary', '二进制')
    return fallback
}

function meta(kind: FieldTypeKind, icon: string, label: string): FieldTypeMeta {
    return { kind, icon: 'lucide:' + icon, label }
}
