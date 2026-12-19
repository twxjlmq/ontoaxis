import { inject, type Component, type InjectionKey } from 'vue'
import type { components } from '@ontoaxis/contract/management'
type Schema = components['schemas']
export type Page<T> = { items: T[]; total: number }
type Search<T> = (
    query: string,
    page: number,
    signal: AbortSignal
) => Promise<Page<T>>
export type Versioned<T> = (
    id: string,
    release: number,
    signal: AbortSignal
) => Promise<T>
export type ObjectType = Schema['ObjectTypeSummaryVO']
export type Instance = Schema['ObjectInstanceVO']
export type Link = Schema['LinkTypeVO']
export type FunctionSummary = Schema['LogicSummaryVO']
export type Definition = Schema['LogicDefinitionVO']
export type SavedSet = Schema['SavedObjectSetVO']
export type Query = Schema['ObjectQueryVO']
export type Action = Schema['ActionTypeVO']
export type ActionRequest = Schema['ActionRequestVO']
/** 由工作区组合评估器与 Logic 设计器。生成结果不直接发布。 */
export interface GraderDesigner {
    path: string
    parseDefinition: (value: unknown) => Definition
    blockLabel: (block: Definition['blocks'][number]) => string
    validate: (definition: Definition, complete: boolean) => string
    saveFunction: (definition: Definition) => Promise<Schema['LogicDetailVO']>
    publishFunction: (
        current: FunctionSummary
    ) => Promise<Schema['LogicDetailVO']>
    evaluate: (
        current: FunctionSummary,
        definition: Definition,
        inputs: Record<string, string>,
        mode: 'test',
        release: 0
    ) => Promise<Schema['LogicResultVO']>
    open: (id: string) => void
}
interface ToolBindings {
    graderDesigner?: GraderDesigner
    listTypes: Search<ObjectType>
    fetchDetail: Versioned<
        Schema['ObjectExplorerSchemaVO'] & { release: number }
    >
    fetchObject: (
        typeId: string,
        id: string,
        signal: AbortSignal
    ) => Promise<Schema['ObjectDetailVO']>
    queryObjects: (
        id: string,
        query: Query,
        signal: AbortSignal
    ) => Promise<Page<Instance>>
    fetchLinks: Search<Link>
    fetchFunctions: Search<FunctionSummary>
    fetchFunction: Versioned<Schema['LogicDetailVO']>
    fetchActions: Search<Action>
    fetchAction: Versioned<Action>
    parseActionResult: (value: unknown) => Schema['ActionResultVO']
    parseActionRun: (value: unknown) => Schema['ActionRunVO']
    SavedSetPicker: Component
    ActionForm: Component
    WikiCandidate: Component
}
export const aipToolsKey: InjectionKey<ToolBindings> = Symbol('AIP tools')
export function useTools() {
    const value = inject(aipToolsKey)
    if (!value) throw new Error('AIP 工具尚未装配')
    return value
}
export function objectScope(search: string, page = 1): Query {
    return {
        search: search.trim(),
        page,
        pageSize: 20,
        sort: '',
        descending: false,
        filters: [],
    }
}
