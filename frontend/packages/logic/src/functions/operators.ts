import type { Argument, Block, Definition } from './api'
export const types: Record<Definition['outputType'], string> = {
    STRING: '文本',
    NUMBER: '数字',
    BOOLEAN: '布尔值',
    DATE: '日期',
    NUMBER_LIST: '数字列表',
    STRING_LIST: '文本列表',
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
}
export function labels(op: string) {
    if (slots[op]) return slots[op]
    if (['COUNT', 'SUM', 'AVERAGE'].includes(op)) return ['列表']
    if (['TRIM', 'UPPER', 'LOWER', 'NOT', 'VALUE'].includes(op)) return ['值']
    if (op.startsWith('FILTER_')) return ['列表', '筛选值']
    return ['左值', '右值']
}
export function argumentsFor(op: string): Argument[] {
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
        if (complete && 'operator' in item) {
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
