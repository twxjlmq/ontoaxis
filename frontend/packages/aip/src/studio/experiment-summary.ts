import type { EvalRun } from './eval-api'

export type Dimension = {
    block: string
    label: string
    kind: 'model' | 'prompt'
}

export function dimensions(runs: EvalRun[]) {
    const blocks = new Set(
        runs.flatMap((r) => r.parameters?.map((p) => p.block) ?? [])
    )
    return [...blocks].flatMap((block): Dimension[] => [
        { block, label: block + ' · 模型', kind: 'model' },
        { block, label: block + ' · 提示词', kind: 'prompt' },
    ])
}

/** 参数序号仅在当前实验的同一步骤下有效。旧记录缺少参数时单列，不从展示名称猜测。 */
export function groupRuns(runs: EvalRun[], by?: Dimension) {
    if (!by) return [{ name: '', runs }]
    const groups = new Map<string, EvalRun[]>()
    for (const run of runs) {
        const parameter = run.parameters?.find((p) => p.block === by.block)
        const name = !parameter
            ? '未记录参数'
            : by.kind === 'prompt'
              ? '提示词 ' + parameter.promptNumber
              : '模型 ' +
                parameter.modelNumber +
                ' · ' +
                parameter.model +
                ' · V' +
                parameter.providerVersion
        const entries = groups.get(name) ?? []
        entries.push(run)
        groups.set(name, entries)
    }
    return [...groups].map(([name, entries]) => ({ name, runs: entries }))
}

/** 相同用例跨运行分别计数，一次运行内全部迭代通过才计入。延迟按执行次数加权，费用按各轮单价累加。 */
export function metrics(...runs: EvalRun[]) {
    let total = 0,
        failed = 0,
        executions = 0,
        duration = 0,
        calls = 0,
        cost = 0
    for (const run of runs) {
        const cases = new Set<number | undefined>()
        const failures = new Set<number | undefined>()
        for (const r of run.results) {
            cases.add(r.caseNumber)
            if (r.status !== 'PASSED') failures.add(r.caseNumber)
            duration += r.elapsedMs
            calls += r.modelCalls
            cost += r.modelCalls * run.pricePerCall
        }
        total += cases.size
        failed += failures.size
        executions += run.results.length
    }
    return {
        用例通过率: total
            ? Math.round((1000 * (total - failed)) / total) / 10 + '%'
            : '—',
        平均耗时: executions ? Math.round(duration / executions) + ' ms' : '—',
        模型调用: calls,
        估算费用: Number(cost.toFixed(6)),
    }
}
