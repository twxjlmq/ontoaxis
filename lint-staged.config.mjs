// 仅格式化暂存的手写源码；lint-staged 负责备份、恢复部分暂存内容及重新暂存。
export default {
  'backend/**/src/{main,test}/java/**/*.java':
    'node frontend/tools/format-java.mjs',
  // 用 Node 直接启动 Prettier，避免 Windows 的 .cmd 包装脚本在大批量提交时超长。
  'frontend/**/*.{js,mjs,cjs,ts,tsx,vue,css,scss,json,yml,yaml,html}':
    'node frontend/node_modules/prettier/bin/prettier.cjs --config .prettierrc.json --ignore-path .prettierignore --write',
}
