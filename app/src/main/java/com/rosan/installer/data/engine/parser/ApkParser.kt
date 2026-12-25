// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.parser

import android.annotation.SuppressLint
import android.content.res.ApkAssets
import android.content.res.AssetManager
import android.content.res.`AssetManager$Builder`
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import com.rosan.installer.core.device.model.Architecture
import com.rosan.installer.core.device.model.Manufacturer
import com.rosan.installer.core.env.DeviceConfig
import com.rosan.installer.core.reflection.ReflectionProvider
import com.rosan.installer.core.reflection.invoke
import com.rosan.installer.core.resParser.parser.AxmlTreeParser
import com.rosan.installer.data.engine.signature.PendingApkSignatureAnalyzer
import com.rosan.installer.domain.engine.exception.AnalyseException
import com.rosan.installer.domain.engine.exception.DescriptorAnalysisUnsupportedException
import com.rosan.installer.domain.engine.model.AnalyseExtraEntity
import com.rosan.installer.domain.engine.model.error.AnalyseErrorType
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.XposedModuleInfo
import com.rosan.installer.domain.engine.model.source.AnalysisMaterializationPolicy
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.engine.model.source.SplitMetadata
import com.rosan.installer.domain.settings.model.preferences.NetworkAppNameSource
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import timber.log.Timber

class ApkParser(
    private val reflect: ReflectionProvider,
    private val pendingApkSignatureAnalyzer: PendingApkSignatureAnalyzer,
    private val unifiedZipFileProvider: UnifiedZipFileProvider,
    private val xposedModuleParser: XposedModuleParser,
) {
    @SuppressLint("DiscouragedPrivateApi")
    fun parseFull(data: DataEntity, extra: AnalyseExtraEntity, zipFile: UnifiedZipFile? = null): List<AppEntity> {
        val parseStartedAt = System.nanoTime()
        val fileEntity = data as? DataEntity.FileEntity
            ?: throw IllegalArgumentException("ApkParser expects a FileEntity, got: ${data::class.simpleName}")

        val path = fileEntity.path
        val sourceContext = fileEntity.apkLogContext()
        Timber.d("ApkParser: Processing source: $sourceContext")
        // Some APKs are rejected by our ZIP backends but still load through the platform's more
        // lenient native asset parser. Parse without a ZIP view then; only architecture selection
        // and Xposed entry probing are lost.
        val archiveOpenStartedAt = System.nanoTime()
        val archive = zipFile ?: runCatching { unifiedZipFileProvider.open(fileEntity) }
            .onFailure { error ->
                Timber.w(error, "ApkParser: ZIP view unavailable, relying on platform asset loader: $sourceContext")
            }
            .getOrNull()
        if (zipFile == null) {
            Timber.d(
                "ApkParser timing: ZIP view opened in ${archiveOpenStartedAt.elapsedMillis()} ms " +
                    "for $sourceContext",
            )
        }

        return try {
            if (fileEntity is DataEntity.FileDescriptorEntity && fileEntity.isNetworkSource && !fileEntity.preInstallIconAnalysis &&
                fileEntity.networkAppNameSource != NetworkAppNameSource.ApkResources
            ) {
                val manifestStartedAt = System.nanoTime()
                val apk = archive ?: throw IOException("Manifest-only analysis requires an APK ZIP directory")
                val manifest = apk.getEntry("AndroidManifest.xml") ?: throw IOException("APK has no AndroidManifest.xml")
                val bytes = apk.openEntry(manifest).use { readBoundedManifest(it) }
                val entity = parseManifestBytes(bytes, fileEntity, extra, apk)
                Timber.d(
                    "ApkParser timing: manifest-only analysis finished in ${manifestStartedAt.elapsedMillis()} ms " +
                        "for $sourceContext",
                )
                return listOf(entity)
            }

            val architectureStartedAt = System.nanoTime()
            val architectures = archive?.let { analyseArchitectures(it) }
            Timber.d(
                "ApkParser: Architectures for $sourceContext are $architectures " +
                    "in ${architectureStartedAt.elapsedMillis()} ms",
            )

            useResources { resources ->
                try {
                    val resourcesStartedAt = System.nanoTime()
                    val apkResources = loadApkResources(resources, fileEntity, extra.cacheDirectory)
                    Timber.d(
                        "ApkParser: Resources loaded successfully for $sourceContext " +
                            "in ${resourcesStartedAt.elapsedMillis()} ms",
                    )

                    val entityStartedAt = System.nanoTime()
                    val entity = try {
                        if (apkResources.closeResourcesAfterUse) {
                            apkResources.resources.assets.use {
                                loadAppEntity(
                                    apkResources.resources,
                                    apkResources.resources.newTheme(),
                                    apkResources.openManifestParser,
                                    archive,
                                    path,
                                    data,
                                    extra,
                                    architectures,
                                )
                            }
                        } else {
                            loadAppEntity(
                                apkResources.resources,
                                apkResources.resources.newTheme(),
                                apkResources.openManifestParser,
                                archive,
                                path,
                                data,
                                extra,
                                architectures,
                            )
                        }
                    } finally {
                        apkResources.cleanup()
                    }
                    Timber.d(
                        "ApkParser: Entity parsed successfully -> Pkg: ${entity.packageName}, " +
                            "entityElapsedMs=${entityStartedAt.elapsedMillis()}",
                    )
                    listOf(entity)
                } catch (e: AnalyseException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "ApkParser: Failed to parse $sourceContext")
                    emptyList()
                }
            }
        } finally {
            if (zipFile == null) archive?.close()
            Timber.d("ApkParser timing: full analysis finished in ${parseStartedAt.elapsedMillis()} ms for $sourceContext")
        }
    }

    fun parseArchiveEntryFull(
        zipFile: UnifiedZipFile,
        entry: UnifiedZipEntry,
        parentData: DataEntity.FileEntity,
        extra: AnalyseExtraEntity,
    ): List<AppEntity> {
        val entryData = zipFile.toDataEntity(entry, parentData)

        if (parentData is DataEntity.FileDescriptorEntity && parentData.isNetworkSource) {
            return parseRemoteArchiveEntry(entryData, parentData, extra)
        }

        // A stored entry from a retained descriptor is already a bounded APK view. Keep the
        // original fd and let ApkAssets/apksig read that range directly instead of extracting it.
        if (entryData is DataEntity.FileDescriptorEntity &&
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R || entryData.startOffset == 0L)
        ) {
            try {
                return parseFull(entryData, extra)
            } catch (e: Exception) {
                // Keep failure semantics aligned with the extraction route below: one bad entry
                // must not abort the whole container analysis, so give extraction a chance.
                Timber.w(e, "Descriptor-backed APK analysis failed, extracting entry instead: ${entry.name}")
            }
        }

        Timber.d(
            "Extracting ZIP entry for full APK analysis: name=${entry.name}, " +
                "compression=${entry.compressionMethod}, " +
                "descriptorBacked=${entryData is DataEntity.FileDescriptorEntity}",
        )
        val tempFile = File.createTempFile("anl_${UUID.randomUUID()}", ".apk", File(extra.cacheDirectory))

        return try {
            val extractionStartedAt = System.nanoTime()
            zipFile.openEntry(entry).use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output, ANALYSIS_COPY_BUFFER_SIZE)
                }
            }
            Timber.d(
                "Extracted ZIP entry for full APK analysis: name=${entry.name}, " +
                    "bytes=${tempFile.length()}, elapsedMs=${extractionStartedAt.elapsedMillis()}",
            )

            val tempData = DataEntity.FileEntity(tempFile.absolutePath, networkLoadAppIcon = parentData.networkLoadAppIcon).apply {
                source = entryData
            }

            val results = parseFull(tempData, extra)

            if (results.isEmpty()) tempFile.delete()
            results
        } catch (e: AnalyseException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to parse zip entry: ${entry.name}")
            tempFile.delete()
            emptyList()
        }
    }

    /**
     * Lists native ABIs inside a split APK without loading its manifest, resources,
     * or signatures. Returns null when the ZIP cannot be inspected, so callers can
     * treat the ABI set as unknown instead of native-free.
     */
    fun analyseArchiveEntryArchitectures(
        zipFile: UnifiedZipFile,
        entry: UnifiedZipEntry,
        parentData: DataEntity.FileEntity,
        extra: AnalyseExtraEntity,
    ): Set<Architecture>? {
        if (isRemoteMetadataSource(parentData)) return null
        return try {
            zipFile.openEntry(entry).use { input ->
                analyseApkArchitectures(input)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (streamError: Exception) {
            Timber.d(streamError, "ApkParser: Streaming split architecture scan failed for ${entry.name}")
            scanArchiveEntryArchitecturesFromCache(zipFile, entry, extra)
        }
    }

    /**
     * Resolves a split's native ABI set without scanning config splits whose
     * architecture or non-native role is already known from the filename.
     */
    fun scanSplitArchitecturesIfNeeded(
        metadata: SplitMetadata,
        zipFile: UnifiedZipFile,
        entry: UnifiedZipEntry,
        parentData: DataEntity.FileEntity,
        extra: AnalyseExtraEntity,
    ): Pair<Set<Architecture>, Boolean> {
        if (!metadata.requiresNativeLibraryScan()) {
            return emptySet<Architecture>() to true
        }
        val parsed = analyseArchiveEntryArchitectures(zipFile, entry, parentData, extra)
        return parsed.orEmpty() to (parsed != null)
    }

    private fun scanArchiveEntryArchitecturesFromCache(
        zipFile: UnifiedZipFile,
        entry: UnifiedZipEntry,
        extra: AnalyseExtraEntity,
    ): Set<Architecture>? {
        val cacheDirectory = File(extra.cacheDirectory)
        if (!cacheDirectory.exists() && !cacheDirectory.mkdirs()) {
            Timber.w("ApkParser: Unable to create split architecture cache directory: ${extra.cacheDirectory}")
            return null
        }
        val tempFile = File.createTempFile(
            "anl_arch_${UUID.randomUUID()}",
            ".apk",
            cacheDirectory,
        )
        return try {
            zipFile.openEntry(entry).use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output, ANALYSIS_COPY_BUFFER_SIZE)
                }
            }
            unifiedZipFileProvider.open(DataEntity.FileEntity(tempFile.absolutePath)).use { apk ->
                analyseArchitectures(apk)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "ApkParser: Split architecture analysis failed for ${entry.name}")
            null
        } finally {
            if (!tempFile.delete() && tempFile.exists()) {
                Timber.w("ApkParser: Failed to delete split architecture temp file: ${tempFile.path}")
            }
        }
    }

    /**
     * Reads only the base APK manifest and native library listing, without loading
     * resources, icons, or signatures. Bundle strategies use this when container
     * metadata already supplied the label and icon, so architecture and permission
     * notices still have data. Returns null when the metadata cannot be read, in
     * which case no architecture or permission claim is made.
     */
    fun parseArchiveEntryMetadata(
        zipFile: UnifiedZipFile,
        entry: UnifiedZipEntry,
        parentData: DataEntity.FileEntity,
        extra: AnalyseExtraEntity,
    ): AppEntity.BaseEntity? {
        // Streaming a remote base APK just for notices would download it;
        // keep the previous no-claim behavior for that source. This check
        // must come first: a stored remote entry also resolves to a
        // descriptor-backed entity, which would bypass a later guard.
        if (isRemoteMetadataSource(parentData)) return null
        val entryData = zipFile.toDataEntity(entry, parentData)
        val metadataExtra = extra.copy(checkAppSignature = false)
        return try {
            when {
                entryData is DataEntity.FileDescriptorEntity ->
                    unifiedZipFileProvider.open(entryData, allowLocalHeaderFallback = false).use { apk ->
                        val manifest = apk.getEntry("AndroidManifest.xml")
                            ?: throw IOException("Base APK has no AndroidManifest.xml")
                        val bytes = apk.openEntry(manifest).use { readBoundedManifest(it) }
                        parseManifestBytes(bytes, entryData, metadataExtra, apk) as? AppEntity.BaseEntity
                    }

                else -> {
                    val tempFile = File.createTempFile(
                        "anl_meta_${UUID.randomUUID()}",
                        ".apk",
                        File(extra.cacheDirectory),
                    )
                    try {
                        zipFile.openEntry(entry).use { input ->
                            tempFile.outputStream().use { output ->
                                input.copyTo(output, ANALYSIS_COPY_BUFFER_SIZE)
                            }
                        }
                        unifiedZipFileProvider.open(DataEntity.FileEntity(tempFile.absolutePath)).use { apk ->
                            val manifest = apk.getEntry("AndroidManifest.xml")
                                ?: throw IOException("Base APK has no AndroidManifest.xml")
                            val bytes = apk.openEntry(manifest).use { readBoundedManifest(it) }
                            parseManifestBytes(
                                bytes,
                                DataEntity.FileEntity(tempFile.absolutePath),
                                metadataExtra,
                                apk,
                            ) as? AppEntity.BaseEntity
                        }
                    } finally {
                        tempFile.delete()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "ApkParser: Base metadata analysis failed for ${entry.name}")
            null
        }
    }

    private fun parseRemoteArchiveEntry(
        entryData: DataEntity,
        parent: DataEntity.FileDescriptorEntity,
        extra: AnalyseExtraEntity,
    ): List<AppEntity> = try {
        if (extra.checkAppSignature) throw IOException("Full split-package signature verification requires a cached source")
        if (parent.preInstallIconAnalysis || parent.networkAppNameSource == NetworkAppNameSource.ApkResources) {
            if (entryData !is DataEntity.FileDescriptorEntity ||
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && entryData.startOffset != 0L)
            ) {
                throw IOException("Loading resources from this base APK requires a cached source")
            }
            parseFull(entryData, extra).also {
                if (it.isEmpty()) throw IOException("Unable to load remote base APK resources")
            }
        } else if (entryData is DataEntity.FileDescriptorEntity) {
            unifiedZipFileProvider.open(entryData, allowLocalHeaderFallback = false).use { apk ->
                val manifest = apk.getEntry("AndroidManifest.xml") ?: throw IOException("Base APK has no AndroidManifest.xml")
                val bytes = apk.openEntry(manifest).use { readBoundedManifest(it) }
                listOf(parseManifestBytes(bytes, entryData, extra, apk))
            }
        } else {
            val bytes = requireNotNull(entryData.getInputStream()).use { readStreamingApkManifest(it) }
            listOf(parseManifestBytes(bytes, entryData, extra, null))
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        // The session owns fallback: Smart retains the entire source once; Low Storage rejects it.
        throw DescriptorAnalysisUnsupportedException(parent, error)
    }

    private fun parseManifestBytes(
        bytes: ByteArray,
        data: DataEntity,
        extra: AnalyseExtraEntity,
        archive: UnifiedZipFile?,
    ): AppEntity {
        val xmlBlockClass = Class.forName("android.content.res.XmlBlock")
        val constructor = reflect.getDeclaredConstructor(xmlBlockClass, ByteArray::class.java)
            ?: throw IOException("XmlBlock constructor is unavailable")
        val newParser = reflect.getDeclaredMethod("newParser", xmlBlockClass)
            ?: throw IOException("XmlBlock parser is unavailable")
        return (constructor.newInstance(bytes) as AutoCloseable).use { block ->
            loadAppEntity(
                resources = null,
                theme = null,
                openManifestParser = { newParser.invoke(block) as XmlResourceParser },
                zipFile = archive,
                path = data.toString(),
                data = data,
                extra = extra,
                architectures = archive?.let { analyseArchitectures(it) },
            )
        }
    }

    private fun <R> useResources(block: (resources: Resources) -> R): R {
        val resources = createResources()
        return resources.assets.use {
            block.invoke(resources)
        }
    }

    @Suppress("DEPRECATION")
    private fun createResources(): Resources {
        val resources = Resources.getSystem()
        val constructor = reflect.getDeclaredConstructor(AssetManager::class.java)
            ?: return resources
        val assetManager = constructor.newInstance() as AssetManager
        return Resources(assetManager, resources.displayMetrics, resources.configuration)
    }

    private data class ApkResourceContext(
        val resources: Resources,
        val openManifestParser: () -> XmlResourceParser,
        val closeResourcesAfterUse: Boolean,
        val cleanup: () -> Unit = {},
    )

    private fun loadApkResources(
        systemResources: Resources,
        file: DataEntity.FileEntity,
        cacheDirectory: String,
    ): ApkResourceContext {
        val path = file.path
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val apkAssets = if (file is DataEntity.FileDescriptorEntity) {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && file.startOffset != 0L) {
                        throw IOException("Android 9 and 10 cannot load APK resources from an fd range")
                    }
                    file.withFileDescriptor { descriptor ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            ApkAssets.loadFromFd(
                                descriptor,
                                path,
                                file.startOffset,
                                file.length,
                                0,
                                null,
                            )
                        } else {
                            ApkAssets.loadFromFd(descriptor, path, false, false)
                        }
                    }
                } else {
                    ApkAssets.loadFromPath(path)
                }
                return createApkResourceContext(systemResources, apkAssets)
            } catch (e: IOException) {
                if (file is DataEntity.FileDescriptorEntity) {
                    when (file.analysisMaterializationPolicy) {
                        AnalysisMaterializationPolicy.TEMPORARY_CACHE -> {
                            val cachedResources = tryLoadApkResourcesFromCache(
                                systemResources = systemResources,
                                file = file,
                                cacheDirectory = cacheDirectory,
                            )
                            if (cachedResources != null) {
                                return cachedResources
                            }
                        }

                        AnalysisMaterializationPolicy.RETAINED_SOURCE_REPLACEMENT,
                        AnalysisMaterializationPolicy.DISALLOW,
                        ->
                            throw DescriptorAnalysisUnsupportedException(file, e)
                    }
                }

                Timber.e(e, "Failed to load APK assets from FD/cache: $path")
                throw AnalyseException(
                    errorType = AnalyseErrorType.ALL_FILES_UNSUPPORTED,
                    message = "Failed to load APK assets.",
                    cause = e,
                )
            }
        } else {
            if (file is DataEntity.FileDescriptorEntity) {
                throw AnalyseException(
                    errorType = AnalyseErrorType.ALL_FILES_UNSUPPORTED,
                    message = "Descriptor-backed APK resources require Android 9 or newer",
                )
            }
            val constructor = reflect.getDeclaredConstructor(AssetManager::class.java)
                ?: throw AnalyseException(
                    errorType = AnalyseErrorType.ALL_FILES_UNSUPPORTED,
                    message = "Failed to find AssetManager constructor via reflection",
                )

            val assets = constructor.newInstance() as AssetManager

            val cookie = reflect.invoke<Int>(
                obj = assets,
                name = "addAssetPath",
                parameterTypes = arrayOf(String::class.java),
                args = arrayOf(path),
            ) ?: throw AnalyseException(
                errorType = AnalyseErrorType.ALL_FILES_UNSUPPORTED,
                message = "Failed to find or invoke addAssetPath via reflection",
            )

            if (cookie == 0) {
                throw AnalyseException(
                    errorType = AnalyseErrorType.ALL_FILES_UNSUPPORTED,
                    message = "addAssetPath returned 0 for: $path",
                )
            }
            @Suppress("DEPRECATION")
            val apkResources = Resources(assets, systemResources.displayMetrics, systemResources.configuration)
            return ApkResourceContext(
                resources = apkResources,
                openManifestParser = { apkResources.assets.openXmlResourceParser("AndroidManifest.xml") },
                closeResourcesAfterUse = true,
            )
        }
    }

    private fun createApkResourceContext(
        systemResources: Resources,
        apkAssets: ApkAssets,
        cleanup: () -> Unit = {},
    ): ApkResourceContext {
        val assetManager = `AssetManager$Builder`()
            .addApkAssets(apkAssets)
            .build()

        @Suppress("DEPRECATION")
        val apkResources = Resources(assetManager, systemResources.displayMetrics, systemResources.configuration)
        return ApkResourceContext(
            resources = apkResources,
            openManifestParser = { apkAssets.openXml("AndroidManifest.xml") },
            closeResourcesAfterUse = true,
            cleanup = cleanup,
        )
    }

    private fun tryLoadApkResourcesFromCache(
        systemResources: Resources,
        file: DataEntity.FileDescriptorEntity,
        cacheDirectory: String,
    ): ApkResourceContext? {
        val directory = File(cacheDirectory)
        if ((!directory.exists() && !directory.mkdirs()) || !directory.isDirectory) {
            Timber.w("ApkParser: Unable to create APK analysis cache directory: $cacheDirectory")
            return null
        }

        val cachedFile = try {
            File.createTempFile("apk-analysis-", ".apk", directory)
        } catch (error: Exception) {
            Timber.w(error, "ApkParser: Unable to create APK analysis cache file")
            return null
        }

        return try {
            val copiedSize = file.getInputStream().use { input ->
                cachedFile.outputStream().use { output ->
                    input.copyTo(output, ANALYSIS_COPY_BUFFER_SIZE)
                }
            }
            if (copiedSize != file.length) {
                throw IOException(
                    "Incomplete APK analysis cache: expected=${file.length}, actual=$copiedSize",
                )
            }

            val apkAssets = ApkAssets.loadFromPath(cachedFile.path)
            Timber.i(
                "ApkParser: Loaded APK assets from analysis cache: " +
                    "path=${cachedFile.path}, source=${file.path}, size=$copiedSize",
            )
            createApkResourceContext(systemResources, apkAssets) {
                if (!cachedFile.delete() && cachedFile.exists()) {
                    Timber.w("ApkParser: Failed to delete APK analysis cache: ${cachedFile.path}")
                }
            }
        } catch (error: Exception) {
            cachedFile.delete()
            Timber.w(error, "ApkParser: Failed to load APK assets from analysis cache: ${cachedFile.path}")
            null
        }
    }

    private fun loadAppEntity(
        resources: Resources?,
        theme: Resources.Theme?,
        openManifestParser: () -> XmlResourceParser,
        zipFile: UnifiedZipFile?,
        path: String,
        data: DataEntity,
        extra: AnalyseExtraEntity,
        architectures: Set<Architecture>?,
    ): AppEntity {
        var packageName: String? = null
        var sharedUserId: String? = null
        var splitName: String? = null
        var versionCode: Long = -1
        var versionName = ""
        var minOsdkVersion: String? = null
        var installLocation: Int? = null
        var label: String? = null
        var icon: Drawable? = null
        var minSdk: String? = null
        var targetSdk: String? = null
        val permissions = mutableListOf<String>()
        val declaredDangerousPermissions = mutableSetOf<String>()
        var manifestComplete = true
        val signatureInfo = if (extra.checkAppSignature) {
            pendingApkSignatureAnalyzer.analyze(data, extra.cacheDirectory, zipFile, extra.checkSourceStamp)
        } else {
            null
        }
        val signatureHash = signatureInfo?.takeIf { it.verified }?.primarySha256

        // Variables for Xposed extraction
        val metaDataMap = mutableMapOf<String, String>()
        var appDescription: String? = null
        var isPotentialXposed = false

        try {
            openManifestParser().use { manifestParser ->
                var insideApplication = false
                var applicationDepth = -1
                var eventType = manifestParser.eventType

                while (eventType != XmlPullParser.END_DOCUMENT) {
                    when (eventType) {
                        XmlPullParser.START_TAG -> when (manifestParser.name) {
                            "manifest" -> {
                                packageName = manifestParser.getAttributeValue(null, "package")
                                @Suppress("DEPRECATION")
                                sharedUserId =
                                    manifestParser.getAndroidAttributeValue("sharedUserId", android.R.attr.sharedUserId)
                                splitName = manifestParser.getAttributeValue(null, "split")
                                val versionCodeMajor = manifestParser.getAndroidAttributeIntValue(
                                    "versionCodeMajor",
                                    // TODO Increase minSDK to 28 to get rid of this magic number
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                        android.R.attr.versionCodeMajor
                                    } else {
                                        0x01010576
                                    },
                                    0,
                                ).toLong()
                                val versionCodeMinor = manifestParser.getAndroidAttributeIntValue(
                                    "versionCode",
                                    android.R.attr.versionCode,
                                    0,
                                ).toLong()
                                versionCode = versionCodeMajor shl 32 or (versionCodeMinor and 0xffffffffL)

                                versionName = resolveString(
                                    resources,
                                    manifestParser.getAndroidAttributeResourceValue("versionName", android.R.attr.versionName),
                                    manifestParser.getAndroidAttributeValue("versionName", android.R.attr.versionName),
                                ) ?: versionName
                                installLocation = manifestParser.getAndroidAttributeIntValue(
                                    "installLocation",
                                    android.R.attr.installLocation,
                                    Int.MIN_VALUE,
                                ).takeIf { it != Int.MIN_VALUE }
                            }

                            "uses-sdk" -> {
                                minSdk = manifestParser.getAndroidAttributeValue("minSdkVersion", android.R.attr.minSdkVersion)
                                    ?: manifestParser.getAndroidAttributeIntValue(
                                        "minSdkVersion",
                                        android.R.attr.minSdkVersion,
                                        -1,
                                    ).takeIf { it >= 0 }?.toString()
                                targetSdk =
                                    manifestParser.getAndroidAttributeValue("targetSdkVersion", android.R.attr.targetSdkVersion)
                                        ?: manifestParser.getAndroidAttributeIntValue(
                                            "targetSdkVersion",
                                            android.R.attr.targetSdkVersion,
                                            -1,
                                        ).takeIf { it >= 0 }?.toString()
                            }

                            "application" -> {
                                insideApplication = true
                                applicationDepth = manifestParser.depth

                                label = resolveString(
                                    resources,
                                    manifestParser.getAndroidAttributeResourceValue("label", android.R.attr.label),
                                    manifestParser.getAndroidAttributeValue("label", android.R.attr.label),
                                )
                                icon = if (resources != null) {
                                    resolveApkIcon(
                                        data = data,
                                        loadPrimaryIcon = {
                                            resolveDrawable(
                                                resources,
                                                theme,
                                                manifestParser.getAndroidAttributeResourceValue("icon", android.R.attr.icon),
                                                "icon",
                                            )
                                        },
                                        loadRoundIcon = {
                                            resolveDrawable(
                                                resources,
                                                theme,
                                                manifestParser.getAndroidAttributeResourceValue("roundIcon", android.R.attr.roundIcon),
                                                "roundIcon",
                                            )
                                        },
                                    )
                                } else {
                                    null
                                }

                                // Extract description for Xposed fallback
                                appDescription = resolveString(
                                    resources,
                                    manifestParser.getAndroidAttributeResourceValue("description", android.R.attr.description),
                                    manifestParser.getAndroidAttributeValue("description", android.R.attr.description),
                                )
                            }

                            "meta-data" -> {
                                if (insideApplication) {
                                    if (DeviceConfig.currentManufacturer == Manufacturer.OPPO ||
                                        DeviceConfig.currentManufacturer == Manufacturer.ONEPLUS
                                    ) {
                                        if ("minOsdkVersion" ==
                                            manifestParser.getAndroidAttributeValue("name", android.R.attr.name)
                                        ) {
                                            minOsdkVersion = resolveString(
                                                resources,
                                                manifestParser.getAndroidAttributeResourceValue("value", android.R.attr.value),
                                                manifestParser.getAndroidAttributeValue("value", android.R.attr.value),
                                            )
                                        }
                                    }

                                    val metaDataName = manifestParser.getAndroidAttributeValue("name", android.R.attr.name)
                                    val metaDataValue = resolveString(
                                        resources,
                                        manifestParser.getAndroidAttributeResourceValue("value", android.R.attr.value),
                                        manifestParser.getAndroidAttributeValue("value", android.R.attr.value),
                                    )

                                    if (metaDataName != null && metaDataValue != null) {
                                        metaDataMap[metaDataName] = metaDataValue
                                    }

                                    // Check legacy xposed indicators
                                    if ("xposedmodule" == metaDataName ||
                                        "xposedminversion" == metaDataName ||
                                        "xposeddescription" == metaDataName
                                    ) {
                                        isPotentialXposed = true
                                    }
                                }
                            }

                            "uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m" -> {
                                // Match the platform filtering applied to the installed
                                // app's requested permissions, so an unchanged update
                                // does not report expired permissions as added
                                val maxSdkVersion = manifestParser.getAndroidAttributeIntValue(
                                    "maxSdkVersion",
                                    android.R.attr.maxSdkVersion,
                                    -1,
                                )
                                if (maxSdkVersion < 0 || maxSdkVersion >= Build.VERSION.SDK_INT) {
                                    manifestParser.getAndroidAttributeValue("name", android.R.attr.name)
                                        ?.let { if (it.isNotBlank()) permissions.add(it) }
                                }
                            }

                            "permission" -> {
                                // A custom dangerous permission cannot be classified by
                                // the platform before this package is installed
                                val protectionLevel = manifestParser.getAndroidAttributeValue(
                                    "protectionLevel",
                                    android.R.attr.protectionLevel,
                                )
                                val protectionLevelInt = manifestParser.getAndroidAttributeIntValue(
                                    "protectionLevel",
                                    android.R.attr.protectionLevel,
                                    -1,
                                )
                                val isDangerous = protectionLevel?.split('|')?.any { it.trim() == "dangerous" } == true ||
                                    (protectionLevelInt >= 0 && (protectionLevelInt and 0xf) == 1)
                                if (isDangerous) {
                                    manifestParser.getAndroidAttributeValue("name", android.R.attr.name)
                                        ?.let { if (it.isNotBlank()) declaredDangerousPermissions.add(it) }
                                }
                            }
                        }

                        XmlPullParser.END_TAG -> {
                            if (insideApplication && manifestParser.depth == applicationDepth &&
                                manifestParser.name == "application"
                            ) {
                                insideApplication = false
                                applicationDepth = -1
                            }
                        }
                    }
                    eventType = manifestParser.next()
                }
            }
        } catch (e: Exception) {
            if (!e.isRecoverableManifestParseException() || packageName.isNullOrEmpty()) throw e
            manifestComplete = false
            Timber.w(e, "ApkParser: Manifest parsing stopped early for $path. Optional manifest data may be incomplete.")
        }

        // Final Xposed verification and data extraction
        var xposedInfo: XposedModuleInfo? = null
        // Check modern Xposed indicators if legacy ones were not found
        if (!isPotentialXposed && zipFile != null &&
            (
                zipFile.getEntry("META-INF/xposed/module.prop") != null ||
                    zipFile.getEntry("assets/xposed_init") != null
                )
        ) {
            isPotentialXposed = true
        }

        if (isPotentialXposed && zipFile != null) {
            xposedInfo = xposedModuleParser.extract(zipFile, metaDataMap, appDescription)
        }

        Timber.d("ApkParser: Manifest parsed. Package: $packageName, Split: $splitName, IsXposed: ${xposedInfo != null}")
        if (packageName.isNullOrEmpty()) throw Exception("Invalid APK: missing package name")

        return if (splitName.isNullOrEmpty()) {
            AppEntity.BaseEntity(
                packageName = packageName,
                sharedUserId = sharedUserId,
                data = data,
                versionCode = versionCode,
                versionName = versionName,
                label = label,
                icon = icon,
                targetSdk = targetSdk,
                minSdk = minSdk,
                minOsdkVersion = minOsdkVersion,
                xposedInfo = xposedInfo, // Using the extracted info object
                arch = architectures?.let {
                    selectBestArchitecture(it, DeviceConfig.supportedArchitectures)
                } ?: Architecture.UNKNOWN,
                architectures = architectures.orEmpty(),
                // A partially collected list would claim unparsed permissions as removed
                permissions = if (manifestComplete) permissions else null,
                declaredDangerousPermissions = declaredDangerousPermissions,
                sourceType = extra.dataType,
                signatureHash = signatureHash,
                signatureInfo = signatureInfo,
                installLocation = installLocation,
            )
        } else {
            val metadata = splitName.parseSplitMetadata()
            AppEntity.SplitEntity(
                packageName = packageName,
                data = data,
                splitName = splitName,
                targetSdk = targetSdk,
                minSdk = minSdk,
                arch = null,
                sourceType = extra.dataType,
                type = metadata.type,
                filterType = metadata.filterType,
                configValue = metadata.configValue,
                signatureInfo = signatureInfo,
                parsedArchitectures = architectures.orEmpty(),
                architecturesParsed = architectures != null,
            )
        }
    }

    private fun XmlResourceParser.findAndroidAttributeIndex(name: String, resId: Int): Int {
        for (index in 0 until attributeCount) {
            if (getAttributeNameResource(index) == resId || getAttributeName(index) == name) return index
        }
        return -1
    }

    private fun XmlResourceParser.getAndroidAttributeValue(name: String, resId: Int): String? {
        getAttributeValue(AxmlTreeParser.ANDROID_NAMESPACE, name)?.let { return it }
        getAttributeValue(null, name)?.let { return it }
        val index = findAndroidAttributeIndex(name, resId)
        return if (index >= 0) getAttributeValue(index) else null
    }

    private fun XmlResourceParser.getAndroidAttributeResourceValue(name: String, resId: Int): Int {
        val namespaced = getAttributeResourceValue(AxmlTreeParser.ANDROID_NAMESPACE, name, ResourcesCompat.ID_NULL)
        if (namespaced != ResourcesCompat.ID_NULL) return namespaced
        val nonNamespaced = getAttributeResourceValue(null, name, ResourcesCompat.ID_NULL)
        if (nonNamespaced != ResourcesCompat.ID_NULL) return nonNamespaced
        val index = findAndroidAttributeIndex(name, resId)
        return if (index >= 0) getAttributeResourceValue(index, ResourcesCompat.ID_NULL) else ResourcesCompat.ID_NULL
    }

    private fun XmlResourceParser.getAndroidAttributeIntValue(name: String, resId: Int, defaultValue: Int): Int {
        val namespaced = getAttributeIntValue(AxmlTreeParser.ANDROID_NAMESPACE, name, defaultValue)
        if (namespaced != defaultValue) return namespaced
        val nonNamespaced = getAttributeIntValue(null, name, defaultValue)
        if (nonNamespaced != defaultValue) return nonNamespaced
        val index = findAndroidAttributeIndex(name, resId)
        return if (index >= 0) getAttributeIntValue(index, defaultValue) else defaultValue
    }

    private fun resolveString(res: Resources?, resId: Int, rawValue: String?): String? {
        if (resId == ResourcesCompat.ID_NULL) return rawValue
        if (res == null) return null
        return try {
            res.getString(resId)
        } catch (_: Exception) {
            rawValue
        }
    }

    private fun resolveDrawable(res: Resources, theme: Resources.Theme?, resId: Int, attrName: String): Drawable? {
        if (resId == ResourcesCompat.ID_NULL) return null
        return try {
            ResourcesCompat.getDrawable(res, resId, theme)
        } catch (e: Exception) {
            Timber.w(e, "ApkParser: Failed to resolve application $attrName resource: 0x${resId.toString(16)}")
            null
        }
    }

    private fun Exception.isRecoverableManifestParseException() = this is XmlPullParserException || this is IOException

    private fun Long.elapsedMillis(): Long = (System.nanoTime() - this) / 1_000_000L

    private companion object {
        const val ANALYSIS_COPY_BUFFER_SIZE = 1024 * 1024
    }

    /** Every native ABI shipped under lib/, empty when the APK has no native libraries. */
    private fun analyseArchitectures(zipFile: UnifiedZipFile): Set<Architecture> = analyseApkArchitectures(zipFile.entries)

    private fun selectBestArchitecture(
        apkArchs: Set<Architecture>,
        deviceSupportedArchs: List<Architecture>,
    ): Architecture {
        if (apkArchs.isEmpty()) return Architecture.NONE

        // If the APK contains an architecture explicitly supported by the device, return it.
        for (deviceArch in deviceSupportedArchs) {
            if (apkArchs.contains(deviceArch)) return deviceArch
        }

        // Force selection for binary translation scenarios (e.g., running 32-bit libs on arm64-only devices).
        if (DeviceConfig.isArm) {
            // Prefer ARMv7a (Architecture.ARM) if available.
            if (apkArchs.contains(Architecture.ARM)) return Architecture.ARM

            // Fallback to ARMEABI if ARMv7a is missing but ARMEABI exists.
            if (apkArchs.contains(Architecture.ARMEABI)) return Architecture.ARMEABI
        }

        if (DeviceConfig.isX86 && apkArchs.contains(Architecture.X86)) return Architecture.X86

        return apkArchs.firstOrNull { it == Architecture.ARM64 }
            ?: apkArchs.firstOrNull { it == Architecture.ARM }
            ?: apkArchs.firstOrNull { it == Architecture.X86_64 }
            ?: apkArchs.firstOrNull { it == Architecture.X86 }
            ?: apkArchs.first()
    }
}

/** Keep icon resource reads lazy so remote analysis can skip both drawable variants. */
internal fun <T> resolveApkIcon(data: DataEntity, loadPrimaryIcon: () -> T?, loadRoundIcon: () -> T?): T? {
    if (!data.shouldLoadApkIcon()) return null
    return loadPrimaryIcon() ?: loadRoundIcon()
}

internal fun DataEntity.shouldLoadApkIcon(): Boolean = when (this) {
    is DataEntity.FileDescriptorEntity -> preInstallIconAnalysis
    is DataEntity.FileEntity -> networkLoadAppIcon ?: true
    else -> true
}

private fun DataEntity.FileEntity.apkLogContext(): String = buildString {
    append("path=")
    append(path)
    if (this@apkLogContext is DataEntity.FileDescriptorEntity) {
        archiveEntryName?.let {
            append(", entry=")
            append(it)
        }
        append(", rangeOffset=")
        append(startOffset)
        append(", rangeLength=")
        append(this@apkLogContext.length)
    }
}

internal fun isRemoteMetadataSource(parentData: DataEntity.FileEntity): Boolean = parentData is DataEntity.FileDescriptorEntity && parentData.isNetworkSource

/** Every native ABI shipped as a `.so` under lib/<abi>/, empty when the APK has no native libraries. */
internal fun analyseApkArchitectures(entries: Iterable<UnifiedZipEntry>): Set<Architecture> = analyseApkArchitectureNames(entries.map { it.name to it.isDirectory })

/** Scan a nested APK stream without extracting it to a temp file. */
internal fun analyseApkArchitectures(input: InputStream): Set<Architecture> {
    val entries = mutableListOf<Pair<String, Boolean>>()
    ZipInputStream(input).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            entries += entry.name to (entry.isDirectory || entry.name.endsWith("/"))
            zip.closeEntry()
            entry = zip.nextEntry
        }
    }
    return analyseApkArchitectureNames(entries)
}

internal fun analyseApkArchitectureNames(entries: Iterable<Pair<String, Boolean>>): Set<Architecture> {
    val apkArchs = mutableSetOf<Architecture>()
    entries.forEach { (name, isDirectory) ->
        if (isDirectory) return@forEach
        if (name.startsWith("lib/") && name.endsWith(".so") && name.count { it == '/' } >= 2) {
            Architecture.fromArchString(name.split('/')[1])
                .takeIf { it != Architecture.UNKNOWN }
                ?.let { apkArchs.add(it) }
        }
    }
    return apkArchs
}
