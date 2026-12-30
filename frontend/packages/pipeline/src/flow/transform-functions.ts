import type { components } from '@ontoaxis/contract/management'
import { meta } from './rules'

type Schemas = components['schemas']
export type Expression = Schemas['FlowExpressionVO']
export type Step = Schemas['FlowStepVO']
export type Parameter = Schemas['FlowParameterVO']
export type Option = { label: string; value: string; type?: string }

// 同一份函数签名用于搜索、创建初始参数、替换函数和展示参数名称。
function fn(op: string, name: string, ...args: string[]) {
    return { op, name, args }
}
export const functions = [
    {
        title: '取值',
        items: [
            fn('COLUMN', '列'),
            fn('STRING', '文本常量'),
            fn('NUMBER', '数字常量'),
            fn('BOOLEAN', '布尔常量'),
            fn('PARAMETER', '参数'),
            fn('REUSE', '引用表达式'),
        ],
    },
    {
        title: '文本',
        items: [
            fn('TRIM', '去除首尾空格', '文本'),
            fn('LOWER', '转小写', '文本'),
            fn('UPPER', '转大写', '文本'),
            fn('LENGTH', '长度', '文本'),
            fn('CONCAT', '拼接', '文本', '追加文本'),
            fn('REPLACE', '替换', '文本', '查找', '替换为'),
            fn('SUBSTR', '截取', '文本', '起始位置', '长度'),
            fn('REGEXP_EXTRACT', '正则提取', '文本', '正则表达式'),
        ],
    },
    {
        title: '逻辑与条件',
        items: [
            fn('IF', '条件分支', '条件', '满足时', '不满足时'),
            fn('CASE', '多条件分支', '条件 1', '结果 1', '其他情况'),
            fn('COALESCE', '空值回退', '值', '替代值'),
            fn('EQ', '等于', '左值', '右值'),
            fn('NE', '不等于', '左值', '右值'),
            fn('LT', '小于', '左值', '右值'),
            fn('LE', '小于等于', '左值', '右值'),
            fn('GT', '大于', '左值', '右值'),
            fn('GE', '大于等于', '左值', '右值'),
            fn('CONTAINS', '包含', '文本', '查找'),
            fn('IS_NULL', '为空', '值'),
            fn('NOT_NULL', '非空', '值'),
            fn('AND', '并且', '条件一', '条件二'),
            fn('OR', '或者', '条件一', '条件二'),
            fn('NOT', '取反', '条件'),
        ],
    },
    {
        title: '数值',
        items: [
            fn('ABS', '绝对值', '数字'),
            fn('ROUND', '四舍五入', '数字'),
            fn('FLOOR', '向下取整', '数字'),
            fn('CEIL', '向上取整', '数字'),
            fn('MOD', '取余', '被除数', '除数'),
            fn('POWER', '幂', '底数', '指数'),
            fn('ADD', '加', '左值', '右值'),
            fn('SUBTRACT', '减', '左值', '右值'),
            fn('MULTIPLY', '乘', '左值', '右值'),
            fn('DIVIDE', '除', '被除数', '除数'),
        ],
    },
    {
        title: '日期时间',
        items: [
            fn('YEAR', '提取年', '日期'),
            fn('MONTH', '提取月', '日期'),
            fn('DAY', '提取日', '日期'),
            fn('DATE_ADD', '增加天数', '天数', '日期'),
            fn('DATE_DIFF', '相差天数', '开始日期', '结束日期'),
            fn('DATE_FORMAT', '日期格式化', '时间', '格式'),
            fn('AT_TIME_ZONE', '从 UTC 转换时区', 'UTC 时间', '时区'),
        ],
    },
    {
        title: '类型转换',
        items: [
            fn('VARCHAR', '转文本', '值'),
            fn('BIGINT', '转整数', '值'),
            fn('DOUBLE', '转浮点数', '值'),
            fn('BOOLEAN_CAST', '转布尔值', '值'),
            fn('DATE', '转日期', '值'),
            fn('TIMESTAMP', '转时间戳', '值'),
        ],
    },
    {
        title: 'JSON 与数组',
        items: [
            fn('JSON_VALUE', '提取 JSON 值', '文本', '路径'),
            fn('SPLIT', '拆成数组', '文本', '分隔符'),
            fn('SPLIT_PART', '提取文本片段', '文本', '分隔符', '序号'),
            fn('ARRAY_LENGTH', '数组长度', '数组'),
            fn('ARRAY_CONCAT', '合并数组', '第一个数组', '第二个数组'),
            fn('ELEMENT_AT', '数组元素', '数组', '序号'),
        ],
    },
]
export const operations = [
    fn('DERIVE', '新增计算列'),
    fn('FILTER', '过滤'),
    fn('RENAME', '重命名列'),
    fn('SELECT', '选择列'),
    fn('DROP', '删除列'),
    fn('AGGREGATE', '分组聚合'),
    fn('WINDOW', '窗口计算'),
    fn('PIVOT', '透视'),
    fn('UNPIVOT', '逆透视'),
    fn('EXPLODE', '展开数组'),
    fn('REUSE', '引用转换路径'),
]
const signatures = new Map(
    functions.flatMap((group) => group.items).map((item) => [item.op, item])
)
export function signature(op: string) {
    return signatures.get(op)
}
const stepIcons: Record<string, string> = {
    DERIVE: 'calculator',
    DROP: 'trash',
    WINDOW: 'panels-top-left',
    PIVOT: 'table-2',
    UNPIVOT: 'rows-3',
    EXPLODE: 'list-tree',
    REUSE: 'link',
}
export function stepIcon(kind: string) {
    return 'lucide:' + (stepIcons[kind] ?? meta(kind).icon)
}
export function stepName(step: Step) {
    if (step.kind === 'DERIVE' && step.expression) {
        const f = signature(step.expression.op)
        if (f?.args.length) return f.name
    }
    return operations.find((item) => item.op === step.kind)?.name ?? step.kind
}
export function makeExpression(op: string, reuse?: Expression): Expression {
    const args = signature(op)?.args ?? []
    if (!args.length) return { op, value: op === 'BOOLEAN' ? 'true' : '' }
    return {
        op,
        args: args.map((arg, index) => {
            const previous =
                reuse?.args?.[index] ??
                (index === 0 && reuse && !reuse.args?.length
                    ? reuse
                    : undefined)
            if (previous) return previous
            if (
                ['天数', '序号', '起始位置', '长度', '指数', '除数'].includes(
                    arg
                )
            )
                return makeExpression('NUMBER')
            if (
                [
                    '追加文本',
                    '查找',
                    '替换为',
                    '正则表达式',
                    '格式',
                    '时区',
                    '路径',
                    '分隔符',
                ].includes(arg)
            )
                return makeExpression('STRING')
            return makeExpression('COLUMN')
        }),
    }
}
export function createStep(kind: string, op?: string): Step {
    switch (kind) {
        case 'DERIVE':
        case 'FILTER':
            return {
                kind,
                expression: makeExpression(
                    op ?? (kind === 'FILTER' ? 'EQ' : 'COLUMN')
                ),
            }
        case 'WINDOW':
            return { kind, operator: 'ROW_NUMBER' }
        case 'AGGREGATE':
            return { kind, operator: 'SUM' }
        case 'PIVOT':
            return {
                kind,
                operator: 'SUM',
                expression: makeExpression('COLUMN'),
            }
        default:
            return { kind }
    }
}
