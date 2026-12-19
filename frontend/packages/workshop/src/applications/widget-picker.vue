<template>
    <ont-management-dialog
        title="添加组件"
        width="min(94vw, 900px)"
        @close="emit('close')">
        <div class="ont-search">
            <el-input
                placeholder="搜索组件"
                aria-label="搜索组件"
                v-model="query"
                clearable
                autofocus>
                <template #prefix><ont-icon name="lucide:search" /></template>
            </el-input>
        </div>
        <template
            v-for="group in filtered"
            :key="group.title">
            <h4>{{ group.title }}</h4>
            <div class="ont-options">
                <el-button
                    v-for="kind in group.items"
                    :key="kind"
                    :aria-label="kinds[kind]"
                    @click="emit('select', kind)">
                    <template #icon>
                        <ont-icon :name="'lucide:' + icons[kind]" />
                    </template>
                    <span class="ont-option">
                        <strong>{{ kinds[kind] }}</strong>
                        <small>{{ descriptions[kind] }}</small>
                    </span>
                </el-button>
            </div>
        </template>
        <el-empty
            v-if="!filtered.length"
            description="未找到匹配的组件" />
        <template #footer>
            <el-button @click="emit('close')">取消</el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import { ElInput, ElButton, ElEmpty } from 'element-plus'
import { OntIcon, OntManagementDialog } from '@ontoaxis/ui'
import { kinds, type Widget } from './api'
import { icons } from './layout'
const emit = defineEmits<{ select: [kind: Widget['kind']]; close: [] }>()
const groups: { title: string; items: Widget['kind'][] }[] = [
    {
        title: '核心展示',
        items: ['TABLE', 'LIST', 'DETAIL', 'PIVOT', 'METRIC', 'TEXT'],
    },
    {
        title: '筛选与选择',
        items: [
            'FILTER',
            'OBJECT_PICKER',
            'OBJECT_SELECTOR',
            'DROPDOWN',
            'DATE_PICKER',
            'CHECKBOX',
        ],
    },
    {
        title: '输入与操作',
        items: [
            'TEXT_INPUT',
            'NUMBER_INPUT',
            'BUTTON',
            'BUTTON_GROUP',
            'AGENT',
            'FUNCTION',
            'ACTION',
        ],
    },
    { title: '可视化', items: ['XY', 'PIE', 'CHART', 'GRAPH'] },
]
const descriptions: Record<Widget['kind'], string> = {
    TABLE: '分页浏览与排序',
    LIST: '以卡片浏览对象',
    DETAIL: '展示当前对象属性',
    PIVOT: '按行列交叉统计',
    METRIC: '统计对象总数',
    TEXT: '展示文字与变量',
    OBJECT_PICKER: '搜索并选择单个对象',
    OBJECT_SELECTOR: '多选并输出对象集合',
    FILTER: '按属性筛选对象',
    DROPDOWN: '从字符串选项中选择',
    DATE_PICKER: '选择日历日期',
    CHECKBOX: '切换布尔值',
    TEXT_INPUT: '单行或多行文本',
    NUMBER_INPUT: '输入数值',
    BUTTON: '点击触发事件',
    BUTTON_GROUP: '组合多个操作按钮',
    AGENT: '与已发布的智能助手对话',
    FUNCTION: '试算 Logic 函数',
    ACTION: '提交对象动作',
    XY: '柱状图、折线图、面积图',
    PIE: '饼图与环形图',
    CHART: '仅统计当前页',
    GRAPH: '展示对象关联',
}
const query = ref('')
const filtered = computed(() =>
    groups
        .map((g) => ({
            ...g,
            items: g.items.filter((k) =>
                (kinds[k] + k + descriptions[k])
                    .toLowerCase()
                    .includes(query.value.trim().toLowerCase())
            ),
        }))
        .filter((g) => g.items.length)
)
</script>
<style scoped>
.ont-search {
    position: sticky;
    top: 0;
    z-index: 1;
    padding-bottom: 4px;
    background: var(--el-bg-color);
}
.ont-option {
    display: grid;
    gap: 4px;
    text-align: left;
}
small {
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
h4 {
    margin: 18px 0 8px;
    color: var(--el-text-color-secondary);
}
.ont-options {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
    gap: 8px;
}
.ont-options .el-button {
    height: 56px;
    padding: 6px 10px;
    justify-content: flex-start;
    margin: 0;
}
</style>
