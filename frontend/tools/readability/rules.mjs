const placeholders =
    /^(?:doIt|doSomething|handleData|processData|doHandle|doProcess|foo|bar|method\d+)$/
const ambiguous = /^(?:handle|process|run|get|doWork)$/

export function inspect(facts) {
    const findings = []
    const methods = new Map()
    const report = (line, code, message, warning = false) =>
        findings.push({ line, code, message, warning })
    for (const [line, kind, ...args] of facts) {
        if (kind === 'method') {
            const [scope, name, arity, next, count, override] = args
            const key = [scope, name, arity].join(':')
            const target = next ? [scope, next, count].join(':') : null
            // 同名同参数个数的重载无法仅凭语法区分。
            methods.set(key, methods.has(key) ? null : { line, name, target })
            if (String(override) === 'true') continue
            if (placeholders.test(name) || ambiguous.test(name))
                report(
                    line,
                    'NAME',
                    name + ' 请用动作和业务对象说明职责，核对接口约定',
                    ambiguous.test(name)
                )
        }
        if (kind === 'parallel')
            report(line, 'LINE', '同一行有多条调用语句，请分行表达执行顺序')
        if (kind === 'steps')
            report(
                line,
                'LAMBDA',
                '多步骤回调请使用大括号分步执行，有结果时显式返回'
            )
        if (kind === 'nested') {
            const [depth, width] = args.map(Number)
            if (width >= 100)
                report(
                    line,
                    'ARG',
                    '长调用的结果直接作为入参，请考虑用具名变量分步表达 (' +
                        depth +
                        ' 层，' +
                        width +
                        ' 字符)',
                    depth < 3
                )
        }
    }
    for (const method of methods.values()) {
        if (!method?.target) continue
        const path = [method]
        while (path.length < 4) {
            const next = methods.get(path.at(-1).target)
            if (!next || path.includes(next)) break
            path.push(next)
        }
        if (path.length === 4)
            report(
                method.line,
                'FORWARD',
                path.map((item) => item.name).join(' → ') +
                    ' 连续三次纯转发，请直达实现'
            )
    }
    return findings
}
