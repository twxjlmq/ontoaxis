import type { Definition, Field, Property, Dataset } from './api'

export const types: Record<Property['type'], string> = {
    STRING: '字符串',
    BOOLEAN: '布尔',
    INTEGER: '整数',
    DECIMAL: '精确小数',
    DATE: '日期',
    DATETIME: '日期时间',
    ENUM: '枚举',
    REFERENCE: '对象引用',
}
export const sources: Record<Property['source'], string> = {
    DATASET: '数据集',
    ACTION: '动作',
    RULE: '规则',
}
export const displays: Record<Property['display'], string> = {
    TEXT: '文本',
    BADGE: '标签',
    NUMBER: '数值',
    DATE: '日期',
    HIDDEN: '隐藏',
}
export const statuses: Record<Definition['status'], string> = {
    EXPERIMENTAL: '实验中',
    ACTIVE: '活跃',
    DEPRECATED: '已弃用',
}
export const visibilities: Record<Definition['visibility'], string> = {
    PROMINENT: '突出显示',
    NORMAL: '正常',
    HIDDEN: '隐藏',
}
const pattern = /^[A-Za-z][A-Za-z0-9_]{0,63}$/
export const codeHint = '以字母开头，限 64 位字母、数字或下划线'
export function deriveCode(name: string) {
    return name
        .trim()
        .replace(/[^A-Za-z0-9_]+/g, '_')
        .replace(/^[^A-Za-z]+/, '')
        .replace(/_+/g, '_')
        .replace(/_+$/, '')
        .slice(0, 64)
}
export function effectiveCode(definition: Pick<Definition, 'code' | 'name'>) {
    return definition.code.trim() || deriveCode(definition.name)
}
export function displayName(
    definition: Pick<Definition, 'name' | 'pluralName'>
) {
    return definition.pluralName.trim() || definition.name.trim()
}
export const blank = (): Definition => ({
    name: '',
    code: '',
    description: '',
    datasetId: '',
    revision: 0,
    identity: [],
    titleProperty: '',
    properties: [],
    pluralName: '',
    status: 'EXPERIMENTAL',
    visibility: 'NORMAL',
    icon: 'lucide:box',
    color: '#316BD6',
    deprecationReason: '',
    deprecationDate: '',
    replacementId: '',
})

export function newProperty(bound: boolean): Property {
    return {
        code: '',
        name: '',
        type: 'STRING',
        source: bound ? 'DATASET' : 'ACTION',
        field: '',
        required: false,
        options: [],
        defaultValue: '',
        precision: 0,
        scale: 0,
        display: 'TEXT',
        indexed: false,
        unit: '',
        description: '',
        referenceTypeId: '',
    }
}
export function presentation(type: string): Property['display'] {
    if (type === 'INTEGER' || type === 'DECIMAL') return 'NUMBER'
    if (type === 'DATE' || type === 'DATETIME') return 'DATE'
    if (type === 'ENUM' || type === 'BOOLEAN') return 'BADGE'
    return 'TEXT'
}

export function classification(column: Field): Property['type'] {
    const type = column.type.toLowerCase()
    if (/^(tinyint|smallint|integer|bigint)$/.test(type)) return 'INTEGER'
    if (/^decimal\(\d+,\s*\d+\)$/.test(type)) return 'DECIMAL'
    if (type === 'boolean') return 'BOOLEAN'
    if (type === 'date') return 'DATE'
    if (type.startsWith('timestamp')) return 'DATETIME'
    return 'STRING'
}

export function fromColumn(column: Field, existing: Property[]): Property {
    const type = classification(column)
    const decimals = column.type.match(/decimal\((\d+),\s*(\d+)\)/i)
    const base = pattern.test(column.name)
        ? column.name
        : 'field' + (existing.length + 1)
    let code = base
    for (
        let suffix = 2;
        existing.some((p) => p.code.toLowerCase() === code.toLowerCase());
        suffix++
    )
        code = base.slice(0, 58) + '_' + suffix
    return {
        ...newProperty(true),
        name: column.meaning || column.name,
        code,
        field: column.name,
        type,
        unit: column.unit,
        required: column.required,
        display: presentation(type),
        precision: Number(decimals?.[1] ?? 0),
        scale: Number(decimals?.[2] ?? 0),
    }
}

export function mapped(definition: Definition, columns: Field[]) {
    const properties = [...definition.properties]
    const identity = [...definition.identity]
    for (const column of columns) {
        if (
            properties.some(
                (p) => p.field === column.name && p.source === 'DATASET'
            )
        )
            continue
        const p = fromColumn(column, properties)
        if (
            !identity.length &&
            column.required &&
            column.unique &&
            typeCanIdentify(p)
        )
            identity.push(p.code)
        properties.push(p)
    }
    return {
        ...definition,
        properties,
        identity,
        titleProperty:
            definition.titleProperty ||
            identity[0] ||
            properties[0]?.code ||
            '',
    }
}

function typeCanIdentify(p: Property) {
    return (
        p.type !== 'DECIMAL' &&
        p.type !== 'REFERENCE' &&
        p.display !== 'HIDDEN' &&
        !p.defaultValue
    )
}
export function basicCheck(definition: Definition) {
    if (!definition.name.trim()) return '请填写类型名称'
    const code = effectiveCode(definition)
    if (!pattern.test(code))
        return definition.code.trim()
            ? 'API 名称需' + codeHint
            : '请填写英文名称以自动生成 API 名称，或填写有效的 API 名称'
    if (
        definition.status === 'DEPRECATED' &&
        !definition.deprecationReason.trim()
    )
        return '请填写弃用原因'
}
export function propertyCheck(p: Property, others: Property[]) {
    if (!p.name.trim()) return '请填写属性名称'
    if (!pattern.test(p.code)) return '属性 API 名称需' + codeHint
    if (others.some((v) => v.code.toLowerCase() === p.code.toLowerCase()))
        return '属性 API 名称重复'
    if (
        !Object.hasOwn(types, p.type) ||
        !Object.hasOwn(sources, p.source) ||
        !Object.hasOwn(displays, p.display)
    )
        return '不支持此属性配置'
    if (p.type === 'ENUM') {
        if (
            !p.options.length ||
            p.options.length > 100 ||
            p.options.some((v) => !v.trim() || v.length > 128) ||
            new Set(p.options).size !== p.options.length
        )
            return '请填写 1 至 100 个不同的枚举值，每项最多 128 字'
        if (p.defaultValue && !p.options.includes(p.defaultValue))
            return '默认值应为枚举选项之一'
    }
    if (p.type === 'REFERENCE' && !p.referenceTypeId)
        return '请选择引用的对象类型'
    if (
        p.type === 'DECIMAL' &&
        (!Number.isInteger(p.precision) ||
            p.precision < 1 ||
            p.precision > 38 ||
            !Number.isInteger(p.scale) ||
            p.scale < 0 ||
            p.scale > p.precision)
    )
        return '小数精度应为 1 至 38，小数位数不能超过精度'
}

export function mappingCheck(definition: Definition, dataset?: Dataset) {
    const { properties, identity, titleProperty, datasetId, revision } =
        definition
    const problems: string[] = []
    const basic = basicCheck(definition)
    if (basic) problems.push(basic)
    if (!properties.length) problems.push('请添加属性')
    if (
        !properties.some(
            (p) => p.code === titleProperty && p.display !== 'HIDDEN'
        )
    )
        problems.push('请选择可见的标题键')
    if (
        identity.length !== 1 ||
        !properties.some(
            (p) =>
                p.code === identity[0] &&
                p.required &&
                typeCanIdentify(p) &&
                p.source === (datasetId ? 'DATASET' : 'ACTION')
        )
    )
        problems.push(
            '请从' +
                (datasetId ? '数据集' : '动作') +
                '属性选择一个必填主键。主键不能隐藏、设置默认值或使用小数及对象引用。'
        )
    if (
        datasetId &&
        (!dataset || dataset.id !== datasetId || revision !== dataset.revision)
    )
        problems.push('请绑定可用的数据集版本')
    for (const p of properties) {
        const problem = propertyCheck(
            p,
            properties.filter((other) => other !== p)
        )
        if (problem) problems.push(p.name + ' · ' + problem)
        if (
            p.source === 'DATASET' &&
            !dataset?.fields.some((f) => f.name === p.field)
        )
            problems.push(p.name + ' · 请映射有效字段')
    }
    return problems
}
