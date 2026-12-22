// 生产构建由 Vue Flow 移除署名；开发环境由全局样式裁切隐藏，避免运行时选项触发控制台提示。
export const flowAttribution = {
    attributionPosition: 'bottom-left',
    proOptions: { hideAttribution: import.meta.env.PROD },
} as const
