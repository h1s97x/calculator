# 工程化试点（Calculator）

更新于 2026-12-29。记录本仓 CI、测试、覆盖率与静态检查的现状，供后续铺开其他 ZenKit App 仓库参考。

## CI（CNB）

`.cnb.yml` 在 `main.push` 下新增 `build-and-test` 流水线，原有 `sync-to-github` 保持不变。

- 构建环境：`ci/android.Dockerfile`（`eclipse-temurin:17-jdk-jammy` + Android cmdline-tools + `platforms;android-36`、`build-tools;36.0.0`、`platform-tools`），由 CNB 的 `docker.build` 构建并缓存。
- 公共库：流水线内把 `h1s97x/zenkit-common` 浅克隆到工作区同级目录 `${CNB_BUILD_WORKSPACE}/../zenkit-common`，通过 `-PzenkitCommonPath` 传入 composite build。
- 命令：

  ```bash
  chmod +x ./gradlew
  ./gradlew :app:testDebugUnitTest :app:assembleDebug \
    -PzenkitCommonPath="${CNB_BUILD_WORKSPACE}/../zenkit-common" \
    --no-daemon --console=plain
  ```

- Gradle 缓存：声明 `gradle:/root/.gradle:copy-on-write` 数据卷。
- 状态：配置按 CNB 文档语法编写，**尚未在 CNB 上真实执行**（本次未推送，本地无法验证镜像构建和 CNB 网络/凭据）。

## 本地基线（2026-12-29）

- `:app:testDebugUnitTest`：101 项单元测试全部通过（0 失败 / 0 跳过）。
- `:app:assembleDebug`：构建成功，产物 `app/build/outputs/apk/debug/app-debug.apk`。
- 本地命令：`./gradlew :app:testDebugUnitTest :app:assembleDebug -PzenkitCommonPath=<zenkit-common 目录> --offline`（未运行 `gradlew --stop`）。

## 覆盖率（Kover）

- Gradle 缓存（`GRADLE_USER_HOME` 对应的 `caches/modules-2`）与 `~/.m2/repository` 中均无 `org.jetbrains.kotlinx.kover`（也无 JaCoCo）插件/依赖，离线无法解析，因此**未改动构建脚本接入 Kover**。
- 当前基线：行覆盖率 / 指令覆盖率 **尚未测得**（联网准备后补记，不填猜测值）。
- 联网准备步骤（在可访问 Maven 镜像的环境执行一次，之后可离线复用缓存）：
  1. `gradle/libs.versions.toml` 增加 `kover = "0.9.11"`（当前 Gradle Plugin Portal 最新版），`[plugins]` 增加 `kover = { id = "org.jetbrains.kotlinx.kover", version.ref = "kover" }`。
  2. 根 `build.gradle.kts` 的 `plugins` 增加 `alias(libs.plugins.kover) apply false`；`app/build.gradle.kts` 的 `plugins` 增加 `alias(libs.plugins.kover)`。
  3. 联网执行 `./gradlew :app:koverHtmlReportDebug :app:koverXmlReportDebug`（任务名以 `./gradlew :app:tasks --all | grep -i kover` 为准），把报告中的行/指令覆盖率写入本节，并确认 `--offline` 可复跑。

## 静态检查（ktlint / detekt）

- Gradle 缓存与本地 Maven 仓库中均无 `org.jlleitschuh.gradle.ktlint` 或 `io.gitlab.arturbosch.detekt` 插件，离线无法解析，因此**未接入**；当前无告警基线。
- 联网准备步骤（二选一，推荐 ktlint）：
  1. `gradle/libs.versions.toml` 增加 `ktlint = "15.0.1"`，`[plugins]` 增加 `ktlint = { id = "org.jlleitschuh.gradle.ktlint", version.ref = "ktlint" }`。
  2. 根 `build.gradle.kts` 增加 `alias(libs.plugins.ktlint) apply false`；`app/build.gradle.kts` 增加 `alias(libs.plugins.ktlint)`。
  3. 联网执行 `./gradlew :app:ktlintCheck`（或 `:app:ktlintMainSourceSetCheck`），记录告警数；之后可 `--offline` 复跑。
  - 备选 detekt 最新为 `1.23.8`，发布较早，需先确认与 Gradle 9.8.2 的兼容性。
