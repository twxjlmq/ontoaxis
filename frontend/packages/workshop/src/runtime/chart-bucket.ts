import type { Analysis } from '../applications/api'
import type { Bucket } from './index'

// 保留聚合返回的真实维度键。坐标轴与图层只决定绘制和交互目标。
export type ChartBucket = Bucket & {
    series?: string
    layer?: number
    axis?: Analysis['axis']
    display?: Extract<Analysis['display'], 'BAR' | 'LINE' | 'AREA' | 'SCATTER'>
    selectable?: boolean
}
