<template>
    <el-select
        v-model="clientId"
        filterable
        remote
        clearable
        aria-label="Keycloak 客户端标识"
        placeholder="搜索 Keycloak Client ID"
        :remote-method="search"
        :loading="loading">
        <template #empty>
            <p class="client-message">{{ empty }}</p>
        </template>
        <el-option
            v-for="id in ids"
            :key="id"
            :label="id"
            :value="id" />
        <template
            v-if="hasMore || failed"
            #footer>
            <el-button
                link
                type="primary"
                :disabled="loading"
                @mousedown.prevent
                @click.stop="load">
                {{ failed ? '重试' : '加载更多客户端' }}
            </el-button>
        </template>
    </el-select>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import { ElSelect, ElOption, ElButton } from 'element-plus'
import { fetchMachineClients } from './api'
const clientId = defineModel<string>({ required: true })
const ids = ref<string[]>([])
const loading = ref(false),
    failed = ref(false),
    hasMore = ref(false)
const empty = computed(() =>
    failed.value
        ? '读取客户端失败，请检查目录配置和查看权限'
        : hasMore.value
          ? '本页没有可登记的客户端，请加载更多'
          : '没有匹配的可登记客户端'
)
let requestId = 0,
    query = '',
    page = 1
function search(value: string) {
    query = value.trim()
    page = 1
    ids.value = []
    hasMore.value = false
    void load()
}
async function load() {
    const id = ++requestId
    loading.value = true
    failed.value = false
    try {
        const result = await fetchMachineClients(query, page)
        if (id !== requestId) return
        ids.value = [...new Set([...ids.value, ...result.clientIds])]
        hasMore.value = result.hasMore
        page++
    } catch {
        if (id === requestId) failed.value = true
    } finally {
        if (id === requestId) loading.value = false
    }
}
</script>
<style scoped>
.client-message {
    margin: 0;
    padding: 10px;
    color: var(--el-text-color-secondary);
    text-align: center;
}
</style>
