// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.executor.appinstaller

import android.content.IIntentReceiver
import android.content.IIntentSender
import android.content.Intent
import android.content.IntentSender
import android.os.Bundle
import android.os.IBinder
import com.rosan.installer.core.reflection.ReflectionProvider
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

class LocalIntentReceiver(private val reflect: ReflectionProvider) {
    private companion object {
        const val RESULT_TIMEOUT_MS = 5 * 60 * 1000L
    }

    private val channel = Channel<Intent>(Channel.BUFFERED)

    private val localSender = object : IIntentSender.Stub() {
        override fun send(
            code: Int,
            intent: Intent?,
            resolvedType: String?,
            whitelistToken: IBinder?,
            finishedReceiver: IIntentReceiver?,
            requiredPermission: String?,
            options: Bundle?,
        ) {
            if (intent == null) {
                Timber.w("LocalIntentReceiver received a null intent")
                return
            }

            val result = channel.trySend(intent)
            if (result.isFailure) {
                Timber.w(result.exceptionOrNull(), "LocalIntentReceiver failed to enqueue result intent")
            }
        }
    }

    fun getIntentSender() = reflect.getDeclaredConstructor(
        IntentSender::class.java,
        IIntentSender::class.java,
    )!!.newInstance(localSender) as IntentSender

    /** Returns null when the system reports nothing in time. */
    suspend fun getResult(): Intent? = receiveWithin(RESULT_TIMEOUT_MS.milliseconds, channel)
}

/**
 * Reports a timeout as null. The exception from withTimeout is a CancellationException, which
 * callers treat as a user cancellation and would leave the operation in progress forever.
 */
internal suspend fun <T : Any> receiveWithin(timeout: Duration, channel: ReceiveChannel<T>): T? = withTimeoutOrNull(timeout) { channel.receive() }
