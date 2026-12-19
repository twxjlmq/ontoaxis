import {
    fetchFunctions,
    fetchFunction,
    parseDefinition,
    saveFunction,
    publishFunction,
    evaluate,
    path,
} from './functions/api'
import { blockLabel, validate } from './functions/operators'

export const logicGraderBindings = {
    path,
    parseDefinition,
    saveFunction,
    publishFunction,
    evaluate,
    blockLabel,
    validate,
}

export const logicWorkshopBindings = { fetchFunctions, fetchFunction }
export { logicObjectsKey } from './functions/use-object-types'
