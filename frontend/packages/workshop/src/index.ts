import { defineAsyncComponent } from 'vue'
import { fetchApp, saveApp, publishApp, path } from './applications/api'

export { workshopRuntimeKey } from './runtime'
export const WorkshopApps = defineAsyncComponent(
    () => import('./applications/index.vue')
)
export const WorkshopDesigner = defineAsyncComponent(
    () => import('./applications/designer.vue')
)
export const workshopLineage = { fetchApp, saveApp, publishApp, path }
