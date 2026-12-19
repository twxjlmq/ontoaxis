import {
    matchModes,
    type EvalCase,
    type LogicCase,
    type EvalResult,
} from './eval-api'

/** 用例编辑、批量录入和提交共用表单检查，正则表达式只交给服务端 RE2 处理。 */
export function caseIssue(item: EvalCase) {
    const order = item.toolOrder ?? []
    const { requiredTool, forbiddenTool, matchMode } = item
    if (
        forbiddenTool &&
        (forbiddenTool === requiredTool || order.includes(forbiddenTool))
    )
        return '同一工具不能同时要求调用和禁止调用。'
    if (
        order.length > 10 ||
        [requiredTool, forbiddenTool, ...order].some((v) => v.length > 128) ||
        order.some((v) => !v.trim())
    )
        return '顺序最多 10 步，工具名称不得为空或超过 128 个字符。'
    if (order.length && requiredTool && !order.includes(requiredTool))
        return '完整顺序中必须包含要求调用的工具。'
    if (
        matchMode === 'NONE' &&
        !item.requireCitation &&
        !item.citationId &&
        !requiredTool &&
        !forbiddenTool &&
        !order.length
    )
        return '没有文本评估器时需要添加工具条件或引用要求。'
    if (
        item.citationPage &&
        (!item.citationId ||
            item.citationPage < 1 ||
            item.citationPage > 999999)
    )
        return '请先选择知识，再填写有效页码。'
    if (
        item.citationId &&
        !/^[\da-f]{8}(?:-[\da-f]{4}){3}-[\da-f]{12}$/i.test(item.citationId)
    )
        return '请核对知识标识。'
    if (!item.question.trim() || item.question.length > 2000)
        return '请填写 1 至 2000 个字符的测试问题。'
    return evaluatorIssue(item)
}
export function usesGrader(item: EvalCase | LogicCase) {
    return item.matchMode === 'JUDGE' || item.matchMode === 'FUNCTION'
}
export function evaluatorIssue(item: EvalCase | LogicCase) {
    const { matchMode, threshold, grader } = item
    if (usesGrader(item)) {
        if (!grader?.resourceId) return '请选择裁判模型或评估函数。'
        if (matchMode === 'JUDGE') {
            if (
                !grader.model ||
                !grader.rubric?.trim() ||
                grader.rubric.length > 2000
            )
                return '请填写 1 到 2000 个字符的裁判标准。'
            if (
                threshold != null &&
                (!Number.isFinite(threshold) || threshold < 0 || threshold > 1)
            )
                return '裁判评分下限应在 0 至 1 之间。'
        } else {
            const sources = Object.values(grader.bindings ?? {})
            if (
                !sources.includes('actual') ||
                sources.some((s) => !['actual', 'expected'].includes(s))
            )
                return '请映射全部参数，且至少使用一次实际输出。'
            if (threshold != null && !Number.isFinite(threshold))
                return '请填写有效阈值。'
        }
        return item.expected.length > 1000
            ? '预期文本不能超过 1000 个字符。'
            : ''
    }
    if (
        matchMode === 'LEVENSHTEIN' &&
        (threshold == null ||
            !Number.isInteger(threshold) ||
            threshold < 0 ||
            threshold > 1000)
    )
        return '编辑距离上限应为 0 至 1000 的整数。'
    if (
        matchMode === 'ROUGE1' &&
        (threshold == null ||
            !Number.isFinite(threshold) ||
            threshold < 0 ||
            threshold > 1)
    )
        return 'ROUGE-1 下限应在 0 至 1 之间。'
    if (
        !item.source?.expectedProperty &&
        matchMode !== 'NONE' &&
        (!item.expected.trim() ||
            item.expected.length > (matchMode === 'REGEX' ? 256 : 1000))
    )
        return '请填写有效的预期文本。'
    return ''
}

/** 基础用例沿用已有请求形状。移除评估器后不再发送隐藏条件。 */
export function casePayload(c: EvalCase): EvalCase {
    const mode = c.matchMode ?? 'CONTAINS'
    return {
        ...(c.source ? { source: c.source } : {}),
        question: c.source ? '集合样本 ' + c.source.row : c.question,
        expected:
            mode === 'NONE' || c.source?.expectedProperty ? '' : c.expected,
        requiredTool: c.requiredTool,
        forbiddenTool: c.forbiddenTool,
        requireCitation: c.requireCitation || !!c.citationId,
        ...(mode !== 'CONTAINS' ? { matchMode: mode } : {}),
        ...(usesGrader(c) ? { grader: c.grader, threshold: c.threshold } : {}),
        ...(mode === 'EXACT'
            ? { ignoreCase: c.ignoreCase, ignoreWhitespace: c.ignoreWhitespace }
            : {}),
        ...(mode === 'LEVENSHTEIN' || mode === 'ROUGE1'
            ? { threshold: c.threshold }
            : {}),
        ...(c.toolOrder?.length ? { toolOrder: c.toolOrder } : {}),
        ...(c.citationId
            ? { citationId: c.citationId, citationPage: c.citationPage || 0 }
            : {}),
    }
}

/** 两个界面按同一组启用条件解释评估结果。 */
export function evaluationChecks(
    result: EvalResult,
    item?: EvalCase | LogicCase
) {
    if (!item) return []
    const mode = (item.matchMode ?? 'CONTAINS') as keyof typeof matchModes
    const agent = 'question' in item ? item : undefined
    const rules = [
        agent?.requiredTool && '必须调用 ' + agent?.requiredTool,
        agent?.forbiddenTool && '禁止调用 ' + agent?.forbiddenTool,
        agent?.toolOrder?.length && '顺序 ' + agent?.toolOrder.join(' → '),
    ]
        .filter(Boolean)
        .join('，')
    const answerOptions = [
        mode === 'EXACT' && item.ignoreCase && '忽略大小写',
        mode === 'EXACT' && item.ignoreWhitespace && '忽略空白',
        mode === 'LEVENSHTEIN' && '距离 ≤ ' + item.threshold,
        mode === 'ROUGE1' && 'F1 ≥ ' + item.threshold,
        mode === 'JUDGE' && item.grader?.model,
        usesGrader(item) && 'V' + item.grader?.version,
        usesGrader(item) &&
            (item.threshold == null
                ? '结果为真'
                : (item.grader?.direction === 'MAX' ? '分数 ≤ ' : '分数 ≥ ') +
                  item.threshold),
    ]
        .filter(Boolean)
        .join(' · ')
    return [
        {
            label: usesGrader(item) ? matchModes[mode] : '预期文本',
            title:
                (mode ? matchModes[mode] : '文本检查') +
                (answerOptions ? ' · ' + answerOptions : ''),
            expected: [
                item.grader?.rubric,
                item.source?.expectedProperty
                    ? '对象属性 · ' + item.source.expectedProperty
                    : item.expected,
            ]
                .filter(Boolean)
                .join(' · '),
            score: result.score,
            passed: result.answerMatched,
            show: mode !== 'NONE',
        },
        {
            label: '工具条件',
            title: '工具调用',
            expected: rules,
            passed: result.toolsMatched,
            show: !!rules,
        },
        {
            label: '引用条件',
            title: '引用',
            expected: agent?.citationId
                ? '必须命中指定知识' +
                  (agent?.citationPage
                      ? ' · PDF 第 ' + agent?.citationPage + ' 页'
                      : '')
                : '必须含引用',
            passed: result.citationMatched,
            show: agent?.requireCitation || !!agent?.citationId,
        },
    ].filter((c) => c.show)
}
