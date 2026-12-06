import type { OntModule } from '@ontoaxis/platform'

// 登记模块身份；已实现的角色、菜单页面由应用组合，其他业务能力按需接入。
export const modules: readonly OntModule[] = [
    { id: 'access' },
    { id: 'system' },
    { id: 'dataconnection' },
    { id: 'pipeline' },
    { id: 'dataset' },
    { id: 'object' },
    { id: 'logic' },
    { id: 'automation' },
    { id: 'wiki' },
    { id: 'workshop' },
    { id: 'aip' },
]
