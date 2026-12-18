<template>
    <ont-management-dialog
        title="新建应用"
        width="min(94vw, 720px)"
        @close="emit('close')">
        <div
            class="ont-templates"
            role="group"
            aria-label="选择起点">
            <button
                v-for="item in options"
                :key="item.kind"
                type="button"
                :aria-pressed="kind === item.kind"
                @click="kind = item.kind">
                <span
                    class="ont-miniature"
                    :class="'is-' + item.kind"
                    aria-hidden="true">
                    <span
                        v-for="n in item.tiles"
                        :key="n"></span>
                    <ont-icon
                        v-if="!item.tiles"
                        name="lucide:plus" />
                </span>
                <strong>{{ item.title }}</strong>
                <span>{{ item.note }}</span>
            </button>
        </div>
        <el-form
            v-if="kind !== 'blank'"
            label-position="top"
            class="ont-options"
            @submit.prevent>
            <el-form-item
                label="对象类型"
                required>
                <resource-select
                    kind="OBJECT_SET"
                    label="对象类型"
                    :selected="typeId"
                    :current="typeName"
                    @choose="chooseType" />
            </el-form-item>
            <el-form-item
                v-if="kind === 'inbox'"
                label="处理动作"
                required>
                <resource-select
                    :key="typeId"
                    kind="ACTION"
                    label="处理动作"
                    :type-id="typeId"
                    :selected="action.id"
                    :current="action.name"
                    :disabled="!typeId"
                    @choose="
                        (id, version, name) => (action = { id, version, name })
                    " />
            </el-form-item>
            <el-form-item
                v-else
                label="分组属性"
                required>
                <el-select
                    v-model="field"
                    aria-label="分组属性"
                    placeholder="选择柱状图的分类属性"
                    :loading="loading"
                    :disabled="!typeId"
                    filterable>
                    <el-option
                        v-for="property in data"
                        :key="property.code"
                        :value="property.code"
                        :label="property.name" />
                </el-select>
            </el-form-item>
            <el-alert
                v-if="error"
                type="error"
                :closable="false"
                :title="error">
                <el-button
                    link
                    @click="refresh">
                    重试
                </el-button>
            </el-alert>
        </el-form>
        <template #footer>
            <el-button @click="emit('close')">取消</el-button>
            <el-button
                type="primary"
                :disabled="!ready"
                @click="start">
                开始搭建
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
} from 'element-plus'
import { OntIcon, OntManagementDialog } from '@ontoaxis/ui'
import { useWorkshopApi } from '../runtime/api'
import type { Definition, Widget } from './api'
import { newId, newPage, newSection, newWidget } from './layout'
import ResourceSelect from './resource-select.vue'
import { useLoad } from './use-load'

const emit = defineEmits<{ close: []; create: [definition: Definition] }>()
const options = [
    { kind: 'blank', title: '空白应用', note: '从一个空白页面开始', tiles: 0 },
    {
        kind: 'inbox',
        title: '待办工作台',
        note: '按条件查找对象，查看详情并处理',
        tiles: 4,
    },
    {
        kind: 'analysis',
        title: '对象分析',
        note: '查看对象数量、分类分布和明细',
        tiles: 3,
    },
] as const
const api = useWorkshopApi()
const kind = ref<(typeof options)[number]['kind']>('blank')
const typeId = ref(''),
    typeName = ref(''),
    field = ref('')
const action = ref({ id: '', version: 0, name: '' })
const { data, error, loading, refresh } = useLoad((signal) =>
    kind.value === 'analysis' && typeId.value
        ? api.fetchFields(typeId.value, signal)
        : undefined
)
const ready = computed(
    () =>
        kind.value === 'blank' ||
        (!!typeId.value &&
            (kind.value === 'inbox'
                ? !!action.value.id
                : !!data.value?.some((p) => p.code === field.value)))
)
function chooseType(id: string, _version: number, name: string) {
    typeId.value = id
    typeName.value = name
    field.value = ''
    action.value = { id: '', version: 0, name: '' }
}

function start() {
    if (!ready.value) return
    if (kind.value === 'blank') {
        emit('create', {
            name: '未命名应用',
            description: '',
            variables: [],
            pages: [newPage()],
        })
        return
    }
    const source = newId()
    function widget(k: Widget['kind']): Widget {
        return { ...newWidget(k), source }
    }
    const inbox = kind.value === 'inbox'
    const page = newPage(inbox ? '待办' : '概览')
    page.sections = inbox
        ? [
              {
                  ...newSection('查找对象'),
                  widgets: [widget('FILTER'), widget('TABLE')],
              },
              {
                  ...newSection('处理对象'),
                  widgets: [
                      widget('DETAIL'),
                      {
                          ...widget('ACTION'),
                          name: action.value.name,
                          refId: action.value.id,
                          version: action.value.version,
                      },
                  ],
              },
          ]
        : [
              {
                  ...newSection('统计'),
                  widgets: [
                      widget('METRIC'),
                      { ...widget('CHART'), fields: [field.value] },
                  ],
              },
              { ...newSection('明细'), columns: 1, widgets: [widget('TABLE')] },
          ]
    emit('create', {
        name: (typeName.value + (inbox ? '待办工作台' : '分析')).slice(0, 100),
        description: '',
        variables: [
            {
                id: source,
                name: typeName.value.slice(0, 100),
                kind: 'OBJECT_SET',
                typeId: typeId.value,
                value: '',
            },
        ],
        pages: [page],
    })
}
</script>
<style scoped>
.ont-templates,
.ont-options {
    display: grid;
    gap: 16px;
    grid-template-columns: repeat(3, minmax(0, 1fr));
}
.ont-options {
    margin-top: 24px;
    grid-template-columns: repeat(2, minmax(0, 1fr));
}
.ont-templates button {
    border: 1px solid var(--el-border-color);
    background: var(--el-bg-color);
    padding: 12px;
    display: flex;
    flex-direction: column;
    gap: 8px;
    text-align: left;
    border-radius: var(--el-border-radius-base);
    cursor: pointer;
    color: var(--el-text-color-regular);
    font: inherit;
}
.ont-templates button:hover,
.ont-templates [aria-pressed='true'] {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
.ont-templates strong {
    color: var(--el-text-color-primary);
}
.ont-miniature {
    display: grid;
    gap: 5px;
    grid-template-columns: 2fr 3fr;
    width: 100%;
    height: 92px;
    box-sizing: border-box;
    background: var(--el-fill-color-light);
    padding: 10px;
    border-radius: 4px;
    color: var(--el-color-primary);
}
.ont-miniature span {
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color);
    border-radius: 3px;
}
.ont-miniature span:first-child {
    background: var(--el-color-primary-light-8);
    border-color: var(--el-color-primary-light-5);
}
.is-analysis span:last-child {
    grid-column: 1/-1;
}
.is-blank {
    place-items: center;
    grid-template-columns: 1fr;
    font-size: 22px;
}
@media (max-width: 620px) {
    .ont-templates,
    .ont-options {
        grid-template-columns: 1fr;
    }
    .ont-miniature {
        display: none;
    }
}
</style>
