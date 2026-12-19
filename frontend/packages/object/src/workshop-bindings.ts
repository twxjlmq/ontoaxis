import ActionForm from './actions/action-form.vue'
import SavedSetPicker from './sets/saved-set-picker.vue'
import { readSet } from './sets/api'
import ParameterInput from './actions/parameter-input.vue'
import RelationshipGraph from './links/relationship-graph.vue'
import {
    fetchTypes,
    fetchSchema,
    queryObjects,
    fetchObject,
    aggregateObjects,
} from './explorer/api'
import {
    fetchAvailableActions,
    fetchAvailableAction,
    parseResult,
    parseRun,
} from './actions/api'
import { fetchInstances, fetchLinks } from './links/api'

// 装配层提供公开能力，应用配置只能选择本体模块已经支持的执行入口。
export const objectWorkshopBindings = {
    SavedSetPicker,
    readSet,
    listTypes: fetchTypes,
    fetchDetail: fetchSchema,
    queryObjects,
    aggregateObjects,
    fetchObject,
    fetchActions: fetchAvailableActions,
    fetchAction: fetchAvailableAction,
    parseActionResult: parseResult,
    parseActionRun: parseRun,
    fetchInstances,
    fetchLinks,
    ActionForm,
    ParameterInput,
    RelationshipGraph,
}
