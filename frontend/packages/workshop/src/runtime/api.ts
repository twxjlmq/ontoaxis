import { inject } from 'vue'
import { usePermissions } from '@ontoaxis/ui'
import type { Bucket } from './index'
import type { components } from '@ontoaxis/contract/management'
import { requestJson, record, string, list } from '@ontoaxis/web'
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
    const response = await requestJson(
        '/api/workshop/app/' + encodeURIComponent(appId) + '/function',
        body,
        { signal }
    )
    const result = record(response)
    return { value: string(result.value), type: string(result.type) }
}

/** 普通函数和图表都只发送组件位置，函数版本和参数由服务端从快照读取。 */
export function useFunctionAccess() {
    const { can, canOperate } = usePermissions()
    return () => {
        if (!can('workshop:app:run')) return '无应用运行权限'
        if (!canOperate('/logic/functions', 'execute')) return '无函数执行权限'
        return ''
    }
}

/** Logic 保留十进制文本，聚合维度由已发布的返回类型确定。 */
export async function executeAggregation(
    appId: string,
    body: Schema['WorkshopFunctionRequestVO'],
    signal: AbortSignal
): Promise<Bucket[]> {
    const result = await executeFunction(appId, body, signal)
    const size =
        result.type === 'AGGREGATION_2D'
            ? 1
            : result.type === 'AGGREGATION_3D'
              ? 2
              : 0
    if (!size) throw new Error('函数未返回二维或三维聚合')
    const rows: unknown = JSON.parse(result.value)
    return list(rows, (item) => {
        const row = record(item)
        const keys = list(row.keys, string)
        const value = string(row.value)
        if (
            keys.length !== size ||
            !value.trim() ||
            !Number.isFinite(Number(value))
        )
            throw new Error('函数聚合数据格式无效')
        return { keys, value, count: 0 }
    })
}
