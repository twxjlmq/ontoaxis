import type { components } from '@ontoaxis/contract/management'
import { requestJson, record, integer, string, list } from '@ontoaxis/web'
import type { InjectionKey } from 'vue'
type S = components['schemas']
export type Policy = S['MachineMcpVO']
export type Draft = S['MachineMcpSaveVO']
export type Kind = 'OBJECT' | 'LINK' | 'FUNCTION' | 'KNOWLEDGE'
type ResourceQuery = (
    kind: Kind,
    keyword: string,
    page: number,
    signal: AbortSignal
) => Promise<{
    items: { key: string; name: string }[]
    total: number
    pageSize: number
}>
export const mcpResourcesKey: InjectionKey<ResourceQuery> =
    Symbol('mcp resources')
const endpoint = (id: string) =>
    '/api/access/machine-application/' + encodeURIComponent(id) + '/mcp'
export async function readMachineMcp(
    id: string,
    signal: AbortSignal
): Promise<Policy> {
    const response = await requestJson(endpoint(id), undefined, { signal })
    const r = record(response)
    return {
        version: integer(r.version),
        tools: list(r.tools, string),
        resources: list(r.resources, string),
        availableTools: list(r.availableTools, string),
        calls: list(r.calls, (x) => {
            const v = record(x)
            return {
                tool: string(v.tool),
                status: string(v.status),
                createdAt: string(v.createdAt),
                durationMs: integer(v.durationMs),
            }
        }),
    }
}
export async function saveMachineMcp(id: string, body: Draft) {
    await requestJson(endpoint(id) + '/save', body)
}
