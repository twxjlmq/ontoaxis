import type { components } from '@ontoaxis/contract/management'
import {
    boolean,
    integer,
    list,
    nullableString,
    record,
    requestJson,
    string,
} from '@ontoaxis/web'
import { parseDepartment, parseDirectoryUser } from '../role/api'
export type Detail = components['schemas']['DirectoryDetailVO']
const base = '/api/system/identity-platform/directory'

export async function fetchDetail(subject: string): Promise<Detail> {
    const response = await requestJson(
        `${base}/detail?subject=${encodeURIComponent(subject)}`
    )
    const value = record(response)
    return {
        issuer: string(value.issuer),
        user: parseDirectoryUser(value.user),
        departments: list(value.departments, parseDepartment),
        suspended: boolean(value.suspended),
        version: integer(value.version),
        grants: list(value.grants, (item) => {
            const grant = record(item)
            return {
                name: string(grant.name),
                direct: boolean(grant.direct),
                groupId: nullableString(grant.groupId),
            }
        }),
    }
}
export async function changeAccess(detail: Detail) {
    const body: components['schemas']['DirectoryAccessVO'] = {
        subject: detail.user.id,
        suspended: !detail.suspended,
        version: detail.version,
    }
    await requestJson(base + '/access', body)
}
