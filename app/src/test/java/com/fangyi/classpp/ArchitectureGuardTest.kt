package com.fangyi.classpp

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 架构守卫（指导 §四 Phase 2 验收）：静态锁死依赖方向，评审不依赖记忆。
 *
 * 1. UI / 宿主层的泛化文件不得 import 任何学校实现（`data.xmu`）——学校能力只经
 *    `data.sync` 契约与 `schools/<id>` 适配层进入；
 * 2. 通用层 `data/sync` 不得引用学校实现、不得 import `schools.*`、不得出现学校 id
 *    字符串字面量或 `R.string.xmu_*` 资源键（资源 id 只能由 spec 从学校适配层提供）；
 * 3. `app/compose-stability.conf` 的每条稳定性声明仍对得上真实类声明，且仍接在
 *    `composeCompiler` 上（否则模型层静默失配，卡片作用域退回永不 skip）。
 *
 * 只查源码文本（import 行与字符串字面量），不解析 Kotlin AST：约束本身就是「不要写」，
 * 注释里提到旧键名（反引号包裹）不算违规。
 */
class ArchitectureGuardTest {

    // ---------- 1. UI / 宿主层不依赖学校实现 ----------

    @Test
    fun `generalized UI and host files do not import school implementation`() {
        val files = listOf(
            "com/fangyi/classpp/MainActivity.kt",
            "com/fangyi/classpp/data/AppContainer.kt",
            "com/fangyi/classpp/ui/settings/AccountSyncScreen.kt",
            "com/fangyi/classpp/ui/settings/CredentialLoginSheet.kt",
            "com/fangyi/classpp/ui/settings/SchoolPickerSheet.kt",
            "com/fangyi/classpp/ui/settings/SettingsScreen.kt",
            "com/fangyi/classpp/ui/schedule/SchoolImportSheet.kt",
            "com/fangyi/classpp/ui/schedule/ScheduleScreen.kt",
            "com/fangyi/classpp/ui/schedule/SchoolTimetableWebViewSheet.kt",
            "com/fangyi/classpp/ui/note/TodoScreen.kt",
            "com/fangyi/classpp/ui/day/DayScreen.kt",
            "com/fangyi/classpp/ui/schools/GenericSchoolUi.kt",
            "com/fangyi/classpp/ui/schools/SchoolUiBindings.kt",
        )
        for (relative in files) {
            val text = source(relative)
            assertFalse(
                "$relative must not import data.xmu",
                IMPORT_SCHOOL_IMPL.containsMatchIn(text),
            )
        }
    }

    @Test
    fun `generalized UI files have no school id literals`() {
        // 学校 id 只能出现在 schools/<id>/ 适配层与注册表装配点；通用 UI 按 spec 驱动，
        // 不允许 `"xmu" -> ...` 式的分发（Phase 5 收编了 SchoolUiBindings 的最后一处）
        val files = listOf(
            "com/fangyi/classpp/MainActivity.kt",
            "com/fangyi/classpp/data/AppContainer.kt",
            "com/fangyi/classpp/ui/settings/AccountSyncScreen.kt",
            "com/fangyi/classpp/ui/settings/CredentialLoginSheet.kt",
            "com/fangyi/classpp/ui/settings/SchoolPickerSheet.kt",
            "com/fangyi/classpp/ui/settings/SettingsScreen.kt",
            "com/fangyi/classpp/ui/schedule/SchoolImportSheet.kt",
            "com/fangyi/classpp/ui/schedule/ScheduleScreen.kt",
            "com/fangyi/classpp/ui/schedule/SchoolTimetableWebViewSheet.kt",
            "com/fangyi/classpp/ui/schools/GenericSchoolUi.kt",
            "com/fangyi/classpp/ui/schools/SchoolUiBindings.kt",
        )
        for (relative in files) {
            val text = source(relative)
            assertFalse(
                "$relative must not contain school id literals",
                SCHOOL_ID_LITERAL.containsMatchIn(text) || text.contains("\"xmu\""),
            )
        }
    }

    @Test
    fun `generalized UI files reference no school-named resource keys`() {
        // 含校名/学号/服务名的文案只能由 spec 从学校适配层提供（指导 §2.3 文案纪律）；
        // Phase 5 起通用 UI 的全部文案走 `sync_*` 中性键，不再有任何 xmu_* 直引
        val files = listOf(
            "com/fangyi/classpp/ui/settings/AccountSyncScreen.kt",
            "com/fangyi/classpp/ui/settings/CredentialLoginSheet.kt",
            "com/fangyi/classpp/ui/settings/SettingsScreen.kt",
            "com/fangyi/classpp/ui/schedule/SchoolImportSheet.kt",
            "com/fangyi/classpp/ui/schedule/ScheduleScreen.kt",
            "com/fangyi/classpp/ui/schedule/SchoolTimetableWebViewSheet.kt",
            "com/fangyi/classpp/ui/schools/GenericSchoolUi.kt",
        )
        for (relative in files) {
            val text = source(relative)
            for (pattern in listOf("R.string.xmu_", "R.string.error_xmu_", "R.string.import_xmu_")) {
                assertFalse("$relative must not reference $pattern", text.contains(pattern))
            }
        }
    }

    // ---------- 2. 通用层不引用任何学校 ----------

    @Test
    fun `school-agnostic package has no school references`() {
        val dir = File(sourceRoot(), "com/fangyi/classpp/data/sync")
        val files = dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("data/sync sources not found under $dir", files.isNotEmpty())
        for (file in files) {
            val text = file.readText(Charsets.UTF_8)
            assertFalse(
                "${file.name} must not import school implementation",
                IMPORT_SCHOOL_IMPL.containsMatchIn(text),
            )
            assertFalse(
                "${file.name} must not reference school implementation types",
                text.contains("data.xmu"),
            )
            assertFalse(
                "${file.name} must not import schools.*",
                IMPORT_SCHOOLS.containsMatchIn(text),
            )
            assertFalse(
                "${file.name} must not reference school resource keys",
                text.contains("R.string.xmu_"),
            )
            assertFalse(
                "${file.name} must not contain school id literals",
                SCHOOL_ID_LITERAL.containsMatchIn(text) || text.contains("\"xmu\""),
            )
        }
    }

    @Test
    fun `phase 4 toolkit packages are present and stay school agnostic`() {
        // 通用工具包按指导 §2.2 分包；守卫随目录遍历生效（net/engine/media/webview/credential）
        val root = File(sourceRoot(), "com/fangyi/classpp/data/sync")
        val expected = listOf(
            "engine/SchoolSyncEngine.kt",
            "engine/SchoolSyncStore.kt",
            "engine/SyncCodec.kt",
            "credential/SchoolSecureStore.kt",
            "credential/AutoRenewManager.kt",
            "webview/WebViewPolicy.kt",
            "webview/WebSessionDriver.kt",
            "webview/WebFetcher.kt",
            "net/HttpTransport.kt",
            "net/CookieMirror.kt",
            "media/AvatarCache.kt",
            "remote/SchoolDeclaration.kt",
            "remote/DeclarativeSyncCodec.kt",
            "remote/RemoteSchoolProvider.kt",
            "remote/SchoolRemoteCatalog.kt",
            "remote/RemoteSchoolPrefs.kt",
            "remote/RemoteSchoolManager.kt",
            "remote/SchoolTimetableDeclaration.kt",
            "remote/RemoteTimetableScript.kt",
            "remote/RemoteTimetableMapper.kt",
            "remote/RemoteScheduleImportService.kt",
        )
        for (relative in expected) {
            assertTrue("missing toolkit file: $relative", File(root, relative).isFile)
        }
        // 通用层不得泄漏学校名（含注释）：大小写无关地查学校 id 前缀
        for (file in File(root, "engine").walkTopDown() +
            File(root, "credential").walkTopDown() +
            File(root, "webview").walkTopDown() +
            File(root, "net").walkTopDown() +
            File(root, "media").walkTopDown() +
            File(root, "remote").walkTopDown()) {
            if (!file.isFile || file.extension != "kt") continue
            assertFalse(
                "${file.name} must not mention any school id",
                Regex("xmu", RegexOption.IGNORE_CASE).containsMatchIn(file.readText()),
            )
        }
    }

    // ---------- 3. 编译器稳定性声明不悬空 ----------

    /**
     * `compose-stability.conf` 让编译器把命中的类当作 `@Stable`：类改名或删掉后，通配条目
     * 会静默失配，卡片作用域悄悄退回「永不 skip」，而编译与运行都不报错。这里逐条回查
     * 源码里还有没有对应的类声明，并确认 build 脚本仍把配置文件接进 composeCompiler。
     */
    @Test
    fun `compose stability config entries point at real declarations`() {
        val conf = stabilityConfigFile()
        // 一行一个 FQCN 模式；编译器解析器不接受任何注释行（写了直接 COMPOSE_CONFIGURATION_ERROR）
        val patterns = conf.readText(Charsets.UTF_8).lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        assertTrue("compose-stability.conf declares no patterns", patterns.isNotEmpty())
        // 接线断言：删掉 stabilityConfigurationFiles 后条目同样静默失效
        val gradle = File(conf.parentFile, "build.gradle.kts")
        assertTrue(
            "compose-stability.conf must be wired into composeCompiler of build.gradle.kts",
            gradle.isFile && gradle.readText(Charsets.UTF_8)
                .contains("stabilityConfigurationFiles"),
        )
        for (pattern in patterns) {
            val pkg = pattern.substringBeforeLast('.')
            val simple = pattern.substringAfterLast('.').trimEnd('*')
            val dir = File(sourceRoot(), pkg.replace('.', '/'))
            assertTrue("$pattern: source package not found (${dir.path})", dir.isDirectory)
            val sources = dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            assertTrue("$pattern: no Kotlin sources under ${dir.path}", sources.isNotEmpty())
            val hit = if (simple.isEmpty()) {
                // 整包通配（`包名.*`）：包里还有任何类即算命中
                sources.any { ANY_CLASS_DECL.containsMatchIn(it.readText(Charsets.UTF_8)) }
            } else {
                val decl = Regex(String.format(CLASS_DECL_TEMPLATE, Regex.escape(simple)))
                sources.any { decl.containsMatchIn(it.readText(Charsets.UTF_8)) }
            }
            assertTrue("$pattern matches no class declaration under ${dir.path}", hit)
        }
    }

    // ---------- 源码定位 ----------

    /** `app/compose-stability.conf`：单元测试工作目录通常是模块目录（app/），兼容仓库根 */
    private fun stabilityConfigFile(): File =
        listOf(File("compose-stability.conf"), File("app/compose-stability.conf"))
            .firstOrNull { it.isFile }
            ?: error("compose-stability.conf not found (working dir = ${File(".").absolutePath})")

    /** 单元测试工作目录通常是模块目录（app/）；兼容从仓库根运行 */
    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: error("main source root not found (working dir = ${File(".").absolutePath})")

    private fun source(relative: String): String {
        val file = File(sourceRoot(), relative)
        assertTrue("source not found: ${file.absolutePath}", file.isFile)
        return file.readText(Charsets.UTF_8)
    }

    private companion object {
        val IMPORT_SCHOOL_IMPL = Regex(
            """(?m)^\s*import\s+com\.fangyi\.classpp\.data\.xmu(?:\.[\w.]*)?\s*$""",
        )
        val IMPORT_SCHOOLS = Regex(
            """(?m)^\s*import\s+com\.fangyi\.classpp\.schools(?:\.\w+)*\s*$""",
        )
        /** 学校 id 出现在任何字符串字面量里（`"xmu"`、`"xmu:homework"` 等） */
        val SCHOOL_ID_LITERAL = Regex(""""xmu[:"\-]""")

        /** 类声明（允许注解与 `data`/`internal` 等前缀），`%s` 填简单类名 */
        val CLASS_DECL_TEMPLATE =
            "(?m)^\\s*(?:@\\w+(?:\\([^)]*\\))?\\s+)*(?:\\w+\\s+)*class\\s+%s\\b"

        /** 同上的无名字版本，用于校验整包通配条目至少还有类 */
        val ANY_CLASS_DECL = Regex(
            "(?m)^\\s*(?:@\\w+(?:\\([^)]*\\))?\\s+)*(?:\\w+\\s+)*class\\s+\\w+",
        )
    }
}
