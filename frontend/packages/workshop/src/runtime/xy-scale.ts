import { validDate, validInstant } from '../applications/date-value'

const format = new Intl.NumberFormat('zh-CN', {
    notation: 'compact',
    maximumSignificantDigits: 4,
})

export const grid = [216, 167, 118, 69, 20]

export function tick(value: number) {
    const magnitude = Math.abs(value)
    return value !== 0 && (magnitude < 0.001 || magnitude >= 1e15)
        ? value.toExponential(2)
        : format.format(value)
}

// 线性轴包含零点，正负两侧各保留至少一格。对数轴以底边作为面积和柱的起点。
export function valueScale(values: number[], logarithmic: boolean) {
    if (logarithmic && values.length) {
        const min = Math.log10(Math.min(...values))
        const max = Math.log10(Math.max(...values))
        // 让最小值高于底边，避免正数柱的高度变成零。
        const bottom = Math.ceil(min) - 1
        const span = Math.ceil(max) - bottom
        const ticks = grid.map((_, i) => {
            const power = bottom + (i * span) / 4
            return power < -323 || power > 308
                ? '10^' + power
                : tick(10 ** power)
        })
        return {
            active: true,
            ticks,
            zero: grid[0],
            y: (n: number) => grid[0] - ((Math.log10(n) - bottom) / span) * 196,
        }
    }
    const below = -Math.min(0, ...values)
    const above = Math.max(0, ...values)
    const base =
        below === 0
            ? 0
            : above === 0
              ? 4
              : Math.max(
                    1,
                    Math.min(3, Math.round(4 * (below / (above + below))))
                )
    const step = Math.max(below / (base || 1), above / (4 - base || 1)) || 1
    const zero = grid[base]
    return {
        active: values.length > 0,
        ticks: grid.map((_, i) => tick((i - base) * step)),
        zero,
        y: (n: number) => zero - 49 * (n / step),
    }
}

// 函数层的键是字符串，不能让 Date.parse 自动纠正无效日期或把纯数字当成年份。
function coordinate(key: string, type: string) {
    if (!key) return
    if (type === 'DATE') return validDate(key) ? Date.parse(key) : undefined
    if (type === 'DATETIME') {
        // 对象的时间戳可能带有微秒或纳秒，坐标精度为毫秒。
        const ms = key.replace(/(\.\d{3})\d{1,6}(?=Z|[+-])/, '$1')
        return validInstant(ms) ? Date.parse(ms) : undefined
    }
    const pattern =
        type === 'INTEGER' ? /^-?\d+$/ : /^-?\d+(?:\.\d+)?(?:[Ee][+-]?\d+)?$/
    if (pattern.test(key)) return Number(key)
}

// 散点与其他图层共用横轴。仅坐标计算使用近似数值，悬停和联动保留原始键。
export function scatterPositions(keys: string[], type?: string) {
    if (!type || !['DATE', 'DATETIME', 'INTEGER', 'DECIMAL'].includes(type))
        return
    const positions = new Map<string, number>()
    for (const key of keys) {
        const n = coordinate(key, type)
        if (n !== undefined && Number.isFinite(n)) positions.set(key, n)
    }
    const min = Math.min(...positions.values())
    const max = Math.max(...positions.values())
    const span = max - min
    for (const [key, n] of positions) {
        // 跨越两个量级极大的正负端点时，差值可能超过浮点数范围。
        const ratio = Number.isFinite(span)
            ? (n - min) / span
            : (n / 2 - min / 2) / (max / 2 - min / 2)
        positions.set(key, min === max ? 0.5 : ratio)
    }
    return positions
}
