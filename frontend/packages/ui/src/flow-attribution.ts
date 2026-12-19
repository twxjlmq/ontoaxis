// 开发时给右下角缩放控件留出空间，生产构建由 Vue Flow 自身关闭署名。
export const flowAttribution = {
    attributionPosition: 'bottom-left',
    proOptions: { hideAttribution: import.meta.env.PROD },
} as const
