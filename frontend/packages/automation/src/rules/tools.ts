import { computed, inject, type Component, type InjectionKey } from 'vue'
import { usePermissions } from '@ontoaxis/ui'
import type { components } from '@ontoaxis/contract/management'

export type SavedSet = components['schemas']['SavedObjectSetVO']

export const automationToolsKey: InjectionKey<{
    SavedSetPicker: Component
    readSet: (
        id: string,
        version: number,
        signal: AbortSignal
    ) => Promise<SavedSet>
}> = Symbol('Automate collections')

export function useSavedSets() {
    const tools = inject(automationToolsKey, null)
    const { can } = usePermissions()
    const canRead = computed(
        () =>
            !!tools &&
            can('object:set:read') &&
            can('object:type:read') &&
            can('object:instance:read')
    )
    return { tools, canRead }
}
