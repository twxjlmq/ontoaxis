<template>
    <div>
        <el-tag :type="tone(result)">
            {{ outcomes[result.status as keyof typeof outcomes] }}
        </el-tag>
        <small>
            {{ result.elapsedMs }} ms · {{ result.modelCalls }} 次调用
        </small>
        <div class="ont-checks">
            <span
                v-if="result.status === 'ERROR'"
                class="ont-failed">
                {{ result.errorCode || '未完成检查' }}
            </span>
            <template v-else>
                <span
                    v-for="check in evaluationChecks(result, item)"
                    :key="check.label"
                    :class="{ 'ont-failed': !check.passed }">
                    {{ check.label }} {{ check.passed ? '✓' : '×' }}
                </span>
                <span v-if="result.score != null">实测 {{ result.score }}</span>
            </template>
        </div>
    </div>
</template>
<script setup lang="ts">
import { ElTag } from 'element-plus'
import {
    outcomes,
    type EvalCase,
    type LogicCase,
    type EvalResult,
} from './eval-api'
import { evaluationChecks } from './eval-case'
defineProps<{ result: EvalResult; item?: EvalCase | LogicCase }>()
function tone(result: EvalResult) {
    return result.status === 'PASSED'
        ? 'success'
        : result.status === 'FAILED'
          ? 'warning'
          : 'danger'
}
</script>
<style scoped>
small {
    margin-left: 8px;
    font-size: var(--el-font-size-small);
    color: var(--el-text-color-regular);
}
.ont-failed {
    color: var(--el-color-danger);
}
.ont-checks {
    display: flex;
    flex-wrap: wrap;
    gap: 2px 8px;
    font-size: var(--el-font-size-small);
}
</style>
