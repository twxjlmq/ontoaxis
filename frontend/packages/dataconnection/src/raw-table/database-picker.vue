<template>
    <el-select
        v-model="selected"
        value-key="id"
        :aria-label="forPull ? '选择数据源' : '筛选数据源'"
        :placeholder="forPull ? '请选择数据库来源' : '全部数据源'"
        :disabled="disabled"
        :loading="loading"
        :remote-method="search"
        filterable
        remote
        remote-show-suffix
        clearable>
        <template #label>{{ selected?.name }}</template>
        <el-option
            v-for="source in options"
            :key="source.id"
            :value="source"
            :label="source.name"
            :disabled="forPull && (!source.enabled || !source.connector)">
            {{ source.name }}{{ source.enabled ? '' : '（停用）' }}
        </el-option>
        <template #empty>
            <div class="selector-message">
                {{
                    loading
                        ? '正在读取数据源…'
                        : error ||
                          (keyword ? '无匹配的数据源' : '暂无数据库来源')
                }}
                <el-button
                    v-if="error"
                    link
                    type="primary"
                    @click="load(page)">
                    重试
                </el-button>
            </div>
        </template>
        <template
            v-if="total > 20"
            #footer>
            <el-pagination
                :current-page="page"
                :page-size="20"
                :total="total"
                :disabled="loading"
                layout="prev, slot, next"
                @current-change="load">
                第 {{ page }} / {{ Math.ceil(total / 20) }} 页
            </el-pagination>
        </template>
    </el-select>
</template>
<script lang="ts" setup>
import { onBeforeUnmount, ref } from 'vue'
import { ElButton, ElOption, ElPagination, ElSelect } from 'element-plus'
import { failureMessage } from '@ontoaxis/web'
import { fetchSourcePage, type TableSource } from '../source/api'

defineProps<{ forPull?: boolean; disabled?: boolean }>()
const selected = defineModel<TableSource>()
const options = ref<TableSource[]>([])
const loading = ref(false)
const keyword = ref('')
const error = ref('')
const page = ref(1)
const total = ref(0)
let request: AbortController | undefined

function search(value: string) {
    keyword.value = value.trim()
    void load(1)
}
async function load(target: number) {
    request?.abort()
    const current = (request = new AbortController())
    error.value = ''
    loading.value = true
    page.value = target
    try {
        const result = await fetchSourcePage(
            keyword.value,
            target,
            current.signal,
            true
        )
        if (current.signal.aborted) return
        options.value = result.items.map(
            ({ id, name, connector, enabled, version }) => ({
                id,
                name,
                connector,
                enabled,
                version,
            })
        )
        total.value = result.total
    } catch (reason) {
        if (current.signal.aborted) return
        options.value = []
        total.value = 0
        error.value = failureMessage(reason)
    } finally {
        if (current === request) loading.value = false
    }
}
onBeforeUnmount(() => request?.abort())
</script>
<style scoped>
.selector-message {
    padding: 10px 16px;
    color: var(--el-text-color-secondary);
    overflow-wrap: anywhere;
}
</style>
