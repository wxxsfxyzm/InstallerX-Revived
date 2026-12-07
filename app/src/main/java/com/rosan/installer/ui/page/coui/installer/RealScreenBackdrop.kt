// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.installer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/**
 * 安装页的「真实背景」：在窗口绘制任何内容之前截取当前屏幕。
 *
 * 安装页 Activity 是 windowIsTranslucent，抓帧时本窗口还没进合成，
 * 截到的就是弹窗背后的真实画面（桌面 / 文件管理器 / 上一个应用）。
 *
 * 三个必须处理好的点（都是实测踩出来的）：
 * 1. InstallerActivity 是 singleInstance 且进程常驻 → 每次 onCreate / onNewIntent 都要重抓，
 *    只在首次抓会导致之后永远沿用旧帧。
 * 2. su + screencap 冷启动耗时在 511ms~1610ms 波动 → 超时要给足（2500ms）且允许重试，
 *    否则抓帧作废退回兜底背景，看起来就是「没渲染出真实背景」。
 * 3. 非 root 环境（Shizuku / Dhizuku）也要能抓 → 由调用方注入命令执行器，
 *    本对象只负责「跑命令 → 解码 → 交付 Bitmap」。
 */
object RealScreenBackdrop {
    private const val TAG = "RealBackdrop"
    private const val TARGET_WIDTH = 320
    private const val ATTEMPT_TIMEOUT_MS = 2500L
    private const val MAX_ATTEMPTS = 2

    var bitmap by mutableStateOf<ImageBitmap?>(null)
        private set

    /** 抓帧成功计数，界面据此重组。 */
    var generation by mutableIntStateOf(0)
        private set

    /** 上一次抓帧用的通道，仅用于日志排查。 */
    var lastChannel: String = "none"
        private set

    /**
     * 执行一条 shell 命令，返回是否成功。
     * root 通道用 LocalProcessRunner，Shizuku/Dhizuku 通道用 ShellExecutionProvider 包装。
     */
    fun interface CommandRunner {
        fun run(command: String): Boolean
    }

    /**
     * 同步抓帧：在后台线程跑命令，主线程最多等 [ATTEMPT_TIMEOUT_MS]。
     *
     * @param tempPath 临时 PNG 落盘路径，需为执行通道可写目录
     *                 （root/shell 用 /data/local/tmp，Dhizuku 用应用缓存目录）
     * @param runner 实际执行 screencap 的通道
     * @param channel 通道名，仅用于日志
     */
    fun captureBlocking(
        tempPath: String,
        runner: CommandRunner,
        channel: String,
        attemptTimeoutMs: Long = ATTEMPT_TIMEOUT_MS,
    ) {
        var result: Bitmap? = null
        var attempt = 0
        val startAt = System.currentTimeMillis()
        while (attempt < MAX_ATTEMPTS && result == null) {
            attempt++
            result = runAttempt(tempPath, runner, attemptTimeoutMs)
        }
        val elapsed = System.currentTimeMillis() - startAt
        lastChannel = channel
        android.util.Log.i(
            TAG,
            "capture channel=$channel attempts=$attempt elapsed=${elapsed}ms ok=${result != null}",
        )
        if (result != null) {
            bitmap = result.asImageBitmap()
            generation++
        } else {
            // 抓帧失败时清掉旧帧，避免把上一次的界面当成本次背景
            bitmap = null
        }
    }

    /**
     * 异步抓帧：不阻塞调用线程。
     *
     * Shizuku 通道的 binder 回调会投递到主线程（日志可见 Processing Shizuku 跑在 main），
     * 因此**不能**在主线程等待它——那会死锁。这里放到后台线程，抓到后更新状态由界面重组。
     */
    fun captureAsync(
        tempPath: String,
        runner: CommandRunner,
        channel: String,
        timeoutMs: Long = 8000L,
    ) {
        val worker = Thread {
            var result: Bitmap? = null
            val startAt = System.currentTimeMillis()
            result = runAttemptOnce(tempPath, runner, timeoutMs)
            val elapsed = System.currentTimeMillis() - startAt
            lastChannel = channel
            android.util.Log.i(
                TAG,
                "capture(async) channel=$channel elapsed=${elapsed}ms ok=${result != null}",
            )
            val finalResult = result
            if (finalResult != null) {
                bitmap = finalResult.asImageBitmap()
                generation++
            }
        }
        worker.isDaemon = true
        worker.start()
    }

    private fun runAttemptOnce(tempPath: String, runner: CommandRunner, timeoutMs: Long): Bitmap? {
        var result: Bitmap? = null
        val worker = Thread {
            result = runCatching {
                val file = File(tempPath)
                file.delete()
                val ok = runner.run("screencap -p $tempPath")
                if (!ok) return@runCatching null
                if (!file.exists() || file.length() <= 0L) return@runCatching null
                decodeScaled(file)
            }.getOrNull()
        }
        worker.start()
        runCatching { worker.join(timeoutMs) }
        runCatching { File(tempPath).delete() }
        return result
    }

    private fun runAttempt(tempPath: String, runner: CommandRunner, timeoutMs: Long): Bitmap? =
        runAttemptOnce(tempPath, runner, timeoutMs)

    private fun decodeScaled(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= TARGET_WIDTH) sample *= 2
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
        if (decoded.width <= TARGET_WIDTH) return decoded
        val targetHeight = (decoded.height.toLong() * TARGET_WIDTH / decoded.width)
            .toInt()
            .coerceAtLeast(1)
        return Bitmap.createScaledBitmap(decoded, TARGET_WIDTH, targetHeight, true).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    fun clear() {
        bitmap = null
    }
}