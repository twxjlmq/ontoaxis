import { defineAsyncComponent } from 'vue'
import { fetchRule, saveRule, path } from './rules/api'

export { automationToolsKey } from './rules/tools'
export const AutomatePage = defineAsyncComponent(
    () => import('./rules/index.vue')
)
export const RuleDesigner = defineAsyncComponent(
    () => import('./rules/rule-workspace.vue')
)
export const automationLineage = { fetchRule, saveRule, path }
