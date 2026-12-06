import { requestJson, list, string } from '@ontoaxis/platform'

export async function fetchCapabilities() {
    return list(
        await requestJson('/api/access/current-permission/list'),
        string
    )
}
