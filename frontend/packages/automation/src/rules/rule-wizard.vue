<template>
    <div class="ont-wizard">
        <nav
            ref="navigation"
            aria-label="自动化配置">
            <el-steps
                :active="step"
                finish-status="success"
                simple>
                <el-step
                    v-for="title in titles"
                    :key="title"
                    :title="title" />
            </el-steps>
        </nav>
        <section
            class="ont-form"
            :inert="busy">
            <h3>{{ titles[step] }}</h3>
            <rule-condition
                ref="condition"
                v-if="step === 0"
                v-model="d"
                :refs="refs" />
            <rule-effects
                v-else-if="step === 1"
                v-model="d"
                :refs="refs" />
            <template v-else>
                <el-form
                    label-position="top"
                    @submit.prevent>
                    <el-form-item
                        label="自动化名称"
                        required>
                        <el-input
                            v-model="d.name"
                            placeholder="例如，通知负责人处理延期订单"
                            maxlength="100" />
                    </el-form-item>
                    <el-form-item label="说明">
                        <el-input
                            v-model="d.description"
                            type="textarea"
                            maxlength="1000"
                            placeholder="说明自动化的用途和影响" />
                    </el-form-item>
                </el-form>
                <rule-summary
                    :d="d"
                    :refs="refs" />
                <p>
                    执行身份 ·
                    {{
                        owner || '当前用户'
                    }}。保存后可预览并发布，已启用的版本在再次发布前保持不变。
                </p>
            </template>
            <el-alert
                v-if="issue"
                :title="issue"
                type="warning"
                :closable="false"
                show-icon />
        </section>
        <footer>
            <el-button
                :disabled="busy"
                @click="emit('cancel')">
                取消
            </el-button>
            <el-button
                v-if="step"
                :disabled="busy"
                @click="back">
                上一步
            </el-button>
            <el-button
                v-if="step < 2"
                type="primary"
                :disabled="busy"
                @click="next">
                下一步
            </el-button>
            <el-button
                v-else
                type="primary"
                :loading="busy"
                @click="save">
                保存草稿
            </el-button>
        </footer>
    </div>
</template>
<script lang="ts" setup>
import { ref, watch } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElInput,
    ElSteps,
    ElStep,
    ElAlert,
    ElButton,
} from 'element-plus'
import type { Definition } from './api'
import { conditionIssue, effectIssue, type References } from './rule-state'
import RuleCondition from './rule-condition.vue'
import RuleEffects from './rule-effects.vue'
import RuleSummary from './rule-summary.vue'
const { refs } = defineProps<{
    busy: boolean
    refs: References
    owner?: string
}>()
const emit = defineEmits<{ cancel: []; save: [] }>()
const d = defineModel<Definition>({ required: true })
const step = ref(0),
    issue = ref('')
const condition = ref<InstanceType<typeof RuleCondition>>()
const navigation = ref<HTMLElement>()
watch(step, () => navigation.value?.scrollIntoView({ block: 'start' }), {
    flush: 'post',
})
const titles = ['条件', '效果', '摘要']
watch([d, () => condition.value?.savedIssue], () => (issue.value = ''), {
    deep: true,
})
// 触发范围和上游绑定变动后，必须再次核对无人值守外发。
watch(
    () =>
        JSON.stringify({
            ...d.value,
            name: '',
            description: '',
            steps: d.value.steps.map((s) => ({
                ...s,
                agentConfirmed: undefined,
            })),
        }),
    () => {
        for (const s of d.value.steps)
            if (s.kind === 'AGENT') s.agentConfirmed = false
    }
)
function back() {
    step.value--
    issue.value = ''
}
function next() {
    issue.value =
        step.value === 0
            ? conditionIssue(d.value, refs) || condition.value?.savedIssue || ''
            : effectIssue(d.value, refs)
    if (!issue.value) step.value++
}
function save() {
    issue.value = d.value.name.trim()
        ? conditionIssue(d.value, refs) || effectIssue(d.value, refs)
        : '请填写自动化名称'
    if (!issue.value) emit('save')
}
</script>
<style scoped>
.ont-wizard {
    max-width: 1200px;
    margin: 0 auto;
}
.ont-form {
    padding: 4px clamp(12px, 4vw, 40px) 24px;
    background: var(--el-bg-color);
}
footer {
    display: flex;
    justify-content: flex-end;
    padding: 15px;
    position: sticky;
    z-index: 2;
    bottom: 0;
    background: var(--el-bg-color);
    border-top: 1px solid var(--el-border-color);
}
p {
    font-size: 13px;
    line-height: 1.65;
    color: var(--el-text-color-secondary);
}
</style>
