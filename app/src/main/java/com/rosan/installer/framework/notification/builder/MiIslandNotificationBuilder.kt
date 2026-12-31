// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.framework.notification.builder

import android.app.Notification
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Icon
import androidx.core.app.NotificationCompat
import com.rosan.installer.R
import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.domain.settings.model.config.InstallMode
import com.rosan.installer.framework.notification.NotificationHelper
import com.xzakota.hyper.notification.focus.FocusNotification

internal class MiIslandNotificationBuilder(
    context: Context,
    session: InstallerSessionRepository,
    helper: NotificationHelper,
) : IslandNotificationBuilder(context, session, helper) {
    private val highlightBgColor = "#006EFF"
    private val highlightTitleColor = "#FFFFFF"

    override fun applyStyle(builder: NotificationCompat.Builder, payload: NotificationPayload, islandContent: IslandContent) {
        val title = islandContent.title
        val contentText = islandContent.contentText
        val shortText = islandContent.shortText.ifEmpty { title }
        val progress = payload.state.progress
        val progressValue = islandContent.progressValue ?: -1
        val isAutoMode = session.config.installMode == InstallMode.AutoNotification

        val lightLogoIcon = Icon.createWithResource(context, R.drawable.ic_notification_logo).setTint(Color.BLACK)
        val darkLogoIcon = Icon.createWithResource(context, R.drawable.ic_notification_logo).setTint(Color.WHITE)

        val islandExtras = FocusNotification.buildV3 {
            val lightLogoKey = createPicture("key_logo_light", lightLogoIcon)
            val darkLogoKey = createPicture("key_logo_dark", darkLogoIcon)
            val appIconKey = islandContent.appIconBitmap?.let { createPicture("key_app_icon", Icon.createWithBitmap(it)) } ?: lightLogoKey

            // Use the dark logo for the black capsule if showAppIcon is false
            val displayIconKey = if (islandContent.showAppIcon) appIconKey else darkLogoKey

            if (isAutoMode) {
                islandFirstFloat = false
                enableFloat = false
            } else {
                islandFirstFloat = true
                enableFloat = !islandContent.isOngoing
            }
            updatable = true
            ticker = title
            tickerPic = lightLogoKey
            if (payload.settings.miIslandOuterGlow) { // Control the outer glow
                outEffectSrc = "outer_glow"
            }

            // 1. Xiaomi Island configuration (includes capsule summary state and large island expanded state)
            island {
                islandProperty = 1

                bigIslandArea {
                    imageTextInfoLeft {
                        type = 1
                        picInfo {
                            type = 1
                            pic = displayIconKey
                        }
                    }

                    if (progress is ProgressEntity.InstallPreparing) {
                        progressTextInfo {
                            progressInfo {
                                isCCW = true
                                this.progress = progressValue.coerceAtLeast(0)
                            }
                            textInfo {
                                this.title = shortText
                                content = contentText.ifEmpty { " " }
                            }
                        }
                    } else {
                        imageTextInfoRight {
                            type = 3
                            textInfo {
                                this.title = shortText
                            }
                        }
                    }
                }

                smallIslandArea {
                    picInfo {
                        type = 1
                        pic = displayIconKey
                    }
                }
            }

            // 2. Focus notification dropdown expanded state configuration
            val (displayTitle, displayContent) = islandContent.displayText(progress)

            if (!islandContent.showAppIcon) {
                // Apply official template [No. 19]: Text component 2 (baseInfo type=2) + Progress component 3 (multiProgressInfo)
                baseInfo {
                    type = 2
                    this.title = displayTitle
                    content = displayContent.ifEmpty { " " }
                }

                // Use multiProgressInfo during the Preparing stage to avoid progressInfo parsing bugs
                if (progress is ProgressEntity.InstallPreparing) {
                    multiProgressInfo {
                        this.progress = progressValue.coerceAtLeast(0)
                    }
                }
            } else {
                // Standard template with icon for other stages
                iconTextInfo {
                    this.title = displayTitle
                    content = displayContent.ifEmpty { " " }
                    animIconInfo {
                        type = 0
                        src = displayIconKey
                    }
                }
            }

            picInfo {
                type = 1
                pic = lightLogoKey
                picDark = darkLogoKey
            }

            if (islandContent.actionsList.isNotEmpty()) {
                textButton {
                    islandContent.actionsList.take(2).forEach { actionItem ->
                        addActionInfo {
                            val nativeAction = Notification.Action.Builder(
                                Icon.createWithResource(context, NotificationHelper.Icon.Pausing.resId),
                                actionItem.title,
                                actionItem.pendingIntent,
                            ).build()

                            action = createAction("miui_action_${actionItem.key}", nativeAction)
                            actionTitle = actionItem.title

                            if (actionItem.isHighlighted) {
                                actionBgColor = highlightBgColor
                                actionBgColorDark = highlightBgColor
                                actionTitleColor = highlightTitleColor
                                actionTitleColorDark = highlightTitleColor
                            }
                        }
                    }
                }
            }
        }

        builder.addExtras(islandExtras)
    }
}
