export function validDate(raw: string) {
    if (!raw) return true
    if (!/^\d{4}-\d{2}-\d{2}$/.test(raw)) return false
    const date = new Date(raw + 'T00:00:00Z')
    return (
        Number.isFinite(date.getTime()) &&
        date.toISOString().slice(0, 10) === raw
    )
}

// 限定到毫秒，与浏览器可无损往返的 ISO 带偏移时间一致。
const timeWithZone =
    /^T(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,3})?)?(?:Z|[+-](?:(?:0\d|1[0-7]):[0-5]\d|18:00))$/
export function validInstant(raw: string) {
    if (!raw) return true
    return (
        validDate(raw.slice(0, 10)) &&
        timeWithZone.test(raw.slice(10)) &&
        Number.isFinite(Date.parse(raw))
    )
}

export const localZone = Intl.DateTimeFormat().resolvedOptions().timeZone

// 单独使用字符串标识浏览器时区，以免下拉组件把空串当作缺失值。
export const zoneOptions = [
    { label: '浏览器本地 · ' + localZone, value: 'local' },
    ...['UTC', ...Intl.supportedValuesOf('timeZone')].map((value) => ({
        value,
        label: value,
    })),
]

export function clockIn(zone: string) {
    let formatter: Intl.DateTimeFormat
    try {
        formatter = new Intl.DateTimeFormat('en-GB', {
            timeZone: zone || localZone,
            year: 'numeric',
            month: '2-digit',
            day: '2-digit',
            hour: '2-digit',
            minute: '2-digit',
            second: '2-digit',
            hourCycle: 'h23',
            fractionalSecondDigits: 3,
        })
    } catch (error) {
        if (error instanceof RangeError) return
        throw error
    }
    function display(ms: number) {
        const p = Object.fromEntries(
            formatter.formatToParts(ms).map((part) => [part.type, part.value])
        )
        return (
            p.year.padStart(4, '0') +
            '-' +
            p.month +
            '-' +
            p.day +
            'T' +
            p.hour +
            ':' +
            p.minute +
            ':' +
            p.second +
            '.' +
            p.fractionalSecond
        )
    }
    // 用切换日前后的真实偏移反推候选瞬间。回显不匹配表示本地时间跳过，多个匹配表示时钟回拨。
    function resolve(wall: string) {
        const naive = Date.parse(wall + 'Z')
        if (!Number.isFinite(naive)) return []
        const candidates = new Set<number>()
        for (const ms of [naive - 86400000, naive, naive + 86400000]) {
            const offset = Date.parse(display(ms) + 'Z') - ms
            const candidate = naive - offset
            if (Number.isFinite(candidate) && display(candidate) === wall)
                candidates.add(candidate)
        }
        return [...candidates]
    }
    return { display, resolve }
}
