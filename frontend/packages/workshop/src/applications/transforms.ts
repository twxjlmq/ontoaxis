import type { Definition, Transform, Variable } from './api'
import { functionInput, stepsFor, validateEvents } from './events'
export { isWritable } from './events'

type Kind = Variable['kind']
export const operations = {
    CONCAT: ['拼接文本', 'STRING', 'STRING'],
    UPPER: ['转大写', 'STRING', 'STRING'],
    LOWER: ['转小写', 'STRING', 'STRING'],
    ADD: ['相加', 'NUMBER', 'NUMBER'],
    EQUALS: ['相等', 'BOOLEAN', 'SCALAR'],
    NOT: ['取反', 'BOOLEAN', 'BOOLEAN'],
    OR: ['或', 'BOOLEAN', 'BOOLEAN'],
    AND: ['且', 'BOOLEAN', 'BOOLEAN'],
    INTERSECT: ['交集', 'OBJECT_SET', 'OBJECT_SET'],
    UNION: ['并集', 'OBJECT_SET', 'OBJECT_SET'],
    SUBTRACT: ['差集', 'OBJECT_SET', 'OBJECT_SET'],
} satisfies Record<Transform['kind'], [string, Kind, Kind | 'SCALAR']>

export function unary(kind: Transform['kind']) {
    return ['UPPER', 'LOWER', 'NOT'].includes(kind)
}

export function isStatic(d: Definition, v: Variable) {
    return (
        !v.transform &&
        !d.pages.some((p) =>
            p.sections.some(
                (s) =>
                    s.layout?.stateVariable === v.id ||
                    s.widgets.some(
                        (w) =>
                            w.control?.variable === v.id ||
                            w.resultVariable === v.id ||
                            w.control?.endVariable === v.id ||
                            w.selection === v.id ||
                            stepsFor(w).some(
                                (e) =>
                                    (e.kind === 'SET' || e.kind === 'RESET') &&
                                    e.target === v.id
                            )
                    )
            )
        )
    )
}

export function inputs(t: Transform, options: Variable[], left?: Variable) {
    const type = operations[t.kind][2]
    return options.filter(
        (v) =>
            (type === 'SCALAR'
                ? v.kind !== 'OBJECT_SET' && v.kind !== 'STRING_ARRAY'
                : v.kind === type) &&
            (!left || (v.kind === left.kind && v.typeId === left.typeId))
    )
}

/** 检查待保存变量定义。对象集合按展开后的叶子数检查，避免重复引用产生指数级查询。 */
export function validateVariables(variables: Variable[]): string {
    const index = new Map(variables.map((v) => [v.id, v]))
    const counts = new Map<string, number>()
    const active = new Set<string>()
    function visit(v: Variable): string {
        if (
            (v.savedSetId || v.savedSetVersion) &&
            (v.kind !== 'OBJECT_SET' ||
                v.transform ||
                !v.savedSetId ||
                !v.savedSetVersion)
        )
            return '请检查已保存集合与固定版本'
        const t = v.transform
        if (!t || counts.has(v.id)) return ''
        if (active.has(v.id)) return '变量“' + v.name + '”存在循环依赖'
        active.add(v.id)
        const left = index.get(t.left)
        const right = index.get(t.right)
        const valid =
            operations[t.kind][1] === v.kind &&
            left &&
            inputs(t, [left]).length &&
            left.typeId === v.typeId &&
            (unary(t.kind)
                ? !t.right
                : right && inputs(t, [right], left).length)
        if (!valid || !left) return '请为变量“' + v.name + '”选择有效的输入变量'
        const issue = visit(left) || (right ? visit(right) : '')
        if (issue) return issue
        const count =
            v.kind === 'OBJECT_SET'
                ? (counts.get(t.left) ?? 1) + (counts.get(t.right) ?? 1)
                : 0
        if (count > 16) return '变量“' + v.name + '”展开后超过 16 个基础集合'
        active.delete(v.id)
        counts.set(v.id, count)
        return ''
    }
    for (const v of variables) {
        const error = visit(v)
        if (error) return error
    }
    return ''
}

export function validateTransforms(d: Definition): string {
    const error = validateVariables(d.variables)
    if (error) return error
    const values = calculate(d.variables, {})
    for (const v of d.variables) {
        if (
            v.kind !== 'OBJECT_SET' &&
            v.kind !== 'STRING_ARRAY' &&
            !Object.hasOwn(values, v.id)
        )
            return '变量“' + v.name + '”计算失败，请检查输入和结果长度'
        if (!isStatic(d, v) && functionInput(d, v)) {
            return '函数只能引用静态变量，请调整“' + v.name + '”的绑定'
        }
    }
    for (const p of d.pages)
        for (const s of p.sections)
            for (const w of s.widgets) {
                const issue = validateEvents(d, w)
                if (issue) return [p.name, s.name, w.name, issue].join(' · ')
            }
    return ''
}

// 整数部分与小数部分统一按最高精度缩放，避免 Number 造成精度损失。
function decimal(a: string, b: string, compare = false) {
    if (!a || !b) return compare ? String(a === b) : ''
    const scale = Math.max(...[a, b].map((x) => x.split('.')[1]?.length ?? 0))
    function scaled(value: string) {
        const [whole, part = ''] = value.split('.')
        return BigInt(whole + part.padEnd(scale, '0'))
    }
    if (compare) return String(scaled(a) === scaled(b))
    const sum = scaled(a) + scaled(b)
    if (!scale) return String(sum)
    const digits = (sum < 0n ? -sum : sum).toString().padStart(scale + 1, '0')
    const fraction = digits.slice(-scale).replace(/0+$/, '')
    return (
        (sum < 0n ? '-' : '') +
        digits.slice(0, -scale) +
        (fraction ? '.' + fraction : '')
    )
}

function evaluate(t: Transform, a: string, b: string, numeric: boolean) {
    switch (t.kind) {
        case 'CONCAT':
            return a + b
        case 'LOWER':
            return a.toLowerCase()
        case 'UPPER':
            return a.toUpperCase()
        case 'ADD':
            return decimal(a, b)
        case 'EQUALS':
            return numeric ? decimal(a, b, true) : String(a === b)
        case 'NOT':
            return String(a !== 'true')
        case 'AND':
            return String(a === 'true' && b === 'true')
        case 'OR':
            return String(a === 'true' || b === 'true')
    }
}

/** 每个依赖只计算一次。无效输入或过长结果不会参与后续条件判断。 */
export function calculate(
    variables: Variable[],
    values: Record<string, string>
): Record<string, string> {
    const index = new Map(variables.map((v) => [v.id, v]))
    const result: Record<string, string> = Object.create(null)
    const visited = new Set<string>()
    function read(id: string): string | undefined {
        if (visited.has(id)) return result[id]
        visited.add(id)
        const v = index.get(id)
        if (!v || v.kind === 'OBJECT_SET' || v.kind === 'STRING_ARRAY') return
        const t = v.transform
        let value: string | undefined = Object.hasOwn(values, id)
            ? values[id]
            : v.value
        if (t) {
            const a = read(t.left)
            const b = unary(t.kind) ? '' : read(t.right)
            if (a === undefined || b === undefined) return
            if (
                t.kind === 'ADD' &&
                (index.get(t.left)?.kind !== 'NUMBER' ||
                    index.get(t.right)?.kind !== 'NUMBER')
            )
                return
            if (
                t.kind === 'EQUALS' &&
                index.get(t.left)?.kind !== index.get(t.right)?.kind
            )
                return
            value = evaluate(t, a, b, index.get(t.left)?.kind === 'NUMBER')
        }
        if (value === undefined || value.length > 8192) return
        if (v.kind === 'NUMBER' && value && !/^[+-]?\d+(\.\d+)?$/.test(value))
            return
        result[id] = value
        return value
    }
    variables.forEach((v) => read(v.id))
    return result
}
