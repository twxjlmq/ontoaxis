import { inject } from 'vue'
import type { components } from '@ontoaxis/contract/management'
import { requestJson, record, string } from '@ontoaxis/web'
import { workshopRuntimeKey } from './index'

type Schema = components['schemas']
export function useWorkshopApi() {
    const bindings = inject(workshopRuntimeKey)
    if (!bindings) throw new Error('Workshop 模块尚未装配')
    const { fetchDetail } = bindings
    return {
        ...bindings,
        async fetchFields(typeId: string, signal: AbortSignal) {
            const type = await fetchDetail(typeId, 0, signal)
            return type.definition.properties.filter(
                (field) => field.display !== 'HIDDEN'
            )
        },
    }
}

export async function executeFunction(
    appId: string,
    body: Schema['WorkshopFunctionRequestVO'],
    signal: AbortSignal
): Promise<Schema['WorkshopFunctionResultVO']> {
    const result = record(
        await requestJson(
            '/api/workshop/app/' + encodeURIComponent(appId) + '/function',
            body,
            { signal }
        )
    )
    return { value: string(result.value), type: string(result.type) }
}
