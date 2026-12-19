<template>
    <div class="ont-exploration">
        <header>
            <ont-icon
                :name="type.icon || 'lucide:box'"
                :style="{ color: type.color }" />
            <h2>{{ type.name }}</h2>
            <el-tag
                v-if="detail"
                type="info"
                effect="plain">
                V{{ detail.release }}
            </el-tag>
            <div class="ont-actions">
                <action-menu
                    v-if="
                        detail &&
                        (!detail.protectedType ||
                            detail.operations.length > 0) &&
                        active === 'results' &&
                        canOperate(actionPath, 'execute')
                    "
                    :type-id="type.id"
                    :model="detail.definition"
                    :policy="detail"
                    @changed="changed" />
                <el-button
                    v-if="
                        detail?.definition.datasetId &&
                        !detail.protectedType &&
                        can('object:sync:read')
                    "
                    @click="sync = true">
                    <template #icon>
                        <ont-icon name="lucide:refresh-cw" />
                    </template>
                    对象同步
                </el-button>
            </div>
        </header>
        <p v-if="type.description">{{ type.description }}</p>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                link
                type="primary"
                @click="load">
                重新加载
            </el-button>
        </el-alert>
        <el-skeleton
            v-else-if="!detail"
            animated />
        <el-tabs
            v-else
            v-model="active"
            @tab-remove="close">
            <el-tab-pane
                label="结果"
                name="results">
                <object-results
                    :type-id="type.id"
                    :definition="detail.definition"
                    :refresh="generation"
                    :searchable="detail.searchable"
                    :masked="detail.masked"
                    @open="open" />
            </el-tab-pane>
            <el-tab-pane
                v-if="selection"
                name="object"
                closable>
                <template #label>
                    <span class="ont-tab-title">
                        {{ selection.title || selection.businessKey }}
                    </span>
                </template>
                <object-view
                    :key="selection.id + ':' + generation"
                    :type-id="type.id"
                    :schema="detail"
                    :id="selection.id"
                    @changed="changed" />
            </el-tab-pane>
        </el-tabs>
        <ont-management-dialog
            v-if="sync && detail && can('object:sync:read')"
            :title="type.name + ' · 对象同步'"
            width="min(96vw, 1080px)"
            @close="finish">
            <sync-panel :detail="detail" />
            <template #footer>
                <el-button @click="finish">关闭</el-button>
            </template>
        </ont-management-dialog>
    </div>
</template>
<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import {
    ElButton,
    ElSkeleton,
    ElAlert,
    ElTabPane,
    ElTabs,
    ElTag,
} from 'element-plus'
import { OntIcon, OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { type Summary } from '../types/api'
import { fetchSchema, type Instance } from './api'
import ObjectResults from './object-results.vue'
import ObjectView from './object-view.vue'
import ActionMenu from '../actions/action-menu.vue'
import { path as actionPath } from '../actions/api'
import SyncPanel from '../sync/sync-panel.vue'
const { type } = defineProps<{ type: Summary }>()
const { can, canOperate } = usePermissions()
const detail = ref<Awaited<ReturnType<typeof fetchSchema>>>(),
    error = ref(''),
    active = ref('results'),
    selection = ref<Instance>()
const sync = ref(false),
    generation = ref(0)
const controller = new AbortController()
async function load() {
    error.value = ''
    try {
        detail.value = await fetchSchema(type.id, 0, controller.signal)
    } catch (e) {
        error.value = failureMessage(e)
    }
}
function open(row: Instance) {
    selection.value = row
    active.value = 'object'
}
function close() {
    active.value = 'results'
    selection.value = undefined
}
function changed(effect: string) {
    if (effect === 'DELETE') close()
    generation.value++
}
function finish() {
    if (!sync.value) return
    sync.value = false
    generation.value++
}
onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>
<style scoped>
header {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    font-size: 22px;
}
h2 {
    font-size: 20px;
    margin: 0;
    overflow-wrap: anywhere;
}
p {
    font-size: 14px;
    color: var(--el-text-color-secondary);
    margin: 8px 0;
    overflow-wrap: anywhere;
}
.ont-actions {
    display: flex;
    gap: 8px;
    margin-left: auto;
}
.ont-tab-title {
    max-width: min(260px, 36vw);
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
}
</style>
