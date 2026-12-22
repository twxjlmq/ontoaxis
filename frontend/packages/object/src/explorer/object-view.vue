<template>
    <el-button
        v-if="trail.length"
        text
        @click="back">
        ← 返回上一个对象
    </el-button>
    <el-alert
        v-if="error"
        :title="error"
        type="error"
        :closable="false">
        <el-button
            link
            type="primary"
            @click="load">
            重试
        </el-button>
    </el-alert>
    <el-skeleton
        v-else-if="!detail"
        animated />
    <div
        v-else
        class="ont-object-view"
        :class="{ 'ont-wide': related || restricted }">
        <article>
            <div class="ont-object-heading">
                <h3>
                    {{ detail.instance.title || detail.instance.businessKey }}
                    <el-tag
                        v-if="detail.instance.deletionCandidate"
                        type="warning">
                        待删除
                    </el-tag>
                </h3>
                <action-menu
                    v-if="canAct && canOperate(actionPath, 'execute')"
                    :type-id="current.typeId"
                    :instance="detail.instance"
                    :model="
                        restricted ? activeSchema.definition : detail.definition
                    "
                    :policy="activeSchema"
                    @changed="changed" />
            </div>
            <p v-if="!restricted">
                业务主键 · {{ detail.instance.businessKey }}　对象版本 · V{{
                    detail.instance.version
                }}
            </p>
            <el-segmented
                v-model="tab"
                :options="tabs"
                aria-label="对象视图" />
            <dl v-if="tab === '属性'">
                <div
                    v-for="property in properties"
                    :key="property.code">
                    <dt>{{ property.name }}</dt>
                    <dd>
                        <ont-object-value
                            :values="detail.instance.properties"
                            :property="property" />
                    </dd>
                    <small v-if="!restricted">
                        {{ sources[property.source] }} {{ property.field }}
                    </small>
                </div>
            </dl>
            <link-instances
                v-else-if="tab === '关联对象' && can('object:link:read')"
                :object-id="detail.instance.id"
                :read-only="restricted"
                @open="follow" />
            <path-explorer
                v-else-if="tab === '路径分析' && graph"
                :start-id="detail.instance.id"
                :read-only="restricted"
                :type-id="current.typeId"
                @open="follow" />
            <action-history
                v-else-if="tab === '动作历史' && can('object:action:read')"
                :object-id="detail.instance.id" />
            <template v-else-if="tab === '变更历史'">
                <p>最近 100 次变更</p>
                <ont-data-table
                    size="small"
                    :data="detail.events"
                    row-key="version"
                    empty-text="暂无变更记录">
                    <column
                        label="版本"
                        prop="version"
                        width="72" />
                    <column
                        label="变更"
                        width="95">
                        <template #default="{ row }">
                            {{ kinds[row.kind] ?? row.kind }}
                        </template>
                    </column>
                    <column
                        label="发生时间"
                        min-width="158">
                        <template #default="{ row }">
                            {{ date.format(new Date(row.createdAt)) }}
                        </template>
                    </column>
                    <column
                        label="执行人"
                        prop="creator"
                        min-width="100"
                        show-overflow-tooltip />
                    <column
                        label="同步运行"
                        min-width="165"
                        show-overflow-tooltip>
                        <template #default="{ row }">
                            {{ row.runId || '人工动作' }}
                        </template>
                    </column>
                </ont-data-table>
            </template>
        </article>
        <el-card
            v-if="!related && !restricted"
            shadow="never">
            <template #header>数据来源</template>
            <section>
                <span>类型与映射</span>
                {{ displayName(detail.definition) }} · V{{
                    detail.instance.release
                }}
                <template v-if="detail.datasetId">
                    <span>数据集 · V{{ detail.revision }}</span>
                    {{ detail.datasetId }}
                    <span>数据集读取</span>
                    {{ detail.readId }}
                    <span>同步运行</span>
                    {{ detail.instance.runId || '人工动作' }}
                </template>
                <template v-else>
                    <span>创建方式</span>
                    人工动作
                </template>
            </section>
            <ont-record-details :record="detail.instance" />
        </el-card>
    </div>
</template>
<script setup lang="ts">
import { computed, ref, onBeforeUnmount, onMounted } from 'vue'
import {
    ElAlert,
    ElSkeleton,
    ElButton,
    ElCard,
    ElTag,
    ElTableColumn,
    ElSegmented,
} from 'element-plus'
import { OntDataTable, OntRecordDetails, usePermissions } from '@ontoaxis/ui'
import ActionMenu from '../actions/action-menu.vue'
import ActionHistory from '../actions/action-history.vue'
import { path as actionPath } from '../actions/api'
import LinkInstances from '../links/link-instances.vue'
import PathExplorer from '../links/path-explorer.vue'
import { path } from '../links/api'
import { OntObjectValue } from '@ontoaxis/renderer'
import { failureMessage } from '@ontoaxis/web'
import { date } from '../types/api'
import { displayName, sources } from '../types/rules'
import {
    fetchObject,
    fetchSchema,
    type ObjectView,
    type ExplorerSchema,
} from './api'
const { id, typeId, schema } = defineProps<{
    id: string
    typeId: string
    schema: ExplorerSchema
}>()
const activeSchema = ref<ExplorerSchema>(schema)
const emit = defineEmits<{ changed: [effect: string] }>()
const Column = ElTableColumn<ObjectView['events'][number]>
const kinds: Record<string, string> = {
    CREATE: '创建',
    UPDATE: '更新',
    MISSING: '待删除',
    RESTORE: '恢复',
    DELETE: '删除',
}
const detail = ref<ObjectView>(),
    error = ref(''),
    tab = ref('属性')
const { can, canOperate } = usePermissions()
const graph = computed(
    () => can('object:link:read') && canOperate(path, 'read')
)
// 关联跳转后目标类型可能另有安全策略。受限实例始终省略业务主键。
const restricted = computed(
    () =>
        activeSchema.value.protectedType || !detail.value?.instance.businessKey
)
const canAct = computed(
    () =>
        !restricted.value ||
        (activeSchema.value.protectedType &&
            activeSchema.value.operations.some((op) => op !== 'CREATE'))
)
const tabs = computed(() => [
    '属性',
    ...(can('object:link:read') ? ['关联对象'] : []),
    ...(graph.value ? ['路径分析'] : []),
    ...(!restricted.value ? ['变更历史'] : []),
    ...(!restricted.value && can('object:action:read') ? ['动作历史'] : []),
])
const related = computed(
    () => tab.value === '关联对象' || tab.value === '路径分析'
)
const current = ref({ id, typeId })
const trail = ref<{ id: string; typeId: string; tab: string }[]>([])
function changed(effect: string) {
    if (trail.value.length) {
        if (effect === 'DELETE') back()
        else void load()
    } else emit('changed', effect)
}
function follow(nextId: string, nextType: string) {
    if (nextId === current.value.id) return
    trail.value.push({ ...current.value, tab: tab.value })
    current.value = { id: nextId, typeId: nextType }
    tab.value = '属性'
    void load()
}
function back() {
    const previous = trail.value.pop()
    if (!previous) return
    current.value = { id: previous.id, typeId: previous.typeId }
    tab.value = previous.tab
    void load()
}
// 保留写入时的来源字段，同时遵循当前类型中隐藏或移除的属性。
const properties = computed(() => {
    const visible = new Set(
        activeSchema.value.definition.properties
            .filter((p) => p.display !== 'HIDDEN')
            .map((p) => p.code)
    )
    return detail.value?.definition.properties.filter(
        (p) => p.display !== 'HIDDEN' && visible.has(p.code)
    )
})
let controller: AbortController | undefined
async function load() {
    controller?.abort()
    const request = (controller = new AbortController())
    detail.value = undefined
    error.value = ''
    try {
        const [result, currentSchema] = await Promise.all([
            fetchObject(current.value.typeId, current.value.id, request.signal),
            current.value.typeId === typeId
                ? schema
                : fetchSchema(current.value.typeId, 0, request.signal),
        ])
        if (!request.signal.aborted) {
            activeSchema.value = currentSchema
            detail.value = result
            if (!tabs.value.includes(tab.value)) tab.value = '属性'
        }
    } catch (e) {
        if (!request.signal.aborted) error.value = failureMessage(e)
    }
}
onMounted(load)
onBeforeUnmount(() => controller?.abort())
</script>
<style scoped>
.ont-object-view {
    display: grid;
    align-items: start;
    gap: 22px;
    grid-template-columns: minmax(0, 1fr) minmax(268px, 30%);
    overflow-wrap: anywhere;
}
.ont-object-heading {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
}
h3 {
    margin: 4px 0 8px;
}
.ont-object-view.ont-wide {
    grid-template-columns: minmax(0, 1fr);
}
article {
    min-width: 0;
}
:deep(.el-segmented) {
    max-width: 100%;
    overflow: auto;
}
p,
section span,
dt,
small {
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
dl {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(210px, 100%), 1fr));
    gap: 18px;
}
dl div {
    border-bottom: 1px solid var(--el-border-color-lighter);
    padding-bottom: 10px;
}
dd {
    margin: 8px 0;
    white-space: pre-wrap;
}
section {
    display: grid;
    gap: 5px;
    font-size: 14px;
}
section span:not(:first-child) {
    margin-top: 10px;
}
@media (max-width: 1060px) {
    .ont-object-view {
        grid-template-columns: minmax(0, 1fr);
    }
}
</style>
