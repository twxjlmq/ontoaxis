import type { components } from '@ontoaxis/contract/session'
import { requestJson } from '@ontoaxis/platform'

/** 获取当前用户，并校验服务端响应的固定外层字段。 */
export async function fetchCurrentUser(): Promise<
    components['schemas']['CurrentUserView']
> {
    const data = await requestJson('/api/session/current')
    if (
        typeof data !== 'object' ||
        data === null ||
        !('subject' in data) ||
        typeof data.subject !== 'string' ||
        !('username' in data) ||
        typeof data.username !== 'string' ||
        !('displayName' in data) ||
        typeof data.displayName !== 'string' ||
        !('administrator' in data) ||
        typeof data.administrator !== 'boolean'
    )
        throw new Error('Invalid session response')
    return {
        subject: data.subject,
        username: data.username,
        displayName: data.displayName,
        administrator: data.administrator,
    }
}
