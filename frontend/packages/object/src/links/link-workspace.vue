<template>
    <section class="ont-link-workspace">
        <header>
            <el-button
                text
                :disabled="busy"
                aria-label="返回关联类型"
                @click="leave">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <ont-icon name="lucide:link" />
            <h2>
                {{
                    type?.definition.code || (id ? '关联类型' : '新建关联类型')
                }}
            </h2>
            <el-tag v-if="type">V{{ type.version }}</el-tag>
            <el-dropdown
                v-if="type && !edit && canOperate(path, 'delete')"
                trigger="click"
                @command="deleting = true">
                <el-button
                    text
                    aria-label="更多操作">
                    <ont-icon name="lucide:ellipsis" />
                </el-button>
                <template #dropdown>
                    <el-dropdown-menu>
                        <el-dropdown-item command="delete">
                            删除关联类型
                        </el-dropdown-item>
                    </el-dropdown-menu>
                </template>
            </el-dropdown>
            <el-button
                v-if="type && !edit && !deleting && canOperate(path, 'update')"
                type="primary"
                @click="edit = true">
                编辑
            </el-button>
        </header>
        <el-alert
            v-if="error"
            :closable="false"
            type="error"
            :title="error">
            <el-button
                v-if="!type"
                link
                @click="load">
                重新加载
            </el-button>
        </el-alert>
        <link-editor
            v-if="edit"
            :type="type"
            @busy="busy = $event"
            @saved="saved"
            @cancel="discard" />
        <el-skeleton
            v-else-if="!type && !error"
            animated />
        <template v-else-if="type">
            <div class="ont-relationship">
                <strong>{{ type.sourceTypeName }}</strong>
                <div>
                    <b>{{ type.definition.forwardName }} →</b>
                    <el-tag>
                        {{ cardinalities[type.definition.cardinality] }}
                    </el-tag>
                    <b>← {{ type.definition.reverseName }}</b>
                </div>
                <strong>{{ type.targetTypeName }}</strong>
            </div>
            <el-alert
                v-if="deleting"
                type="warning"
                :closable="false"
                title="已暂存删除，保存后生效。请确认不再需要此关联类型。">
                <el-button
                    :disabled="busy"
                    @click="deleting = false">
                    放弃删除
                </el-button>
                <el-button
                    :loading="busy"
                    type="danger"
                    @click="remove">
                    确认删除并保存
                </el-button>
            </el-alert>
            <el-tabs
                v-else
                v-model="tab">
                <el-tab-pane
                    label="概述"
                    name="overview">
                    <el-descriptions :column="1">
                        <el-descriptions-item label="说明">
                            {{ type.definition.description || '—' }}
                        </el-descriptions-item>
                    </el-descriptions>
                    <ont-record-details :record="type" />
                </el-tab-pane>
                <el-tab-pane
                    label="数据来源"
                    name="source">
                    <link-editor
                        v-if="tab === 'source'"
                        :type="type"
                        readonly />
                </el-tab-pane>
                <el-tab-pane
                    label="关联实例"
                    name="instances">
                    <link-instances
                        v-if="tab === 'instances'"
                        :type-id="type.id" />
                </el-tab-pane>
                <el-tab-pane
                    label="同步"
                    name="sync">
                    <link-sync
                        v-if="tab === 'sync'"
                        :type="type" />
                </el-tab-pane>
            </el-tabs>
        </template>
        <ont-management-dialog
            v-if="leaving"
            title="放弃未保存的更改？"
            width="min(94vw,440px)"
            @close="leaving = false">
            返回后将丢弃本次更改。
            <template #footer>
                <el-button @click="leaving = false">取消</el-button>
                <el-button
                    type="danger"
                    @click="emit('close')">
                    放弃更改
                </el-button>
            </template>
        </ont-management-dialog>
    </section>
</template>
<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount } from 'vue'
import {
    ElAlert,
    ElButton,
    ElDescriptions,
    ElDescriptionsItem,
    ElDropdown,
    ElDropdownItem,
    ElDropdownMenu,
    ElSkeleton,
    ElTag,
    ElTabs,
    ElTabPane,
} from 'element-plus'
import {
    OntIcon,
    OntManagementDialog,
    OntRecordDetails,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    path,
    fetchLink,
    removeLink,
    cardinalities,
    type LinkType,
} from './api'
import LinkEditor from './link-editor.vue'
import LinkInstances from './link-instances.vue'
import LinkSync from './link-sync.vue'
const { id } = defineProps<{ id: string }>()
const emit = defineEmits<{ close: [] }>()
const { canOperate } = usePermissions()
const type = ref<LinkType>(),
    tab = ref('overview'),
    edit = ref(!id),
    deleting = ref(false),
    leaving = ref(false),
    busy = ref(false),
    error = ref('')
const controller = new AbortController()
async function load() {
    error.value = ''
    try {
        type.value = await fetchLink(id, 0, controller.signal)
    } catch (e) {
        error.value = failureMessage(e)
    }
}
function leave() {
    if (edit.value || deleting.value) leaving.value = true
    else emit('close')
}
function discard() {
    if (!type.value) emit('close')
    else edit.value = false
}
function saved(value: LinkType) {
    type.value = value
    tab.value = 'overview'
    edit.value = false
}
async function remove() {
    if (!type.value || busy.value) return
    busy.value = true
    try {
        await removeLink(type.value)
        emit('close')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(() => {
    if (id) void load()
})
onBeforeUnmount(() => controller.abort())
</script>
<style scoped>
.ont-link-workspace {
    padding: 20px 24px;
    background: var(--el-bg-color);
    overflow: auto;
    height: 100%;
    box-sizing: border-box;
    min-width: 0;
}
header,
.ont-relationship,
.ont-relationship div {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
}
h2 {
    margin: 0 auto 0 0;
    font-size: 18px;
    overflow-wrap: anywhere;
}
.ont-relationship {
    padding: 28px 12px;
    justify-content: center;
    gap: 24px;
    background: var(--el-fill-color-lighter);
    border-radius: var(--el-border-radius-base);
    margin: 18px 0;
    overflow-wrap: anywhere;
}
.ont-relationship div {
    flex-direction: column;
    font-size: 13px;
    color: var(--el-text-color-secondary);
}
.ont-relationship strong {
    padding: 14px 22px;
    border: 1px solid var(--el-border-color);
    background: var(--el-bg-color);
    border-radius: var(--el-border-radius-base);
    max-width: 30%;
}
@media (max-width: 680px) {
    .ont-link-workspace {
        padding: 12px;
    }
    .ont-relationship {
        gap: 6px;
    }
    .ont-relationship strong {
        padding: 8px;
    }
}
</style>
