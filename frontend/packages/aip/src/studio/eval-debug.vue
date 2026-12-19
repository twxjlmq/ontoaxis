<template>
    <ont-management-dialog
        title="调试测试用例"
        :description="
            (logic ? '函数 V' : '助手 V') +
            run.release +
            ' · 评估集 V' +
            run.version +
            ' · 用例 ' +
            result.caseNumber +
            ' · 第 ' +
            result.iteration +
            ' 次'
        "
        width="min(1220px, 97vw)"
        @close="emit('close')">
        <div class="ont-debug-header">
            <el-segmented
                v-model="section"
                :options="['执行链路', '测试函数', '评估器']" />
            <span>
                {{ outcomes[result.status as keyof typeof outcomes] }} ·
                {{ result.elapsedMs }} ms · {{ result.modelCalls }} 次模型调用
            </span>
        </div>
        <el-alert
            v-if="
                result.steps.includes('JUDGE') ||
                result.steps.includes('GRADER')
            "
            :type="result.status === 'ERROR' ? 'error' : 'info'"
            :closable="false"
            :title="
                (result.steps.includes('JUDGE') ? '模型裁判' : '评估函数') +
                (result.status === 'ERROR'
                    ? '执行异常 · ' + result.errorCode
                    : result.answerMatched
                      ? '判定通过'
                      : '判定未通过') +
                '。下方链路仅展示被测目标。'
            " />
        <el-alert
            v-else-if="result.status === 'ERROR'"
            type="error"
            :closable="false"
            :title="'执行错误 · ' + (result.errorCode || '未记录错误码')" />
        <div v-show="section === '执行链路'">
            <agent-trace
                :agent-id="agentId"
                :logic="logic"
                :request-id="result.requestId || ''" />
        </div>
        <div
            v-if="section !== '执行链路'"
            class="ont-check-details">
            <el-alert
                v-if="!item"
                type="info"
                :closable="false"
                title="旧修订未保留用例内容，仅展示当次运行记录。" />
            <template v-if="section === '测试函数'">
                <dl>
                    <template v-if="item && 'inputs' in item">
                        <dt>评估输出</dt>
                        <dd>{{ item.block || '最终输出' }}</dd>
                        <template
                            v-for="(input, name) in item.inputs"
                            :key="name">
                            <dt>{{ name }}</dt>
                            <dd>{{ input || '（空文本）' }}</dd>
                        </template>
                    </template>
                    <template v-else-if="item && !item.source">
                        <dt>输入问题</dt>
                        <dd>{{ item.question }}</dd>
                    </template>
                    <template v-if="item?.source">
                        <dt>样本映射</dt>
                        <dd><eval-source-note :source="item.source" /></dd>
                    </template>
                    <dt>输出</dt>
                    <dd>
                        运行记录不保存模型答复原文，请查看执行链路和评估器结果。
                    </dd>
                    <dt>步骤</dt>
                    <dd>{{ result.steps.join(' → ') || '无记录' }}</dd>
                    <dt>请求标识</dt>
                    <dd>{{ result.requestId || '无记录' }}</dd>
                </dl>
            </template>
            <template v-else>
                <section v-if="result.graderSpan">
                    <strong>
                        {{ result.graderSpan.name }} ·
                        {{ result.graderSpan.elapsedMs }} ms
                    </strong>
                    <p>输入参数 {{ result.graderSpan.inputs.join('、') }}</p>
                    <p>
                        {{
                            result.graderSpan.errorCode ||
                            result.graderSpan.output
                        }}
                    </p>
                    <p v-if="result.graderSpan.kind === 'JUDGE'">
                        输入 Token
                        {{ result.graderSpan.inputTokens ?? '未报告' }} · 输出
                        Token {{ result.graderSpan.outputTokens ?? '未报告' }}
                    </p>
                </section>
                <section
                    v-for="check in checks"
                    :key="check.title">
                    <strong>{{ check.title }}</strong>
                    <el-tag
                        :type="
                            result.status === 'ERROR'
                                ? 'info'
                                : check.passed
                                  ? 'success'
                                  : 'danger'
                        ">
                        {{
                            result.status === 'ERROR'
                                ? '未完成'
                                : check.passed
                                  ? '通过'
                                  : '未通过'
                        }}
                    </el-tag>
                    <p v-if="check.expected">{{ check.expected }}</p>
                    <p v-if="check.score != null">实测值 {{ check.score }}</p>
                </section>
            </template>
        </div>
        <template #footer>
            <el-button @click="emit('close')">返回运行结果</el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import EvalSourceNote from './eval-source-note.vue'
import { computed, ref } from 'vue'
import { ElAlert, ElButton, ElSegmented, ElTag } from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { evaluationChecks } from './eval-case'
import AgentTrace from './agent-trace.vue'
import {
    outcomes,
    type EvalCase,
    type LogicCase,
    type EvalRun,
    type EvalResult,
} from './eval-api'
const { agentId, run, item, result } = defineProps<{
    agentId: string
    run: EvalRun
    item?: EvalCase | LogicCase
    logic?: boolean
    result: EvalResult
}>()
const emit = defineEmits<{ close: [] }>()
const section = ref('执行链路')
const checks = computed(() => evaluationChecks(result, item))
</script>
<style scoped>
.ont-debug-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    flex-wrap: wrap;
    margin-bottom: 14px;
}
.ont-check-details {
    min-height: min(40dvh, 320px);
    overflow-wrap: anywhere;
    white-space: pre-wrap;
}
dl {
    display: grid;
    grid-template-columns: 90px minmax(0, 1fr);
    gap: 18px;
}
dd {
    margin: 0;
}
dt {
    color: var(--el-text-color-secondary);
}
section {
    padding: 14px 0;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
strong {
    margin-right: 12px;
}
p {
    margin: 8px 0 0;
}
</style>
