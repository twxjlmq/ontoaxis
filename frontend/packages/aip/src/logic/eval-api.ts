import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    list,
    integer,
    string,
    boolean,
    record,
    parseRecordAudit,
} from '@ontoaxis/web'
import { parseEvalSource } from '../studio/eval-source'
import { url } from './api'
import {
    parseEvalRun,
    readGrader,
    matchModes,
    type LogicSuite,
    type LogicCase,
} from '../studio/eval-api'
type Schema = components['schemas']
export type Seed = Pick<LogicCase, 'inputs' | 'block' | 'expected'>

function readCase(value: unknown): LogicCase {
    const c = record(value),
        mode = string(c.matchMode ?? 'EXACT')
    if (!Object.hasOwn(matchModes, mode) || mode === 'NONE')
        throw new Error('Unknown evaluator')
    if (
        c.threshold != null &&
        (typeof c.threshold !== 'number' || !Number.isFinite(c.threshold))
    )
        throw new Error('Invalid threshold')
    const source = parseEvalSource(c.source)
    return {
        source,
        name: string(c.name),
        inputs: source
            ? {}
            : Object.fromEntries(
                  Object.entries(record(c.inputs)).map(([key, v]) => [
                      key,
                      string(v),
                  ])
              ),
        block: string(c.block ?? ''),
        expected: source?.expectedProperty ? '' : string(c.expected),
        matchMode: mode,
        ignoreCase: boolean(c.ignoreCase ?? false),
        ignoreWhitespace: boolean(c.ignoreWhitespace ?? false),
        threshold:
            c.threshold == null && ['JUDGE', 'FUNCTION'].includes(mode)
                ? undefined
                : (c.threshold ?? 0),
        grader: readGrader(c.grader),
    }
}

function parseSuite(value: unknown): LogicSuite {
    const r = record(value),
        version = integer(r.version),
        audit = parseRecordAudit(r.audit)
    if (version && !audit) throw new Error('Missing suite audit')
    return {
        version,
        audit,
        release: integer(r.release),
        name: string(r.name),
        cases: list(r.cases, readCase),
        runs: list(r.runs, parseEvalRun),
    }
}
export async function loadSuite(id: string, signal: AbortSignal) {
    const response = await requestJson(url(id) + '/evals', undefined, {
        signal,
    })
    return parseSuite(response)
}
export async function saveSuite(id: string, body: Schema['AiLogicEvalSaveVO']) {
    return parseSuite(await requestJson(url(id) + '/evals', body))
}
export async function runSuite(id: string, body: Schema['AgentEvalRequestVO']) {
    const response = await requestJson(url(id) + '/evals/run', body, {
        timeoutMs: 300000,
    })
    return parseSuite(response)
}

export type Plan = Pick<
    Schema['AiLogicExperimentVO'],
    'name' | 'block' | 'models' | 'prompts' | 'layers'
>
export function totalRuns(plan: Plan | undefined) {
    if (!plan) return 1
    return [plan, ...(plan.layers ?? [])].reduce(
        (total, p) => total * p.models.length * p.prompts.length,
        1
    )
}
export async function runExperiment(
    id: string,
    body: Schema['AiLogicExperimentVO']
) {
    const response = await requestJson(url(id) + '/evals/experiments', body, {
        timeoutMs: 300000,
    })
    return parseSuite(response)
}
