import type { components } from '@ontoaxis/contract/management'
import { list, record, requestJson } from '@ontoaxis/web'
import { metric, testCase } from './api'

type Schema = components['schemas']
export const suggestedModes = [
    'EXACT',
    'CONTAINS',
    'LEVENSHTEIN',
    'ROUGE1',
] as const

export async function suggest(
    body: Schema['EvalSuggestionRequestVO'],
    signal: AbortSignal
): Promise<Schema['EvalSuggestionsVO']> {
    const responseData = await requestJson(
        '/api/aip/evals/suites/suggest',
        body,
        {
            signal,
            timeoutMs: 30000,
        }
    )
    const response = record(responseData)
    const cases = list(response.cases, testCase)
    const metrics = list(response.metrics, metric)
    if (
        cases.length !== body.caseCount ||
        metrics.length !== body.metricCount ||
        cases.some(
            (c) =>
                c.scenario ||
                Object.keys(c.values).length !== body.columns.length ||
                body.columns.some((k) => !Object.hasOwn(c.values, k))
        ) ||
        metrics.some(
            (m) =>
                !suggestedModes.some((mode) => mode === m.matchMode) ||
                !body.expectedColumns.includes(m.expectedColumn) ||
                m.block ||
                m.grader ||
                m.targets?.length
        )
    )
        throw new Error('Invalid evaluation proposal')
    return { cases, metrics }
}

/** 只传递本次确认的要求与签名，不自动附加评估集内容。 */
export async function suggestFunction(
    body: Schema['EvalFunctionRequestVO'],
    signal: AbortSignal,
    parse: (value: unknown) => Schema['LogicDefinitionVO']
) {
    const response = await requestJson(
        '/api/aip/evals/suites/suggest-function',
        body,
        {
            signal,
            timeoutMs: 30000,
        }
    )
    const proposal = parse(response)
    if (
        !isGrader(proposal, body.inputType ?? 'STRING', body.outputType) ||
        !proposal.tests.length
    )
        throw new Error('Invalid evaluation function proposal')
    return proposal
}

/** 与已审核的签名一致才允许自动绑定。函数在另一个标签页内可以独立修改。 */
export function isGrader(
    definition: Schema['LogicDefinitionVO'],
    inputType: string,
    outputType: string
) {
    return (
        definition.inputs.length === 2 &&
        ['actual', 'expected'].every((name) =>
            definition.inputs.some(
                (input) => input.name === name && input.type === inputType
            )
        ) &&
        definition.outputType === outputType
    )
}
