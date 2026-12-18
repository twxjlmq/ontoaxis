<template>
    <el-form-item
        label="审批顺序"
        required>
        <div class="ont-levels">
            <div
                class="ont-level"
                v-for="(subject, i) in subjects"
                :key="subject">
                <span>第 {{ i + 1 }} 级</span>
                <b>{{ names.get(subject) || subject }}</b>
                <el-button
                    text
                    circle
                    :disabled="!i"
                    :aria-label="'上移第 ' + (i + 1) + ' 级'"
                    @click="swap(i, i - 1)">
                    <ont-icon name="lucide:arrow-up" />
                </el-button>
                <el-button
                    text
                    circle
                    :disabled="i === subjects.length - 1"
                    :aria-label="'下移第 ' + (i + 1) + ' 级'"
                    @click="swap(i, i + 1)">
                    <ont-icon name="lucide:arrow-down" />
                </el-button>
                <el-button
                    text
                    circle
                    :aria-label="'移除第 ' + (i + 1) + ' 级'"
                    @click="subjects.splice(i, 1)">
                    <ont-icon name="lucide:x" />
                </el-button>
            </div>
            <el-select
                v-if="subjects.length < 10"
                :model-value="''"
                filterable
                remote
                :remote-method="search"
                :loading="loading"
                aria-label="添加审批人"
                placeholder="搜索并添加下一级审批人"
                @change="add">
                <el-option
                    v-for="user in data"
                    :key="user.subject"
                    :label="user.name + ' · ' + user.subject"
                    :value="user.subject"
                    :disabled="subjects.includes(user.subject)" />
            </el-select>
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                :closable="false">
                <el-button
                    link
                    @click="refresh">
                    重试
                </el-button>
            </el-alert>
            <small>
                按顺序逐级审批，全部通过后才继续。任一级拒绝将终止运行。
            </small>
        </div>
    </el-form-item>
</template>
<script setup lang="ts">
import { ref, watch, reactive } from 'vue'
import { ElFormItem, ElButton, ElSelect, ElOption, ElAlert } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { useQuery } from './use-query'
import { fetchReviewers } from './api'
const subjects = defineModel<string[]>({ required: true })
const query = ref('')
const { data, loading, error, refresh } = useQuery((signal) =>
    fetchReviewers(query.value, signal)
)
const names = reactive(new Map<string, string>())
watch(data, (users) =>
    users?.forEach((user) =>
        names.set(user.subject, user.name + ' · ' + user.subject)
    )
)
function search(q: string) {
    query.value = q
}
function add(subject: string) {
    if (!subjects.value.includes(subject) && subjects.value.length < 10)
        subjects.value.push(subject)
    query.value = ''
}
function swap(a: number, b: number) {
    const rows = subjects.value
    ;[rows[a], rows[b]] = [rows[b], rows[a]]
}
</script>
<style scoped>
.ont-levels {
    display: grid;
    width: 100%;
    gap: 8px;
    min-width: 0;
}
.ont-level {
    display: flex;
    align-items: center;
    gap: 6px;
    background: var(--el-fill-color-light);
    padding: 6px 10px;
    border-radius: var(--el-border-radius-base);
}
.ont-level .el-button {
    margin: 0;
}
b {
    flex: 1;
    overflow-wrap: anywhere;
    min-width: 0;
}
small,
span {
    color: var(--el-text-color-secondary);
}
</style>
