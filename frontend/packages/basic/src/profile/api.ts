import type { components } from '@ontoaxis/contract/management'
import { record, requestJson, string } from '@ontoaxis/web'
export type Profile = components['schemas']['ProfileVO']
export async function fetchProfile(): Promise<Profile> {
    const data = record(await requestJson('/api/system/profile'))
    return {
        issuer: string(data.issuer),
        subject: string(data.subject),
        timeZone: string(data.timeZone),
    }
}
export async function saveTimeZone(timeZone: string) {
    const body: components['schemas']['SaveTimeZoneVO'] = { timeZone }
    await requestJson('/api/system/profile/time-zone', body)
}
