import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    string,
    integer,
    boolean,
    list,
    parseRecordAudit,
} from '@ontoaxis/web'
import { parseEvalSource } from './eval-source'
import { endpoint } from './api'
import { parseSpan } from './run-api'
type Schema = components['schemas']
export type Evaluation = Schema['AgentEvalVO']
export type EvalCase = Evaluation['cases'][number]
export type LogicSuite = Schema['AiLogicEvalVO']
export type LogicCase = LogicSuite['cases'][number]
export type EvalRun = Evaluation['runs'][number]
export type EvalResult = EvalRun['results'][number]
export type Grader = Schema['EvalGraderVO']
export const matchModes = {
    JUDGE: '大模型裁判',
    FUNCTION: '自定义评估函数',
    CONTAINS: '包含文本',
    EXACT: '精确匹配',
    REGEX: '正则匹配',
    LEVENSHTEIN: '编辑距离',
    ROUGE1: 'ROUGE-1',
    NONE: '仅检查工具或引用',
}
export const outcomes = { PASSED: '通过', FAILED: '未通过', ERROR: '错误' }
const url = (id: string) => endpoint(id) + '/evals'
function metric(value: unknown) {
    if (typeof value !== 'number' || !Number.isFinite(value))
        throw new Error('Invalid evaluation metric')
    return value
}
function result(value: unknown, index: number): EvalResult {
    const r = record(value),
        status = string(r.status)
    if (!Object.hasOwn(outcomes, status)) throw new Error('Unknown result')
    return {
        status: status as keyof typeof outcomes,
        answerMatched: boolean(r.answerMatched),
        toolsMatched: boolean(r.toolsMatched),
        citationMatched: boolean(r.citationMatched),
        elapsedMs: integer(r.elapsedMs),
        modelCalls: integer(r.modelCalls),
        steps: list(r.steps, string),
        requestId: string(r.requestId ?? ''),
        caseNumber: integer(r.caseNumber ?? 0) || index + 1,
        iteration: integer(r.iteration ?? 0) || 1,
        score: r.score == null ? undefined : metric(r.score),
        errorCode: string(r.errorCode ?? ''),
        graderSpan: r.graderSpan == null ? undefined : parseSpan(r.graderSpan),
    }
}
export function parseEvalRun(value: unknown): EvalRun {
    const r = record(value),
        audit = parseRecordAudit(r.audit)
    if (
        !audit ||
        typeof r.pricePerCall !== 'number' ||
        !Number.isFinite(r.pricePerCall)
    )
        throw new Error('Invalid evaluation run')
    return {
        id: string(r.id),
        version: integer(r.version),
        release: integer(r.release),
        startedAt: string(r.startedAt),
        pricePerCall: r.pricePerCall,
        fullSuite: boolean(r.fullSuite ?? false),
        experimentId: string(r.experimentId ?? ''),
        variant: string(r.variant ?? ''),
        parameters: list(r.parameters ?? [], (item) => {
            const parameter = record(item)
            return {
                block: string(parameter.block),
                model: string(parameter.model),
                providerId: string(parameter.providerId),
                providerVersion: integer(parameter.providerVersion),
                modelNumber: integer(parameter.modelNumber),
                promptNumber: integer(parameter.promptNumber),
            }
        }),
        results: list(r.results, record).map(result),
        audit,
    }
}
export function readGrader(value: unknown): Grader | undefined {
    if (value == null) return
    const g = record(value)
    const direction = string(g.direction || 'MIN')
    if (direction !== 'MIN' && direction !== 'MAX')
        throw new Error('Invalid objective')
    return {
        resourceId: string(g.resourceId),
        version: integer(g.version),
        model: string(g.model ?? ''),
        rubric: string(g.rubric ?? ''),
        direction,
        bindings: Object.fromEntries(
            Object.entries(record(g.bindings ?? {})).map(([k, v]) => [
                k,
                string(v),
            ])
        ),
    }
}
export function parseEvalCase(value: unknown): EvalCase {
    const c = record(value)
    const mode = string(c.matchMode ?? 'CONTAINS')
    if (!Object.hasOwn(matchModes, mode)) throw new Error('Unknown evaluator')
    const source = parseEvalSource(c.source)
    return {
        source,
        question: source ? '集合样本 ' + source.row : string(c.question),
        expected: source?.expectedProperty ? '' : string(c.expected ?? ''),
        requiredTool: string(c.requiredTool ?? ''),
        forbiddenTool: string(c.forbiddenTool ?? ''),
        requireCitation: boolean(c.requireCitation ?? false),
        matchMode: mode as keyof typeof matchModes,
        ignoreCase: boolean(c.ignoreCase ?? false),
        ignoreWhitespace: boolean(c.ignoreWhitespace ?? false),
        threshold:
            c.threshold == null && ['JUDGE', 'FUNCTION'].includes(mode)
                ? undefined
                : metric(c.threshold ?? 0),
        grader: readGrader(c.grader),
        toolOrder: list(c.toolOrder ?? [], string),
        citationId: string(c.citationId ?? ''),
        citationPage: integer(c.citationPage ?? 0),
    }
}
function suite(value: unknown): Evaluation {
    const r = record(value),
        version = integer(r.version),
        audit = parseRecordAudit(r.audit)
    if (version && !audit) throw new Error('Missing evaluation audit')
    return {
        name: string(r.name),
        version,
        audit,
        cases: list(r.cases, parseEvalCase),
        runs: list(r.runs, parseEvalRun),
    }
}
export async function loadEvals(id: string, signal: AbortSignal) {
    return suite(await requestJson(url(id), undefined, { signal }))
}
export async function saveEvals(id: string, body: Schema['AgentEvalSaveVO']) {
    return suite(await requestJson(url(id), body))
}
export async function runEvals(id: string, body: Schema['AgentEvalRequestVO']) {
    const response = await requestJson(url(id) + '/run', body, {
        timeoutMs: 300_000,
    })
    return suite(response)
}
