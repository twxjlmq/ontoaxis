<template>
    <el-form-item
        v-if="
            !mapped &&
            item.matchMode !== 'NONE' &&
            !item.source?.expectedProperty
        "
        :label="expectedLabel"
        :required="!usesGrader(item)">
        <el-input
            v-model="item.expected"
            type="textarea"
            :maxlength="item.matchMode === 'REGEX' ? 256 : 1000"
            :disabled="disabled"
            :placeholder="
                item.matchMode === 'REGEX'
                    ? 'RE2 整串匹配，最多 256 个字符'
                    : '输入用于对比的预期文本'
            " />
    </el-form-item>
    <el-form-item label="文本评估器">
        <el-select
            v-model="item.matchMode"
            :disabled="disabled"
            @change="changeMode">
            <el-option
                v-for="(name, mode) in modes"
                :label="name"
                :value="mode"
                :key="mode" />
        </el-select>
    </el-form-item>
    <eval-grader
        v-if="usesGrader(item)"
        v-model="item"
        :disabled="disabled" />
    <el-form-item
        v-if="item.matchMode === 'EXACT'"
        label="匹配选项">
        <el-checkbox
            v-model="item.ignoreCase"
            :disabled="disabled">
            忽略大小写
        </el-checkbox>
        <el-checkbox
            v-model="item.ignoreWhitespace"
            :disabled="disabled">
            忽略空白
        </el-checkbox>
    </el-form-item>
    <el-form-item
        v-else-if="
            item.matchMode === 'LEVENSHTEIN' || item.matchMode === 'ROUGE1'
        "
        required
        :label="rouge ? 'ROUGE-1 F1 下限' : '编辑距离上限'">
        <el-input-number
            v-model="item.threshold"
            :min="0"
            :max="rouge ? 1 : 1000"
            :precision="rouge ? 3 : 0"
            :step="rouge ? 0.05 : 1"
            :disabled="disabled" />
    </el-form-item>
    <p
        v-else-if="item.matchMode === 'REGEX'"
        class="ont-form-note">
        按完整答复匹配，不支持反向引用和前后查找。
    </p>
    <p
        v-else-if="item.matchMode === 'CONTAINS'"
        class="ont-form-note">
        答复包含指定文字即通过文本检查，区分大小写。
    </p>
</template>
<script setup lang="ts">
import { usesGrader } from './eval-case'
import EvalGrader from './eval-grader.vue'
import { computed } from 'vue'
import {
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElCheckbox,
    ElSelect,
    ElOption,
} from 'element-plus'
import { type EvalCase, type LogicCase, matchModes } from './eval-api'
defineProps<{ disabled: boolean; mapped?: boolean }>()
const item = defineModel<EvalCase | LogicCase>({ required: true })
const modes = computed(() =>
    'question' in item.value
        ? matchModes
        : Object.fromEntries(
              Object.entries(matchModes).filter(([k]) => k !== 'NONE')
          )
)
const rouge = computed(() => item.value.matchMode === 'ROUGE1')
const expectedLabel = computed(() =>
    item.value.matchMode === 'REGEX'
        ? '预期正则表达式'
        : item.value.matchMode === 'CONTAINS'
          ? '预期包含的文本'
          : usesGrader(item.value)
            ? '参考答案（可选）'
            : '预期文本'
)
function changeMode() {
    delete item.value.grader
    item.value.threshold = usesGrader(item.value)
        ? undefined
        : rouge.value
          ? 0.8
          : 0
}
</script>
<style scoped>
.ont-form-note {
    align-self: center;
}
</style>
