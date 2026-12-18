import type { Component, InjectionKey } from 'vue'
import type { components } from '@ontoaxis/contract/management'

type Schema = components['schemas']
export type Property = Schema['ObjectPropertyVO']
export type Query = Schema['ObjectQueryVO']
export type Instance = Schema['ObjectInstanceVO']
type ReadPage<T> = Promise<{ items: T[]; total: number }>
type ListByName<T> = (
    query: string,
    page: number,
    signal: AbortSignal
) => ReadPage<T>
type Versioned<T> = (
    id: string,
    release: number,
    signal: AbortSignal
) => Promise<T>

export type Bucket = Schema['ObjectBucketVO']
interface WorkshopBindings {
    aggregateObjects: (
        typeId: string,
        request: Schema['ObjectAggregateVO'],
        signal: AbortSignal
    ) => Promise<Bucket[]>
    listTypes: ListByName<Schema['ObjectTypeSummaryVO']>
    fetchDetail: Versioned<Schema['ObjectTypeDetailVO']>
    queryObjects: (
        typeId: string,
        query: Query,
        signal: AbortSignal
    ) => ReadPage<Instance>
    fetchObject: (
        typeId: string,
        id: string,
        signal: AbortSignal
    ) => Promise<Schema['ObjectDetailVO']>
    fetchActions: (
        query: string,
        page: number,
        signal: AbortSignal,
        typeId?: string
    ) => ReadPage<Schema['ActionTypeVO']>
    fetchAction: Versioned<Schema['ActionTypeVO']>
    fetchInstances: (
        criteria: { objectId: string },
        history: false,
        page: number,
        signal: AbortSignal
    ) => ReadPage<Schema['LinkInstanceVO']>
    fetchFunctions: ListByName<Schema['LogicSummaryVO']>
    fetchFunction: Versioned<Schema['LogicDetailVO']>
    ActionForm: Component
    ParameterInput: Component
    RelationshipGraph: Component
}

export const workshopRuntimeKey: InjectionKey<WorkshopBindings> =
    Symbol('Workshop')
