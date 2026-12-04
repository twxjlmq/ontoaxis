import type { OntModule } from '@ontoaxis/kernel'

// 仅注册已创建的模块身份；业务路由、菜单和权限尚未实现。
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
