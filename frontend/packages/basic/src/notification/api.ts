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

export type InboxMessage = components['schemas']['NotificationVO']
export type NotificationPreferences =
    components['schemas']['NotificationPreferencesVO']
const base = '/api/system/notification'

function parseMessage(value: unknown): InboxMessage {
    const data = record(value)
    return {
        id: string(data.id),
        title: string(data.title),
        sentAt: string(data.sentAt),
        read: boolean(data.read),
        content: nullableString(data.content ?? null),
        personalToken: boolean(data.personalToken),
    }
}
export async function fetchMessages(
    page: number,
    pageSize: number,
    unreadOnly: boolean
) {
    const params = new URLSearchParams({
        page: String(page),
        pageSize: String(pageSize),
        unreadOnly: String(unreadOnly),
    })
    const data = record(await requestJson(`${base}/list?${params}`))
    return { items: list(data.items, parseMessage), total: integer(data.total) }
}
export async function fetchUnreadCount() {
    return integer(await requestJson(`${base}/unread-count`))
}
export async function readMessage(id: string) {
    const response = await requestJson(
        `${base}/${encodeURIComponent(id)}/read`,
        {}
    )
    return parseMessage(response)
}
export async function readAllMessages() {
    await requestJson(`${base}/read-all`, {})
}
export async function fetchPreferences(): Promise<
    Required<NotificationPreferences>
> {
    const data = record(await requestJson(`${base}/preferences`))
    return {
        roles: boolean(data.roles),
        tokens: boolean(data.tokens),
        automation: boolean(data.automation ?? true),
    }
}
export async function savePreferences(preferences: NotificationPreferences) {
    await requestJson(`${base}/preferences`, preferences)
}
