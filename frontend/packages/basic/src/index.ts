export const loadMenusPage = () => import('./menu/index.vue')
export const loadRolesPage = () => import('./role/index.vue')
export const loadTasksPage = () => import('./task/index.vue')
export const loadOperationTypesPage = () => import('./operation-type/index.vue')
export const loadDictionariesPage = () => import('./dictionary/index.vue')
export const loadParametersPage = () => import('./parameter/index.vue')
export const loadDirectoryPage = () => import('./directory/index.vue')
export const loadAuditLogPage = () => import('./audit/index.vue')

export { groupOrderedMenus } from './menu/tree'
export { fetchNavigation } from './menu/api'
export { fetchProfile, saveTimeZone, type Profile } from './profile/api'
export { auditPages } from './audit/api'
export { fetchMemberCandidates } from './role/api'
