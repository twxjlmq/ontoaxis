import { defineAsyncComponent } from 'vue'

export { validTraceId } from './observability/api'
export { loadLineageUsage } from './observability/api'
export { default as AipUsageSummary } from './observability/summary.vue'
export const AipChat = defineAsyncComponent(() => import('./chat/index.vue'))
export const AipAgents = defineAsyncComponent(
    () => import('./studio/index.vue')
)
export const AipEvals = defineAsyncComponent(
    () => import('./studio/eval-catalog.vue')
)
export const AipLogic = defineAsyncComponent(() => import('./logic/index.vue'))
export { studioAgents, studioInputs } from './studio/api'
export type { Handoff as AgentHandoff } from './studio/run-api'
export { aipToolsKey } from './tools/bindings'
export { fetchModels as fetchAipModels } from './chat/api'
export {
    path as aiLogicPath,
    readFunction as readAiLogic,
    saveFunction as saveAiLogic,
} from './logic/api'
export { validate as validateAiLogic } from './logic/rules'
