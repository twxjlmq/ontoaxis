<template>
    <section>
        <header>
            <el-button
                text
                circle
                aria-label="返回动作类型"
                :disabled="busy"
                @click="emit('close')">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <ont-icon name="lucide:zap" />
            <h2>{{ current?.definition.name || '新建动作类型' }}</h2>
            <el-tag
                v-if="current"
                effect="plain">
                V{{ current.version }}
            </el-tag>
            <div
                class="ont-tools"
                v-if="current && !editing">
                <el-button
                    v-if="canOperate(path, 'delete')"
                    @click="removing = true">
                    删除
                </el-button>
                <el-button
                    v-if="canOperate(path, 'update')"
                    type="primary"
                    @click="editing = true">
                    编辑
                </el-button>
            </div>
        </header>
        <el-alert
            v-if="error"
            type="error"
            :closable="false"
            :title="error">
            <el-button
                link
                @click="load">
                重新加载
            </el-button>
        </el-alert>
        <el-skeleton
            v-else-if="loading"
            animated />
        <action-editor
            v-else-if="editing"
            :action="current"
            @close="cancel"
            @saved="saved"
            @busy="busy = $event" />
        <el-tabs
            v-else-if="current"
            v-model="tab">
            <el-tab-pane
                name="overview"
                label="概述">
                <el-descriptions :column="1">
                    <el-descriptions-item label="API 名称">
                        {{ current.definition.code }}
                    </el-descriptions-item>
                    <el-descriptions-item label="说明">
                        {{ current.definition.description || '—' }}
                    </el-descriptions-item>
                    <el-descriptions-item label="状态">
                        {{ statuses[current.definition.status] }}
                    </el-descriptions-item>
                    <el-descriptions-item label="对象类型">
                        {{ current.typeName }}
                    </el-descriptions-item>
                    <el-descriptions-item label="规则">
                        {{ effects[current.definition.effect] }}
                    </el-descriptions-item>
                </el-descriptions>
                <ont-record-details :record="current" />
            </el-tab-pane>
            <el-tab-pane
                name="rules"
                label="规则与参数"
                lazy>
                <action-editor
                    :action="current"
                    view="rules" />
            </el-tab-pane>
            <el-tab-pane
                name="security"
                label="安全与提交条件"
                lazy>
                <action-editor
                    :action="current"
                    view="security" />
            </el-tab-pane>
            <el-tab-pane
                name="versions"
                label="版本"
                lazy>
                <el-pagination
                    layout="prev,pager,next"
                    :page-size="1"
                    :total="current.version"
                    :current-page="version?.version || current.version"
                    @current-change="loadVersion" />
                <el-alert
                    v-if="versionError"
                    :title="versionError"
                    type="error"
                    :closable="false">
                    <el-button
                        link
                        @click="loadVersion(requested)">
                        重试
                    </el-button>
                </el-alert>
                <el-skeleton
                    v-else-if="reading"
                    animated />
                <template v-else>
                    <h3>
                        {{ (version || current).definition.name }} · V{{
                            (version || current).version
                        }}
                    </h3>
                    <p>{{ (version || current).definition.description }}</p>
                    <ont-record-details :record="version || current" />
                    <action-editor
                        :key="version?.version"
                        :action="version || current"
                        view="version" />
                </template>
            </el-tab-pane>
            <el-tab-pane
                name="runs"
                label="动作历史"
                lazy>
                <action-history :action-id="current.id" />
            </el-tab-pane>
        </el-tabs>
        <ont-management-dialog
            v-if="removing && current"
            title="删除动作类型"
            :busy="busy"
            @close="removing = false">
            确认删除“{{ current.definition.name }}”？该动作将不再可用。
            <el-alert
                v-if="removeError"
                :title="removeError"
                type="error"
                :closable="false" />
            <template #footer>
                <el-button
                    :disabled="busy"
                    @click="removing = false">
                    取消
                </el-button>
                <el-button
                    :loading="busy"
                    type="danger"
                    @click="remove">
                    确认删除
                </el-button>
            </template>
        </ont-management-dialog>
    </section>
</template>
<script lang="ts" setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import {
    ElButton,
    ElSkeleton,
    ElAlert,
    ElTag,
    ElTabs,
    ElTabPane,
    ElDescriptions,
    ElDescriptionsItem,
    ElPagination,
} from 'element-plus'
import {
    OntManagementDialog,
    OntIcon,
    OntRecordDetails,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { statuses } from '../types/rules'
import { fetchAction, deleteAction, effects, path, type Action } from './api'
import ActionEditor from './action-editor.vue'
import ActionHistory from './action-history.vue'
const { id } = defineProps<{ id: string }>()
const emit = defineEmits<{ close: [] }>()
const { canOperate } = usePermissions()
const current = ref<Action>(),
    version = ref<Action>(),
    tab = ref('overview')
const editing = ref(!id),
    busy = ref(false),
    loading = ref(false),
    reading = ref(false),
    removing = ref(false)
const error = ref(''),
    versionError = ref(''),
    removeError = ref('')
let requested = 0,
    controller: AbortController | undefined
async function load() {
    if (!id) return
    controller?.abort()
    const request = (controller = new AbortController())
    loading.value = true
    error.value = ''
    try {
        const data = await fetchAction(id, 0, request.signal)
        if (!request.signal.aborted) current.value = data
    } catch (e) {
        if (!request.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (request === controller) loading.value = false
    }
}
async function loadVersion(release: number) {
    if (!current.value) return
    requested = release
    controller?.abort()
    const request = (controller = new AbortController())
    reading.value = true
    versionError.value = ''
    try {
        const data = await fetchAction(
            current.value.id,
            release,
            request.signal
        )
        if (!request.signal.aborted) version.value = data
    } catch (e) {
        if (!request.signal.aborted) versionError.value = failureMessage(e)
    } finally {
        if (request === controller) reading.value = false
    }
}
async function remove() {
    if (!current.value || busy.value) return
    busy.value = true
    removeError.value = ''
    try {
        await deleteAction(current.value)
        emit('close')
    } catch (e) {
        removeError.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
function cancel() {
    if (current.value) editing.value = false
    else emit('close')
}
function saved(action: Action) {
    controller?.abort()
    current.value = action
    editing.value = false
    tab.value = 'overview'
    version.value = undefined
    reading.value = false
    versionError.value = ''
}
onMounted(load)
onBeforeUnmount(() => controller?.abort())
</script>
<style scoped>
header,
.ont-tools {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
}
.ont-tools {
    margin-left: auto;
}
h2 {
    margin: 0;
    font-size: 19px;
    overflow-wrap: anywhere;
}
section {
    overflow-wrap: anywhere;
}
</style>
