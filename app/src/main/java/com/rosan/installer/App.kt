package com.rosan.installer

import android.app.Application
import android.os.Build
import com.kieronquinn.monetcompat.core.MonetCompat
import com.rosan.installer.core.crash.CrashHandler
import com.rosan.installer.core.env.AppConfig
import com.rosan.installer.di.init.appModules
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import kotlinx.coroutines.launch
import org.lsposed.hiddenapibypass.HiddenApiBypass
import timber.log.Timber

class App : Application() {
    override fun onCreate() {
        CrashHandler.init()
        super.onCreate()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            HiddenApiBypass.addHiddenApiExemptions("")
        }

        // COUI 需要一次默认风格装配（demo: Coui.initialize(CouiMaterial3Style())），
        // 否则材质/轮廓光/跟手光等效果管线整体不生效。
        runCatching {
            com.itos.coui.theme.Coui.initialize(com.itos.coui.material3.CouiMaterial3Style())
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            MonetCompat.setup(this)
            MonetCompat.enablePaletteCompat()
            MonetCompat.getInstance().updateMonetColors()
        }

        if (AppConfig.isLogEnabled) {
            Timber.plant(object : Timber.DebugTree() {
                override fun createStackElementTag(element: StackTraceElement) = super.createStackElementTag(element)
                    ?.substringBefore('$')
                    ?.take(23)
            })
        }

        startKoin {
            // Koin Android Logger
            androidLogger()
            // Koin Android Context
            androidContext(this@App)
            // use modules
            modules(appModules)
        }

        // 预热特权 shell 通道。
        // Shizuku user service 首次启动实测约 4.1 秒，若等到安装页 onCreate 才首次连接，
        // 抓帧会因超时作废、真实背景失效。这里在进程启动时就把它连起来。
        runCatching {
            kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val koin = org.koin.core.context.GlobalContext.get()
                    val configRepo = koin.get<com.rosan.installer.domain.settings.repository.ConfigRepository>()
                    val shellProvider =
                        koin.get<com.rosan.installer.domain.privileged.provider.ShellExecutionProvider>()
                    val config = configRepo.findDefault() ?: return@launch
                    val authorizer = config.authorizer
                    if (authorizer == com.rosan.installer.domain.settings.model.config.Authorizer.Shizuku ||
                        authorizer == com.rosan.installer.domain.settings.model.config.Authorizer.Dhizuku
                    ) {
                        shellProvider.executeCommandArray(config, arrayOf("true"))
                        android.util.Log.i("RealBackdrop", "privileged shell prewarmed for $authorizer")
                    }
                }
            }
        }
    }
}
