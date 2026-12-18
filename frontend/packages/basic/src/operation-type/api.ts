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
    const data = record(
        await requestJson(
            `/api/system/operation-type/list?query=${encodeURIComponent(query)}&page=${page}&pageSize=20`
        )
    )
    return {
        items: list(data.items, parseOperationType),
        total: integer(data.total),
    }
}
export async function fetchOperationTypeOptions() {
    return list(
        await requestJson('/api/system/operation-type/options'),
        parseOperationType
    )
}
export async function saveOperationType(
    id: string | null,
    body: OperationTypeInput
) {
    return parseOperationType(
        await requestJson(
            id
                ? `/api/system/operation-type/${encodeURIComponent(id)}/update`
                : '/api/system/operation-type/create',
            body
        )
    )
}
export async function deleteOperationType(id: string) {
    await requestJson(
        `/api/system/operation-type/${encodeURIComponent(id)}/delete`,
        {}
    )
}
