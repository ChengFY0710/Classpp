package com.fangyi.freshui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 语义化文字 token（阶段 1 建立，阶段 2 迁移调用点，阶段 3 按方案 B 调值）。
 *
 * 取值说明：
 * - 方案 B 阶梯：UI 文字 `11 / 12 / 14 / 16 / 20 / 23sp`，展示数字 `32 / 52 / 64sp`。
 * - 特殊展示字号（不进入常规阶梯）：`24sp` 仅台历日期副标题（[calendarSubtitle]）；
 *   `17sp` 仅课表页顶栏周数选择胶囊（[weekPill]）、课表日期带（[courseGridDate]）
 *   与选择方格中文标签（[weekCellChinese]）；
 *   `40sp` 仅横向数字滚轮（[horizontalWheelNumber]）。
 * - 中文正文/描述字距统一 `0sp`；只有 ≥20sp 的展示标题保留负字距，
 *   14sp 动作标签（[actionLabel]）用 `0.8sp` 正字距补齐小字可读性，
 * AI 对话与「用前须知」文档的 Markdown（Chat 模式）另经
 *   [withChatMarkdownLetterSpacing] 派生 `0.3sp` 正字距。
 * - token 只描述字号 / 字重 / 行高 / 字距 / 字体家族，不包含颜色；颜色仍由
 *   `MaterialTheme.colorScheme` / `FreshColors` 在调用处或 [FreshTextStyles] 中派生。
 * - 默认无衬线字族统一为 [FreshSans]（Android 为系统默认字体，Web 展示画廊替换为 MiSans）；
 *   仅台历展示衬线（[SerifDisplay]）与 Markdown 等宽代码保留各自字族。
 * - `Text` 未显式传 `style` 时会继承 `LocalTextStyle`（[Typography.bodyLarge]：
 *   16sp / Normal / 24sp / 0sp）；未写行高、字距的 token 也会继承该值。
 * - 时间、倒计时、数字滚轮统一用 [tabularNumbers] 的等宽数字。
 */
object FreshTextTokens {
    // ---------- 标题族 ----------
    /** 页面顶栏日期标题：23sp SemiBold，UI 最大常规档；仅此级展示标题保留负字距。 */
    val pageTitle = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 28.sp, letterSpacing = (-0.3).sp)
    /** 台历日期副标题：24sp Medium，台历专用特殊展示字号。 */
    val calendarSubtitle = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 28.sp, letterSpacing = (-0.3).sp)
    /** 台历大日期：64sp 思源宋体 Heavy；24sp 行高是台历几何的紧行盒锚点，不随字号放大。 */
    val displayDate = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Black, fontFamily = SerifDisplay, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** 台历节日/节气：52sp 思源宋体 Heavy，行高同 [displayDate]。 */
    val displayDateMark = TextStyle(fontSize = 52.sp, fontWeight = FontWeight.Black, fontFamily = SerifDisplay, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** 详情页标题（课程/待办）：23sp SemiBold，与 [pageTitle] 同为 UI 最大常规档。 */
    val detailTitle = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 28.sp, letterSpacing = 0.sp)
    /** 标题信息卡标题（`TitleInfoCard`）：与 [detailTitle] 同字号字重，字距放宽到 0.5sp，卡内大标题更舒展。 */
    val titleInfoCardTitle = detailTitle.copy(letterSpacing = 0.5.sp)
    /** 浮层顶栏标题：20sp SemiBold。 */
    val sheetTitle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans)
    /** 浮层顶栏标题自动缩小的最小字号：两侧胶囊间放不下时逐档缩到此为止（12sp 常规最小档）。 */
    val sheetTitleMinFontSize = 12.sp
    /** 浮层顶栏标题自动缩小的档距：按 0.5sp 逐档选能放下的最大字号。 */
    val sheetTitleAutoSizeStep = 0.5.sp
    /** 确认框标题：20sp SemiBold（方案 B 取消 Bold）。 */
    val dialogTitle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** 空态标题：20sp SemiBold。 */
    val emptyTitle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** 卡片标题（日历月标题）：16sp SemiBold。 */
    val cardTitle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 课程提醒卡标题：16sp SemiBold，单行紧行高。 */
    val alertCardTitle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 任务卡标题：16sp SemiBold。 */
    val taskCardTitle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 课程任务卡标题：16sp SemiBold。 */
    val courseTaskCardTitle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 密集卡片标题（课表课程名）：12sp SemiBold。 */
    val compactCardTitle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 16.sp, letterSpacing = 0.sp)
    /** 收集箱瀑布流卡标题（待办收集箱两列视图的待办标题）：14sp SemiBold。 */
    val masonryCardTitle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 课表切换卡标题：16sp SemiBold；行高 20，按单行设置卡标题处理。 */
    val listRowTitle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 交替课选择行标题：16sp SemiBold。 */
    val alternateRowTitle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 分组标题 / AI 对话思考过程卡标题：14sp Medium，行高 20 与 14sp 档统一。 */
    val sectionTitle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 分组头「全选/取消全选」文字按钮：14sp SemiBold，行高 20；与 [sectionTitle] 同字号，仅字重提高一档。 */
    val sectionAction = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)

    // ---------- 正文 / 表单族 ----------
    /** 行卡左侧 label：16sp SemiBold。 */
    val fieldLabel = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans)
    /** 行卡右侧值 / 输入值：16sp Medium（右侧 label 与行内输入值同字重）。 */
    val bodyValue = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans)
    /** 输入占位：16sp Medium；与输入值同字重，输入前后不跳字重。 */
    val placeholder = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans)
    /** 次级说明（待办属性行）：14sp Normal；行高继承 24sp 以容纳倒计时数字。 */
    val secondaryText = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans)
    /** 小号次级说明（标签文字）：14sp Normal。 */
    val secondaryTextSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 20.sp)
    /** 设置页描述：14sp Normal。 */
    val settingsDescription = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 20.sp)
    /** 大号次级说明（添加课程/课程详情）：14sp Medium。 */
    val secondaryTextLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** AI 对话气泡正文：16sp Normal，行高 24 与 bodyLarge 同节奏；AI 消息与围栏块使用。 */
    val chatBody = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** AI 对话用户气泡正文：16sp Normal；字距 0.3sp，与 Chat 模式 Markdown 正文同档。 */
    val chatUserBody = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.3.sp)
    /** AI 对话 / 关于页文档 Markdown 一级标题：23sp SemiBold，与详情页标题同档。 */
    val chatHeading1 = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 28.sp, letterSpacing = 0.sp)
    /** AI 对话 / 关于页文档 Markdown 二级标题：20sp SemiBold，与浮层标题同档。 */
    val chatHeading2 = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** AI 对话 / 关于页文档 Markdown 三级标题：16sp Medium；四级及以下走 [chatHeading4]。 */
    val chatHeading3 = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** Markdown 四级及以下标题：14sp Medium，h4/h5/h6 共用，靠字号与 h3 分层。 */
    val chatHeading4 = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** Markdown 表格正文：14sp Normal，行高 20 与表格密度一致；AI 对话与关于页文档共用。 */
    val chatTable = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** Markdown 表格表头：14sp SemiBold；库默认表头强制 Bold，自定义表头使用本 token。 */
    val chatTableHeader = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** AI 对话行内代码：16sp 等宽，与正文同档。 */
    val chatInlineCode = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        fontFamily = FontFamily.Monospace,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    )
    /** AI 对话围栏代码块：14sp 等宽，行高 20 更紧凑。 */
    val chatCodeBlock = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        fontFamily = FontFamily.Monospace,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )
    /** AI 对话 Markdown 粗体（**…**）字重：SemiBold；项目禁用 Bold，强调只上调一档。 */
    val chatStrong = TextStyle(fontWeight = FontWeight.SemiBold)
    /** 确认框正文：14sp Normal。 */
    val dialogMessage = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 空态提示：14sp Normal。 */
    val emptyHint = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 课表切换卡日期范围：14sp Normal。 */
    val captionText = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 大号空态提示（图片页）：14sp Normal。 */
    val emptyHintLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)

    // ---------- 元信息 / 动作族 ----------
    /** 卡片信息行（教师/地点/备注）：14sp Normal。 */
    val metaText = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 密集提示文字（交替课提示）：14sp Normal。 */
    val hintText = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 卡片时间行：12sp Medium，等宽数字。 */
    val metaTextSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 16.sp).tabularNumbers()
    /** 课程卡「上课」标签：12sp Medium。 */
    val tagText = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 16.sp, letterSpacing = 0.sp)
    /** 任务卡标签：12sp Medium。 */
    val compactTagText = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 16.sp, letterSpacing = 0.sp)
    /** 课表课程卡时间行：12sp Medium，等宽数字避免时间切换抖动（添加卡起止时间同源）。 */
    val courseCardMeta = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 16.sp, letterSpacing = 0.sp).tabularNumbers()
    /** 课表课程卡教师行：11sp Medium，行高 16 与时间行同节奏。 */
    val courseCardTeacher = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 16.sp, letterSpacing = 0.sp)
    /** 课表课程卡地点行：11sp Medium，与教师行同档。 */
    val courseCardLocation = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 16.sp, letterSpacing = 0.sp)

    /**
     * [compactCardTitle] 的等比缩放形态：字号与行高同乘 [scale]，供课表课程卡片按用户
     * 设置的「课程卡片字号」缩放课程名使用；[scale] = 1f 时直接返回原 token。
     *
     * 派生只发生在本文件，字号数值仍以 token 为唯一事实源；业务代码只传倍率，不碰裸字号。
     */
    fun compactCardTitleScaled(scale: Float): TextStyle =
        if (scale == 1f) {
            compactCardTitle
        } else {
            compactCardTitle.copy(
                fontSize = compactCardTitle.fontSize * scale,
                lineHeight = compactCardTitle.lineHeight * scale,
            )
        }

    /**
     * [courseCardLocation] 的等比缩放形态：字号与行高同乘 [scale]，供课表课程卡片的
     * 地点、教师、备注三行共用（三行同属 11sp 次级文字档）；[scale] = 1f 时直接返回原 token。
     *
     * 派生只发生在本文件，字号数值仍以 token 为唯一事实源；业务代码只传倍率，不碰裸字号。
     */
    fun courseCardLocationScaled(scale: Float): TextStyle =
        if (scale == 1f) {
            courseCardLocation
        } else {
            courseCardLocation.copy(
                fontSize = courseCardLocation.fontSize * scale,
                lineHeight = courseCardLocation.lineHeight * scale,
            )
        }
    /** 备忘标签 chip：12sp Normal。 */
    val tagChip = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans)
    /** 胶囊按钮：16sp SemiBold。 */
    val buttonText = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans)
    /** 文字按钮（设置-通知与提醒「发布」）：16sp Medium，弱于胶囊按钮的 SemiBold。 */
    val textButton = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 底栏标签：11sp Medium。 */
    val navLabel = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 13.sp, letterSpacing = 0.sp)
    /** 顶栏/编辑栏图标下动作标签：14sp Medium，字距 0.8sp，行高 16 不变。 */
    val actionLabel = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 16.sp, letterSpacing = 0.8.sp)

    // ---------- 日历 / 数字族 ----------
    /** 日历星期：16sp SemiBold。 */
    val calendarWeekday = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 日历日号：16sp SemiBold。 */
    val calendarDay = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** 日程页「回到今天」/ 课表页「返回本周」：16sp SemiBold。 */
    val calendarAction = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** 课表页顶栏周数选择胶囊：17sp SemiBold，特殊展示字号；仅胶囊使用，行高 20 不变。 */
    val weekPill = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 20.sp, letterSpacing = 0.sp)
    /** 周数选择卡内数字：23sp Medium，常规阶梯最大档；仅周数选择卡方格使用，行高 24 不变。 */
    val weekGridNumber = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)

    /**
     * [weekGridNumber] 的等比缩放形态：字号与行高同乘 [scale]，供窄窗/矮窗下周数弹窗
     * 整体等比缩小使用（scale 由 `weekPickerGeometry` 统一计算）。
     *
     * 派生只发生在本文件，字号数值仍以 token 为唯一事实源；业务代码只传比例，不碰裸字号。
     */
    fun weekGridNumberScaled(scale: Float): TextStyle =
        weekGridNumber.copy(
            fontSize = weekGridNumber.fontSize * scale,
            lineHeight = weekGridNumber.lineHeight * scale,
        )

    /** 周数/重复设置方格：20sp Medium。 */
    val weekCell = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** 选择方格中文标签（星期「一」、月份「1月」）：17sp Medium，中文比数字宽，用特殊展示字号降一档防贴边。 */
    val weekCellChinese = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** 课表日期带日期行：17sp Medium，特殊展示字号（与周数选择胶囊同档）。 */
    val courseGridDate = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
    /** 时间轴刻度：12sp Medium，等宽数字。 */
    val timelineLabel = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 16.sp, letterSpacing = 0.sp).tabularNumbers()
    /** 时间轴当前时刻胶囊：11sp Medium，等宽数字。 */
    val timelineNowChip = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans, lineHeight = 16.sp, letterSpacing = 0.sp).tabularNumbers()
    /** 日期滚轮数字：32sp Medium，等宽数字。 */
    val dateWheelNumber = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans).tabularNumbers()
    /** 竖向数字滚轮：32sp Medium，等宽数字。 */
    val timeWheelNumber = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans).tabularNumbers()
    /** 横向数字滚轮：40sp Medium，等宽数字，特殊展示字号。 */
    val horizontalWheelNumber = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans).tabularNumbers()
    /** 滚轮单位：16sp Medium。 */
    val wheelUnit = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = FreshSans)
    /** 倒计时数字：23sp SemiBold，等宽数字。 */
    val countdownNumber = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans).tabularNumbers()
    /** 倒计时单位：14sp Normal，等宽数字。 */
    val countdownUnit = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFamily = FreshSans).tabularNumbers()
    /** 概览统计数字：23sp SemiBold，等宽数字，行高收紧到 24——默认行盒的下延留白会把「数字+标签」整组顶偏（待办概览小卡）。 */
    val statNumber = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 24.sp).tabularNumbers()

    // ---------- 头像族 ----------
    /** 账户头像圆内首字：20sp SemiBold，行高 24 与圆形留白同心（设置-账号与同步连接卡）。 */
    val avatarInitial = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = FreshSans, lineHeight = 24.sp, letterSpacing = 0.sp)
}

/**
 * 等宽数字（tabular figures）：1/0 等数字同宽，滚轮换值、倒计时跳秒时不会左右抖动。
 * 时间、倒计时、数字滚轮统一使用。
 */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * AI 对话 Markdown 的统一正字距：0.3sp，仅 Chat 模式使用。
 *
 * 对话气泡承载的是中文长段落，token 统一 `0sp` 在连排时略显紧。这里只给自然语言
 * 文本（段落、标题、列表、引用、表格）加一点正字距；行内代码与围栏代码保持 `0sp`，
 * 等宽字符本身已有固定步进。关于页文档（Document 模式）不套用。
 */
private val ChatMarkdownLetterSpacing = 0.3.sp

/**
 * 给 AI 对话 Markdown 的自然语言样式补上统一正字距。
 *
 * 与 [tabularNumbers] 一样，派生只发生在 `ui/theme`：业务代码禁止裸 `letterSpacing`，
 * 由 `ChatMarkdown` 按 Chat / Document 模式决定是否调用。
 */
fun TextStyle.withChatMarkdownLetterSpacing(): TextStyle =
    copy(letterSpacing = ChatMarkdownLetterSpacing)
