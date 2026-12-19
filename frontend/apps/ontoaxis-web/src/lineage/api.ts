import type { components } from '@ontoaxis/contract/management'
import {
    requestJson,
    record,
    integer,
    string,
    list,
    boolean,
} from '@ontoaxis/web'

type Schema = components['schemas']
export type Resource = Schema['LineageNodeVO']
export type Input = Schema['LineageInputVO']
export type Graph = Schema['LineageGraphVO']
function evaluation(value: unknown) {
    if (value == null) return undefined
    const summary = record(value)
    return {
        runId: string(summary.runId),
        release: integer(summary.release),
        passed: integer(summary.passed),
        total: integer(summary.total),
    }
}
function identifier(value: unknown) {
    const row = record(value)
    return {
        kind: string(row.kind),
        id: string(row.id),
        version: integer(row.version),
    }
}
function input(value: unknown): Input {
    const row = record(value)
    return {
        ...identifier(row),
        label: string(row.label),
        properties: list(row.properties ?? [], string),
    }
}
export async function fetchGraph(signal: AbortSignal): Promise<Graph> {
    const response = await requestJson('/api/lineage/graph', undefined, {
        signal,
    })
    const data = record(response)
    return {
        truncated: boolean(data.truncated),
        viewerKey: data.viewerKey == null ? undefined : string(data.viewerKey),
        nodes: list(data.nodes, (v) => {
            const row = record(v)
            return {
                ...identifier(row),
                name: string(row.name),
                status: string(row.status),
                properties: list(row.properties ?? [], string),
                evaluation: evaluation(row.evaluation),
                inputs: list(row.inputs, input),
                potentialTriggers: list(row.potentialTriggers ?? [], input),
            }
        }),
    }
}
