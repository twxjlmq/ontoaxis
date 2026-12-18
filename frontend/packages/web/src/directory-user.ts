import type { components } from '@ontoaxis/contract/management'
import { record, string, boolean, parseRecordAudit } from './validation'
export type DirectoryUser = components['schemas']['DirectoryUser']
export function parseDirectoryUser(value: unknown): DirectoryUser {
    const data = record(value)
    return {
        id: string(data.id),
        username: string(data.username),
        displayName: string(data.displayName),
        enabled: boolean(data.enabled),
        audit: parseRecordAudit(data.audit),
    }
}
