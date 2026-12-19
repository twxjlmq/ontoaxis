<template>
    <section
        class="ont-report"
        aria-label="指标面板">
        <header>
            <strong>各用例通过率</strong>
            <small>相同评估集修订 · 每次迭代单独计入</small>
        </header>
        <div class="ont-legend">
            <span
                v-for="(run, index) in runs"
                :key="run.id">
                <i :data-series="index" />
                {{
                    index
                        ? runs.length > 2
                            ? '对照 ' + index
                            : '对照'
                        : '当前'
                }}
                · V{{ run.release }}
            </span>
        </div>
        <div class="ont-cases">
            <section
                v-for="number in numbers"
                :key="number"
                class="ont-case">
                <strong>用例 {{ number }}</strong>
                <div class="ont-stacks">
                    <div
                        v-for="(series, index) in stats.get(number)"
                        :key="series.run.id"
                        class="ont-series">
                        <template v-if="series.items.length">
                            <div class="ont-percentage">
                                <span
                                    :data-series="index"
                                    :style="{ width: series.percent + '%' }" />
                            </div>
                            <b>{{ series.percent }}%</b>
                            <small>
                                {{ series.passed }} /
                                {{ series.items.length }} 通过 ·
                                {{ series.latency }}
                            </small>
                            <div class="ont-iterations">
                                <button
                                    v-for="item in series.items"
                                    :key="item.iteration"
                                    type="button"
                                    :data-result="item.status"
                                    :aria-label="
                                        (index ? '对照' : '当前') +
                                        '用例 ' +
                                        number +
                                        ' 第 ' +
                                        item.iteration +
                                        ' 次 · ' +
                                        outcomes[
                                            item.status as keyof typeof outcomes
                                        ]
                                    "
                                    @click="emit('debug', series.run, item)">
                                    #{{ item.iteration }}
                                    {{
                                        outcomes[
                                            item.status as keyof typeof outcomes
                                        ]
                                    }}
                                </button>
                            </div>
                        </template>
                        <small v-else>本次未运行</small>
                    </div>
                </div>
            </section>
        </div>
        <small>
            耗时显示每条用例的最小值至最大值。点击任一迭代可调试该次调用。
        </small>
    </section>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { outcomes, type EvalRun, type EvalResult } from './eval-api'
const { runs } = defineProps<{ runs: EvalRun[] }>()
const emit = defineEmits<{ debug: [run: EvalRun, item: EvalResult] }>()
const numbers = computed(() =>
    [
        ...new Set(
            runs.flatMap((run) => run.results.map((row) => row.caseNumber ?? 0))
        ),
    ].sort((a, b) => a - b)
)
function summarize(run: EvalRun, number: number) {
    const items = run.results.filter((r) => r.caseNumber === number)
    const passed = items.filter((r) => r.status === 'PASSED').length
    const durations = items.map((r) => r.elapsedMs)
    const min = Math.min(...durations),
        max = Math.max(...durations)
    return {
        run,
        items,
        passed,
        percent: items.length
            ? Math.round((1000 * passed) / items.length) / 10
            : 0,
        latency: min === max ? min + ' ms' : min + '–' + max + ' ms',
    }
}
const stats = computed(
    () =>
        new Map(
            numbers.value.map((number) => [
                number,
                runs.map((run) => summarize(run, number)),
            ])
        )
)
</script>
<style scoped>
.ont-report {
    display: grid;
    gap: 14px;
    min-width: 0;
}
header,
.ont-legend,
.ont-legend span,
.ont-iterations {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
}
header {
    justify-content: space-between;
}
small {
    color: var(--el-text-color-regular);
}
.ont-legend {
    gap: 22px;
    font-size: 13px;
}
.ont-legend i,
.ont-percentage span {
    display: block;
    background: var(--el-color-primary);
    border-radius: 3px;
    height: 10px;
    width: 10px;
}
.ont-legend [data-series='1'],
.ont-percentage [data-series='1'] {
    background: var(--el-color-success);
}
.ont-legend [data-series='2'],
.ont-percentage [data-series='2'] {
    background: var(--el-color-warning);
}
.ont-legend [data-series='3'],
.ont-percentage [data-series='3'] {
    background: var(--el-color-info);
}
.ont-case {
    display: grid;
    grid-template-columns: 62px minmax(0, 1fr);
    gap: 10px;
    padding: 16px 0;
    border-top: 1px solid var(--el-border-color-lighter);
    font-size: 13px;
}
.ont-stacks {
    display: grid;
    gap: 12px;
}
.ont-series {
    display: grid;
    grid-template-columns: minmax(90px, 1fr) 58px 175px minmax(120px, auto);
    align-items: center;
    gap: 8px;
}
.ont-percentage {
    width: 100%;
    background: var(--el-fill-color);
    border-radius: 3px;
}
.ont-iterations {
    gap: 4px;
}
.ont-iterations button {
    background: var(--el-fill-color-light);
    color: var(--el-text-color-primary);
    border: 1px solid var(--el-border-color);
    border-radius: 4px;
    cursor: pointer;
    padding: 4px 7px;
    font: inherit;
}
.ont-iterations button:hover {
    border-color: var(--el-color-primary);
}
.ont-iterations button[data-result='PASSED'] {
    color: var(--el-color-success);
}
.ont-iterations button[data-result='ERROR'],
.ont-iterations button[data-result='FAILED'] {
    color: var(--el-color-danger);
}
@media (max-width: 1120px) {
    .ont-series {
        grid-template-columns: minmax(0, 1fr) 50px;
    }
    .ont-series small,
    .ont-iterations {
        grid-column: 1/-1;
    }
}
</style>
