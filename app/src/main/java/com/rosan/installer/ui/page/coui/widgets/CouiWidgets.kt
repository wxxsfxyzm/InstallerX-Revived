@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")
// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.layout.Scaffold
import com.itos.coui.radiobutton.RadioButton
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.LargeTopAppBar
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween

/**
 * COUI 页面族共享小组件。
 *
 * 与 COUI demo 的 Group/Item 体系保持一致：卡片圆角、行分隔线缩进、文字层级
 * （ItemTitle/ItemSummary/ItemValue）全部来自 COUI 组件，不在外部手搓样式。
 */

/**
 * Activity 窗口层的 COUI backdrop。
 *
 * 弹窗材质（模糊/玻璃）必须采样「不包含弹窗自身」的窗口背景，
 * 所以在 InstallerCouiTheme 的根层创建并注入这里，弹窗直接用。
 */
val LocalCouiRootBackdrop = androidx.compose.runtime.staticCompositionLocalOf<com.itos.coui.backdrop.CouiBackdrop?> { null }

/** 列表行彩色图标的尺寸。 */
val CouiIconBlockSize: Dp = 24.dp

/**
 * 凝光色板：直接复用 COUI 官方的固定日夜色值，避免自造颜色和主题脱节。
 * 顺序固定，同一个图标在日夜模式下对到同一语义色位。
 */
@Composable
private fun couiIconPalette(): List<Color> {
    val dark = CouiTheme.isDark
    return if (dark) {
        listOf(
            com.itos.coui.theme.CouiColor.Night.BLUE,
            com.itos.coui.theme.CouiColor.Night.GREEN,
            com.itos.coui.theme.CouiColor.Night.ORANGE,
            com.itos.coui.theme.CouiColor.Night.YELLOW,
            com.itos.coui.theme.CouiColor.Night.RED,
            com.itos.coui.theme.CouiColor.Night.CYAN_BLUE,
        )
    } else {
        listOf(
            com.itos.coui.theme.CouiColor.Day.BLUE,
            com.itos.coui.theme.CouiColor.Day.GREEN,
            com.itos.coui.theme.CouiColor.Day.ORANGE,
            com.itos.coui.theme.CouiColor.Day.YELLOW,
            com.itos.coui.theme.CouiColor.Day.RED,
            com.itos.coui.theme.CouiColor.Day.CYAN_BLUE,
        )
    }
}

/** 按图标名取稳定色位：同一图标在任何页面都是同一个颜色，不用逐个页面配色。 */
private fun couiIconColorIndex(vector: ImageVector, paletteSize: Int): Int {
    if (paletteSize <= 0) return 0
    val h = vector.name.hashCode()
    return ((h % paletteSize) + paletteSize) % paletteSize
}

/** COUI 彩色图标：无底色，直接以凝光色板渲染字形本身。 */
@Composable
fun CouiRowIcon(vector: ImageVector, size: Dp = CouiIconBlockSize) {
    val palette = couiIconPalette()
    val tint = palette[couiIconColorIndex(vector, palette.size)]
    Image(
        painter = rememberVectorPainter(vector),
        contentDescription = null,
        modifier = Modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}

/** 列表行内分隔线：缩进对齐 COUI 图标列，与 demo 一致。 */
@Composable
fun CouiRowDivider() {
    Divider(
        startIndent = CouiPageDefaults.rowPadding +
            CouiIconBlockSize + CouiPageDefaults.iconSpacing,
    )
}

/** 普通行：标题 + 可选副标题，可选点击。 */
@Composable
fun CouiBaseItem(
    title: String,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    icon: ImageVector? = null,
) {
    Item(
        icon = icon?.let { { CouiRowIcon(it) } },
        iconSize = CouiIconBlockSize,
        summary = summary?.let { { Text(text = it, kind = CouiTextKind.ItemSummary) } },
        trailing = trailing ?: {},
        onClick = onClick?.takeIf { enabled },
        enabled = enabled,
    ) {
        Text(text = title, kind = CouiTextKind.ItemTitle)
    }
}

/** 开关行：整行点击切换，行尾是 COUI Switch。 */
@Composable
fun CouiSwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    Item(
        icon = icon?.let { { CouiRowIcon(it) } },
        iconSize = CouiIconBlockSize,
        summary = summary?.let { { Text(text = it, kind = CouiTextKind.ItemSummary) } },
        trailing = {
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        },
        onClick = if (enabled) {
            { onCheckedChange(!checked) }
        } else null,
    ) {
        Text(text = title, kind = CouiTextKind.ItemTitle)
    }
}

/** 单选行：行尾画 COUI RadioButton。 */
@Composable
fun CouiRadioItem(
    title: String,
    summary: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    Item(
        icon = icon,
        summary = summary?.let { { Text(text = it, kind = CouiTextKind.ItemSummary) } },
        onClick = onClick.takeIf { enabled },
        enabled = enabled,
    ) {
        Text(text = title, kind = CouiTextKind.ItemTitle)
    }
    // RadioButton 作为行尾附件画在 trailing 之外：Item 没有 trailing radio 语义，
    // 直接用 trailing 槽位传参版本。
}

/** 带行尾单选圆点的行（真正的单选行实现）。 */
@Composable
fun CouiRadioTrailingItem(
    title: String,
    summary: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    Item(
        icon = icon?.let { { CouiRowIcon(it) } },
        iconSize = CouiIconBlockSize,
        summary = summary?.let { { Text(text = it, kind = CouiTextKind.ItemSummary) } },
        onClick = onClick.takeIf { enabled },
        enabled = enabled,
        trailing = { RadioButton(selected = selected, enabled = enabled) },
    ) {
        Text(text = title, kind = CouiTextKind.ItemTitle)
    }
}

/** 胶囊小标签（默认档案 / 未激活 / 历史徽标）。 */
@Composable
fun CouiCapsuleTag(text: String, container: Color, content: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text = text, kind = CouiTextKind.ItemValue, color = content)
    }
}

/** 状态提示卡（激活/未激活、提示条），凝光卡片样式。 */
@Composable
fun CouiTipCard(
    title: String,
    summary: String? = null,
    container: Color = CouiTheme.colorScheme.container,
    contentColor: Color = CouiTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            // 与 Group 内部卡片同一条基准线
            .padding(horizontal = CouiPageDefaults.horizontalMargin)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Column {
            Text(text = title, kind = CouiTextKind.ItemTitle, color = contentColor)
            if (summary != null) {
                Spacer(Modifier.height(2.dp))
                Text(text = summary, kind = CouiTextKind.ItemSummary, color = contentColor)
            }
        }
    }
}

/**
 * COUI 风格按压反馈：按下时整块浮起一层顶部高光并轻微缩小，松手回弹。
 *
 * 反馈为自绘 couiPressGlow（库反馈 API 对宿主 internal）。
 * 这里直接监听指针事件（不改动 clickable 的消费），注入事件与真机手指都生效。
 */
@Composable
fun Modifier.couiPressGlow(
    tint: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.White,
): Modifier {
    var pressed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val glow by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 150),
        label = "couiPressGlow",
    )
    return this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    when (event.type) {
                        androidx.compose.ui.input.pointer.PointerEventType.Press -> pressed = true
                        androidx.compose.ui.input.pointer.PointerEventType.Release,
                        androidx.compose.ui.input.pointer.PointerEventType.Exit,
                        -> pressed = false
                    }
                }
            }
        }
        .graphicsLayer {
            val scale = 1f - 0.015f * glow
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (glow > 0.01f) {
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            tint.copy(alpha = 0.28f * glow),
                            tint.copy(alpha = 0.06f * glow),
                        ),
                    ),
                )
            }
        }
}


/**
 * 主题色确认按钮：官方胶囊 Shape + accent 底 + 自绘按压高光（库反馈 API internal）。
 */
@Composable
fun CouiAccentButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colorScheme
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CouiPageDefaults.horizontalMargin, vertical = 4.dp)
            .height(56.dp)
            .couiPressGlow()
            .clip(com.itos.coui.shape.CouiCapsuleShape)
            .background(if (enabled) colors.accent else colors.accent.copy(alpha = 0.38f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            kind = CouiTextKind.ItemTitle,
            color = if (enabled) colors.onAccent else colors.onAccent.copy(alpha = 0.7f),
        )
    }
}

/**
 * 顶部工具栏胶囊按钮（取消/完成）：同官方胶囊 Shape + 自绘按压高光。
 */
@Composable
fun CouiPillButton(text: String, onClick: () -> Unit) {
    val c = CouiTheme.colorScheme
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        modifier = Modifier
            .couiPressGlow()
            .clip(com.itos.coui.shape.CouiCapsuleShape)
            .background(c.container)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, kind = CouiTextKind.ItemTitle, color = c.onSurface)
    }
}

/**
 * COUI 风格按压反馈：按下浮起顶部高光并轻微缩小，松手回弹。
 * 库的 couiButtonFeedback 对宿主 internal，此处自绘等效实现。
 */
/** 圆形小按钮（列表卡片的编辑/删除/应用操作）。 */
@Composable
fun CouiRoundIconButton(
    vector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = CouiTheme.colorScheme.onSurface,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = rememberVectorPainter(vector),
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(tint),
        )
    }
}

/** COUI 大标题页脚手架：折叠大顶栏 + 滚动内容列。 */
@Composable
fun CouiPageScaffold(
    title: String,
    scroll: ScrollState,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val behavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        canScroll = { scroll.maxValue > 0 },
    )
    val header = behavior.state
    val colors = CouiTheme.colorScheme
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(behavior.nestedScrollConnection),
        containerColor = colors.background,
        topBar = {
            LargeTopAppBar(
                title = {
                    // HomeTitle 是 demo 的展开大标题排版（40sp / semibold），
                    // 折叠时由顶栏按 collapsedTitleSize 自动缩放。
                    Text(text = title, kind = CouiTextKind.HomeTitle, color = colors.onSurface)
                },
                navigationIcon = { navigationIcon?.invoke() },
                actions = { actions?.invoke(this) },
                scrollBehavior = behavior,
                dark = CouiTheme.isDark,
            )
        },
    ) { inner ->
        val padding = header.contentPadding(inner, LocalDensity.current)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(padding)
                // 浮岛底栏浮在内容之上，Scaffold 的内容内边距不含其高度，
                // 补一段底部留白，最后一行才能完整滚到导航栏上方
                .padding(bottom = CouiFloatingBarInset),
            content = content,
        )
    }
}

/**
 * 返回键：使用 COUI 顶栏按钮规范（外框 48dp、圆面 40dp、图标 24dp）。
 *
 * 顶栏按「12dp 内边距 + 按钮宽度 + 8dp 间距」定位标题起点，
 * 因此按钮宽度必须与 COUI 规范一致，否则大标题会跟着错位。
 */
@Composable
fun CouiBackButton(onBack: () -> Unit) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        com.itos.coui.topappbar.TopAppBarButton(
            modifier = Modifier.size(40.dp),
            onClick = onBack,
        ) {
            Image(
                painter = rememberVectorPainter(com.rosan.installer.ui.icons.AppIcons.ArrowBack),
                contentDescription = "back",
                modifier = Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurface),
            )
        }
    }
}

/** COUI 顶栏动作按钮：与官方返回键同款 TopAppBarButton（凝光圆钮材质），供各子页保存等动作用。 */
@Composable
fun CouiTopActionButton(
    vector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        com.itos.coui.topappbar.TopAppBarButton(
            modifier = Modifier.size(40.dp),
            onClick = onClick,
        ) {
            Image(
                painter = rememberVectorPainter(vector),
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurface),
            )
        }
    }
}

/** COUI 大标题页脚手架（Lazy 版）：折叠大顶栏 + LazyColumn 内容，避免嵌套滚动冲突。 */
@Composable
fun CouiPageScaffoldLazy(
    title: String,
    scroll: ScrollState,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(),
    content: LazyListScope.() -> Unit,
) {
    val behavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        canScroll = { scroll.maxValue > 0 },
    )
    val header = behavior.state
    val colors = CouiTheme.colorScheme
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(behavior.nestedScrollConnection),
        containerColor = colors.background,
        topBar = {
            LargeTopAppBar(
                title = {
                    // HomeTitle 是 demo 的展开大标题排版（40sp / semibold），
                    // 折叠时由顶栏按 collapsedTitleSize 自动缩放。
                    Text(text = title, kind = CouiTextKind.HomeTitle, color = colors.onSurface)
                },
                navigationIcon = { navigationIcon?.invoke() },
                actions = { actions?.invoke(this) },
                scrollBehavior = behavior,
                dark = CouiTheme.isDark,
            )
        },
    ) { inner ->
        val padding = header.contentPadding(inner, LocalDensity.current)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = padding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr) + contentPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                top = padding.calculateTopPadding() + contentPadding.calculateTopPadding(),
                end = padding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr) + contentPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                bottom = padding.calculateBottomPadding() +
                    contentPadding.calculateBottomPadding() +
                    CouiFloatingBarInset,
            ),
            content = content,
        )
    }
}

/**
 * COUI 输入行。COUI 没有输入框组件，这里用 BasicTextField + COUI 卡片与排版自绘一行，
 * 视觉上与 [CouiBaseItem] 同一套边距，避免插入 Material 输入框破坏对齐。
 */
@Composable
fun CouiEditableItem(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    summary: String? = null,
) {
    val colors = CouiTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(
                horizontal = CouiPageDefaults.rowPadding,
                vertical = CouiPageDefaults.contentPadding,
            ),
    ) {
        Text(text = title, kind = CouiTextKind.ItemTitle)
        if (summary != null) {
            Spacer(Modifier.height(2.dp))
            Text(text = summary, kind = CouiTextKind.ItemSummary)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.container)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (value.isEmpty()) {
                Text(text = " ", kind = CouiTextKind.ItemValue, color = colors.onSurfaceVariant)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = colors.onSurface,
                    fontSize = 14.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * COUI 确认框：用 COUI 的 Dialog（凝光底部弹层）替代 Material AlertDialog，
 * 保证确认交互与整个界面同一套视觉。
 */
@Composable
fun CouiConfirmDialog(
    title: String,
    message: String? = null,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dark: Boolean = CouiTheme.isDark,
) {
    com.itos.coui.dialog.Dialog(
        onDismissRequest = onDismiss,
        confirmAction = com.itos.coui.dialog.CouiDialogAction(
            text = confirmText,
            onClick = onConfirm,
            style = com.itos.coui.dialog.CouiDialogActionStyle.Primary,
            colors = com.itos.coui.dialog.CouiDialogDefaults.primaryActionColors(
                CouiTheme.colorScheme.accent,
            ),
        ),
        dark = dark,
        title = title,
        message = message,
        dismissAction = com.itos.coui.dialog.CouiDialogAction(
            text = dismissText,
            onClick = onDismiss,
        ),
        // 不指定 placement：CouiDialogPlacement 默认就是 Bottom，即 demo 的底部弹层形态
        material = couiDialogMaterialOrNull(dark),
        backdrop = LocalCouiRootBackdrop.current,
    )
}

/** 卡片外沿留白：与 Group 内部卡片同一条基准线（对齐用）。 */
@Composable
fun CouiCardMargin(): Modifier = Modifier.padding(horizontal = CouiPageDefaults.horizontalMargin)

/**
 * COUI 内容弹窗：标题 + 自定义内容 + 主/可选次操作。
 * 用于需要列表或输入行的确认流程，替代 Material AlertDialog。
 */
@Composable
fun CouiContentDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    dismissText: String? = null,
    confirmEnabled: Boolean = true,
    dark: Boolean = CouiTheme.isDark,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {},
) {
    com.itos.coui.dialog.Dialog(
        onDismissRequest = onDismiss,
        confirmAction = com.itos.coui.dialog.CouiDialogAction(
            text = confirmText,
            onClick = onConfirm,
            enabled = confirmEnabled,
            style = com.itos.coui.dialog.CouiDialogActionStyle.Primary,
            colors = com.itos.coui.dialog.CouiDialogDefaults.primaryActionColors(
                CouiTheme.colorScheme.accent,
            ),
        ),
        dark = dark,
        title = title,
        message = message,
        dismissAction = dismissText?.let {
            com.itos.coui.dialog.CouiDialogAction(text = it, onClick = onDismiss)
        },
        // 同上：使用 COUI 默认的底部弹层，不覆盖成居中
        material = couiDialogMaterialOrNull(dark),
        backdrop = LocalCouiRootBackdrop.current,
        content = content,
    )
}

/**
 * COUI 下拉菜单行：点击后在**本行旁**弹出 demo 同款 Menu（图标 + 选中强调色）。
 *
 * 这是 demo 的实际形态——Menu 是锚点浮层，必须用 [CouiMenuAnchor] 定位到触发行；
 * 塞进 Dialog 会变成窄条压在按钮上，宽度也跟随锚点而不铺满。
 *
 * @param currentText 行尾显示的当前值
 */
@Composable
fun <T> CouiMenuRow(
    title: String,
    currentText: String,
    items: List<com.itos.coui.menu.CouiMenuItem<T>>,
    onItemClick: (T) -> Unit,
    icon: ImageVector? = null,
    summary: String? = null,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val anchor = com.itos.coui.menu.rememberCouiMenuAnchor()
    val colors = CouiTheme.colorScheme

    Box(
        Modifier
            .fillMaxWidth()
            .couiMenuAnchor(anchor),
    ) {
        Item(
            icon = icon?.let { { CouiRowIcon(it) } },
            iconSize = CouiIconBlockSize,
            summary = summary?.let { { Text(text = it, kind = CouiTextKind.ItemSummary) } },
            onClick = if (enabled) {
                { anchor.open { expanded = true } }
            } else {
                null
            },
            enabled = enabled,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = currentText, kind = CouiTextKind.ItemValue)
                    Image(
                        painter = rememberVectorPainter(com.rosan.installer.ui.icons.AppIcons.ArrowDropDown),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        colorFilter = ColorFilter.tint(colors.onSurfaceVariant),
                    )
                }
            },
        ) {
            Text(text = title, kind = CouiTextKind.ItemTitle)
        }

        com.itos.coui.menu.Menu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = items,
            onItemClick = { item ->
                expanded = false
                onItemClick(item.value)
            },
            anchor = anchor,
        )
    }
}

/**
 * COUI 对话框材质（原厂 blur 分支）：Kawase 模糊 + 玻璃叠色 + 轮廓光。
 * 与 demo 一致，仅在系统支持 RenderEffect 的 API 33+ 启用；低版本返回 null 退回普通面板。
 */
@Composable
fun couiDialogMaterialOrNull(dark: Boolean = CouiTheme.isDark): com.itos.coui.dialog.CouiDialogMaterial? =
    if (android.os.Build.VERSION.SDK_INT >= 33 &&
        com.itos.coui.dialog.CouiDialogDefaults.isMaterialSupported() &&
        // 没有窗口背景源时不能用材质：CouiDialogWindow 会直接 checkNotNull 抛异常
        LocalCouiRootBackdrop.current != null
    ) {
        com.itos.coui.dialog.CouiDialogDefaults.material(dark)
    } else {
        null
    }

/**
 * COUI 官方输入弹窗（[com.itos.coui.dialog.InputDialog]）的包装。
 *
 * 单字段输入一律走这个入口：底部弹层 + 官方输入框材质 + 清空按钮 + 计数器，
 * 不用自绘输入行拼凑。
 */
@Composable
fun CouiInputDialog(
    title: String?,
    value: androidx.compose.ui.text.input.TextFieldValue,
    onValueChange: (androidx.compose.ui.text.input.TextFieldValue) -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String? = null,
    confirmEnabled: Boolean = true,
    message: String? = null,
    placeholder: String? = null,
    dark: Boolean = CouiTheme.isDark,
) {
    com.itos.coui.dialog.InputDialog(
        value = value,
        onValueChange = onValueChange,
        onDismissRequest = onDismiss,
        confirmAction = com.itos.coui.dialog.CouiDialogAction(
            text = confirmText,
            onClick = onConfirm,
            enabled = confirmEnabled,
            style = com.itos.coui.dialog.CouiDialogActionStyle.Primary,
            colors = com.itos.coui.dialog.CouiDialogDefaults.primaryActionColors(
                CouiTheme.colorScheme.accent,
            ),
        ),
        dark = dark,
        title = title,
        message = message,
        placeholder = placeholder,
        dismissAction = dismissText?.let {
            com.itos.coui.dialog.CouiDialogAction(text = it, onClick = onDismiss)
        },
        clearContentDescription = "clear",
        material = couiDialogMaterialOrNull(dark),
        backdrop = LocalCouiRootBackdrop.current,
    )
}

/**
 * 系统是否允许「跨窗口背后模糊」。
 *
 * COUI 的 CouiDialogMaterial 只能在应用内 backdrop 上采样；半透明 Activity（安装页）
 * 里没有可采样的内容，此时只能依赖系统窗口模糊。该开关由 ROM 控制，
 * vivo 等部分系统默认关闭（cmd window disable-blur 可查/改）。
 */
@Composable
fun couiWindowBlurAvailable(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(context) {
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
            (context.getSystemService(android.view.WindowManager::class.java))
                ?.isCrossWindowBlurEnabled == true
    }
}

/** 浮岛底栏在内容之上的额外高度：让列表最后一行能滚到导航栏上方。 */
val CouiFloatingBarInset = 88.dp
