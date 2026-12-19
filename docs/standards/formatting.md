# 自动格式化与提交检查

[规范索引](README.md) · [交付检查](verification.md)

## 日常使用

在项目根目录执行，需使用项目指定的 Node、pnpm、JDK 和 Maven，JAVA_HOME/PATH 必须指向正确工具链。
本机 Maven 仓库沿用已有 settings.xml，不在脚本中硬编码个人路径。

```powershell
pnpm --dir frontend install --frozen-lockfile
pnpm --dir frontend format
pnpm --dir frontend format:check
```

`format` 修改手写 Java 与前端文件。`format:check` 依次执行后端格式检查、前端格式检查、可读性规则测试、全量可读性检查、暂存区隔离测试和[前端生产分块体积检查](verification.md#前端生产分块体积)，不修改项目源码。单端格式检查使用 `format:backend:check` 或 `format:frontend:check`。
Java 插件已绑定 Maven validate，普通后端构建也会拒绝格式不符合要求的源码，构建过程不会自动改源码。
CI 执行 format:check 和对应构建/测试，不依赖开发者本地钩子。

## 提交前自动处理

Husky 通过 frontend 的 prepare 自动安装根目录 .husky 钩子。
如果安装依赖时还未初始化 Git，初始化后可在根目录重新安装钩子。

```powershell
pnpm --dir frontend hooks:install
```

涉及迁移或实体的提交先执行现有迁移检查。随后由 lint-staged 格式化暂存文件，再执行 `check:readability --staged` 和前端类型检查。暂存区含 `frontend/` 变更时，另执行分块体积检查。提交时的类型和分块检查共用格式化后的[前端暂存区快照](verification.md#前端生产分块体积)，任一任务失败阻止提交。
Java 按模块和源码相对路径筛选，只处理暂存的 main/test Java；前端处理暂存的 JS/TS/Vue/CSS/JSON/YAML/HTML 等文件。
lint-staged 使用默认备份与部分暂存恢复机制，并自动暂存格式化结果；禁止在钩子中增加 git add . 或改为全仓自动格式化。
不要关闭其备份/隐藏未暂存修改的机制。发生冲突时按工具提示恢复，不自动丢弃工作区改动。
提交前仍需查看暂存差异；格式化不替代语义、权限或设计审查。

后端测试按交付流程执行，当前真实浏览器测试需要运行中的应用和 Keycloak，不加入每次提交的钩子。
仅使用 IDE 提交时，也须确保 IDE 的 Git 环境能找到 Node、pnpm、JDK 与 Maven。
CI 或明确设置 HUSKY=0 的环境跳过钩子安装，因此 CI 必须独立执行检查。

## 可读性自动检查

[调用路径与可读性](design.md#调用路径与可读性)由仓库内的[检查器](../../frontend/tools/readability/check.mjs)和[人工复查](verification.md#可读性复查)共同落实。使用已有 JDK、TypeScript 和 Vue 编译器解析语法树，无需启动服务。

| 根目录命令 | 用途 |
| --- | --- |
| `pnpm --dir frontend check:readability --staged` | 读取 Git 暂存区中的完整文件，显示错误与建议。部分暂存时不读取工作区同名文件。 |
| `pnpm --dir frontend check:readability` | 扫描工作区，包括未被 Git 忽略的新源码。显示错误位置与建议数量。 |
| `pnpm --dir frontend check:readability --review` | 展开全量建议，按文件、行号和规则逐项复核。 |
| `pnpm --dir frontend test:readability` | 在独立临时仓库和内存样例中验证规则。修改规则时同时补充应拦截及应放行的例子。 |

检查后端各模块 `src/main/java` 下的 Java 和前端 `apps/*/src`、`packages/*/src` 下的 JS、TS、JSX、TSX 与 Vue 两种脚本块。跳过声明文件、生成契约、测试文件与构建产物。Vue 模板事件、跨文件委托和运行时调用交由评审。删除文件跳过，重命名检查新路径。语法解析失败或工具执行失败会返回非零退出码。

| 规则 | 阻止提交的情况 | 处理方式 |
| --- | --- | --- |
| `FORWARD` | 同一类或同一词法作用域内连续三次纯转发，如 `a → b → c → d`。每一步只有一次调用或返回调用，参数仅为标识符、常量等简单值。 | 让入口或重载直达实现。按名称和参数个数匹配，歧义重载、递归和已识别的事务、授权等边界不做穿透推断。 |
| `NAME` | 使用 `doIt`、`doSomething`、`handleData`、`processData` 等占位名称。 | 用业务动作和对象命名。Java 的 `@Override` 保留接口命名。`handle`、`process`、`run`、`get` 等只提示复核。 |
| `LINE` | 同一行相邻的调用语句，包括直接用调用结果声明或赋值的情形。 | 拆成各自独立的语句。单个链式调用保留。 |
| `LAMBDA` | 表达式回调直接嵌套至少三层调用，或箭头函数用逗号运算符串联步骤。 | 使用块体，在回调内分步执行，按原语义返回。 |
| `ARG` | 调用作为唯一实参逐层传递，至少三层且整个表达式去除空白后达到 100 个字符。 | 给中间结果取业务名称。仅两层且达到相同长度时提示复核。 |

嵌套深度沿直接入参计算，链式接收者和无参成员取值不计入。换行不会缩短计数长度。同一嵌套链优先提示外层问题。建议不阻断提交，评审时结合职责、契约及副作用判断，不能为了消除提示绕过事务、鉴权或改变求值顺序。

## 规则来源与范围

- Java 使用 Spring Java Format 0.0.47、Tab 缩进、LF；.springjavaformatconfig 选择工具支持的 17 格式器基线，不改变项目 Java 25 编译版本。现有源码已实际构建验证；采用新语言语法时应先验证格式器兼容性。
- 前端使用 Prettier 3.10.2，根目录 .prettierrc.json 对 frontend/** 指定 4 个空格缩进；其他前端风格遵循项目 F-01，缩进宽度是项目对 Element Plus 风格的明确调整。Java 仍用 Tab，仓库其他文件沿用原缩进。
- .editorconfig 描述编辑器规则，.gitattributes 统一文本检出为 LF，工具配置是自动格式化的唯一执行来源。
- 不手动格式化生成契约、依赖、构建产物、pnpm 锁文件与本地秘密配置；生成物仍从来源重新生成。
- Spring Java Format 仅整理换行与空白，不负责导入排序、命名、注释完备性或全部 Spring Framework 源码规则；这些仍按后端规范审查。当前不宣称已接入 Checkstyle/ESLint。
- 格式化成功不代表注释完整：Spring Java Format 会保留已有的短单行 Javadoc，不自动展开成多行，也不生成遗漏的参数说明。方法和构造器须在源码中按后端规范写成多行，并在复查时核对参数契约；不能把格式校验通过当作注释规范检查通过。

## 开发工具审查与验证

检索确认此前只有 EditorConfig，没有格式化器或提交钩子。采用 Husky 9.1.7、lint-staged 17.6.3、Prettier 3.10.2（均 MIT）与 Spring Java Format 0.0.47（Apache-2.0）；cross-spawn 7.1.2（MIT）用于 Windows/Linux 参数数组调用 Maven，避免 shell 字符串拼接。
这些均为构建/开发依赖，不进入产品运行包；npm 依赖使用精确版本与 pnpm 锁文件，Maven 插件使用精确版本。
版本选择以现有工具链兼容性和实际验证为准，升级后须复验格式稳定性与部分暂存保护。

官方依据：[Husky 子目录工程](https://typicode.github.io/husky/how-to.html#project-not-in-git-root-directory)、[lint-staged 默认备份与暂存处理](https://github.com/lint-staged/lint-staged)、[Spring Java Format](https://github.com/spring-io/spring-javaformat)、[Prettier 配置](https://prettier.io/docs/configuration)。


## Vue/HTML标签换行

根目录.prettierrc.json对frontend/**/*.vue与frontend/**/*.html设置bracketSameLine=true及htmlWhitespaceSensitivity=ignore，保留singleAttributePerLine=true和前端4空格缩进。非自闭合开始标签的`>`跟随最后一个属性，内容按结构换行，结束标签保持完整；不再使用行首`>`与内容拼接、结束标签的`>`单独换行等排版。

```vue
<strong
    class="ont-account-name"
    :title="accountName">
    {{ accountName }}
</strong>
```

自闭合标签继续由Prettier统一整理，不强制`/>`必须另起一行。短标签是否合为一行由行宽及格式器决定；长属性和表达式仍按既有80字符目标折行。

命令行format:frontend、format:frontend:check以及lint-staged提交格式化均使用同一根配置；IDE保存格式化须选择项目Prettier并读取根配置，不能用IDE自带HTML格式器覆盖。Prettier忽略HTML空白敏感性是排版约定，具有语义的行内空格、pre及代码内容应明确表达并通过行为/视觉验证，不依赖标签折行暗中提供空格。

依据：[Prettier bracketSameLine](https://prettier.io/docs/options#bracket-line)、[HTML whitespace sensitivity](https://prettier.io/docs/options#html-whitespace-sensitivity)。
