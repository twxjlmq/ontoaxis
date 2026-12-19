<template>
    <el-form
        label-position="top"
        :disabled="disabled"
        @submit.prevent>
        <el-form-item
            label="助手名称"
            required>
            <el-input
                v-model="draft.name"
                maxlength="128"
                placeholder="输入助手名称" />
        </el-form-item>
        <el-form-item label="头像">
            <el-input
                v-model="draft.avatar"
                maxlength="32"
                placeholder="输入表情符号" />
        </el-form-item>
        <el-form-item label="说明">
            <el-input
                type="textarea"
                v-model="draft.description"
                maxlength="1000"
                placeholder="描述助手的用途" />
        </el-form-item>
        <el-form-item label="输入提示">
            <el-input
                v-model="draft.placeholder"
                maxlength="300"
                placeholder="显示在消息输入框中的提示" />
        </el-form-item>
        <strong>起始问题</strong>
        <div
            class="ont-prompt"
            v-for="(key, i) in keys"
            :key="key">
            <el-input
                v-model="draft.starters[i]"
                :aria-label="'起始问题 ' + (i + 1)"
                placeholder="输入示例问题"
                maxlength="500" />
            <el-button
                text
                :aria-label="'移除问题 ' + (i + 1)"
                @click="remove(i)">
                <ont-icon name="lucide:circle-minus" />
            </el-button>
        </div>
        <div class="ont-prompt">
            <el-button
                :disabled="keys.length >= 10"
                @click="add">
                <template #icon><ont-icon name="lucide:plus" /></template>
                添加起始问题
            </el-button>
            <small>{{ keys.length }} / 10</small>
        </div>
    </el-form>
</template>
<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElForm, ElFormItem, ElButton, ElInput } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import type { Definition } from './api'
defineProps<{ disabled: boolean }>()
const draft = defineModel<Definition>({ required: true })
const keys = ref<string[]>([])
watch(draft, (d) => (keys.value = d.starters.map(() => crypto.randomUUID())), {
    immediate: true,
})
function add() {
    keys.value.push(crypto.randomUUID())
    draft.value.starters.push('')
}
function remove(i: number) {
    keys.value.splice(i, 1)
    draft.value.starters.splice(i, 1)
}
</script>
<style scoped>
.ont-prompt {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-top: 10px;
    gap: 8px;
}
small {
    color: var(--el-text-color-secondary);
}
</style>
