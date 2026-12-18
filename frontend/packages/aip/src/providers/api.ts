import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    integer,
    list,
    parseRecordAudit,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'

type Schemas = components['schemas']
export type Provider = Required<Omit<Schemas['LlmProviderVO'], 'audit'>> &
    Pick<Schemas['LlmProviderVO'], 'audit'>
export type Preset = Required<Schemas['ModelPresetVO']>
export type ProviderInput = Schemas['SaveLlmProviderVO']
export const providerPath = '/system/llm-providers'
const base = '/api/system/llm-provider'
const path = (id: string) => base + '/' + encodeURIComponent(id)

export async function providers(signal: AbortSignal): Promise<Provider[]> {
    return list(
        await requestJson(base + '/list', undefined, { signal }),
        (value) => {
            const row = record(value)
            return {
                id: string(row.id),
                name: string(row.name),
                preset: row.preset == null ? null : string(row.preset),
                endpoint: string(row.endpoint),
                keyConfigured: boolean(row.keyConfigured),
                models: list(row.models, string),
                enabled: boolean(row.enabled),
                version: integer(row.version),
                audit: parseRecordAudit(row.audit),
            }
        }
    )
}
export async function presets(signal: AbortSignal): Promise<Preset[]> {
    return list(
        await requestJson(base + '/presets', undefined, { signal }),
        (value) => {
            const row = record(value)
            return {
                id: string(row.id),
                name: string(row.name),
                endpoint: string(row.endpoint),
                models: list(row.models, string),
            }
        }
    )
}
export async function discover(
    input: Schemas['ModelLookupVO'],
    signal: AbortSignal,
    id?: string
) {
    return list(
        await requestJson((id ? path(id) : base) + '/discover', input, {
            signal,
        }),
        string
    )
}

export function saveProvider(input: ProviderInput, id?: string) {
    return requestJson(id ? path(id) + '/update' : base + '/create', input)
}
export function providerAction(provider: Provider, action: 'delete' | 'test') {
    return requestJson(path(provider.id) + '/' + action, {
        version: provider.version,
    } satisfies Schemas['ModelVersionVO'])
}
