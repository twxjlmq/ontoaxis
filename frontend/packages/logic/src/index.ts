import { fetchFunctions, fetchFunction } from './functions/api'

export { default as FunctionsPage } from './functions/index.vue'
export const logicWorkshopBindings = { fetchFunctions, fetchFunction }
export { default as FunctionDesigner } from './functions/function-designer.vue'
