package com.fangyi.classpp.ui.ai

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.withChatMarkdownLetterSpacing
import com.mikepenz.markdown.annotator.AnnotatorSettings
import com.mikepenz.markdown.annotator.DefaultAnnotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.compose.LocalMarkdownA11yLabels
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.DefaultMarkdownAnimation
import com.mikepenz.markdown.model.MarkdownA11yLabels
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownDimens
import com.mikepenz.markdown.model.MarkdownPadding
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.ReferenceLinkHandler
import com.mikepenz.markdown.model.ReferenceLinkHandlerImpl
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownDimens
import com.mikepenz.markdown.model.markdownPadding
import com.mikepenz.markdown.model.rememberMarkdownState
import org.intellij.markdown.MarkdownElementTypes

/**
 * 关闭库给每个文本块默认套的 `animateContentSize`：流式重解析时块尺寸持续变化，
 * 尺寸 spring 会和消息列的流式钉底抢同一段时间轴，气泡/思考卡会跟着上下抖。
 * 库的尺寸动画主要服务行内图片占位→实图的过渡，AI 文本回复没有行内图片，不需要。
 */
private val NoTextSizeAnimation = DefaultMarkdownAnimation(animateTextSize = { this })

/**
 * Markdown 渲染的两种排版上下文：
 * - [Chat]：AI 对话气泡与「用前须知」文档浮层（免责声明 / 开源协议 / 隐私与政策），
 *   块间距收紧、自然语言文本带正字距，与对话气泡完全同源；
 * - [Document]：关于页更新日志，长文档，块间距与标题上间距更松，不加正字距。
 */
internal enum class ChatMarkdownMode { Chat, Document }

/**
 * AI 回复 / 关于页文档的 Markdown 渲染（GFM）：解析与块级布局交给
 * [mikepenz/multiplatform-markdown-renderer](https://github.com/mikepenz/multiplatform-markdown-renderer)，
 * 字号/字重全部映射到 [FreshTextTokens]，颜色只取当前主题槽位。
 *
 * 流式适配：
 * - `retainState = true` 在增量重解析期间保留上一次成功结果，气泡不会先闪空再出字；
 * - `immediate = true` 让新消息首帧同步解析（聊天文本量级小），避免先露出原始 Markdown；
 * - 解析仍由库异步驱动（除首帧），后续增量的整段重解析在后台完成。
 *
 * 库对 material3 是 compileOnly，运行时用的是本项目已装配的 androidx material3；
 * 图片走库默认的 NoOp transformer（AI 文本回复不加载图片，不额外引入 coil 模块）。
 *
 * 表格、标题、有序列表由 [rememberChatMarkdownComponents] 接管（见该文件 KDoc）；
 * 行内代码 / `==高亮==` 的圆角药丸由 [chatMarkdownExtendedSpans] 绘制。
 */
@Composable
internal fun ChatMarkdown(
    content: String,
    modifier: Modifier = Modifier,
    mode: ChatMarkdownMode = ChatMarkdownMode.Chat,
) {
    // 解析器会把 CRLF 的空白行拆成「EOL + 空 PARAGRAPH + EOL」，空段落按段落行高渲染出
    // 一整行空白（标题与列表之间因此出现大段空隙）；先规范为 LF 再解析。
    val markdownContent = remember(content) { content.normalizedLineEndings() }
    // 样式组的输入指纹：主题档位与模式是全部样式对象的唯一变量（字号全取静态 token）。
    // 不记忆就是流式每批增量重建一套 MarkdownColors / MarkdownTypography（含十余次
    // TextStyle.copy）/ Padding / Dimens，新实例还会让 Markdown 整棵子树跟着重排——
    // 长回复越写越卡（库构造器是 @Composable，remember 用不了，见 [ChatMarkdownStyles]）。
    val colorScheme = MaterialTheme.colorScheme
    val freshColors = MaterialTheme.freshColors
    val contentColor = LocalContentColor.current
    val density = LocalDensity.current
    val styles = remember { ChatMarkdownStyles() }
    if (styles.needsRebuild(listOf(contentColor, colorScheme, freshColors, density, mode))) {
        styles.colors = markdownColor(
            // AI 气泡 Surface 的内容色 = onSurface，行内文字/表格/引用统一跟它走
            text = contentColor,
            codeBackground = colorScheme.surfaceContainerHigh,
            inlineCodeBackground = colorScheme.surfaceContainerHigh,
            dividerColor = freshColors.onSurfaceCard,
            tableBackground = Color.Transparent,
            // ==高亮== 的默认色是未装配的 secondaryContainer（M3 紫色基线），改用已装配槽位
            highlightText = contentColor,
            highlightBackground = colorScheme.surfaceContainerHigh,
        )
        styles.textLink = TextLinkStyles(
            style = SpanStyle(
                color = colorScheme.primary,
                textDecoration = TextDecoration.Underline,
            ),
        )
        // Chat 模式的自然语言文本补统一正字距（见 [withChatMarkdownLetterSpacing]）：对话气泡里的
        // 中文长段落连排偏紧；Document 模式（更新日志）是长文档排版，保持 token 原值。
        // 行内代码与代码块不加，等宽字符本身已有固定步进。
        styles.typography = markdownTypography(
            text = FreshTextTokens.chatBody.markdownSpacing(mode),
            code = FreshTextTokens.chatCodeBlock,
            inlineCode = FreshTextTokens.chatInlineCode,
            // 标题层级 23 / 20 / 16 / 14sp：两种模式共用同一套字号，只有块间距与字距不同
            h1 = FreshTextTokens.chatHeading1.markdownSpacing(mode),
            h2 = FreshTextTokens.chatHeading2.markdownSpacing(mode),
            h3 = FreshTextTokens.chatHeading3.markdownSpacing(mode),
            h4 = FreshTextTokens.chatHeading4.markdownSpacing(mode),
            h5 = FreshTextTokens.chatHeading4.markdownSpacing(mode),
            h6 = FreshTextTokens.chatHeading4.markdownSpacing(mode),
            // 库只用 quote.color 画引用 bar；引用正文由自定义 blockQuote 在子树内换成 secondaryText
            quote = FreshTextTokens.chatBody
                .copy(color = freshColors.secondaryText)
                .markdownSpacing(mode),
            paragraph = FreshTextTokens.chatBody.markdownSpacing(mode),
            ordered = FreshTextTokens.chatBody.markdownSpacing(mode),
            bullet = FreshTextTokens.chatBody.markdownSpacing(mode),
            list = FreshTextTokens.chatBody.markdownSpacing(mode),
            table = FreshTextTokens.chatTable.markdownSpacing(mode),
            // 链接色不能进 token（token 不含颜色），在调用处按主题取 primary
            textLink = styles.textLink,
            alertTitle = FreshTextTokens.chatHeading3.markdownSpacing(mode),
        )
        styles.padding = markdownPadding(
            block = when (mode) {
                ChatMarkdownMode.Chat -> MarkdownChatBlockSpacing
                ChatMarkdownMode.Document -> MarkdownDocumentBlockSpacing
            },
            listIndent = MarkdownListIndent,
        )
        styles.dimens = markdownDimens(
            blockQuoteThickness = MarkdownQuoteBarThickness,
            tableCellWidth = MarkdownTableCellWidth,
            tableCellPadding = MarkdownTableCellPadding,
        )
    }
    val colors = styles.colors
    val textLink = styles.textLink
    val typography = styles.typography
    val padding = styles.padding
    val dimens = styles.dimens
    val components = rememberChatMarkdownComponents(mode)

    // 库把 **…**（STRONG）的字重硬编码为 Bold，项目禁用该档：
    // 用拦截器换成 SemiBold（见 [StrongWeightAnnotator]）。
    // settings 直接构造 DefaultAnnotatorSettings，不走 annotatorSettings()：后者的默认
    // 参数依赖 LocalMarkdownColors 等只在 Markdown 内部提供的局部量，在外层会抛
    // "No local MarkdownColors"。链接点击监听这里按 UriHandler 自建。
    val uriHandler = LocalUriHandler.current
    // 引用式链接处理器同时交给 markdownState 与 annotator settings：两处若各建一个实例，
    // **…[ref]** 这类“粗体内部的引用式链接”会解析不到。
    val referenceLinks = remember { ReferenceLinkHandlerImpl() }
    val strongAnnotator = remember { StrongWeightAnnotator() }
    val inlineCodeStyle = remember(contentColor, colorScheme) {
        FreshTextTokens.chatInlineCode.toSpanStyle().copy(
            background = colorScheme.surfaceContainerHigh,
            color = contentColor,
        )
    }
    val highlightStyle = remember(colors) {
        // 普通 ==…== 由库默认 annotatorSettings() 处理；这里补上 STRONG 内部嵌套高亮的背景
        SpanStyle(color = colors.highlightText, background = colors.highlightBackground)
    }
    val linkInteractionListener = remember(uriHandler) {
        LinkInteractionListener { link ->
            val url = (link as? LinkAnnotation.Url)?.url
            if (url != null) runCatching { uriHandler.openUri(url) }
        }
    }
    strongAnnotator.settings = remember(
        inlineCodeStyle,
        highlightStyle,
        textLink,
        linkInteractionListener,
    ) {
        chatMarkdownAnnotatorSettings(
            inlineCodeStyle = inlineCodeStyle,
            linkTextStyle = textLink,
            highlightStyle = highlightStyle,
            annotator = strongAnnotator.annotator,
            referenceLinkHandler = referenceLinks,
            linkInteractionListener = linkInteractionListener,
        )
    }
    val a11yLabels = markdownA11yLabels()
    CompositionLocalProvider(LocalMarkdownA11yLabels provides a11yLabels) {
        Markdown(
            markdownState = rememberMarkdownState(
                content = markdownContent,
                retainState = true,
                immediate = true,
                referenceLinkHandler = referenceLinks,
            ),
            colors = colors,
            typography = typography,
            padding = padding,
            dimens = dimens,
            components = components,
            annotator = strongAnnotator.annotator,
            extendedSpans = chatMarkdownExtendedSpans(),
            // 流式期间不做块级尺寸动画（原因见 NoTextSizeAnimation）
            animations = NoTextSizeAnimation,
            // 不传库默认的 fillMaxSize：短回复的气泡宽度仍按内容自适应
            modifier = modifier,
            // 正常不会走到（immediate + retainState），万一 Loading 也先显示原文而不是空白
            loading = { loadingModifier ->
                Text(
                    text = markdownContent,
                    style = FreshTextTokens.chatBody.markdownSpacing(mode),
                    modifier = loadingModifier,
                )
            },
            // 解析失败时退回原文：宁可露出标记，也不要让回复消失
            error = { errorModifier ->
                Text(
                    text = markdownContent,
                    style = FreshTextTokens.chatBody.markdownSpacing(mode),
                    modifier = errorModifier,
                )
            },
        )
    }
}

/**
 * [ChatMarkdown] 的一组样式缓存（颜色 / 链接样式 / 排版 / 内距 / 尺寸）。
 *
 * 不用 `remember` 而用「输入指纹不变就不重建」：库的 markdownColor / markdownTypography /
 * markdownPadding / markdownDimens 都标了 `@Composable`（默认值要读 MaterialTheme 与
 * LocalDensity），remember 的算子处在非组合上下文、调不到它们。样式实例参与 Markdown
 * 子树的跳过判定，流式每批换一套新实例等于把已渲染的文本整棵重排，长回复越写越卡。
 *
 * 指纹所需的主题值在组合期无条件读取，因此换主题、换深色档、换模式都会触发重建；
 * 库构造器内部另读的局部量（如 LocalDensity）随同一批输入一起进指纹。
 */
private class ChatMarkdownStyles {
    lateinit var colors: MarkdownColors
    lateinit var textLink: TextLinkStyles
    lateinit var typography: MarkdownTypography
    lateinit var padding: MarkdownPadding
    lateinit var dimens: MarkdownDimens

    private var fingerprint: List<Any?>? = null

    /** 传入本轮输入；返回 true 表示已换代，调用方需重建上面五个对象 */
    fun needsRebuild(inputs: List<Any?>): Boolean {
        if (fingerprint == inputs) return false
        fingerprint = inputs
        return true
    }
}

/**
 * Markdown 无障碍标签中文化：库默认是英文（读屏会中英混读）。
 *
 * [MarkdownA11yLabels] 的函数字段不是 `@Composable`，所以先取 `Context.resources`，
 * 再在 lambda 里 `getString`；字符串标签走 `stringResource` 参与配置变更重建，整组对象
 * 只在文案/资源实例变化时重建（流式每批增量不重新组装）。
 *
 * 已知限制：M3 Checkbox 的 “Checked/Unchecked” 是库内硬编码，无法通过本组标签覆盖。
 */
@Composable
private fun markdownA11yLabels(): MarkdownA11yLabels {
    val resources = LocalContext.current.resources
    val blockquote = stringResource(R.string.markdown_a11y_quote)
    val codeBlock = stringResource(R.string.markdown_a11y_code_block)
    val codeFallbackLanguage = stringResource(R.string.markdown_a11y_code_fallback)
    val copyCode = stringResource(R.string.markdown_a11y_copy_code)
    return remember(resources, blockquote, codeBlock, codeFallbackLanguage, copyCode) {
        MarkdownA11yLabels(
            blockquote = blockquote,
            codeBlock = codeBlock,
            codeBlockWithLanguage = {
                resources.getString(R.string.markdown_a11y_code_block_with_language, it)
            },
            codeLanguage = { resources.getString(R.string.markdown_a11y_code_language, it) },
            codeFallbackLanguage = codeFallbackLanguage,
            copyCode = copyCode,
            alert = { resources.getString(R.string.markdown_a11y_alert, it) },
        )
    }
}

/**
 * 构造 Markdown 行内注解设置；独立成纯函数便于 JVM 单测校验高亮 / 行内代码样式。
 *
 * [highlightStyle] 同时覆盖普通 `==…==`（库默认设置）与 `**==…==**` 的嵌套路径：
 * 后者走 [StrongWeightAnnotator.settings]，此前是空 [SpanStyle]，嵌套高亮因此没有底色。
 */
internal fun chatMarkdownAnnotatorSettings(
    inlineCodeStyle: SpanStyle,
    linkTextStyle: TextLinkStyles,
    highlightStyle: SpanStyle,
    annotator: MarkdownAnnotator,
    referenceLinkHandler: ReferenceLinkHandler,
    linkInteractionListener: LinkInteractionListener?,
): AnnotatorSettings = DefaultAnnotatorSettings(
    linkTextSpanStyle = linkTextStyle,
    codeSpanStyle = inlineCodeStyle,
    annotator = annotator,
    referenceLinkHandler = referenceLinkHandler,
    linkInteractionListener = linkInteractionListener,
    highlightSpanStyle = highlightStyle,
)

/**
 * CRLF / 孤立 CR 统一规范为 LF。
 *
 * 解析器会把 CRLF 的空白行解析成「EOL + 空 PARAGRAPH + EOL」，空 PARAGRAPH 会按
 * `chatBody` 的行高渲染出一整行空白，标题与列表之间因此多出约 24sp 的空隙。
 * 仓库里的 raw markdown 在 Windows 上会被 checkout 成 CRLF，需在解析前抹平。
 */
private fun String.normalizedLineEndings(): String =
    if ('\r' !in this) this else replace("\r\n", "\n").replace('\r', '\n')

/**
 * Chat 模式给 Markdown 自然语言样式（段落/标题/列表/引用/表格）补统一正字距；
 * Document 模式（更新日志）保持 token 原值。
 */
internal fun TextStyle.markdownSpacing(mode: ChatMarkdownMode): TextStyle =
    if (mode == ChatMarkdownMode.Chat) withChatMarkdownLetterSpacing() else this

/** Chat 模式块间距：4dp，段落/代码块/表格之间不再黏连。 */
private val MarkdownChatBlockSpacing = 4.dp

/** Document 模式块间距：8dp，长文档章节之间需要更多呼吸。 */
private val MarkdownDocumentBlockSpacing = 8.dp

/** 列表缩进：16dp，嵌套列表层级更清楚（库默认 8dp 偏浅）。 */
private val MarkdownListIndent = 16.dp

/** 引用 bar 厚度：3dp，从“近黑细线”变成可识别的引用标记。 */
private val MarkdownQuoteBarThickness = 3.dp

/** 表格列宽：120dp，两列表格可在手机内容区内放下；三列仍由库横向滚动兜底。 */
private val MarkdownTableCellWidth = 120.dp

/** 表格单元格内距：8dp，表格高度比库默认 16dp 明显收紧。 */
private val MarkdownTableCellPadding = 8.dp

/**
 * STRONG（`**…**`）字重覆盖：库在行内注解里把 Bold 写死，项目禁用 Bold。
 *
 * 拦截 STRONG 节点：压入 [FreshTextTokens.chatStrong]（SemiBold），再把子节点交回库的
 * 默认行内渲染；其余节点返回 false 走库的默认逻辑。[settings] 必须由调用方在构造后、
 * 首次解析前回填——annotator 与 AnnotatorSettings 互相引用（settings 持有 annotator，
 * annotator 递归子节点时又需要 settings）。
 */
internal class StrongWeightAnnotator {
    lateinit var settings: AnnotatorSettings

    val annotator: MarkdownAnnotator = markdownAnnotator(annotate = { markdown, node ->
        if (node.type == MarkdownElementTypes.STRONG) {
            pushStyle(FreshTextTokens.chatStrong.toSpanStyle())
            buildMarkdownAnnotatedString(markdown, node.children, settings)
            pop()
            true
        } else {
            false
        }
    })
}
