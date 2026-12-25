package com.fangyi.freshui.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOutExpo
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI

/**
 * 全局动效规格（时长 / 曲线 / 弹簧）的唯一定义点：动画调用点从这里取 token，
 * 调整节奏只动这一个文件。曲线名沿用 Material Motion 语义——[Standard] 标准
 * （先加速后减速）、[Decelerate] 减速（起点即全速、单调收慢，用于进场与微交互）、
 * [Accelerate] 加速（先慢后快，用于退场收场）；另有整页覆盖层与浮层共用的
 * [Overlay]（iOS 风格强非线性，前重后轻）。
 *
 * 仅供单一效果使用的参数（视差比例、手势阈值等）不在此列，留在各效果文件内。
 */
object Motion {
    /**
     * 微交互统一节奏：选中态、描边生长、开关、颜色渐变等小状态切换共用
     * （配合 [Decelerate]）。原先散落在多个组件文件里的 150ms 内联值收编于此。
     */
    const val FastMillis = 150

    /**
     * tab 转场时长：旧页居中缩小淡出、新页从相对方向整屏滑入，新旧页所有属性共用
     * [Overlay] 一条曲线、同帧启动。时长与 [PageEnterMillis] 同值——tab 切换与
     * 设置页覆盖层进场保持同一套整页手感。课表跨多周跳转（旧周缩小淡出 + 目标周
     * 相对方向滑入）与它同源，改这里两处同步。想让节奏更利落可下调（440ms 左右），
     * 曲线不变。
     */
    const val TabMillis = 520

    /**
     * tab 转场旧页缩小目标：居中缩到该倍率、同时淡出至透明。越小收缩感越强
     * （iOS 风格 0.9；想更含蓄可上调至 0.94 左右）。课表跨多周跳转的旧周快照
     * 复用同一倍率。
     */
    const val TabShrinkScale = 0.9f

    /**
     * 编辑态过渡时长：整段转场共用同一时长——顶栏 ↔ 编辑栏（ScheduleScreen 内
     * AnimatedContent，配 [Standard]：起步更缓，避免顶栏的大位移在 [Overlay] 前段
     * 一口气窜完）、课程网格收拢（编辑进度 Animatable）、底部渐变遮罩与底部导航栏
     * 的 AnimatedVisibility（三者配 [Overlay]）。同一个 editing 翻转同帧启动，
     * 各处才能严格同步。想更快收场可下调（300ms 左右），两套曲线都不变。
     */
    const val EditMillis = 450

    /**
     * 整页覆盖层（设置页、个性化子页）进场时长：整页右滑入，配合 [Overlay]。
     * 子页转场必须与设置页覆盖层本身同源，同源才有连续感。
     * [Overlay] 前重后轻，观感比总时长短；偏快再往上加，560ms 左右封顶。
     */
    const val PageEnterMillis = 520

    /** 整页覆盖层退场时长：同方向右滑出，比进场短一些，返回更利落。 */
    const val PageExitMillis = 380

    /**
     * 日程页台历三态转场（01→02→04 及反向、02 点卡重播）的吸附时长：
     * 三段转场与重播共用 [Overlay] 同一条曲线，松手后从当前进度收束到目标态。
     * 取值由设计稿节奏定，约 380ms；改这里全局同步。
     */
    const val AgendaSnapMillis = 450

    /**
     * 01 落定后的收角时长：02→01 展开动画结束时图片已铺满全屏，机身圆角再单独
     * 渐收成直角，作为展开动画的短尾；配合 [Decelerate]，不阻塞手势。
     */
    const val AgendaCornerFadeMillis = 320

    /**
     * 日程页换图淡入时长：02 态点日历切查看日期（随机轮播按日命中新图）、图片浮层
     * 换选等背景图变化时，新图在旧图上单向淡入（cross-dissolve）——旧图恒满强度
     * 垫底、新图盖上淡入，双向各淡一半会在中段同时半透明、透出页面底色。新图等
     * Coil 解码就绪才起播，本时长只花在真正的淡入上、不被磁盘解码吃掉。配合
     * [Overlay]——与台历吸附（[AgendaSnapMillis]）同族节奏，前重后轻，换图干脆。
     */
    const val AgendaImageFadeMillis = 450

    /**
     * 课表背景「解码原图 → 预模糊纹理」的淡入时长：纹理烘焙完成时新纹理在解码原图
     * 上单向淡入（与日程页换图 [AgendaImageFadeMillis] 同一 cross-dissolve 手法——
     * 底图恒满强度垫底、新纹理盖上淡入，消除清晰→模糊的瞬切），配合 [Overlay]。
     * 只用于首次出纹理；纹理替换（换图 / 改模糊度重烘焙）与回退原图直接切换，这两类
     * 都发生在设置页覆盖层之下。独立成 token——调这里不动日程页换图节奏。
     */
    const val ScheduleImageFadeMillis = 450

    /**
     * 日历卡（DayCalendar）换页横滑时长：展开态箭头翻月/跨月跳转时整月网格横向滑动
     * 换页，折叠态箭头翻周同样横滑换行——新旧两层同帧启动、共用 [Overlay] 一条曲线，
     * 前重后轻，与台历吸附（[AgendaSnapMillis]）同族节奏。月切换时外框高度在 5/6 行
     * 之间随同一进度插值，底栏不跳。想更利落可下调（380ms 左右），曲线不变。
     */
    const val AgendaCalendarSwitchMillis = 450

    /**
     * 日历卡（DayCalendar）折叠/展开松手吸附时长：拖拽松手后进度收束到展开或单行周
     * 视图的节奏，配合 [Standard]——普通缓动（先加速后减速），不用弹簧收尾。
     */
    const val AgendaCalendarFoldMillis = 520

    /** 浮层（OverlaySheet）入场时长：从屏幕底部滑入，配合 [Overlay]。 */
    const val SheetEnterMillis = 400

    /** 浮层出场时长：向下滑出，配合 [Overlay]。 */
    const val SheetExitMillis = 360

    /**
     * 半屏浮层（OverlaySheet 的 [halfScreenEnabled] 形态）入场时长：配合 [Overlay]。
     * 内容短的半屏浮层轻快来去，节奏比全屏浮层（[SheetEnterMillis]）快一档。
     * 独立成 token——调半屏节奏不动全屏浮层，反之亦然。
     */
    const val HalfScreenEnterMillis = 240

    /**
     * 半屏浮层出场时长：配合 [Overlay]。独立于 [HalfScreenEnterMillis]；
     * 比全屏浮层（[SheetExitMillis]）短一拍的收场节奏。
     */
    const val HalfScreenExitMillis = 200

    /**
     * 底部弹出选择卡（BottomSelectSheet）入场时长：从屏幕底部滑入，配合 [Overlay]。
     * 与浮层 [SheetEnterMillis] 同值起步，但独立成 token——选择卡族调节奏不动浮层，
     * 反之亦然。
     */
    const val BottomSheetEnterMillis = 400

    /**
     * 底部弹出选择卡（BottomSelectSheet）出场时长：向下滑出，配合 [Overlay]。
     * 独立于浮层 [SheetExitMillis]；比入场短一拍的收场节奏与浮层保持一致。
     */
    const val BottomSheetExitMillis = 340

    /**
     * 遮罩弹窗（FadeOverlayDialog）淡入淡出时长：遮罩与卡片共用同一条透明度，
     * 进场 [Decelerate]、退场 [Accelerate]。
     */
    const val DialogMillis = 200

    /**
     * AI 思考光场「出现」时长：整片光场自下而上轻微浮入（纵向位移与 alpha 同步），
     * 光斑同时向外散开、开始游动，配合 [Decelerate]——起步即全速、收尾渐缓。
     * 光斑各自的 Lissajous 周期与整片配色轮换节奏属单一效果参数，留在
     * AiThinkingAurora 内。
     */
    const val AiAuroraEnterMillis = 600

    /**
     * 光场「退出」时长：回答结束 / 收起浮层时整片光场下沉并淡出，光斑同时回落到基准位，
     * 配合 [Accelerate]。比进场长一拍，彩色光场从容退场、不与收尾文字抢注意力；
     * 退场播完 AiThinkingAurora 卸载整层，空闲不保留全屏离屏图层。
     */
    const val AiAuroraExitMillis = 900

    /**
     * 发送后列表「接住」新气泡的滚动时长：新消息入列时不再下一帧硬跳到底，而是用
     * 这一小段滚动把气泡托上来。配合 [Overlay]——前重后轻，起步吃掉大部分距离、
     * 尾巴轻收，与浮层进出场同族。
     * 只用于离散新消息；流式逐字走逐帧平滑跟底（追 maxValue），不套固定时长动画。
     */
    const val ChatScrollCatchMillis = 200

    /**
     * AI 回复气泡的高度过渡：流式正文按解析批次生长时，卡片会一段一段突然变高，
     * 再让列表补滚就成了「突然变长又猛地闪现上移」。这一小段 tween 把整条消息
     * （思考卡 + 气泡）的高度增量摊平；流式跟底只追它逐帧写回的 maxValue。
     * 与库的逐块 `animateContentSize` 不同：单节点、非 spring、不复用块槽位，
     * 不会在 Markdown 块重排时来回伸缩。
     */
    const val ChatBubbleResizeMillis = 150

    /**
     * 弹出菜单内容层淡入时长（alpha 0→1），与进场果冻曲线同帧启动。
     * 淡入只作用于内容行——毛玻璃卡壳在本组件内不淡入（整卡只在进出场首尾一个
     * [PopupCardFadeMillis] 短窗内由宿主缩放层统一淡入淡出，中段恒满强度）：
     * 整卡长时间半透明会把锐利背景混进毛玻璃，模糊看起来「由弱变强」（6f7cae7 存档的
     * 已知问题，分层方案由弹层卡壳的自绘实现（PopupMenuCard）承担）。
     */
    const val PopupFadeMillis = 120

    /**
     * 弹出菜单退场时长：scale 1→0.8 与内容淡出共用，同步收尾（进场是 fade 先行、scale 收尾，
     * 退场若沿用不同时长会出现「alpha 已归零、scale 还在隐形缩小」的空窗）。
     * 配合 [Accelerate]，比进场短，收起更利落。
     */
    const val PopupExitMillis = 120

    /**
     * 弹层整卡（白底卡壳 + 柔影留白，含内容）进出场首尾的淡入淡出窗口时长：进场开头
     * 本窗口内整卡淡入、退场最后同样长的尾窗内整卡淡出，其余时段恒满强度。整卡长时间
     * 半透明会把锐利背景混进毛玻璃、模糊看起来「由弱变强」（6f7cae7 存档的已知问题），
     * 故淡入淡出压在首尾短窗内——只软化「凭空出现 / 凭空消失」的生硬切变，不给伪影
     * 留可见窗口。内容层的长淡入另见 [PopupFadeMillis]。
     */
    const val PopupCardFadeMillis = 100

    /** 弹出菜单进场起始缩放（退场缩回同值）；投影强度按 scale 距该值的进度渐入（PopupMenuPopup）。 */
    const val PopupEnterStartScale = 0.3f

    /**
     * 容器高度/进出场 tween 的通用时长：待办顶栏特殊胶囊进出场、动作行让位、通知卡
     * 与重复设置结束卡的内容高度过渡共用（进场配 [Decelerate]、退场配 [Accelerate]）。
     * 内容区展开/收起（Expandable）已改用 iOS 风格弹簧，见 [expandSpring] /
     * [collapseSpring]。
     */
    const val ExpandMillis = 300

    /**
     * 内容区展开弹簧（Expandable 高度动画，iOS 风格）：欠阻尼（ζ=0.8）中低刚度，
     * 收尾过冲约总高的 1.5%（小内容区约 1~2dp）——卡片底缘先多撑一点再落定，
     * 贴近 iOS 系统展开手感；感知时长约 0.4s，与旧 300ms tween 同档。
     * 内容不加淡入淡出（窗帘式揭示、全程实色，同 iOS DisclosureGroup）。
     * 配套变化（chevron 旋转、周边让位）必须同用本弹簧，同帧启动、同帧落定。
     */
    fun <T> expandSpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.8f,
        stiffness = Spring.StiffnessMediumLow,
    )

    /**
     * 内容区收起弹簧：临界阻尼（无过冲）——欠阻尼向 0 收束会过冲到负高度，被裁剪
     * 在 0 反而突兀，且尺寸转负有布局风险；无过冲收束与 [expandSpring] 同族，
     * 展开/收起观感一致。
     */
    fun <T> collapseSpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    /**
     * [expandSpring] 的归一化比例（0..1）重载：曲线完全一致，只把吸附阈值改为显式
     * 传入——弹簧默认阈值 0.01 在像素单位上不可见，但在**高度比例**上意味着收尾一帧
     * 吸附掉总高的 1%~1.5%（机理见 [settle] 的 KDoc）：多行合计数百 dp 的槽位堆叠
     * 会一帧跳变数个 dp，肉眼可见地顿一下。比例单位须传「不足一像素」的值
     * （如 `0.5f / 像素高`）。
     */
    fun expandSpring(visibilityThreshold: Float): FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.8f,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = visibilityThreshold,
    )

    /** [collapseSpring] 的比例重载：曲线与 [collapseSpring] 一致，吸附阈值语义同 [expandSpring] 的比例重载。 */
    fun collapseSpring(visibilityThreshold: Float): FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = visibilityThreshold,
    )

    /**
     * 拖拽重排时长：条目避让位移（长按拖拽排序时其余条目让位）、拖拽浮层落位与缩放
     * 三条动画共用同一条时长——同一个松手事件触发的动画同帧启动、同帧收尾，
     * 浮层落点与其余条目就位才会严格对齐；配合 [Decelerate]。
     * 无效区域回弹例外：走 [Settle] 弹簧（无过冲），不走这条时长。
     */
    const val ReorderMillis = 220

    /**
     * 待办顶栏特殊胶囊（特殊分组页/标签页胶囊）的邻粒避让时长：胶囊进出场与邻粒移动
     * 分两段先后播放（TodoTopBar）——进场先让位（宽度槽在胶囊隐形时张开，邻粒移到位）、
     * 退场末尾再收拢（胶囊淡出完毕，宽度槽塌掉、邻粒合拢），本值是让位/收拢这一段的
     * 时长，让位配 [Decelerate]、收拢配 [Accelerate]。
     */
    const val TodoPillPlaceMillis = 220

    /**
     * 待办顶栏特殊胶囊自身的淡入时长：邻粒让位完成后，胶囊才在就位的槽位里淡入——
     * 「先腾地方、再现身」。配合 [Decelerate]。
     */
    const val TodoPillEnterMillis = 220

    /**
     * 待办顶栏特殊胶囊自身的淡出时长：胶囊先在原位谢幕，淡出完毕邻粒才开始收拢——
     * 「先谢幕、再收桌」。配合 [Accelerate]；比淡入短一拍，与 Sheet/Popup 族进出场
     * 节奏一致。
     */
    const val TodoPillExitMillis = 180

    /**
     * 待办顶栏分组条滚动收束时长：特殊分组页/标签页打开时分组条从当前滚动位滚回首位
     * （animateScrollTo(0)），配合 [Overlay]——前重后轻，与台历吸附（[AgendaSnapMillis]
     * 配 [Overlay]）同一手感。这是点击触发的导航性位移而非松手回弹，故用 tween 而非
     * [Settle] 弹簧：节奏确定，且与全 app 转场时长语义对齐。
     */
    const val TodoPillRowSnapMillis = 400

    /**
     * 待办列表卡片进场时长：列表项淡入（LazyColumn animateItem 的 fadeInSpec，TodoList）。
     * 配合 [Decelerate]——起步即全速。animateItem 的进出场只动透明度、不动尺寸，占位
     * 由邻居的避让动画让出，两条动画同帧启动才有「让位到位、内容渐显」的整体感。
     */
    const val TodoCardEnterMillis = 260

    /**
     * 待办列表卡片退场时长：列表项淡出（animateItem 的 fadeOutSpec）。配合 [Accelerate]
     * ——与 [Decelerate] 成同族曲线对。条目移除时占位立即释放，其余项由
     * [TodoCardPlaceDelayMillis] 延迟本值后再滑合缺口——本值即「退场卡谢幕」到
     * 「余卡收拢」的分界：两段先后播放，删除不再是一枚淡出中的卡与滑上的邻居交叠。
     */
    const val TodoCardExitMillis = 220

    /**
     * 待办列表卡片避让收拢时长：增删/跨组移动后，其余卡片与分区滑合缺口的节奏
     * （animateItem 的 placementSpec）。配合 [Decelerate]——起步即全速、贴着上一帧的
     * 内容位置跟手让位。与 [ReorderMillis] 同档（同为「条目避让位移」语义）但独立成
     * token——那是分组管理页拖拽重排的节奏，跨屏共用会互相牵动。
     */
    const val TodoCardPlaceMillis = 220

    /**
     * 待办列表卡片避让收拢的启动延迟：条目退场帧（key 集缺项——侧滑删除 / 撤回 / 彻底
     * 删除 / 取消归档等列表变短的帧，以及勾选完成/取消完成的完成态换位、分组折叠、分类
     * 菜单显隐、退出编辑收回折叠卡这些条数不变但有卡退场的帧）里，其余条目先停在原位，
     * 等退场卡按 [TodoCardExitMillis] 完整谢幕，再按 [TodoCardPlaceMillis] 滑合缺口——
     * 「先消失、余卡再靠拢」。条目移除当帧占位即释放，若避让同帧起步，淡出中的旧卡与
     * 滑上的邻居会整段交叠（旧实现只比条数，勾选完成的换位退场漏判，重叠正出在这里）。
     * 只加在退场帧：新增 / 排序 / 跨组移动这些 key 集不变的位移仍同帧起步，不拖慢该
     * 立即反馈的避让。
     */
    const val TodoCardPlaceDelayMillis = TodoCardExitMillis

    /**
     * 待办列表卡片进场的延迟：animateItem 的 fadeInSpec 用带 delay 的 tween（TodoList）
     * ——退场卡先谢幕一拍，同位置补位的新卡才淡入。重复待办完成一期后窗口前移，「下一期」
     * 卡与刚退场的卡内容几乎相同、又大概率落在同一位置，若与退场淡出交叉同跑，观感就是
     * 同一张卡闪了一下；延迟让两段动画错开（退场 [TodoCardExitMillis] 先走完大半），完成
     * 读作「勾上的卡退场、下一天再出现」。折叠展开、恢复删除等其余进场同样吃到这一拍，
     * 统一为「先腾位、再现身」的节奏（与 [TodoPillEnterMillis] 的胶囊编排同语义）。
     */
    const val TodoCardEnterDelayMillis = 120

    /**
     * 待办勾选完成的「停一拍」：勾选手势先在 UI 层乐观生效（TodoScreen 的 completionEcho
     * 回显覆盖卡片完成态，勾选与划线动画当帧起播），延后本值再落库——仓库回流触发的
     * 列表重排（退场/避让/补位进场）等完成反馈播完才开始，反馈不被重排动画截断。
     * 取值盖过 Checkbox 勾选与 NoteCard 划线过渡（[FastMillis]）的时长即可。
     */
    const val TodoCardCompleteSettleMillis = 180

    /**
     * 待办倒计时完成退场时长：卡片左区倒计时标签「左移淡出」的节奏（NoteCard 的
     * CountdownExitSlot，勾选完成当帧起播）。配合 [Accelerate]——退场收场，与划线
     * 过渡（[FastMillis]）几乎同时起播、同时档收束。
     */
    const val TodoCountdownExitMillis = 160

    /**
     * 待办倒计时退场时右区内容跟随的启动延迟：标签先走、内容随后跟上——倒计时左移
     * 淡出先播一拍，槽位收拢（内容左移让位）延后本值再启动，「先…跟随」的两段错拍。
     * 取消完成的入场（标签淡入回归、内容右移让位）用同一拍镜像。
     */
    const val TodoCountdownFollowDelayMillis = 60

    /**
     * 待办倒计时让位后右区内容跟随左移的时长：倒计时槽位宽度从自然宽收缩到 0（或反向
     * 张回）的节奏，内容由布局自动跟随。配合 [Decelerate]——与 [TodoCardPlaceMillis]
     * 同语义（条目内让位位移）但独立成 token：那是列表级避让收拢，这是卡内让位，
     * 跨效果共用会互相牵动。
     */
    const val TodoCountdownFollowMillis = 180

    /**
     * 开倒计时的待办勾选完成的「停一拍」：[TodoCardCompleteSettleMillis] 的倒计时版。
     * 取值盖过倒计时退场与内容跟随的总长（[TodoCountdownExitMillis] 与
     * [TodoCountdownFollowDelayMillis] + [TodoCountdownFollowMillis] 取大者），倒计时
     * 待办的完成反馈比普通待办多一拍，播完再落库、列表重排才开始。
     */
    const val TodoCountdownCompleteSettleMillis = 260

    /**
     * 元素模糊浮现入场时长：透明度、上浮、缩放、散焦四条属性同帧起播、同帧走完
     * （BlurReveal），元素从满糊中浮上来聚焦落定。配合 [Standard]。
     */
    const val BlurRevealEnterMillis = 260

    /**
     * 元素模糊消失退场时长：四条属性反向同帧走完，播完后节点退出组合（BlurReveal）。
     * 配合 [Standard]；比入场短一档，消失时手感干脆。
     */
    const val BlurRevealExitMillis = 200

    /**
     * 让位 → 浮现展开（RevealExpandable）的槽位让位时长：出现时槽位高度先在内容全透明的
     * 状态下从 0 长到全高、邻卡逐帧被推开，配合 [ExpoOut]——前段极快、长尾轻收，大部分
     * 让位在头一百毫秒内走完，「腾地方」先于内容现身。退场不用本值：收起仍走
     * [collapseSpring]（内容先谢幕，槽位再收拢）。
     */
    const val RevealSlotExpandMillis = 300

    /**
     * 槽位让位到内容浮现的领先量（RevealExpandable）：从槽位张开的瞬间算起，播到本值时
     * 高度已走进 [ExpoOut] 的约 97.9%（160/300，cubic-bezier(0.16,1,0.3,1) 采样；
     * 150ms 处 97.2% 太贴线），剩下不到 3% 由 [RevealSlotExpandMillis] 的长尾收完——
     * 内容此时才起播 [BlurRevealEnterMillis] 的模糊浮现，两段尾段重叠约 140ms，读作
     * 「让位将尽、卡片顺势浮现」。须保证 [ExpoOut] 在本时刻进度 ≥ 0.97
     * （守卫见 RevealSlotTimingTest）。
     */
    const val RevealSlotLeadMillis = 160

    /**
     * 文字交叉模糊的交叉淡入总时长（BlurText）：旧字淡出、新字淡入共用一条进度。
     * 单次换字真实总时长 = [BlurTextAttackMillis] + [BlurTextReleaseMillis]，
     * 三条互相对齐，改一边记得补另一边。
     */
    const val BlurTextFadeMillis = 320

    /**
     * 换字瞬间从 0 糊到满的时长（BlurText）：攻击一到位就立刻开始散，中间不留保持段；
     * 半途再换字会从当前模糊值重新攻击（先快后慢），连续换字因此全程都糊着，
     * 只有最后一次换字之后才真的走到底——「一直模糊、最后才清晰」。
     */
    const val BlurTextAttackMillis = 140

    /**
     * 满糊后散焦回清晰的时长（BlurText），配合 [Standard]。与 [BlurTextAttackMillis]
     * 相加即单次换字总时长，与 [BlurTextFadeMillis] 同值。
     */
    const val BlurTextReleaseMillis = 180

    /** 标准曲线：先加速后减速，页面级进出场与弹出菜单的主曲线。 */
    val Standard: Easing = FastOutSlowInEasing

    /** 减速曲线：起点即全速、此后单调减速收尾（先快后慢），进场与微交互用。 */
    val Decelerate: Easing = LinearOutSlowInEasing

    /** 加速曲线：先慢后快，退场收场用，与 [Decelerate] 成「同族曲线对」。 */
    val Accelerate: Easing = FastOutLinearInEasing

    /**
     * 整页覆盖层转场与浮层（OverlaySheet）进出场的共用曲线：iOS 风格强非线性
     * cubic-bezier(0.32, 0.72, 0, 1)（UIKit 弹层/push 同款）——起步即接近全速、
     * 大部分位移集中在开头，长尾缓慢收住，比 [Standard] 更「前重后轻」。
     * 进场与退场同一条曲线（退场只是时长更短，同 iOS pop/dismiss），
     * 遮罩、视差等从同一进度派生，自动跟随这一条。
     */
    val Overlay: Easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    /**
     * 强减速曲线：cubic-bezier(0.16, 1, 0.3, 1)（Material 的 EaseOutExpo）——起步即近全速、
     * 长尾极缓，位移前 1/3 就基本走完，收尾只剩「落稳」。用于槽位让位这种「先腾地方」的
     * 开场位移（[RevealSlotExpandMillis]）；与整页层级交叉的进场放大同源（同为 EaseOutExpo，
     * 那边按单效果参数自包含在 CrossPageSpec 内）。
     */
    val ExpoOut: Easing = EaseOutExpo

    /**
     * 页面切换的层级交叉时序（[CrossPageSpec]）：「旧页原位沉退、新页延迟后浮入」的
     * 整页换内容，用于待办页顶栏分组切换（TodoScreen 的 [CrossPages]）。
     * 取值即 [CrossPageSpec] 默认值（Cresto 原版调参）：进场延迟 100（旧页先退出
     * 一小段再让位）、淡入 200 + 放大 400（EaseOutExpo 快收）、退场淡出 200 + 缩小 600
     *（alpha 归零即卸载，缩小长尾在隐形中收完）、幅度端点 0.95。
     */
    val PageJumpCross: CrossPageSpec = CrossPageSpec()

    /**
     * 松手回弹归位弹簧：无过冲（NoBouncy）、中低刚度，接近终点自然减速停住。
     * 当前用于浮层拖拽松手后的回位（跟手 snapTo 之后的收尾），
     * 以及待办顶栏分组条的极限橡皮筋回弹（Overscroll 效果的回弹 spec）。
     */
    val Settle: AnimationSpec<Float> = settle(Spring.DefaultDisplacementThreshold)

    /**
     * [Settle] 的带可见阈值变体。[visibilityThreshold] 是「距终点多近算到位」，它同时决定
     * 弹簧提前收站的时刻与**末帧吸附的幅度**——动画循环在估计时长处终止，终止帧直接落到
     * 终点，而上一帧还在以正常速度运动（距终点 ≈1.3~1.5 个阈值），这段差值就是一帧内的
     * 吸附跳变。以像素为单位动画时默认 0.01 只有 0.014px，不可见；但 OverlaySheet 的进度
     * 是「浮层高度比例」，0.01 ≈ 浮层高度的 1%（约 30px+），回弹尾段会肉眼可见地窜一下。
     * 归一化单位必须传「不足一像素」的比例值（如 1f / 浮层高度 px），吸附才隐形。
     */
    fun settle(visibilityThreshold: Float): AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = visibilityThreshold,
    )

    // ---- 玻璃面液态拖拽（LiquidGlassInteraction）----
    //
    // 这一族只服务「按住鼓起 + 拖动拉伸 + 松手回弹」：幅度取面板档（鼓起 3.5dp、
    // 拉伸 3.8%、位移阻尼 0.07），比小控件档大一档以上；放大 / 位移按 tanh 渐近曲线
    // 收向渐近上限（1.07 / 20dp）——小位移段与原始增量同斜率、拖远后越涨越慢但始终
    // 在动，没有硬钳位或拐点。上限仍受投影留白约束——变形层外面还有左右上 64dp、
    // 下 96dp 的柔影留白，超出就会被宿主窗口切边。全部数值在绘制阶段读，不引入布局动画。
    //
    // 下方这组是「标准手感」（软硬值 [LiquidSoftnessDefault] = 0.5）：宿主可经
    // LocalLiquidSoftness 下发 0（最硬）～1（最软）的软硬值，两端档位见 LiquidHard* /
    // LiquidSoft*，中间线性插值（映射见 LiquidGlassInteraction 的 liquidTuning）。
    // 软端（1.09 / 24dp）仍在 64dp 留白余量内。

    /**
     * 按住不动时的鼓起量（dp）：换算成参考高度（[LiquidPressReferenceMin]～
     * [LiquidPressReferenceMax]）上的约 1.5%～3.9% 放大——200dp 高的卡约 +1.7%，
     * 45dp 的矮控件按 80dp 参考高度向上取约 +3.9%，读作被手指按鼓起来。
     */
    const val LiquidPressLiftDp = 3.5f

    /** 鼓起换算的高度下限：比它矮的控件（45dp 胶囊）按此向上取，鼓起上限约 3.9%。 */
    val LiquidPressReferenceMin: Dp = 80.dp

    /** 鼓起换算的高度上限：比它高的卡按此向下取，鼓起仍看得见（约 1.5%）而不被摊薄。 */
    val LiquidPressReferenceMax: Dp = 240.dp

    /**
     * 拖动拉伸比：轴向位移每满一个短边，该轴原始增量 3.8%（再乘方向投影与长宽比惩罚）；
     * 纵向参考长度随拖拽比例收缩到短边的 60%，纵向拖起来更明显。
     */
    const val LiquidStretchRatio = 0.038f

    /**
     * 位移阻尼（局部斜率）：位移按 `渐近上限 × tanh(阻尼 × 轴向位移 / 渐近上限)` 走，
     * 小位移段近似线性跟手（斜率即本值），拖远后平滑收向 [LiquidMaxTranslationDp]。
     */
    const val LiquidTranslationDamping = 0.07f

    /**
     * 放大渐近上限：鼓起 + 拉伸的总放大增量按 `上限增量 × tanh(原始增量 / 上限增量)`
     * 收敛——小位移段与原始增量同斜率、拖得越远涨得越慢，但不会被截停（没有硬钳位
     * 或拐点）。上限值受投影留白约束（放大 + 位移不能把卡缘推出留白、被宿主窗口切掉）。
     */
    const val LiquidMaxScale = 1.07f

    /** 位移渐近上限（dp）：同 [LiquidMaxScale]，同为投影留白约束，tanh 渐近逼近。 */
    const val LiquidMaxTranslationDp = 20f

    /** 软硬滑杆默认位置：0 = 最硬、1 = 最软，0.5 即上面这组标准手感（面板档参数）。 */
    const val LiquidSoftnessDefault = 0.5f

    /** 硬端（软硬值 0）：按压鼓起量（dp）。 */
    const val LiquidHardPressLiftDp = 2.5f

    /** 硬端：拖动拉伸比。 */
    const val LiquidHardStretchRatio = 0.026f

    /** 硬端：位移阻尼（局部斜率，跟手更收敛）。 */
    const val LiquidHardTranslationDamping = 0.060f

    /** 硬端：位移渐近上限（dp，更早拉满）。 */
    const val LiquidHardMaxTranslationDp = 14f

    /** 硬端：放大的渐近上限（更早拉满）。 */
    const val LiquidHardMaxScale = 1.05f

    /** 硬端：回弹弹簧阻尼比（过冲约 5%，利落收住）。 */
    const val LiquidHardSettleDampingRatio = 0.72f

    /** 硬端：回弹弹簧刚度（更快回位）。 */
    const val LiquidHardSettleStiffness = 330f

    /** 软端（软硬值 1）：按压鼓起量（dp）。 */
    const val LiquidSoftPressLiftDp = 4.5f

    /** 软端：拖动拉伸比。 */
    const val LiquidSoftStretchRatio = 0.047f

    /** 软端：位移阻尼（局部斜率，跟手更软）。 */
    const val LiquidSoftTranslationDamping = 0.080f

    /** 软端：位移渐近上限（dp，跟得更远）。 */
    const val LiquidSoftMaxTranslationDp = 24f

    /** 软端：放大的渐近上限（拉伸持续更久）。 */
    const val LiquidSoftMaxScale = 1.09f

    /** 软端：回弹弹簧阻尼比（过冲约 28%，更弹）。 */
    const val LiquidSoftSettleDampingRatio = 0.38f

    /** 软端：回弹弹簧刚度（余振更慢、更明显）。 */
    const val LiquidSoftSettleStiffness = 240f

    /**
     * 按压「鼓满」的响应时长（秒）：快起。由 [liquidPressSpring] 换算刚度，
     * 临界阻尼、无过冲——鼓起不能跟着弹簧抖，否则读作抖动。
     */
    const val LiquidPressInResponse = 0.15f

    /** 按压「熄灭」的响应时长（秒）：比进慢一档，避免收起时与位移回弹抢节奏。 */
    const val LiquidPressOutResponse = 0.4f

    /**
     * 残余位移的收零响应时长（秒）：上一轮回弹被打断（快速连点）或拖动被滚动接管时，
     * 手上那截位移接过来平滑收掉。比灭档快一档——残余是「没人拉着的一截」，收得慢
     * 会读作卡片在飘；又必须无过冲（临界阻尼），否则会让卡片往反方向顶一下。
     */
    const val LiquidResidualResponse = 0.22f

    /**
     * 按压弹簧：给定响应时长，刚度按 `(2π / 响应)²` 换算（质量取 1）、临界阻尼。
     * 手感只用响应时长描述，不直接暴露刚度数字；改节奏只改两个 response token。
     */
    fun liquidPressSpring(responseSeconds: Float): AnimationSpec<Float> {
        val omega = (2.0 * PI / responseSeconds).toFloat()
        return spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = omega * omega,
        )
    }

    /** 标准手感回弹弹簧的阻尼比（ζ = 0.5，约 16% 过冲）。 */
    const val LiquidSettleDampingRatio = 0.5f

    /** 标准手感回弹弹簧的刚度。 */
    const val LiquidSettleStiffness = 300f

    /**
     * 标准手感回弹弹簧（软硬值 [LiquidSoftnessDefault] 时使用）：欠阻尼（ζ = 0.5）中刚度，
     * 约 16% 过冲——位移渐近上限 20dp 时反向多弹约 2~3dp，「Q弹」的来源，单调收束就没有
     * 回弹感。**不能复用 [Settle]**：那是无过冲的收敛，语义正好相反。驱动的是回位进度
     * （0→1，位移按 `位移 × (1 − 进度)` 折算），所以只要标量版；阈值 0.001 让末帧吸附在
     * 位移上不可见。软硬滑杆非标准档的回弹弹簧由 [LiquidSettleDampingRatio] /
     * [LiquidSettleStiffness] 与软硬两端档位插值得到（见 LiquidGlassInteraction）。
     */
    val LiquidDragSettleFloat: AnimationSpec<Float> = spring(LiquidSettleDampingRatio, LiquidSettleStiffness, 0.001f)

    // ---- ActionRow 底部动作行胶囊指示器（参考 miuix GlassNavigationBar）----
    //
    // 阻尼比 / 响应时长按 Folme 弹簧换算为刚度：(2π / 响应)²（与 [liquidPressSpring] 同式）。
    // 前缘快、后缘慢，滑动时胶囊先被拉长再收拢；欠阻尼让落位带轻微过冲（Q弹）。

    /** ActionRow 指示器前缘弹簧：阻尼 0.7、响应 0.4s，先到位并带轻微过冲。 */
    val ActionRowIndicatorLead: SpringSpec<Float> = folmeSpring(0.7f, 0.4f)

    /** ActionRow 指示器后缘弹簧：阻尼 0.75、响应 0.5s，比前缘慢半拍，移动时把胶囊拉长。 */
    val ActionRowIndicatorTrail: SpringSpec<Float> = folmeSpring(0.75f, 0.5f)

    /** ActionRow 指示器按下加深染色弹簧：阻尼 1、响应 0.2s。 */
    val ActionRowPressEnter: SpringSpec<Color> = folmeSpring(1f, 0.2f)

    /** ActionRow 指示器松手褪回常色弹簧：阻尼 0.95、响应 0.35s。 */
    val ActionRowPressExit: SpringSpec<Color> = folmeSpring(0.95f, 0.35f)

    /** 由阻尼比与响应时长（秒）换算 [SpringSpec]：刚度 = (2π / 响应)²。 */
    private fun <T> folmeSpring(damping: Float, response: Float): SpringSpec<T> {
        val omega = (2.0 * PI / response).toFloat()
        return spring(dampingRatio = damping, stiffness = omega * omega)
    }
}
