import type { Rule, Group, Condition, Mask } from './api'
import type { Property } from '../types/api'
import { effects } from '../actions/api'

export const subjects: Record<string, string> = {
    ROLE: '角色',
    USER: '用户',
    DEPARTMENT: '部门',
    APPLICATION: '机器应用',
}
export const labels: Record<string, string> = {
    NAME: '姓名',
    PHONE: '手机号',
    ID_CARD: '身份证',
    CARD: '银行卡',
    EMAIL: '电子邮箱',
    FULL: '完全遮盖',
    CUSTOM: '自定义',
}
export const examples: Record<string, string> = {
    NAME: '李**',
    PHONE: '138****5678',
    ID_CARD: '440101********1234',
    CARD: '************0123',
    EMAIL: 'u***@example.com',
    FULL: '******',
}
export const operations: Record<string, string> = {
    EQ: '等于',
    NE: '不等于',
    IN: '属于',
    GT: '大于',
    GE: '大于等于',
    LT: '小于',
    LE: '小于等于',
}
export const sources: Record<string, string> = {
    CONSTANT: '固定值',
    USER: '当前用户',
    DEPARTMENTS: '当前用户所属部门',
    DESCENDANTS: '所属部门及下级',
}
export const modes = [
    { label: '全部满足', value: 'ALL' },
    { label: '任一满足', value: 'ANY' },
]
export const condition = (): Condition => ({
    property: '',
    source: 'CONSTANT',
    operator: 'EQ',
    values: [],
})
export const group = (): Group => ({ match: 'ALL', conditions: [condition()] })
export const blankRule = (): Rule => ({
    name: '',
    subjectKind: 'ROLE',
    subject: '',
    subjectName: '',
    groups: [group()],
    match: 'ALL',
    plain: [],
    masked: [],
    operations: [],
    editable: [],
})
export const defaultMask = (property: string): Mask => ({
    property,
    kind: 'FULL',
    prefix: 0,
    suffix: 0,
    symbol: '*',
})
export function describe(rule: Rule, properties: Property[]) {
    const join = (match: string) => (match === 'ALL' ? ' 且 ' : ' 或 ')
    return (
        rule.groups
            .map((g) =>
                g.conditions
                    .map((c) => {
                        const p = properties.find((p) => p.code === c.property)
                        return (
                            (p?.name ?? '失效属性') +
                            ' ' +
                            operations[c.operator] +
                            ' ' +
                            (c.source === 'CONSTANT'
                                ? c.values.join('、')
                                : sources[c.source])
                        )
                    })
                    .join(join(g.match))
            )
            .map((line) => (rule.groups.length > 1 ? '（' + line + '）' : line))
            .join(join(rule.match)) || '全部对象'
    )
}

export function operationLabels(codes: string[] = []) {
    return (
        Object.entries(effects)
            .filter(([key]) => codes.includes(key))
            .map(([, label]) => label)
            .join('、') || '只读'
    )
}
