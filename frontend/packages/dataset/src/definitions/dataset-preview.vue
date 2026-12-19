<template>
    <section class="ont-dataset">
        <header class="ont-head">
            <el-button
                text
                circle
                aria-label="返回数据集列表"
                @click="emit('close')">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <ont-icon
                class="ont-symbol"
                name="lucide:table-2" />
            <div class="ont-path">
                <span>数据集</span>
                <ont-icon name="lucide:chevron-right" />
                <b>{{ detail?.name || '加载数据集' }}</b>
            </div>
            <el-select
                v-if="detail"
                :model-value="detail.revision"
                aria-label="查看版本"
                class="ont-revisions"
                @change="loadDatasetRevision">
                <el-option
                    v-for="v in detail.versions"
                    :key="v.revision"
                    :value="v.revision"
                    :label="
                        'V' +
                        v.revision +
                        (v.revision === detail.summary.currentVersion
                            ? ' · 当前'
                            : '')
                    " />
            </el-select>
        </header>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                link
                @click="loadDatasetRevision(requested)">
                重试
            </el-button>
        </el-alert>
        <p
            v-if="loading"
            role="status">
            正在加载数据集…
        </p>
        <template v-if="detail">
            <div class="ont-tools">
                <div
                    role="tablist"
                    aria-label="数据集视图"
                    class="ont-tabs">
                    <button
                        v-for="label in tabs"
                        :key="label"
                        type="button"
                        role="tab"
                        :aria-selected="tab === label"
                        @click="tab = label">
                        {{ label }}
                    </button>
                </div>
                <div class="ont-actions">
                    <el-button
                        v-if="upstream"
                        @click="showSql">
                        <template #icon>
                            <ont-icon name="lucide:database" />
                        </template>
                        SQL 预览
                    </el-button>
                    <el-button
                        v-if="upstream"
                        @click="emit('pipeline', detail.plan.flowId)">
                        <template #icon>
                            <ont-icon name="lucide:workflow" />
                        </template>
                        探索管道
                    </el-button>
                    <el-dropdown
                        v-if="mayEdit || canDelete || canCreate"
                        trigger="click"
                        @command="handleDatasetCommand">
                        <el-button
                            type="primary"
                            plain>
                            所有操作
                            <ont-icon name="lucide:chevron-down" />
                        </el-button>
                        <template #dropdown>
                            <el-dropdown-menu>
                                <el-dropdown-item
                                    v-if="mayEdit"
                                    command="edit">
                                    编辑元数据
                                </el-dropdown-item>
                                <el-dropdown-item
                                    v-if="canCreate"
                                    command="create">
                                    创建对象类型
                                </el-dropdown-item>
                                <el-dropdown-item
                                    v-if="canDelete"
                                    command="delete">
                                    删除数据集
                                </el-dropdown-item>
                            </el-dropdown-menu>
                        </template>
                    </el-dropdown>
                </div>
            </div>
            <el-alert
                v-if="removeError"
                type="error"
                :title="removeError"
                @close="removeError = ''" />
            <div
                class="ont-pane"
                role="tabpanel"
                :aria-label="tab">
                <query-panel
                    v-if="mayRead"
                    v-show="tab === '预览'"
                    :detail="detail"
                    :active="tab === '预览'"
                    :can-export="canOperate(path, 'export')"
                    @pipeline="emit('pipeline', detail.plan.flowId)" />
                <dataset-history
                    v-if="tab === '历史记录'"
                    :detail="detail"
                    @open="loadDatasetRevision" />
                <dataset-details
                    v-if="tab === '详情'"
                    v-model="section"
                    :detail="detail"
                    :upstream="upstream"
                    :may-edit="mayEdit"
                    @edit="editing = true" />
                <dataset-compare
                    v-if="tab === '比较'"
                    :detail="detail" />
            </div>
            <metadata-dialog
                v-if="editing && mayEdit"
                :detail="detail"
                @close="editing = false"
                @saved="saved" />
            <ont-confirm-dialog
                v-if="confirm && canDelete"
                title="删除数据集"
                :message="
                    '确定删除「' +
                    detail.name +
                    '」？存在对象映射或正在运行的查询时无法删除。'
                "
                confirm-icon="lucide:trash-2"
                confirm-text="确认删除"
                @close="confirm = false"
                @confirm="remove" />
        </template>
    </section>
</template>
<script setup lang="ts">
import { ref, computed, onBeforeUnmount, watch } from 'vue'
import {
    ElButton,
    ElSelect,
    ElOption,
    ElDropdown,
    ElDropdownMenu,
    ElDropdownItem,
    ElAlert,
} from 'element-plus'
import { OntConfirmDialog, OntIcon, usePermissions } from '@ontoaxis/ui'
import { HttpError } from '@ontoaxis/web'
import {
    path,
    loadDetail,
    deleteDataset,
    errorMessage,
    type Detail,
} from './api'
import QueryPanel from './query-panel.vue'
import DatasetHistory from './dataset-history.vue'
import DatasetDetails from './dataset-details.vue'
import DatasetCompare from './dataset-compare.vue'
import MetadataDialog from './metadata-dialog.vue'
const { id } = defineProps<{ id: string }>()
const emit = defineEmits<{
    close: []
    pipeline: [flowId: string]
    objectType: [id: string, revision: number]
}>()
const { can, canOperate } = usePermissions()
const upstream = computed(
    () => can('pipeline:flow:read') && can('dataconnection:data-source:read')
)
const mayRead = computed(
    () =>
        upstream.value &&
        canOperate(path, 'execute') &&
        can('dataconnection:data-source:execute')
)
const canCreate = computed(
    () =>
        mayRead.value &&
        can('object:type:read') &&
        canOperate('/object/types', 'create') &&
        canOperate('/object/types', 'execute')
)
const detail = ref<Detail>()
const current = computed(
    () =>
        !!detail.value &&
        detail.value.revision === detail.value.summary.currentVersion
)
const mayEdit = computed(
    () => current.value && upstream.value && canOperate(path, 'publish')
)
const canDelete = computed(() => current.value && canOperate(path, 'delete'))
const tabs = computed(() => [
    ...(mayRead.value ? ['预览'] : []),
    '历史记录',
    '详情',
    '比较',
])
const tab = ref(mayRead.value ? '预览' : '详情'),
    section = ref('架构')
watch(tabs, (items) => {
    if (!items.includes(tab.value)) tab.value = '详情'
})
const error = ref(''),
    removeError = ref(''),
    editing = ref(false),
    confirm = ref(false),
    loading = ref(false),
    deleting = ref(false)
let request: AbortController | undefined,
    requested = 0
async function loadDatasetRevision(revision: number) {
    request?.abort()
    const current = (request = new AbortController())
    requested = revision
    loading.value = true
    detail.value = undefined
    error.value = ''
    removeError.value = ''
    try {
        const result = await loadDetail(
            id,
            revision,
            current.signal,
            upstream.value
        )
        if (!current.signal.aborted) detail.value = result
    } catch (e) {
        if (!current.signal.aborted) error.value = errorMessage(e)
    } finally {
        if (request === current) loading.value = false
    }
}
function saved() {
    editing.value = false
    tab.value = '详情'
    section.value = '架构'
    void loadDatasetRevision(0)
}
function showSql() {
    section.value = '作业规范'
    tab.value = '详情'
}
function handleDatasetCommand(command: string) {
    if (command === 'edit') editing.value = true
    if (command === 'delete') confirm.value = true
    if (command === 'create' && detail.value && canCreate.value)
        emit('objectType', id, detail.value.revision)
}
async function remove() {
    if (!canDelete.value || deleting.value || !detail.value) return
    confirm.value = false
    deleting.value = true
    try {
        await deleteDataset(detail.value.summary)
        emit('close')
    } catch (e) {
        removeError.value =
            e instanceof HttpError && e.status === 409
                ? '数据集仍在使用或已更新，请检查对象映射和运行记录后刷新。'
                : errorMessage(e)
    } finally {
        deleting.value = false
    }
}
watch(
    upstream,
    () => {
        editing.value = false
        confirm.value = false
        void loadDatasetRevision(requested)
    },
    { immediate: true }
)
onBeforeUnmount(() => request?.abort())
</script>
<style scoped>
.ont-dataset {
    --ont-inset: clamp(22px, 2.5vw, 40px);
    --ont-line: var(--el-border-color);
    --ont-aside: clamp(246px, 22vw, 342px);
    display: flex;
    flex-direction: column;
    min-height: 420px;
    height: calc(100% + var(--ont-inset) * 2);
    margin: calc(-1 * var(--ont-inset));
    background: var(--el-bg-color);
    color: var(--el-text-color-primary);
    font-size: 13px;
}
.ont-head,
.ont-path,
.ont-tools,
.ont-tabs,
.ont-actions {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 0;
}
.ont-head,
.ont-tools {
    padding: 8px 14px;
    border-bottom: 1px solid var(--ont-line);
}
.ont-symbol {
    font-size: 22px;
    color: var(--el-color-primary);
    flex-shrink: 0;
}
.ont-path {
    color: var(--el-text-color-secondary);
    flex: 1;
}
.ont-path b {
    color: var(--el-text-color-primary);
    font-size: 15px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
.ont-path span {
    flex-shrink: 0;
}
.ont-revisions {
    width: 126px;
}
.ont-tools {
    padding-block: 0;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 0 12px;
}
.ont-tabs {
    gap: 20px;
    overflow: auto;
}
.ont-tabs button {
    background: transparent;
    color: inherit;
    border: 0;
    cursor: pointer;
    padding: 15px 1px;
    white-space: nowrap;
    font: inherit;
    border-bottom: 2px solid transparent;
}
.ont-tabs button[aria-selected='true'] {
    color: var(--el-color-primary);
    border-color: currentColor;
    font-weight: 600;
}
.ont-actions {
    padding: 5px 0;
    flex-wrap: wrap;
    gap: 6px;
}
.ont-actions button {
    margin: 0;
}
.ont-pane {
    flex: 1;
    min-height: 0;
    min-width: 0;
    display: flex;
    flex-direction: column;
    overflow: auto;
}
p {
    padding: 14px;
}
@media (max-width: 600px) {
    .ont-dataset {
        margin: -20px -14px;
        height: calc(100% + 40px);
    }
    .ont-path span,
    .ont-path > :not(b) {
        display: none;
    }
    .ont-head,
    .ont-tools {
        padding-inline: 8px;
        gap: 5px;
    }
    .ont-tools {
        gap: 0;
    }
    .ont-tabs {
        gap: 14px;
    }
    .ont-tabs button {
        padding: 9px 0;
    }
    .ont-actions button {
        padding-inline: 8px;
    }
    .ont-revisions {
        width: 108px;
    }
}
</style>
