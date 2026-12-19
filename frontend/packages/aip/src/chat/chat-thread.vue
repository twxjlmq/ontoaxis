<template>
    <div
        ref="thread"
        class="ont-thread"
        role="log"
        aria-label="对话内容">
        <div
            v-if="!messages.length"
            class="ont-empty">
            <ont-icon name="lucide:messages-square" />
            <h3>有什么问题想了解？</h3>
            <p>{{ hint }}</p>
        </div>
        <article
            v-for="m in messages"
            :key="m.id">
            <template v-if="m.status === 'UNAVAILABLE'">
                <el-alert
                    type="warning"
                    :closable="false"
                    title="这轮对话暂时不可用，请确认来源和访问权限。" />
            </template>
            <template v-else>
                <p class="ont-question">{{ m.question }}</p>
                <div class="ont-author">
                    <ont-icon
                        :name="
                            m.status === 'MODEL'
                                ? 'lucide:bot'
                                : 'lucide:book-open'
                        " />
                    <strong>
                        {{ m.status === 'MODEL' ? m.model : '知识库检索' }}
                    </strong>
                    <small>{{ formatRecordTime(m.audit?.createTime) }}</small>
                </div>
                <p>{{ m.answer }}</p>
                <details
                    v-if="m.citations.length"
                    open>
                    <summary>引用来源 · {{ m.citations.length }}</summary>
                    <div
                        v-for="c in m.citations"
                        :key="c.id + '-' + c.release"
                        class="ont-citation">
                        <el-button
                            link
                            type="primary"
                            @click="emit('citation', c.id, c.release)">
                            {{ c.title }} · V{{ c.release }}
                            <ont-icon name="lucide:external-link" />
                        </el-button>
                        <small>{{ c.source }}</small>
                    </div>
                </details>
                <el-button
                    v-if="canPropose"
                    class="ont-propose"
                    text
                    bg
                    :disabled="busy"
                    @click="proposal = m">
                    <template #icon><ont-icon name="lucide:zap" /></template>
                    发起动作建议
                </el-button>
                <save-knowledge
                    kind="CHAT"
                    :source-id="m.id"
                    :title="m.question"
                    :busy="busy" />
            </template>
        </article>
        <p v-if="busy">正在处理本轮问题…</p>
        <action-suggestion
            v-if="proposal && canPropose"
            :session="session"
            :message="proposal"
            @close="proposal = undefined" />
    </div>
</template>
<script setup lang="ts">
import { ref, watch, nextTick, computed, shallowRef } from 'vue'
import { ElButton, ElAlert } from 'element-plus'
import { OntIcon, formatRecordTime, usePermissions } from '@ontoaxis/ui'
import { path, type Message } from './api'
import ActionSuggestion from '../tools/action-suggestion.vue'
import SaveKnowledge from '../tools/save-knowledge.vue'
const props = defineProps<{
    session: string
    version: number
    messages: Message[]
    hint: string
    busy: boolean
}>()
const emit = defineEmits<{ citation: [id: string, release: number] }>()
const thread = ref<HTMLElement>()
const { can, canOperate } = usePermissions()
const proposal = shallowRef<Message>()
const canPropose = computed(
    () =>
        canOperate(path, 'execute') &&
        [
            'object:action:read',
            'object:action:execute',
            'object:type:read',
            'object:instance:read',
            'object:link:read',
        ].every((key) => can(key))
)
watch(
    () => [props.session, props.version],
    () => {
        proposal.value = undefined
    }
)
watch(
    () => [props.messages, props.busy],
    async () => {
        await nextTick()
        if (thread.value) thread.value.scrollTop = thread.value.scrollHeight
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-thread {
    flex: 1;
    overflow: auto;
    padding: 4px clamp(12px, 4vw, 72px);
    min-height: 180px;
}
.ont-empty {
    display: grid;
    justify-items: center;
    align-content: center;
    min-height: 95%;
    text-align: center;
}
.ont-empty .el-icon {
    font-size: 34px;
    color: var(--el-color-primary);
}
article {
    max-width: 820px;
    margin: 20px auto 32px;
    line-height: 1.65;
    overflow-wrap: anywhere;
}
p {
    white-space: pre-wrap;
    margin: 8px 0;
}
.ont-question {
    width: fit-content;
    max-width: 90%;
    padding: 10px 16px;
    margin: 0 0 18px auto;
    background: var(--el-color-primary-light-9);
    border-radius: var(--el-border-radius-base);
}
.ont-author {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
}
small,
.ont-empty p {
    color: var(--el-text-color-secondary);
}
summary {
    cursor: pointer;
    font-size: var(--el-font-size-small);
}
.ont-citation {
    display: grid;
    justify-items: start;
    margin-top: 6px;
    padding: 8px 12px;
    background: var(--el-fill-color-lighter);
    border-left: 2px solid var(--el-color-primary);
}
.ont-citation .el-button {
    white-space: normal;
    line-height: 1.5;
    text-align: left;
}
.ont-propose {
    margin-top: 12px;
}
</style>
