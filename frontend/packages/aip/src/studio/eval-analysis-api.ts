import type { components } from '@ontoaxis/contract/management'
import { url as logicEndpoint } from '../logic/api'
import { endpoint } from './api'
import { requestJson, string } from '@ontoaxis/web'

export async function analyzeFailures(
    id: string,
    logic: boolean,
    body: components['schemas']['EvalAnalysisVO'],
    signal: AbortSignal
) {
    const base = logic ? logicEndpoint(id) : endpoint(id)
    const response = await requestJson(base + '/evals/analyze', body, {
        signal,
        timeoutMs: 240000,
    })
    return string(response)
}
