<template>
    <header>
        <strong>资源范围 · {{ resources.length }} / 100</strong>
        <el-radio-group
            v-if="editable"
            v-model="manual"
            size="small"
            aria-label="添加资源方式">
            <el-radio-button :value="false">从目录选择</el-radio-button>
            <el-radio-button :value="true">按标识添加</el-radio-button>
        </el-radio-group>
    </header>
    <el-form
        v-if="editable"
        label-position="top"
        @submit.prevent="add">
        <el-form-item label="资源类型">
            <el-select
                v-model="kind"
                aria-label="资源类型">
                <el-option
                    v-for="(label, id) in kinds"
                    :key="id"
                    :value="id"
                    :label="label" />
            </el-select>
        </el-form-item>
        <template v-if="manual">
            <el-form-item label="资源标识">
                <el-input
                    v-model.trim="id"
                    aria-label="资源标识"
                    placeholder="粘贴资源 UUID"
                    maxlength="36" />
            </el-form-item>
            <el-form-item
                v-if="versioned"
                label="发布版本">
                <el-input-number
                    v-model="release"
                    :min="1"
                    :max="2147483647"
                    step-strictly
                    controls-position="right"
                    aria-label="发布版本" />
            </el-form-item>
        </template>
        <el-form-item
            v-else
            label="可访问资源">
            <el-select
                v-model="selected"
                filterable
                remote
                :remote-method="search"
                :loading="loading"
                placeholder="搜索名称或编码"
                aria-label="选择资源"
                no-data-text="本页暂无可选资源"
                @visible-change="open">
                <el-option
                    v-for="item in items"
                    :value="item.key"
                    :label="item.name"
                    :key="item.key"
                    :disabled="resources.includes(item.key)" />
                <template
                    v-if="total > size"
                    #footer>
                    <el-pagination
                        layout="prev,slot,next"
                        size="small"
                        :total="total"
                        :page-size="size"
                        :current-page="page"
                        @current-change="load">
                        {{ page }}
                    </el-pagination>
                </template>
            </el-select>
        </el-form-item>
        <el-button
            native-type="submit"
            :disabled="!canAdd">
            <template #icon><ont-icon name="lucide:plus" /></template>
            添加资源
        </el-button>
    </el-form>
    <el-alert
        v-if="!manual && error"
        :title="error"
        :closable="false"
        type="warning" />
    <el-alert
        v-if="!resources.length"
        title="尚未授权任何资源，应用无法读取数据。"
        :closable="false"
        type="warning" />
    <ul v-else>
        <li
            v-for="{ key, kind, id, label } in entries"
            :key="key">
            <el-tag effect="plain">{{ kind }}</el-tag>
            <span>{{ label }}</span>
            <small v-if="names[key]">{{ id }}</small>
            <el-button
                v-if="editable"
                link
                type="danger"
                aria-label="移除资源"
                @click="resources = resources.filter((v) => v !== key)">
                <ont-icon name="lucide:x" />
            </el-button>
        </li>
    </ul>
</template>
<script setup lang="ts">
import { computed, inject, onScopeDispose, ref, watch } from 'vue'
import {
    ElSelect,
    ElOption,
    ElForm,
    ElFormItem,
    ElTag,
    ElRadioGroup,
    ElRadioButton,
    ElInput,
    ElInputNumber,
    ElButton,
    ElAlert,
    ElPagination,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { mcpResourcesKey, type Kind } from './api'
defineProps<{ editable: boolean }>()
const resources = defineModel<string[]>({ required: true })
const kinds: Record<string, string> = {
    OBJECT: '对象类型',
    LINK: '关联类型',
    FUNCTION: 'Logic 函数',
    KNOWLEDGE: '知识词条',
}
const query = inject(mcpResourcesKey)
const kind = ref<Kind>('OBJECT'),
    manual = ref(false),
    id = ref(''),
    release = ref<number>(),
    selected = ref(''),
    names = ref<Record<string, string>>({})
const entries = computed(() =>
    resources.value.map((key) => {
        const [type, id, version] = key.split(':')
        return {
            key,
            id,
            kind: kinds[type],
            label: names.value[key] || (version ? id + ' · V' + version : id),
        }
    })
)
const loading = ref(false),
    error = ref(''),
    items = ref<{ key: string; name: string }[]>([]),
    page = ref(1),
    size = ref(20),
    total = ref(0)
const versioned = computed(
    () => kind.value === 'FUNCTION' || kind.value === 'KNOWLEDGE'
)
const key = computed(() =>
    manual.value
        ? kind.value +
          ':' +
          id.value.toLowerCase() +
          (versioned.value ? ':' + release.value : '')
        : selected.value
)
const canAdd = computed(
    () =>
        resources.value.length < 100 &&
        !resources.value.includes(key.value) &&
        (manual.value
            ? /^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/i.test(id.value) &&
              (!versioned.value || !!release.value)
            : !!selected.value &&
              items.value.some((row) => row.key === selected.value))
)
let request: AbortController | undefined
let keyword = ''
watch([kind, manual], reset)
function reset() {
    request?.abort()
    selected.value = ''
    keyword = ''
    error.value = ''
    id.value = ''
    release.value = undefined
    items.value = []
    total.value = 0
    loading.value = false
}
function add() {
    if (!canAdd.value) return
    const item = items.value.find((v) => v.key === key.value)
    if (item) names.value[key.value] = item.name
    resources.value = [...resources.value, key.value]
    reset()
}
function open(visible: boolean) {
    if (visible && !items.value.length) search('')
}
function search(q: string) {
    keyword = q.trim()
    void load(1)
}
async function load(p: number) {
    if (!query) return
    request?.abort()
    const { signal } = (request = new AbortController())
    error.value = ''
    loading.value = true
    try {
        const result = await query(kind.value, keyword, p, signal)
        if (signal.aborted) return
        page.value = p
        items.value = result.items
        total.value = result.total
        size.value = result.pageSize
    } catch (e) {
        if (!signal.aborted) {
            items.value = []
            error.value = failureMessage(e)
        }
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
onScopeDispose(() => request?.abort())
</script>
<style scoped>
header,
form,
li {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px;
}
header {
    justify-content: space-between;
    margin: 16px 0 12px;
}
form {
    align-items: flex-end;
    margin-bottom: 12px;
}
.el-form-item {
    margin: 0;
    flex: 1 1 130px;
}
.el-form-item:nth-child(2) {
    flex: 2 1 230px;
}
ul {
    padding: 0;
    margin: 0;
    max-height: 192px;
    overflow: auto;
}
li {
    padding: 8px 0;
    border-bottom: 1px solid var(--el-border-color-lighter);
    overflow-wrap: anywhere;
}
small {
    color: var(--el-text-color-secondary);
}
li button {
    margin-left: auto;
}
</style>
