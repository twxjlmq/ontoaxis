// 仅格式化暂存的手写源码；lint-staged 负责备份、恢复部分暂存内容及重新暂存。
export default {
  'backend/**/src/{main,test}/java/**/*.java':
    'node frontend/tools/format-java.mjs',
  'frontend/**/*.{js,mjs,cjs,ts,tsx,vue,css,scss,json,yml,yaml,html}':
    'prettier --config .prettierrc.json --ignore-path .prettierignore --write',
}
