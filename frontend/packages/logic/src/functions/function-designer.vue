<template>
    <section class="ont-designer">
        <header>
            <el-button
                text
                circle
                aria-label="返回函数"
                :disabled="busy"
                @click="emit('close')">
                <ont-icon name="lucide:arrow-left" />
            </el-button>
            <ont-icon name="lucide:square-function" />
            <h2>{{ draft.name || '新建函数' }}</h2>
            <el-button
                v-if="current"
                text
                :disabled="busy"
                @click="settings = true">
                函数详情
            </el-button>
            <small v-if="dirty">未保存</small>
            <div class="ont-actions">
                <el-select
                    v-if="latestRelease"
                    :model-value="release"
                    aria-label="查看版本"
                    :disabled="busy"
                    class="ont-version"
                    @change="openVersion($event)">
                    <el-option
                        :value="0"
                        label="当前草稿" />
                    <el-option
                        v-for="v in latestRelease"
                        :key="v"
                        :value="latestRelease - v + 1"
                        :label="'已发布 V' + (latestRelease - v + 1)" />
                </el-select>
                <el-button
                    v-if="current"
                    :disabled="busy"
                    @click="history = true">
                    <template #icon>
                        <ont-icon name="lucide:history" />
                    </template>
                    运行历史
                </el-button>
                <el-button
                    v-if="current && editable"
                    :disabled="busy || !dirty"
                    @click="save">
                    保存草稿
                </el-button>
                <el-button
                    v-if="current && !release && canOperate(path, 'publish')"
                    type="primary"
                    :disabled="busy || dirty || !current.changed"
                    :title="dirty ? '请先保存草稿' : '发布函数'"
                    @click="publishing = true">
                    发布
                </el-button>
            </div>
        </header>
        <el-alert
            v-if="error && !settings"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                v-if="!current"
                link
                @click="load(0)">
                重新加载
            </el-button>
            <el-button
                v-else
                link
                @click="history = true">
                查看运行历史
            </el-button>
        </el-alert>
        <el-skeleton
            v-if="!current && busy"
            animated />
        <div
            v-if="current"
            class="ont-columns"
            :inert="busy">
            <block-editor
                v-model="draft"
                v-model:inputs="inputs"
                :editable="editable" />
            <step-debugger
                :definition="draft"
                :result="result" />
            <run-panel
                :key="release"
                v-model="draft"
                v-model:inputs="inputs"
                :result="result"
                :release="release"
                :editable="editable"
                :busy="busy"
                @run="evaluateFunction" />
        </div>
        <function-settings
            v-if="settings"
            :definition="draft"
            :current="current"
            :release="release"
            :editable="editable"
            :busy="busy"
            :error="error"
            @submit="configure"
            @close="cancelSettings" />
        <run-history
            v-if="history && current"
            :id="current.id"
            @close="history = false" />
        <ont-confirm-dialog
            v-if="publishing && current"
            title="发布函数"
            :message="
                '发布 V' +
                (current.release + 1) +
                ' 前将校验全部步骤并运行已定义的单元测试。发布后该版本不可修改。'
            "
            confirm-icon="lucide:upload"
            confirm-text="确认发布"
            @close="publishing = false"
            @confirm="confirmPublish" />
        <ont-confirm-dialog
            v-if="discard"
            title="放弃更改"
            message="尚有未保存的更改，确定放弃吗？"
            confirm-icon="lucide:trash-2"
            confirm-text="放弃更改"
            @close="resolve(false)"
            @confirm="resolve(true)" />
    </section>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import { ElAlert, ElButton, ElSkeleton, ElSelect, ElOption } from 'element-plus'
import {
    OntIcon,
    OntConfirmDialog,
    useUnsavedChanges,
    usePermissions,
} from '@ontoaxis/ui'
import { path, type Definition } from './api'
import { useFunction } from './use-function'
import RunHistory from './run-history.vue'
import RunPanel from './run-panel.vue'
import BlockEditor from './block-editor.vue'
import StepDebugger from './step-debugger.vue'
import FunctionSettings from './function-settings.vue'
const { id, registerLeaveGuard } = defineProps<{
    id: string
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const emit = defineEmits<{ close: []; saved: [id: string] }>()
const { canOperate } = usePermissions()
const {
    current,
    draft,
    inputs,
    release,
    latestRelease,
    busy,
    error,
    result,
    dirty,
    load,
    evaluateFunction,
    save,
    publish,
} = useFunction(id, (savedId) => emit('saved', savedId))
const editable = computed(
    () =>
        !release.value && canOperate(path, current.value ? 'update' : 'create')
)
const settings = ref(!id),
    history = ref(false),
    publishing = ref(false)
const { discard, resolve, canLeave } = useUnsavedChanges(
    dirty,
    busy,
    registerLeaveGuard
)
async function openVersion(version: number) {
    if (await canLeave()) void load(version)
}
function confirmPublish() {
    publishing.value = false
    void publish()
}
function cancelSettings() {
    if (!current.value) emit('close')
    else settings.value = false
}
async function configure(definition: Definition) {
    draft.value = definition
    if (!current.value) await save()
    if (current.value) settings.value = false
}
</script>
<style scoped>
.ont-designer {
    height: 100%;
    box-sizing: border-box;
    padding: 12px;
    display: flex;
    flex-direction: column;
    gap: 12px;
    container-type: inline-size;
}
header,
.ont-actions {
    display: flex;
    gap: 8px;
    align-items: center;
    flex-wrap: wrap;
}
.ont-actions {
    margin-left: auto;
}
.ont-version {
    width: 148px;
}
h2 {
    font-size: 17px;
    margin: 0;
    max-width: 28ch;
    text-overflow: ellipsis;
    white-space: nowrap;
    overflow: hidden;
}
small {
    color: var(--el-text-color-secondary);
}
.ont-columns {
    flex: 1;
    min-height: 0;
    display: grid;
    grid-template-columns: minmax(348px, 1.35fr) minmax(204px, 1fr) minmax(
            258px,
            1fr
        );
    gap: 12px;
    grid-template-rows: minmax(0, 1fr);
}
@container (max-width:855px) {
    .ont-columns {
        display: flex;
        flex-direction: column;
        overflow: auto;
    }
    .ont-columns > * {
        flex-shrink: 0;
    }
}
</style>
