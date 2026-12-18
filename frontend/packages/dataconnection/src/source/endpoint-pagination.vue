<template>
    <el-form-item label="分页采集">
        <el-radio-group
            :model-value="settings?.mode ?? 'NONE'"
            aria-label="分页采集"
            @update:model-value="changeMode">
            <el-radio-button value="NONE">不分页</el-radio-button>
            <el-radio-button value="PAGE">页码</el-radio-button>
            <el-radio-button value="OFFSET">偏移量</el-radio-button>
            <el-radio-button value="CURSOR">游标</el-radio-button>
        </el-radio-group>
    </el-form-item>
    <template v-if="settings">
        <div class="ont-form-grid">
            <el-form-item
                :label="positionLabel + '参数名'"
                required>
                <el-input
                    v-model.trim="settings.positionParam"
                    maxlength="80" />
            </el-form-item>
            <el-form-item
                label="每页条数参数名"
                required>
                <el-input
                    v-model.trim="settings.sizeParam"
                    maxlength="80" />
            </el-form-item>
            <el-form-item
                label="每页条数"
                required>
                <el-input-number
                    v-model="settings.pageSize"
                    :precision="0"
                    :min="1"
                    :max="1000" />
            </el-form-item>
            <el-form-item
                label="页数上限"
                required>
                <el-input-number
                    v-model="settings.maxPages"
                    :precision="0"
                    :min="1"
                    :max="100" />
            </el-form-item>
            <template v-if="settings.mode !== 'CURSOR'">
                <el-form-item
                    :label="'起始' + positionLabel"
                    required>
                    <el-input-number
                        v-model="settings.start"
                        :precision="0"
                        :min="0"
                        :max="1000000000" />
                </el-form-item>
                <el-form-item label="更多数据标记路径">
                    <el-input
                        v-model="settings.hasMorePath"
                        maxlength="256"
                        placeholder="例如 /data/hasMore" />
                </el-form-item>
            </template>
        </div>
        <el-form-item
            v-if="settings.mode === 'CURSOR'"
            label="下一游标路径"
            required>
            <el-input
                v-model="settings.nextCursorPath"
                maxlength="256"
                placeholder="例如 /data/nextCursor" />
        </el-form-item>
        <p class="ont-field-help">
            {{
                settings.mode === 'CURSOR'
                    ? '首屏省略游标，末页需返回 null 或空串。预览隐藏游标值。'
                    : '更多数据标记需为布尔值。路径留空时读到空页结束，空页计入页数上限。'
            }}
        </p>
        <p class="ont-field-help">
            记录路径须指向数组。预览仅取第一页，手动和定时同步均自动翻页。超限时整批不保存。
        </p>
    </template>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import {
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElRadioButton,
    ElRadioGroup,
} from 'element-plus'
import type { EndpointPagination } from './endpoint-api'
const settings = defineModel<EndpointPagination>()
const positionLabel = computed(() =>
    settings.value?.mode === 'CURSOR'
        ? '游标'
        : settings.value?.mode === 'OFFSET'
          ? '偏移量'
          : '页码'
)
function changeMode(mode: unknown) {
    if (mode === 'NONE') {
        settings.value = undefined
        return
    }
    if (mode !== 'PAGE' && mode !== 'OFFSET' && mode !== 'CURSOR') return
    const previous = settings.value
    settings.value = {
        mode,
        positionParam:
            mode === 'CURSOR' ? 'cursor' : mode === 'PAGE' ? 'page' : 'offset',
        sizeParam:
            previous?.sizeParam ?? (mode === 'PAGE' ? 'pageSize' : 'limit'),
        start: mode === 'PAGE' ? 1 : 0,
        pageSize: previous?.pageSize ?? 100,
        maxPages: previous?.maxPages ?? 20,
        nextCursorPath: '',
        hasMorePath: '',
    }
}
</script>
<style scoped>
.ont-field-help {
    margin: 0 0 12px;
}
</style>
