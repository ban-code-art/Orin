# Android 开发协作约定

当前规划与改动范围仅限 Android。不得新增其他客户端平台目标或写入其他平台的实施、构建、安装步骤。Kotlin `shared` 代码变更仍须核实 Android `app` 的真实调用路径；共享层编译成功不能代替 Android 应用构建与设备验证。

## 单代理串行开发

- 禁止使用子代理、委派任务或并行代理。由当前主代理独立完成开发、复审和验证。
- 并发上限为 1。每次只执行一项任务，等待当前命令或后台任务结束后再启动下一项。Gradle 使用 `--no-parallel --max-workers=1`，不并行运行构建和测试。
- 若技能或计划建议分派子代理或并行执行，改为由当前主代理按顺序执行。

## 复盘要点

- Android Compose 中用 `Box` 叠加阴影时，`matchParentSize()` 子项不参与父容器尺寸测量。至少安排一个正常参与测量的内容子项（例如固定高度 `Row`），防止胶囊或按钮宽度变为 0。
- 应用安装后核对 APK manifest application ID、实际设备安装路径和版本；Gradle 变体可能加 application ID 后缀，不能拿基础 ID 猜 Debug 包名。
- 搜索源码时排除缓存、第三方源码、构建物、生成文件和其他生成目录，除非任务明确要求检查。

## Android 真机验证

1. 执行 `adb devices -l`，明确选定目标 serial。多设备环境每条 adb 命令都使用 `-s <serial>`。
2. 在仓库根目录执行 `./gradlew :app:assembleDebug --no-daemon`；确认退出码为 0，且 APK 存在于 `app/build/outputs/apk/debug/app-debug.apk`。默认不构建或安装 `app-debug-androidTest.apk`。
3. 用 `apkanalyzer manifest application-id <APK>` 读取实际 ID。当前 Debug 配置以 `com.baimoqilin.aether.debug` 为预期值；与 APK manifest 不符时停止安装并先查明构建变体。
4. 执行 `adb -s <serial> install -r <APK>`。安装成功后用读取到的实际 application ID 执行 `adb -s <serial> shell pm path <application-id>` 和 `adb -s <serial> shell dumpsys package <application-id>`，确认路径、版本和 build number。SDK 工具、设备或 ID 核验失败时不宣称设备验证通过。
5. 安装后启动实际应用，走通本次改动的用户路径并留存脱敏结果。除非用户明确要求，禁止安装 androidTest APK。

---

# Android 工程约定

- Host 与应用：本仓库 Aether Android 应用；现有实现以 Kotlin、Compose、`app` 与 `shared` Android target 为准。
- Pi/扩展接入：只有在当前生产调用链和依赖版本验证后才能复用，禁止依据旧方案臆造接口。
- 数据：遵循当前 Room、DataStore 及仓库抽象；不为计划中的功能跳过迁移、来源追踪或既有存储责任。
- 测试：运行对应 Gradle 任务；不得声称未实际执行的测试通过。

## Development Rules
1. Read existing source code before making changes.
2. Never invent Aether or Pi APIs.
3. Verify API names and types against the installed project version.
4. Do not modify Aether core unless explicitly approved.
5. Follow the approved architecture and phased implementation plan.
6. Do not implement future phases without approval.
7. Keep business logic independent from UI.
8. All database operations must go through repositories.
9. Validate all LLM-generated structured output.
10. Never store API keys, passwords or authentication tokens in memory.
11. Preserve memory provenance and change history.
12. Run relevant tests after every implementation stage.
13. Do not claim tests passed unless they were actually executed.
14. Update project documentation when architecture or behavior changes.

## Workflow
Before implementation:
- Inspect relevant files.
- Explain the proposed changes.
- Identify risks and compatibility concerns.

After implementation:
- List changed files.
- Report actual test results.
- Report unresolved issues.
- Stop and wait for approval at phase boundaries.
