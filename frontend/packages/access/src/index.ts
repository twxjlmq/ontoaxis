export { default as LoginPage } from './login/index.vue'

export const loadCredentialsPage = () => import('./credentials/index.vue')
export { fetchCapabilities } from './api/authorization'
export { mcpResourcesKey } from './mcp/api'
