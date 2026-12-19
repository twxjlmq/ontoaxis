<template>
    <section aria-label="失败分析">
        <el-empty
            v-if="!failed.length"
            description="本次运行没有未通过或出错的迭代。" />
        <template v-else>
            <header>
                <strong>
                    当前运行 · {{ failed.length }} /
                    {{ rows.length }} 次执行需检查
                </strong>
                <small>按实测结果归类。同一次执行可能有多个未通过条件。</small>
            </header>
            <slot />
            <div class="ont-analysis-grid">
                <nav aria-label="失败类别">
                    <button
                        v-for="g in groups"
                        :key="g.name"
                        type="button"
                        :aria-pressed="group === g"
                        @click="chosen = g.name">
                        <span>{{ g.name }}</span>
                        <b>{{ g.entries.length }}</b>
                    </button>
                </nav>
                <article v-if="group">
                    <strong>{{ group.name }}</strong>
                    <p>{{ group.hint }}</p>
                    <div
                        class="ont-entry"
                        v-for="{ result, reason } in group.entries"
                        :key="result.caseNumber + '-' + result.iteration">
                        <div>
                            <b>
                                用例 {{ result.caseNumber }} · 第
                                {{ result.iteration }} 次
                            </b>
                            <p>{{ reason }}</p>
                            <small>
                                {{ result.elapsedMs }} ms ·
                                {{ result.modelCalls }} 次模型调用
                            </small>
                        </div>
                        <el-button
                            link
                            type="primary"
                            :aria-label="
                                '调试失败用例 ' +
                                result.caseNumber +
                                ' 第 ' +
                                result.iteration +
                                ' 次'
                            "
                            @click="emit('debug', result)">
                            {{ result.requestId ? '查看执行链路' : '查看记录' }}
                        </el-button>
                    </div>
                </article>
            </div>
        </template>
    </section>
</template>
<script setup lang="ts">
import { ref, computed } from 'vue'
import { ElButton, ElEmpty } from 'element-plus'
import { evaluationChecks } from './eval-case'
import type { EvalCase, LogicCase, EvalResult } from './eval-api'
const { rows } = defineProps<{
    rows: { item?: EvalCase | LogicCase; result: EvalResult }[]
}>()
const emit = defineEmits<{ debug: [result: EvalResult] }>()
const chosen = ref('')
const failed = computed(() =>
    rows.filter((row) => row.result.status !== 'PASSED')
)
type Group = {
    name: string
    hint: string
    entries: { result: EvalResult; reason: string }[]
}
function advice(name: string) {
    switch (name) {
        case '工具条件':
            return '展开执行链路，对照工具名称、顺序和禁止调用项，检查是否有漏调或重复调用。'
        case '引用条件':
            return '检查知识检索步骤、引用标识和 PDF 页码，核对引用是否来自指定文档。'
        case '大模型裁判':
            return '在评估器中核对裁判标准、参考答案和通过条件。裁判调用在被测函数或助手完成后进行。'
        case '自定义评估函数':
            return '检查评估函数版本、参数映射和数值阈值方向。'
        default:
            return '在评估器中核对预期和实测分数。若选择了中间参数，请确认目标步骤和匹配规则。'
    }
}
const groups = computed(() => {
    const values = new Map<string, Group>()
    function add(
        name: string,
        hint: string,
        result: EvalResult,
        reason: string
    ) {
        let g = values.get(name)
        if (!g) {
            g = { name, hint, entries: [] }
            values.set(name, g)
        }
        g.entries.push({ result, reason })
    }
    for (const { item, result } of failed.value) {
        if (result.status === 'ERROR') {
            add(
                '执行错误 · ' + (result.errorCode || '未知错误'),
                '先核对错误码和执行链路中失败的步骤。若被测调用成功，再检查评估器。',
                result,
                result.steps.length
                    ? '已记录步骤 · ' + result.steps.join(' → ')
                    : '本次执行未记录步骤。'
            )
            continue
        }
        const checks = evaluationChecks(result, item).filter(
            (check) => !check.passed
        )
        if (!checks.length) {
            add(
                '未通过 · 条件未保留',
                '只能根据当次运行记录核查，不能套用当前修订的条件。',
                result,
                item ? '未记录具体未通过项。' : '旧修订未保留用例内容。'
            )
            continue
        }
        for (const c of checks) {
            const reason = [
                c.title,
                c.score != null ? '实测 ' + c.score : '',
                item && 'inputs' in item && item.block
                    ? '步骤 ' + item.block
                    : '',
            ]
                .filter(Boolean)
                .join(' · ')
            add(c.label, advice(c.label), result, reason)
        }
    }
    return [...values.values()].sort(
        (a, b) => b.entries.length - a.entries.length
    )
})
const group = computed(
    () => groups.value.find((g) => g.name === chosen.value) ?? groups.value[0]
)
</script>
<style scoped>
header {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
    margin: 4px 0 12px;
}
.ont-analysis-grid {
    display: grid;
    grid-template-columns: minmax(168px, 27%) minmax(0, 1fr);
    gap: 16px;
}
nav button {
    display: flex;
    text-align: left;
    width: 100%;
    border: 0;
    gap: 8px;
    justify-content: space-between;
    padding: 10px 12px;
    font: inherit;
    cursor: pointer;
    border-radius: 4px;
    background: transparent;
    color: inherit;
    overflow-wrap: anywhere;
}
nav button:hover {
    background: var(--el-fill-color-light);
}
nav button[aria-pressed='true'] {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
}
article {
    padding: 12px;
    border: 1px solid var(--el-border-color-light);
    border-radius: 6px;
    overflow-wrap: anywhere;
}
p,
small {
    line-height: 1.6;
    margin: 6px 0;
    color: var(--el-text-color-regular);
}
.ont-entry {
    border-top: 1px solid var(--el-border-color-lighter);
    display: flex;
    justify-content: space-between;
    align-items: center;
    flex-wrap: wrap;
    padding: 10px 0;
    gap: 10px;
}
@media (max-width: 720px) {
    .ont-analysis-grid {
        grid-template-columns: minmax(0, 1fr);
    }
}
</style>
