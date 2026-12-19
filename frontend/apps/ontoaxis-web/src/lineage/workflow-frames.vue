<template>
    <div class="ont-frames">
        <server-views
            :key="workflow.viewerKey.value"
            :workflow="workflow" />
        <strong>本机演示</strong>
        <p>
            仅在本机保存节点标识、布局、缩放、颜色与手写文本。请勿输入敏感内容。最多
            20 帧。
        </p>
        <el-button
            type="primary"
            :disabled="!workflow.visible.value.size"
            @click="workflow.save()">
            保存为新画面
        </el-button>
        <el-button
            :disabled="!frames.length"
            @click="workflow.step(0)">
            演示
        </el-button>
        <el-empty
            v-if="!frames.length"
            description="还未保存画面"
            :image-size="56" />
        <el-card
            v-for="(frame, i) in frames"
            :key="frame.title + i"
            shadow="never"
            draggable="true"
            @dragstart="from = i"
            @dragend="from = -1"
            @dragover.prevent
            @drop.prevent="reorder(from, i)">
            <div class="ont-heading">
                <ont-icon name="lucide:grip-vertical" />
                <button @click="workflow.showFrame(frame.state)">
                    {{ frame.title }}
                </button>
            </div>
            <p>
                {{ frame.state.entries.length }} 个节点 · {{ frame.state.mode }}
            </p>
            <el-button
                text
                :disabled="!i"
                aria-label="上移"
                @click="reorder(i, i - 1)">
                <ont-icon name="lucide:arrow-up" />
            </el-button>
            <el-button
                text
                :disabled="i === frames.length - 1"
                aria-label="下移"
                @click="reorder(i, i + 1)">
                <ont-icon name="lucide:arrow-down" />
            </el-button>
            <el-button
                text
                aria-label="重命名"
                @click="rename(i)">
                <ont-icon name="lucide:pencil" />
            </el-button>
            <el-popconfirm
                title="移除此画面？"
                @confirm="persist(frames.filter((f) => f !== frame))">
                <template #reference>
                    <el-button
                        text
                        type="danger"
                        aria-label="移除画面">
                        <ont-icon name="lucide:trash-2" />
                    </el-button>
                </template>
            </el-popconfirm>
        </el-card>
    </div>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import {
    ElButton,
    ElEmpty,
    ElCard,
    ElMessageBox,
    ElPopconfirm,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import ServerViews from './server-views.vue'
import type { Workflow } from './use-workflow'
const props = defineProps<{ workflow: Workflow }>()
const { frames, persist, reorder } = props.workflow.shots
const from = ref(-1)
async function rename(i: number) {
    const frame = frames.value[i]
    try {
        const { value } = await ElMessageBox.prompt('画面名称', '重命名', {
            inputValue: frame.title,
            inputValidator: (v) =>
                (!!v.trim() && v.length <= 50) || '请输入 1 至 50 字',
        })
        persist(
            frames.value.map((f) =>
                f === frame ? { ...f, title: value.trim() } : f
            )
        )
    } catch {
        /* 用户取消 */
    }
}
</script>
<style scoped>
.ont-frames {
    padding: 0 14px;
}
p {
    color: var(--el-text-color-secondary);
    font-size: 12px;
    line-height: 1.7;
}
.el-card {
    margin-top: 12px;
    --el-card-padding: 12px;
}
.el-card .el-button {
    margin: 0;
}
.ont-heading {
    display: flex;
    align-items: center;
    gap: 6px;
    cursor: grab;
}
button:not(.el-button) {
    cursor: pointer;
    color: var(--el-color-primary);
    border: none;
    background: none;
    text-align: left;
    overflow-wrap: anywhere;
}
</style>
