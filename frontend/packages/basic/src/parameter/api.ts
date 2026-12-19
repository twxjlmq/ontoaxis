import type { components } from '@ontoaxis/contract/management'
import {
    parseRecordAudit,
    requestJson,
    record,
    string,
    integer,
    list,
} from '@ontoaxis/web'

export type SystemParameter = components['schemas']['SystemParameterVO']
export const parameterPath = '/system/parameters'
function parseParameter(value: unknown): SystemParameter {
    const data = record(value)
    return {
        id: string(data.id),
        audit: parseRecordAudit(data.audit),
        code: string(data.code),
        name: string(data.name),
        description: string(data.description),
        minimum: integer(data.minimum),
        maximum: integer(data.maximum),
        defaultValue: integer(data.defaultValue),
        value: integer(data.value),
    }
}

export async function fetchParameters() {
    const response = await requestJson('/api/system/parameter/list')
    return list(response, parseParameter)
}

export async function updateParameter(
    parameter: SystemParameter,
    value: number
) {
    const body: components['schemas']['UpdateSystemParameterVO'] = {
        value,
    }
    const response = await requestJson(
        `/api/system/parameter/${encodeURIComponent(parameter.id)}/update`,
        body
    )
    return parseParameter(response)
}
