import { requestJson, list, string } from '@ontoaxis/web'

export async function fetchCapabilities() {
    const response = await requestJson('/api/access/current-permission/list')
    return list(response, string)
}
