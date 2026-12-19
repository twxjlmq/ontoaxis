import type { components } from '@ontoaxis/contract/management'
import {
    parseRecordAudit,
    requestJson,
    record,
    string,
    boolean,
    integer,
    list,
} from '@ontoaxis/web'
export type OperationType = components['schemas']['OperationTypeVO']
export type OperationTypeInput = components['schemas']['SaveOperationTypeVO']
function parseOperationType(value: unknown): OperationType {
    const data = record(value)
    return {
        id: string(data.id),
        audit: parseRecordAudit(data.audit),
        code: string(data.code),
        name: string(data.name),
        description: string(data.description),
        builtin: boolean(data.builtin),
        enabled: boolean(data.enabled),
        sortOrder: integer(data.sortOrder),
    }
}
export async function fetchOperationTypes(query: string, page: number) {
    const response = await requestJson(
        `/api/system/operation-type/list?query=${encodeURIComponent(query)}&page=${page}&pageSize=20`
    )
    const data = record(response)
    return {
        items: list(data.items, parseOperationType),
        total: integer(data.total),
    }
}
export async function fetchOperationTypeOptions() {
    const response = await requestJson('/api/system/operation-type/options')
    return list(response, parseOperationType)
}
export async function saveOperationType(
    id: string | null,
    body: OperationTypeInput
) {
    const response = await requestJson(
        id
            ? `/api/system/operation-type/${encodeURIComponent(id)}/update`
            : '/api/system/operation-type/create',
        body
    )
    return parseOperationType(response)
}
export async function deleteOperationType(id: string) {
    await requestJson(
        `/api/system/operation-type/${encodeURIComponent(id)}/delete`,
        {}
    )
}
