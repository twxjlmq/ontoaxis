import type { components } from '@ontoaxis/contract/management'
import { integer, list, record, requestJson, string } from '@ontoaxis/web'

type Schema = components['schemas']
export type EvalSource = Schema['EvalSourceVO']

function source(value: unknown): EvalSource {
    const data = record(value)
    const bindings = Object.fromEntries(
        Object.entries(record(data.bindings)).map(([name, field]) => [
            name,
            string(field),
        ])
    )
    return {
        setId: string(data.setId),
        setVersion: integer(data.setVersion),
        bindings,
        expectedProperty: string(data.expectedProperty),
        row: integer(data.row),
        fingerprint: string(data.fingerprint),
    }
}

export function parseEvalSource(value: unknown): EvalSource | undefined {
    return value == null ? undefined : source(value)
}

export async function previewEvalSources(
    body: Schema['EvalSourcePreviewVO'],
    signal: AbortSignal
) {
    const response = await requestJson('/api/aip/evals/source/preview', body, {
        signal,
    })
    return list(response, source)
}
