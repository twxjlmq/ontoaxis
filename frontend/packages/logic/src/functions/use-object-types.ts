import {
    inject,
    onScopeDispose,
    shallowReactive,
    watch,
    type InjectionKey,
} from 'vue'
import type { components } from '@ontoaxis/contract/management'
import { failureMessage } from '@ontoaxis/web'
import type { Definition } from './api'

type Schema = components['schemas']
type ObjectType = Schema['ObjectTypeSummaryVO']
export type Field = Schema['ObjectPropertyVO']
export const logicObjectsKey: InjectionKey<{
    listTypes: (
        keyword: string,
        page: number,
        signal: AbortSignal
    ) => Promise<{ items: ObjectType[]; total: number }>
    fetchDetail: (
        id: string,
        release: number,
        signal: AbortSignal
    ) => Promise<Schema['ObjectTypeDetailVO']>
}> = Symbol('Logic objects')

export function useObjects() {
    const api = inject(logicObjectsKey)
    if (!api) throw new Error('未装配对象类型查询')
    return api
}

type Metadata = { name: string; fields: Field[]; error?: string }

// 同一编辑器内多个集合与计算步骤共享属性，移除类型时终止未完成的请求。
export function useObjectTypes(inputs: () => Definition['inputs']) {
    const api = useObjects()
    const types = shallowReactive(new Map<string, Metadata>())
    const pending = new Map<string, AbortController>()
    async function load(id: string) {
        if (!id || pending.has(id)) return
        types.delete(id)
        const request = new AbortController()
        pending.set(id, request)
        try {
            const detail = await api.fetchDetail(id, 0, request.signal)
            if (request.signal.aborted) return
            const version = detail.summary.publishedVersion
            if (!version) throw new Error('对象类型尚未发布')
            const published =
                detail.release === version
                    ? detail
                    : await api.fetchDetail(id, version, request.signal)
            if (request.signal.aborted) return
            const { name, properties } = published.definition
            types.set(id, {
                name,
                fields: properties.filter((p) => p.display !== 'HIDDEN'),
            })
        } catch (e) {
            if (!request.signal.aborted)
                types.set(id, {
                    name: '',
                    fields: [],
                    error: failureMessage(e),
                })
        } finally {
            if (pending.get(id) === request) pending.delete(id)
        }
    }
    watch(
        () =>
            new Set(
                inputs().flatMap((p) =>
                    p.type === 'OBJECT_SET' && p.typeId ? [p.typeId] : []
                )
            ),
        (ids) => {
            for (const [id, request] of pending)
                if (!ids.has(id)) {
                    request.abort()
                    pending.delete(id)
                }
            for (const id of types.keys()) if (!ids.has(id)) types.delete(id)
            for (const id of ids) if (!types.has(id)) void load(id)
        },
        { immediate: true }
    )
    onScopeDispose(() => pending.forEach((request) => request.abort()))
    return { types, load }
}
