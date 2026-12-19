<template>
    <section>
        <strong>单独确认裁判调用</strong>
        <p>
            每次评估将向以下裁判模型发送实际输出、参考答案及裁判标准，产生额外模型调用。
        </p>
        <article
            v-for="(item, i) in cases"
            :key="i">
            <strong>
                {{ item.grader?.model }} · 提供商
                {{ item.grader?.resourceId }} V{{ item.grader?.version }}
            </strong>
            <p>
                {{
                    'inputs' in item
                        ? item.name + ' · ' + (item.block || '最终输出')
                        : item.question
                }}
            </p>
            <p>裁判标准 · {{ item.grader?.rubric }}</p>
            <p>
                参考答案 ·
                {{
                    item.source?.expectedProperty
                        ? '对象属性 · ' + item.source.expectedProperty
                        : item.expected || '（空文本）'
                }}
            </p>
        </article>
        <el-checkbox v-model="confirmed">
            同意向裁判模型发送以上内容和实际输出
        </el-checkbox>
    </section>
</template>
<script setup lang="ts">
import { ElCheckbox } from 'element-plus'
import type { EvalCase, LogicCase } from './eval-api'
defineProps<{ cases: (EvalCase | LogicCase)[] }>()
const confirmed = defineModel<boolean>({ required: true })
</script>
<style scoped>
section {
    border-top: 1px solid var(--el-border-color);
    padding-top: 12px;
    line-height: 1.6;
    overflow-wrap: anywhere;
}
article {
    padding: 8px 12px;
    background: var(--el-fill-color-light);
    margin: 8px 0;
    white-space: pre-wrap;
}
p {
    margin: 4px 0;
}
.el-checkbox {
    white-space: normal;
    height: auto;
    min-height: 32px;
}
</style>
