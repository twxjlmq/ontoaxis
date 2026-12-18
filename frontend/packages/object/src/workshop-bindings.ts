import ActionForm from './actions/action-form.vue'
import ParameterInput from './actions/parameter-input.vue'
import RelationshipGraph from './links/relationship-graph.vue'
import {
    fetchTypes,
    queryObjects,
    fetchObject,
    aggregateObjects,
} from './explorer/api'
import { fetchDetail } from './types/api'
import { fetchActions, fetchAction } from './actions/api'
import { fetchInstances } from './links/api'

// 装配层提供公开能力，应用配置只能选择本体模块已经支持的执行入口。
export const objectWorkshopBindings = {
    listTypes: fetchTypes,
    fetchDetail,
    queryObjects,
    aggregateObjects,
    fetchObject,
    fetchActions,
    fetchAction,
    fetchInstances,
    ActionForm,
    ParameterInput,
    RelationshipGraph,
}
