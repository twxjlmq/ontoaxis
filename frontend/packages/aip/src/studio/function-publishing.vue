<template>
    <ont-management-dialog
        title="作为函数发布"
        :description="
            '发布版 V' +
            release +
            ' · 仅对该版本生效。停用后新的函数调用会被拒绝。'
        "
        :busy="loading || calling"
        width="min(94vw, 800px)"
        @close="emit('close')">
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                link
                :disabled="loading"
                @click="load()">
                重新加载
            </el-button>
        </el-alert>
        <el-skeleton
            v-if="loading"
            animated />
        <template v-else-if="config && definition">
            <header>
                <strong>{{ definition.name }}</strong>
                <el-tag :type="config.enabled ? 'success' : 'info'">
                    {{ config.enabled ? '已启用' : '未启用' }}
                </el-tag>
                <el-button
                    v-if="
                        canOperate(path, 'publish') &&
                        can('system:llm-provider:execute')
                    "
                    :disabled="calling || (!config.enabled && unsupported)"
                    @click="confirm = true">
                    {{ config.enabled ? '停用函数' : '启用函数' }}
                </el-button>
            </header>
            <p>
                输入为当前问题、已确认的历史问答和可见文本变量。输出为回答及其引用。
            </p>
            <p>可用变量 · {{ config.inputs.join('、') || '无' }}</p>
            <p>
                模型 · {{ definition.model }}（提供商版本 V{{
                    definition.providerVersion
                }}）
            </p>
            <p>固定知识 · {{ definition.references.length }} 条</p>
            <el-button
                v-for="r in definition.references"
                :key="r.id"
                link
                type="primary"
                @click="citation(r.id, r.release)">
                {{ titles[r.id] || '查看知识' }} · V{{ r.release }}
            </el-button>
            <p
                v-for="v in definition.variables.filter(
                    (v) => v.visible && v.kind === 'OBJECT_SET'
                )"
                :key="v.name">
                检索集合 · {{ v.name }} V{{ v.setVersion }}
            </p>
            <p v-if="definition.tools.length">
                允许的工具 ·
                {{ definition.tools.map((t) => t.name).join('、') }}
            </p>
            <el-alert
                v-if="unsupported"
                title="带动作建议或状态更新工具的版本不能作为函数发布。"
                type="warning"
                :closable="false" />
            <div
                v-else-if="
                    config.enabled &&
                    canOperate(path, 'execute') &&
                    can('system:llm-provider:execute')
                "
                class="ont-call">
                <agent-conversation
                    as-function
                    :id="id"
                    :release="release"
                    :definition="definition"
                    :titles="titles"
                    :disabled="false"
                    @citation="citation"
                    @running="calling = $event" />
            </div>
        </template>
        <template #footer>
            <el-button
                :disabled="loading || calling"
                @click="emit('close')">
                关闭
            </el-button>
        </template>
    </ont-management-dialog>
    <ont-confirm-dialog
        v-if="confirm && config"
        :title="config.enabled ? '停用函数' : '启用函数'"
        :message="
            '确认' +
            (config.enabled ? '停用' : '启用') +
            '发布版 V' +
            release +
            ' 的函数调用吗？'
        "
        :confirm-icon="config.enabled ? 'lucide:pause' : 'lucide:play'"
        confirm-text="确定"
        @close="confirm = false"
        @confirm="toggle" />
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef, watch } from 'vue'
import { ElAlert, ElButton, ElSkeleton, ElTag } from 'element-plus'
import {
    OntConfirmDialog,
    OntManagementDialog,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { path, readPublished, type Definition } from './api'
import { functionStatus } from './run-api'
import { useSourceTitles } from './use-source-titles'
import AgentConversation from './agent-conversation.vue'
const { id, release } = defineProps<{ id: string; release: number }>()
const emit = defineEmits<{
    close: []
    citation: [id: string, release: number, page?: number]
    busy: [value: boolean]
}>()
function citation(id: string, release: number, page?: number) {
    emit('citation', id, release, page)
}
const { canOperate, can } = usePermissions()
const loading = ref(false),
    calling = ref(false),
    error = ref(''),
    confirm = ref(false)
const definition = shallowRef<Definition>(),
    config = shallowRef<Awaited<ReturnType<typeof functionStatus>>>()
const unsupported = computed(() =>
    definition.value?.tools.some(
        (t) => t.kind === 'STATE' || t.kind === 'ACTION'
    )
)
const controller = new AbortController()
const titles = useSourceTitles(() => definition.value?.references ?? [])
watch(
    () => loading.value || calling.value,
    (v) => emit('busy', v)
)
function toggle() {
    confirm.value = false
    if (config.value && canOperate(path, 'publish'))
        void load(!config.value.enabled)
}
async function load(enabled?: boolean) {
    if (loading.value || calling.value) return
    error.value = ''
    loading.value = true
    try {
        if (!definition.value)
            definition.value = await readPublished(
                id,
                release,
                controller.signal
            )
        config.value = await functionStatus(
            id,
            release,
            controller.signal,
            enabled
        )
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
onScopeDispose(() => controller.abort())
void load()
</script>
<style scoped>
header {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
}
header strong {
    margin-right: auto;
}
.ont-call {
    display: flex;
    height: clamp(400px, 55vh, 640px);
    background: var(--el-fill-color-lighter);
}
</style>
