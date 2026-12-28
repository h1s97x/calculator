# ZenKit Calculator (Android)

Android 原生计算器（Kotlin + Jetpack Compose），ZenKit 系列应用之一。

> 旧 Web 版（React / Vite / PWA）完整代码、设计语言与语义规范保留在 `legacy` 分支，
> 可用 `git show legacy:<path>` 查看（如 `legacy:spec/semantics.md`、`legacy:fixtures/golden-cases.json`）。

## 当前功能（MVP）

- 标准 + 科学两种模式（科学：sin / cos / tan / asin / acos / atan / ln / log / √ / xʸ / ( ) / π / e / mod，角度制 DEG / RAD / GRAD）
- 纯 Kotlin 计算内核（调度场 + RPN）：后缀 `%` 除以 100、隐式乘法、`e` 双重身份、错误码、15 位有效数字格式化
- 实时预览、求值后续算、退格、模式/角度切换
- Room 历史记录（上限 200，记录表达式 / 结果 / 模式 / 角度 / 时间，回填恢复模式与角度）
- 界面默认中文；人民币大写金额转换（顶栏「大写」开关）
- 主题：ZenKit DS v1（暖灰橙，跟随系统深色），来自 `zenkit-common`

## 技术栈

Kotlin 2.4.21 · Jetpack Compose / Material3 · AGP 9.4.1 · Gradle 9.8.2 · Room 2.8.5（KSP）· minSdk 26 / compileSdk 36 · JVM 17

## 构建与测试

```bash
# 共享库 zenkit-common 本地联调（未发布到仓库时通过 includeBuild 引用）
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common
./gradlew :app:assembleDebug     -PzenkitCommonPath=F:/code/h1s97x/zenkit-common
```

## 目录

```text
app/src/main/kotlin/com/zenkit/calculator/
  domain/   纯 Kotlin 内核：引擎、格式化、会话状态机、历史规则、大写金额
  data/     Room 实体 / DAO / 数据库 / 历史存储抽象
  ui/       ViewModel 与 Compose 界面（标准 + 科学键盘、历史面板、大写金额）
  MainActivity.kt / CalculatorApplication.kt
app/src/test/java/com/zenkit/calculator/domain/  移植自 legacy 黄金用例的单元测试
```
