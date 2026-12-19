import type { Argument, Block, Definition } from './api'
export const constants: Record<Exclude<Argument['kind'], 'REF'>, string> = {
    STRING: '文本',
    NUMBER: '数字',
    BOOLEAN: '布尔值',
    DATE: '日期',
    NUMBER_LIST: '数字列表',
    STRING_LIST: '文本列表',
}
export const inputTypes: Record<Definition['inputs'][number]['type'], string> =
    {
        ...constants,
        OBJECT_SET: '对象集合',
    }
export const types: Record<Definition['outputType'], string> = {
    ...constants,
    AGGREGATION_2D: '二维聚合',
    AGGREGATION_3D: '三维聚合',
}
export const groups = {
    数值: {
        ADD: '加',
        SUBTRACT: '减',
        MULTIPLY: '乘',
        DIVIDE: '除',
        MIN: '较小值',
        MAX: '较大值',
        ROUND: '四舍五入',
    },
    日期: { DAYS_BETWEEN: '日期间隔（天）', ADD_DAYS: '增加天数' },
    条件与逻辑: {
        IF: '如果…则…否则',
        EQ: '等于',
        GT: '大于',
        GTE: '大于等于',
        LT: '小于',
        LTE: '小于等于',
        AND: '且',
        OR: '或',
        NOT: '非',
    },
    列表: {
        FILTER_GT: '筛选大于',
        FILTER_GTE: '筛选大于等于',
        FILTER_LT: '筛选小于',
        FILTER_LTE: '筛选小于等于',
        FILTER_EQ: '筛选等于',
        COUNT: '计数',
        SUM: '求和',
        AVERAGE: '平均值',
        APPEND_NUMBER: '追加数字',
    },
    对象集合: {
        SET_COUNT: '集合计数',
        SET_AGGREGATE_2D: '集合二维聚合',
        SET_AGGREGATE_3D: '集合三维聚合',
    },
    图表聚合: {
        AGGREGATE_2D: '二维聚合',
        AGGREGATE_3D: '三维聚合',
    },
    文本与值: {
        VALUE: '取值',
        CONCAT: '拼接',
        UPPER: '转大写',
        LOWER: '转小写',
        TRIM: '移除首尾空白',
    },
} satisfies Record<string, Partial<Record<Block['operator'], string>>>
export const operators: Record<string, string> = Object.fromEntries(
    Object.values(groups).flatMap((entries) => Object.entries(entries))
)
const keys = new WeakMap<object, number>()
let sequence = 0
export function keyOf(item: object) {
    const key = keys.get(item) ?? ++sequence
    keys.set(item, key)
    return key
}
const slots: Record<string, string[]> = {
    IF: ['条件', '满足时', '否则'],
    DAYS_BETWEEN: ['开始日期', '结束日期'],
    ADD_DAYS: ['日期', '天数'],
    ROUND: ['数字', '小数位数'],
    APPEND_NUMBER: ['数字列表', '追加的数字'],
    AGGREGATE_2D: ['横轴键 · 文本列表', '数值 · 数字列表'],
    AGGREGATE_3D: ['横轴键 · 文本列表', '分段键 · 文本列表', '数值 · 数字列表'],
}
export function labels(op: string) {
    if (slots[op]) return slots[op]
    if (['COUNT', 'SUM', 'AVERAGE'].includes(op)) return ['列表']
    if (['TRIM', 'UPPER', 'LOWER', 'NOT', 'VALUE'].includes(op)) return ['值']
    if (op.startsWith('FILTER_')) return ['列表', '筛选值']
    return ['左值', '右值']
}
export function setOperator(op: Block['operator']) {
    return Object.hasOwn(groups.对象集合, op)
}

export function setArguments(op: Block['operator'], name: string): Argument[] {
    const source: Argument = { kind: 'REF', value: name }
    if (op === 'SET_COUNT') return [source]
    const text = (value = ''): Argument => ({ kind: 'STRING', value })
    const dimensions = op === 'SET_AGGREGATE_3D' ? [text(), text()] : [text()]
    return [source, ...dimensions, text('COUNT'), text()]
}

export function argumentsFor(op: string): Argument[] {
    if (op === 'APPEND_NUMBER')
        return [
            { kind: 'NUMBER_LIST', value: '[]' },
            { kind: 'REF', value: '' },
        ]
    if (op === 'AGGREGATE_2D' || op === 'AGGREGATE_3D')
        return labels(op).map((_, i, args) => ({
            kind: i === args.length - 1 ? 'NUMBER_LIST' : 'STRING_LIST',
            value: '',
        }))
    return labels(op).map((label) => ({
        kind: label === '小数位数' ? 'NUMBER' : 'REF',
        value: label === '小数位数' ? '0' : '',
    }))
}

export function blank(): Definition {
    return {
        code: '',
        name: '',
        description: '',
        inputs: [],
        blocks: [],
        tests: [],
        outputType: 'NUMBER',
    }
}

export function validate(d: Definition, complete: boolean) {
    const validName = /^[A-Za-z][A-Za-z0-9_]{0,63}$/
    if (!d.name.trim() || !validName.test(d.code))
        return '请填写函数名称和有效的 API 名称'
    const known = new Set<string>()
    for (const item of [...d.inputs, ...d.blocks]) {
        if (!validName.test(item.name) || known.has(item.name))
            return '输入和步骤名称须唯一，以字母开头，仅含字母、数字、下划线'
        if ('type' in item && item.type === 'OBJECT_SET' && !item.typeId)
            return '请为 ' + item.name + ' 选择对象类型'
        if (complete && 'operator' in item) {
            if (setOperator(item.operator)) {
                const [source, ...properties] = item.arguments
                if (
                    !d.inputs.some(
                        (input) =>
                            input.type === 'OBJECT_SET' &&
                            input.name === source?.value
                    )
                )
                    return '请为 ' + item.name + ' 选择对象集合输入'
                if (item.operator !== 'SET_COUNT') {
                    const method = properties.at(-2)?.value
                    if (!properties[0]?.value)
                        return '请为 ' + item.name + ' 选择分组属性'
                    if (
                        item.operator === 'SET_AGGREGATE_3D' &&
                        !properties[1]?.value
                    )
                        return '请为 ' + item.name + ' 选择分段属性'
                    if (method !== 'COUNT' && !properties.at(-1)?.value)
                        return '请选择数值属性'
                }
            }
            if (!Object.hasOwn(operators, item.operator))
                return '此运算暂不受支持'
            if (
                item.arguments.some(
                    (a) => a.kind === 'REF' && !known.has(a.value)
                )
            )
                return (
                    '请检查 ' + item.name + ' 的引用，只能使用输入或前面的步骤'
                )
        }
        known.add(item.name)
    }
    if (complete && !d.blocks.length) return '请先添加计算步骤'
    if (d.tests.some((t) => !t.name.trim())) return '请填写单元测试名称'
    return ''
}

export function values(d: Definition, inputs: Record<string, string>) {
    return Object.fromEntries(
        d.inputs.map((p) => [
            p.name,
            Object.hasOwn(inputs, p.name) ? inputs[p.name] : '',
        ])
    )
}

export function blockLabel(b: Block) {
    return (
        (operators[b.operator] ?? b.operator) +
        '(' +
        b.arguments
            .map((a) =>
                a.kind === 'STRING' || a.kind === 'DATE'
                    ? JSON.stringify(a.value)
                    : a.value || '?'
            )
            .join(', ') +
        ')'
    )
}
