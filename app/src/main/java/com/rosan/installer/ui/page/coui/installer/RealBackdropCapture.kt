// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.installer

import com.rosan.installer.domain.privileged.provider.ShellExecutionProvider
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.ConfigModel
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * 按当前授权方式抓取真实背景。
 *
 * root / 自定义 su：直接进程调用 `su -c screencap`，落盘到 /data/local/tmp。
 * Shizuku / Dhizuku / 系统应用：经 [ShellExecutionProvider] 远程执行
 * （实测该链路耗时未达标，抓帧走 captureAsync 异步兜底；shell 身份只能写 /data/local/tmp）。
 * Global / None：探测 su 可用性后选择通道。
 * 抓帧失败时清空旧帧，界面退回兜底背景。
 */
object RealBackdropCapture {

    fun capture(
        config: ConfigModel?,
        shellExecutionProvider: ShellExecutionProvider,
        cacheDir: File,
        isSystemApp: Boolean,
    ) {
        val authorizer = config?.authorizer ?: Authorizer.None
        when {
            authorizer == Authorizer.Root -> {
                RealScreenBackdrop.captureBlocking(
                    tempPath = ROOT_TEMP_PATH,
                    runner = { command -> runLocalSu(command) },
                    channel = "root",
                )
            }

            authorizer == Authorizer.Customize -> {
                val prefix = config?.customizeAuthorizer.orEmpty().trim()
                if (prefix.isEmpty()) {
                    RealScreenBackdrop.captureBlocking(
                        tempPath = ROOT_TEMP_PATH,
                        runner = { command -> runLocalSu(command) },
                        channel = "root-default",
                    )
                } else {
                    RealScreenBackdrop.captureBlocking(
                        tempPath = ROOT_TEMP_PATH,
                        runner = { command -> runCustom(prefix, command) },
                        channel = "customize",
                    )
                }
            }

            authorizer == Authorizer.Shizuku || authorizer == Authorizer.Dhizuku || isSystemApp -> {
                // shell(2000) 身份无法写入应用私有 cacheDir，必须落在 /data/local/tmp
                val temp = ROOT_TEMP_PATH
                val runner = RealScreenBackdrop.CommandRunner { command ->
                    val targetConfig = config ?: return@CommandRunner false
                    runCatching {
                        // ShellExecutionProvider 是 suspend 接口，这里在抓帧工作线程里同步等待，
                        // 不会阻塞主线程（调用方已在独立线程中执行）。
                        val output = runBlocking {
                            shellExecutionProvider.executeCommandArray(
                                targetConfig,
                                arrayOf("screencap", "-p", temp),
                            )
                        }
                        val ok = !output.startsWith("Exit Code") && File(temp).length() > 0L
                        if (!ok) {
                            android.util.Log.w("RealBackdrop", "remote screencap failed: $output")
                        }
                        ok
                    }.getOrElse { error ->
                        android.util.Log.w("RealBackdrop", "remote screencap exception: ${error.message}")
                        false
                    }
                }
                // Shizuku 的 binder 回调跑在主线程，主线程等待会死锁 → 必须异步。
                RealScreenBackdrop.captureAsync(
                    tempPath = temp,
                    runner = runner,
                    channel = authorizer.name.lowercase(),
                )
            }

            else -> {
                // Global / None：授权方式按「实际可用」兜底探测。
                // 不能直接跳过——实测默认配置就是 Global，跳过会让真实背景彻底失效。
                if (runLocalSu("true")) {
                    RealScreenBackdrop.captureBlocking(
                        tempPath = ROOT_TEMP_PATH,
                        runner = { command -> runLocalSu(command) },
                        channel = "global-su",
                    )
                } else {
                    val temp = ROOT_TEMP_PATH
                    val runner = RealScreenBackdrop.CommandRunner { command ->
                        val targetConfig = config ?: return@CommandRunner false
                        runCatching {
                            val output = runBlocking {
                                shellExecutionProvider.executeCommandArray(
                                    targetConfig,
                                    arrayOf("screencap", "-p", temp),
                                )
                            }
                            val ok = !output.startsWith("Exit Code") && File(temp).length() > 0L
                            if (!ok) {
                                android.util.Log.w("RealBackdrop", "global fallback screencap failed: $output")
                            }
                            ok
                        }.getOrElse { false }
                    }
                    RealScreenBackdrop.captureAsync(
                        tempPath = temp,
                        runner = runner,
                        channel = "global-fallback",
                    )
                }
            }
        }
    }

    private fun runLocalSu(command: String): Boolean = runCatching {
        val process = ProcessBuilder("su", "-c", command).start()
        val exit = process.waitFor()
        process.destroy()
        exit == 0
    }.getOrDefault(false)

    private fun runCustom(prefix: String, command: String): Boolean = runCatching {
        val parts = prefix.split(Regex("\\s+")).filter { it.isNotBlank() }
        val process = ProcessBuilder(parts + listOf("-c", command)).start()
        val exit = process.waitFor()
        process.destroy()
        exit == 0
    }.getOrDefault(false)

    private const val ROOT_TEMP_PATH = "/data/local/tmp/installerx_backdrop.png"
}