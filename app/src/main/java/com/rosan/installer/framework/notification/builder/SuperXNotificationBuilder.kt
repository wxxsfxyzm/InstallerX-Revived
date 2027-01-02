// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.framework.notification.builder

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Icon
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.rosan.installer.R
import com.rosan.installer.core.device.vivoIslandScene
import com.rosan.installer.domain.privileged.provider.AppOpsProvider
import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.framework.notification.NotificationHelper
import timber.log.Timber

internal const val SUPERX_OPERATION = "notification.superx.operation"
private const val SCENE = "notification.superx.scene"
private const val TEMPLATE = "notification.superx.template"
private const val CHANGED_RECORD = "notification.superx.changedRecord"
private const val NEW_NODE = "notification.superx.newNode"
private const val DISPLAYS = "notification.superx.displays"
private const val SHOW_NOTIFY = "notification.superx.showNotify"
private const val ISLAND_INFO = "notification.superx.island"
private const val SHORT_INFOS = "notification.superx.shortInfos"
private const val SHORT_CORE = "notification.superx.shortInfos.coreInfoShort"
private const val SHORT_DESCRIBE = "notification.superx.shortInfos.describeShort"
private const val SHORT_IMAGE = "notification.superx.shortInfos.image"
private const val SHORT_IMAGE_CLICK = "notification.superx.shortInfos.imageClickResp"
private const val CLICK_RESP = "notification.superx.clickResp"

private const val ISLAND_TEMPLATE = "island.superx.template"
private const val ISLAND_INFOS = "island.superx.infos"
private const val BASE_INFOS = "notification.superx.baseInfos"
private const val ISLAND_BASE_INFOS = "island.superx.baseInfos"
private const val BASE_TITLE = "notification.superx.baseInfos.title"
private const val BASE_CONTENT = "notification.superx.baseInfos.content"
private const val BASE_ICON = "notification.superx.baseInfos.icon"
private const val BASE_SUB_INFO = "notification.superx.baseInfos.subInfo"
private const val BASE_SUB_IMAGE = "notification.superx.baseInfos.subImage"
private const val CARD_BG_COLOR = "notification.superx.cardBgColor"
private const val DISABLE_INVERT_COLOR = "notification.superx.disableInvertColor"
private const val INFOS = "notification.superx.infos"
private const val INFO_NODE_ICON = "notification.superx.infos.nodeIcon"
private const val INFO_PROGRESS = "notification.superx.infos.progress"
private const val INFO_PROGRESS_COLOR = "notification.superx.infos.progressColor"
private const val INFO_BUTTON_TYPE = "notification.superx.infos.btnType"
private const val INFO_BUTTON_TEXT_COLOR_LIST = "notification.superx.infos.btnTextColorList"
private const val INFO_BUTTON_TEXT_LIST = "notification.superx.infos.btnTextList"
private const val INFO_BUTTON_ICON_LIST = "notification.superx.infos.btnIconList"
private const val INFO_BUTTON_COLOR_LIST = "notification.superx.infos.btnColorList"
private const val INFO_BUTTON_CLICK_RESP_LIST = "notification.superx.infos.btnClickRespList"
private const val ISLAND_LEFT_TEMPLATE = "island.superx.leftTemplate"
private const val ISLAND_RIGHT_TEMPLATE = "island.superx.rightTemplate"
private const val ISLAND_LEFT_INFO = "island.superx.leftInfo"
private const val ISLAND_RIGHT_INFO = "island.superx.rightInfo"
private const val ISLAND_LEFT_ICON = "island.superx.leftInfo.icon"
private const val ISLAND_LEFT_CONTENT = "island.superx.leftInfo.content"
private const val ISLAND_RIGHT_CONTENT = "island.superx.rightInfo.content"
private const val ISLAND_RIGHT_ICON = "island.superx.rightInfo.icon"
private const val ISLAND_RIGHT_CAPSULE_CONTENT = "island.superx.rightInfo.capsuleContent"
private const val ISLAND_CLICK = "island.superx.clickResp"
private const val ISLAND_LANDING_PACKAGE = "island.superx.landingPkg"
private const val ISLAND_LANDING_INFO = "island.superx.landingInfo"
private const val ISLAND_SCENE = "island.superx.scene"
private const val ISLAND_SHOW_TIME = "island.superx.showTime"
private const val ISLAND_PRIORITY = "island.superx.priority"
private const val ISLAND_BUSINESS = "island.superx.business"
private const val ISLAND_CUSTOM_TEMPLATE = "island.superx.customTemplate"
private const val NOTIFICATION_CUSTOM_TEMPLATE = "notification.superx.customTemplate"

private const val ISLAND_TEMPLATE_NORMAL = 4
private const val ISLAND_TEMPLATE_PROGRESS = 2
private const val ISLAND_TEMPLATE_CUSTOM = 7
private const val ISLAND_TEMPLATE_BUTTONS = 8
private const val ISLAND_LEFT_TEMPLATE_IMAGE_ONLY = 4
private const val ISLAND_RIGHT_TEMPLATE_TEXT_IMAGE = 4
private const val ISLAND_DISPLAYS_STATUS_BAR = 256
private val ISLAND_ACCENT_COLOR = Color.rgb(0, 110, 255)
private val ISLAND_PROGRESS_BG_COLOR = Color.rgb(160, 160, 160)
private val ISLAND_ACTION_COLOR = Color.argb(51, 255, 255, 255)
private val ISLAND_ACTION_TEXT_COLOR = Color.WHITE
private const val COLLAPSED_PROGRESS_SIZE_DP = 20f
private const val COLLAPSED_PROGRESS_STROKE_DP = 2.3f
private const val COLLAPSED_LOGO_CONTAINER_DP = 24f
private const val COLLAPSED_LOGO_CONTENT_DP = 18f
private const val EXPANDED_LOGO_CONTAINER_DP = 40f
private const val EXPANDED_LOGO_CONTENT_DP = 20f
private const val TRANSPARENT_ICON_SIZE_DP = 24f
private const val NEVER_EXPIRE_SHOW_TIME_SECONDS = Int.MAX_VALUE

internal class SuperXNotificationBuilder(
    context: Context,
    session: InstallerSessionRepository,
    helper: NotificationHelper,
    private val registrationAuthorizer: Authorizer?,
) : IslandNotificationBuilder(context, session, helper) {
    private val logo by lazy { Icon.createWithBitmap(createLogoBitmap(COLLAPSED_LOGO_CONTAINER_DP, COLLAPSED_LOGO_CONTENT_DP)) }
    private val expandedLogo by lazy { createLogoBitmap(EXPANDED_LOGO_CONTAINER_DP, EXPANDED_LOGO_CONTENT_DP) }
    private val expandedLogoIcon by lazy { Icon.createWithBitmap(expandedLogo) }
    private val placeholder by lazy { Icon.createWithBitmap(createIconBitmap(TRANSPARENT_ICON_SIZE_DP)) }
    private var changedRecord = 0
    private var newNode = 0
    private var lastNodeKey: String? = null
    private var registered: Boolean? = null

    fun canBuild(payload: NotificationPayload): Boolean {
        if (registered == false) return false
        // Only the custom reading card can omit the card-wide click action.
        return payload.state.progress is ProgressEntity.InstallPreparing || helper.contentIntent(payload.settings.showDialog) != null
    }

    suspend fun ensureSceneRegistered(appOps: AppOpsProvider): Boolean {
        registered?.let { return it }
        // A failed registration should not be retried on every progress update.
        registered = false
        val enabled = appOps.ensureVivoIslandScene(registrationAuthorizer)
        registered = enabled
        if (!enabled) Timber.w("SuperX scene unavailable, using standard notifications for this session")
        return enabled
    }

    override fun applyStyle(builder: NotificationCompat.Builder, payload: NotificationPayload, islandContent: IslandContent) {
        islandContent.appIconBitmap?.let { builder.setLargeIcon(it) }
        islandContent.actionsList.forEach { builder.addAction(0, it.title, it.pendingIntent) }
        val progress = payload.state.progress
        val template = cardTemplate(progress, islandContent)
        builder.addExtras(sceneExtras(progress, islandContent, template))
    }

    private fun sceneExtras(progress: ProgressEntity, content: IslandContent, template: Int): Bundle = Bundle().apply {
        val appIcon = content.appIconBitmap?.let { Icon.createWithBitmap(it) } ?: logo
        val (title, body) = content.displayText(progress)
        val base = baseInfo(title, body, appIcon, content.showAppIcon)
        val island = islandInfo(progress, template, appIcon, content)
        content.contentIntent?.let { island.putParcelable(ISLAND_CLICK, it) }
        island.putBundle(ISLAND_BASE_INFOS, base)
        putBundle(BASE_INFOS, base)
        putBundle(ISLAND_INFO, island)
        putBundle(SHORT_INFOS, shortInfo(content, appIcon))
        addCardDetails(template, island, content)
        addSceneFields(progress, template, content)
    }

    private fun Bundle.addCardDetails(template: Int, island: Bundle, content: IslandContent) {
        val details = when (template) {
            ISLAND_TEMPLATE_PROGRESS -> progressCardInfo(requireNotNull(content.progressValue))
            ISLAND_TEMPLATE_BUTTONS -> buttonCardInfo(content)
            else -> null
        }
        details?.let {
            putBundle(INFOS, it)
            island.putBundle(ISLAND_INFOS, it)
        }
        if (template == ISLAND_TEMPLATE_CUSTOM) {
            val reading = createReadingCardRemoteViews(content)
            putParcelable(NOTIFICATION_CUSTOM_TEMPLATE, reading)
            island.putParcelable(ISLAND_CUSTOM_TEMPLATE, reading)
        }
    }

    private fun Bundle.addSceneFields(progress: ProgressEntity, template: Int, content: IslandContent) {
        putInt(TEMPLATE, template)
        putString(SCENE, vivoIslandScene)
        putInt(CHANGED_RECORD, ++changedRecord)
        putInt(NEW_NODE, nodeFor(progress, content))
        putInt(DISPLAYS, ISLAND_DISPLAYS_STATUS_BAR)
        putBoolean(SHOW_NOTIFY, true)
        putInt(CARD_BG_COLOR, Color.BLACK)
        putBoolean(DISABLE_INVERT_COLOR, true)
        content.contentIntent?.let { putParcelable(CLICK_RESP, it) }
    }

    private fun shortInfo(content: IslandContent, appIcon: Icon) = Bundle().apply {
        putString(SHORT_CORE, content.title)
        putString(SHORT_DESCRIBE, content.shortText)
        putParcelable(SHORT_IMAGE, appIcon)
        content.contentIntent?.let { putParcelable(SHORT_IMAGE_CLICK, it) }
    }

    private fun baseInfo(title: CharSequence, body: CharSequence, appIcon: Icon, showAppIcon: Boolean) = Bundle().apply {
        // OriginOS rejects cards with a blank title or body, including whitespace.
        putCharSequence(BASE_TITLE, title.ifBlank { body })
        putCharSequence(BASE_CONTENT, body.ifBlank { title })
        if (showAppIcon) {
            putParcelable(BASE_ICON, appIcon)
            putInt(BASE_SUB_INFO, 3)
            putParcelable(BASE_SUB_IMAGE, expandedLogoIcon)
        }
    }

    private fun islandInfo(progress: ProgressEntity, template: Int, appIcon: Icon, content: IslandContent) = Bundle().apply {
        val leftInfo = Bundle().apply {
            putParcelable(ISLAND_LEFT_ICON, appIcon)
            putCharSequence(ISLAND_LEFT_CONTENT, content.title)
        }
        val rightInfo = Bundle().apply {
            putCharSequence(ISLAND_RIGHT_CONTENT, content.shortText)
            if (progress is ProgressEntity.InstallPreparing && content.progressValue != null) {
                putParcelable(ISLAND_RIGHT_ICON, createCollapsedProgressIcon(content.progressValue))
            }
            putCharSequence(ISLAND_RIGHT_CAPSULE_CONTENT, content.shortText)
        }
        putInt(ISLAND_TEMPLATE, template)
        putInt(ISLAND_LEFT_TEMPLATE, ISLAND_LEFT_TEMPLATE_IMAGE_ONLY)
        putInt(ISLAND_RIGHT_TEMPLATE, ISLAND_RIGHT_TEMPLATE_TEXT_IMAGE)
        putBundle(ISLAND_LEFT_INFO, leftInfo)
        putBundle(ISLAND_RIGHT_INFO, rightInfo)
        putString(ISLAND_LANDING_PACKAGE, context.packageName)
        putString(ISLAND_LANDING_INFO, "{\"mType\":\"app\",\"mPkgName\":\"${context.packageName}\"}")
        putString(ISLAND_SCENE, vivoIslandScene)
        putInt(ISLAND_SHOW_TIME, NEVER_EXPIRE_SHOW_TIME_SECONDS)
        putInt(ISLAND_PRIORITY, 3)
        putString(ISLAND_BUSINESS, "installerx")
    }

    private fun cardTemplate(progress: ProgressEntity, content: IslandContent): Int = when {
        content.actionsList.isNotEmpty() -> ISLAND_TEMPLATE_BUTTONS
        progress is ProgressEntity.InstallPreparing -> ISLAND_TEMPLATE_CUSTOM
        content.progressValue != null -> ISLAND_TEMPLATE_PROGRESS
        else -> ISLAND_TEMPLATE_NORMAL
    }

    private fun progressCardInfo(percent: Int): Bundle = Bundle().apply {
        // SuperX requires at least two node icons for a progress card.
        putParcelableArrayList(INFO_NODE_ICON, arrayListOf(placeholder, placeholder))
        putInt(INFO_PROGRESS, percent)
        putInt(INFO_PROGRESS_COLOR, ISLAND_ACCENT_COLOR)
    }

    private fun createReadingCardRemoteViews(content: IslandContent) = RemoteViews(
        context.packageName,
        R.layout.notification_vivo_island_reading,
    ).apply {
        setTextViewText(R.id.vivo_reading_title, content.title)
        setTextViewText(R.id.vivo_reading_content, content.contentText)
        setProgressBar(
            R.id.vivo_reading_progress,
            100,
            content.progressValue ?: 0,
            content.progressValue == null,
        )
        setImageViewBitmap(R.id.vivo_reading_logo, expandedLogo)
    }

    private fun iconSizePx(sizeDp: Float) = (sizeDp * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun createIconBitmap(sizeDp: Float): Bitmap {
        val size = iconSizePx(sizeDp)
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            density = context.resources.displayMetrics.densityDpi
        }
    }

    private fun buttonCardInfo(content: IslandContent): Bundle = Bundle().apply {
        val actions = content.actionsList.take(3)
        putInt(INFO_BUTTON_TYPE, 1)
        putIntegerArrayList(INFO_BUTTON_TEXT_COLOR_LIST, ArrayList(actions.map { ISLAND_ACTION_TEXT_COLOR }))
        putStringArrayList(INFO_BUTTON_TEXT_LIST, ArrayList(actions.map { it.title }))
        putParcelableArrayList(INFO_BUTTON_ICON_LIST, ArrayList<Icon?>(actions.size).apply { repeat(actions.size) { add(null) } })
        val colors = actions.map { if (it.isHighlighted) ISLAND_ACCENT_COLOR else ISLAND_ACTION_COLOR }
        putIntegerArrayList(INFO_BUTTON_COLOR_LIST, ArrayList(colors))
        putParcelableArrayList(INFO_BUTTON_CLICK_RESP_LIST, ArrayList(actions.map { it.pendingIntent }))
    }

    private fun createCollapsedProgressIcon(progress: Int): Icon {
        val bitmap = createIconBitmap(COLLAPSED_PROGRESS_SIZE_DP)
        val stroke = COLLAPSED_PROGRESS_STROKE_DP * context.resources.displayMetrics.density
        drawProgressRing(Canvas(bitmap), bitmap.width / 2f, stroke, progress)
        return Icon.createWithBitmap(bitmap)
    }

    private fun drawProgressRing(canvas: Canvas, center: Float, stroke: Float, progress: Int) {
        val radius = center - stroke / 2f
        val bounds = RectF(center - radius, center - radius, center + radius, center + radius)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        paint.color = ISLAND_PROGRESS_BG_COLOR
        canvas.drawCircle(center, center, radius, paint)
        paint.color = ISLAND_ACCENT_COLOR
        canvas.drawArc(bounds, -90f, 360f * progress / 100f, false, paint)
    }

    private fun createLogoBitmap(containerDp: Float, contentDp: Float): Bitmap {
        val bitmap = createIconBitmap(containerDp)
        val logoSize = iconSizePx(contentDp)
        context.getDrawable(R.drawable.ic_notification_logo)?.let { drawable ->
            val inset = (bitmap.width - logoSize) / 2
            drawable.setBounds(inset, inset, inset + logoSize, inset + logoSize)
            drawable.draw(Canvas(bitmap))
        }
        return bitmap
    }

    private fun nodeFor(progress: ProgressEntity, content: IslandContent): Int {
        val key = when (progress) {
            is ProgressEntity.Installing -> "installing:${progress.phase}:${progress.current}:${progress.total}:${progress.appLabel}"

            is ProgressEntity.InstallPreparing -> "preparing"

            else ->
                progress::class.qualifiedName + ":" + content.title + ":" + content.shortText + ":" +
                    content.contentText + ":" + content.actionsList.joinToString { it.title }
        }
        if (key != lastNodeKey) {
            lastNodeKey = key
            newNode++
        }
        return newNode
    }
}
