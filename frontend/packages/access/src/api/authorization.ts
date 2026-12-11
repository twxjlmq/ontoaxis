import { requestJson, list, string } from '@ontoaxis/web'

export async function fetchCapabilities() {
    return list(
        await requestJson('/api/access/current-permission/list'),
        string
    )
}
