<template>
    <section class="ont-editor">
        <header>
            <el-button
                text
                aria-label="返回应用列表"
                :disabled="busy"
                @click="emit('close')">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <ont-icon name="lucide:panels-top-left" />
            <el-input
                v-if="writable && !preview"
                v-model="definition.name"
                class="ont-name"
                :disabled="busy"
                aria-label="应用名称"
                maxlength="100"
                placeholder="应用名称"
                @keydown.enter="saveAppDraft" />
            <strong v-else>{{ definition.name }}</strong>
            <el-tag type="info">
                {{
                    release
                        ? 'V' + release
                        : preview
                          ? '草稿预览'
                          : dirty
                            ? '未保存'
                            : '草稿'
                }}
            </el-tag>
            <nav>
                <el-button
                    v-if="preview"
                    @click="preview = false">
                    退出预览
                </el-button>
                <template v-else>
                    <el-button
                        v-if="!release && writable"
                        :disabled="busy || !dirty"
                        @click="saveAppDraft">
                        保存草稿
                    </el-button>
                    <el-button
                        v-if="current"
                        :disabled="busy"
                        @click="showVersions = true">
                        版本
                    </el-button>
                    <el-button
                        v-if="current?.release && canOperate(path, 'execute')"
                        :disabled="busy"
                        @click="
                            navigate(
                                '/workshop/run/' +
                                    encodeURIComponent(current.id)
                            )
                        ">
                        运行
                    </el-button>
                    <el-button
                        v-if="!release"
                        :disabled="busy"
                        @click="showPreview">
                        <template #icon>
                            <ont-icon name="lucide:play" />
                        </template>
                        预览
                    </el-button>
                    <el-button
                        v-else
                        :disabled="busy"
                        @click="loadAppVersion(0)">
                        返回草稿
                    </el-button>
                    <el-button
                        v-if="
                            canOperate(path, 'publish') &&
                            (!release || release !== current?.release)
                        "
                        :disabled="
                            busy ||
                            (!release &&
                                !dirty &&
                                !!current?.release &&
                                !current.changed)
                        "
                        type="primary"
                        @click="preparePublish">
                        {{ release ? '回退版本' : '发布' }}
                    </el-button>
                </template>
            </nav>
        </header>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            show-icon
            @close="error = ''" />
        <el-result
            v-if="id && !current && !busy"
            icon="warning"
            title="应用读取失败">
            <template #extra>
                <el-button @click="loadAppVersion(0)">重新加载</el-button>
            </template>
        </el-result>
        <el-skeleton
            v-else-if="id && !current"
            animated />
        <div
            v-else
            class="ont-editor-content"
            :inert="busy"
            :aria-busy="busy">
            <runtime-workspace
                v-if="preview"
                :definition="definition"
                :app-id="current?.id ?? ''"
                :unsaved="dirty || !current"
                :release="0"
                :version="current?.version ?? 0"
                :active-page="activePage"
                preview />
            <layout-builder
                v-else
                v-model="definition"
                v-model:page-id="activePage"
                :readonly="!writable"
                :summary="snapshot" />
        </div>
        <version-dialog
            v-if="showVersions && current"
            :current="current"
            :release="release"
            @close="showVersions = false"
            @open="openVersion" />
        <ont-confirm-dialog
            v-if="publishing"
            :title="release ? '回退版本' : '发布应用'"
            :message="
                release
                    ? '将 V' +
                      release +
                      ' 重新发布为新版本，当前草稿和业务数据保持不变。'
                    : dirty
                      ? '确认后将先保存草稿，再发布应用。'
                      : '发布后，运行入口将使用当前已保存的配置。'
            "
            :confirm-text="release ? '确认回退' : '确认发布'"
            confirm-icon="lucide:check"
            @confirm="publish"
            @close="publishing = false" />
        <ont-confirm-dialog
            v-if="discard"
            title="放弃更改"
            message="离开后将丢失尚未保存的配置。"
            confirm-text="放弃更改"
            confirm-icon="lucide:trash"
            @confirm="resolve(true)"
            @close="resolve(false)" />
    </section>
</template>
<script lang="ts" setup>
import { computed, onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
import {
    ElAlert,
    ElButton,
    ElInput,
    ElMessage,
    ElResult,
    ElSkeleton,
    ElTag,
} from 'element-plus'
import {
    OntConfirmDialog,
    OntIcon,
    useUnsavedChanges,
    usePermissions,
} from '@ontoaxis/ui'
import {
    fetchApp,
    saveApp,
    publishApp,
    message,
    path,
    type Summary,
    type Definition,
    type Detail,
} from './api'
import { validateDraft, validatePublish } from './layout'
import LayoutBuilder from './layout-builder.vue'
import VersionDialog from './version-dialog.vue'
import RuntimeWorkspace from '../runtime/workspace.vue'

const { id, initial, registerLeaveGuard } = defineProps<{
    id: string
    initial?: Definition
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
    navigate: (path: string) => void
}>()
const emit = defineEmits<{ close: []; saved: [id: string] }>()
const { canOperate } = usePermissions()
const definition = ref<Definition>(
    initial
        ? structuredClone(initial)
        : { name: '', description: '', pages: [], variables: [] }
)
const current = shallowRef<Summary>()
const snapshot = shallowRef<Summary>()
const activePage = ref(initial?.pages[0]?.id ?? '')
const saved = ref(''),
    release = ref(0),
    busy = ref(false),
    error = ref('')
const preview = ref(false),
    publishing = ref(false),
    showVersions = ref(false)
const controller = new AbortController()
const writable = computed(
    () =>
        !release.value && canOperate(path, current.value ? 'update' : 'create')
)
const dirty = computed(
    () =>
        writable.value &&
        (!id || !!current.value) &&
        JSON.stringify(definition.value) !== saved.value
)
onMounted(() => {
    if (id) void loadAppVersion(0)
})
onBeforeUnmount(() => controller.abort())
const { discard, resolve, canLeave } = useUnsavedChanges(
    dirty,
    busy,
    registerLeaveGuard
)
async function perform(job: () => Promise<void>) {
    if (busy.value) return false
    busy.value = true
    error.value = ''
    try {
        await job()
        return true
    } catch (e) {
        error.value = message(e)
        return false
    } finally {
        busy.value = false
    }
}
function applyAppDetail(item: Detail, version: number) {
    if (!version) current.value = item.summary
    snapshot.value = item.summary
    definition.value = item.definition
    release.value = version
    saved.value = JSON.stringify(item.definition)
    if (!item.definition.pages.some((p) => p.id === activePage.value))
        activePage.value = item.definition.pages[0]?.id ?? ''
}
function loadAppVersion(version: number) {
    return perform(async () => {
        const appDetail = await fetchApp(
            current.value?.id ?? id,
            version,
            controller.signal
        )
        return applyAppDetail(appDetail, version)
    })
}
async function openVersion(version: number) {
    showVersions.value = false
    if (version !== release.value && (await canLeave()))
        await loadAppVersion(version)
}
async function saveAppDraft() {
    if (!dirty.value) return !!current.value
    const problem = validateDraft(definition.value)
    if (problem) {
        error.value = problem
        return false
    }
    return perform(async () => {
        const item = await saveApp(definition.value, current.value)
        emit('saved', item.summary.id)
        applyAppDetail(item, 0)
        ElMessage.success('草稿已保存')
    })
}
function showPreview() {
    preview.value = true
}
function preparePublish() {
    error.value =
        validateDraft(definition.value) || validatePublish(definition.value)
    if (!error.value) publishing.value = true
}
async function publish() {
    publishing.value = false
    if (!release.value && !(await saveAppDraft())) return
    return perform(async () => {
        if (!current.value) return
        const published = await publishApp(current.value, release.value)
        applyAppDetail(published, 0)
        emit('saved', current.value.id)
        ElMessage.success('已发布 V' + current.value.release)
    })
}
</script>
<style scoped>
.ont-editor {
    height: 100%;
    display: flex;
    flex-direction: column;
    background: var(--el-bg-color);
    overflow: hidden;
}
header,
nav {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
}
header {
    padding: 8px 12px;
    border-bottom: 1px solid var(--el-border-color);
}
strong {
    max-width: 26ch;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
}
.ont-name {
    width: clamp(115px, 20vw, 260px);
}
nav {
    margin-left: auto;
}
nav .el-button {
    margin: 0;
}
.ont-editor-content {
    min-height: 0;
    flex: 1;
    overflow: auto;
}
@media (max-width: 650px) {
    nav {
        flex-wrap: nowrap;
        overflow: auto;
        width: 100%;
    }
}
</style>
