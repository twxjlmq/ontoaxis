import type { ExecutionModel } from './api'
export type ModelRate = { input: string; output: string }

// 按百万 Token 录入单价，保留六位小数。使用整数运算避免把极小的正成本显示成零。
function units(text: string) {
    if (!/^\d{1,12}(?:\.\d{1,6})?$/.test(text)) return
    const [whole, fraction = ''] = text.split('.')
    return BigInt(whole + fraction.padEnd(6, '0'))
}

export function estimate(model: ExecutionModel, rate?: ModelRate) {
    if (!model.reported && !model.inputTokens && !model.outputTokens)
        return '未上报'
    if (!rate?.input || !rate.output) return '未填写单价'
    const input = units(rate.input),
        output = units(rate.output)
    if (input === undefined || output === undefined) return '单价格式无效'
    const amount =
        BigInt(model.inputTokens) * input + BigInt(model.outputTokens) * output
    const digits = amount.toString().padStart(13, '0')
    const fraction = digits.slice(-12).replace(/0+$/, '')
    return (
        digits.slice(0, -12) +
        (fraction ? '.' + fraction : '') +
        (model.reported < model.calls ? '（部分）' : '')
    )
}
