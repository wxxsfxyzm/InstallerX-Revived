// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.about.ossLicensePage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.rosan.installer.R
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffoldLazy
import com.rosan.installer.ui.page.coui.widgets.CouiRoundIconButton
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider

/**
 * COUI 版开源许可页。
 *
 * 列表完全使用 COUI 组件渲染（Group + 逐库一行，点击展开许可证正文），
 * 不再套用 AboutLibraries 的 Material 3 容器；仅数据仍来自 [produceLibraries]。
 */
@Composable
fun CouiOpenSourceLicensePage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val libraries by produceLibraries(R.raw.aboutlibraries)
    val entries = libraries?.libraries.orEmpty()
    val scroll = rememberScrollState()
    var expandedName by remember { mutableStateOf<String?>(null) }

    CouiPageScaffoldLazy(
        title = stringResource(R.string.open_source_license),
        scroll = scroll,
        navigationIcon = { com.rosan.installer.ui.page.coui.widgets.CouiBackButton { navigator.pop() } },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 0.dp,
            end = 0.dp,
            top = 4.dp,
            bottom = 32.dp,
        ),
    ) {
        item {
            Group(title = null) {
                Column(Modifier.fillMaxWidth().padding(
                    horizontal = CouiPageDefaults.rowPadding,
                    vertical = CouiPageDefaults.contentPadding,
                )) {
                    Text(
                        text = stringResource(R.string.open_source_license),
                        kind = CouiTextKind.ItemTitle,
                    )
                    Text(
                        text = "${entries.size}",
                        kind = CouiTextKind.ItemSummary,
                        color = CouiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(entries, key = { it.uniqueId }) { library ->
            Group(title = null) {
                CouiLicenseRow(
                    library = library,
                    expanded = expandedName == library.uniqueId,
                    onToggle = {
                        expandedName = if (expandedName == library.uniqueId) null else library.uniqueId
                    },
                )
            }
        }
    }
}

@Composable
private fun CouiLicenseRow(
    library: Library,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val colors = CouiTheme.colorScheme

    com.itos.coui.layout.Item(
        onClick = onToggle,
        summary = {
            Text(
                text = library.organization?.name ?: library.uniqueId,
                kind = CouiTextKind.ItemSummary,
            )
        },
        trailing = {
            if (!library.website.isNullOrBlank()) {
                CouiRoundIconButton(
                    vector = Icons.Rounded.OpenInNew,
                    contentDescription = "website",
                    onClick = { uriHandler.openUri(library.website!!) },
                    tint = colors.accent,
                )
            }
        },
    ) {
        Text(text = library.name, kind = CouiTextKind.ItemTitle)
        Text(
            text = library.licenses.joinToString { it.name }.ifBlank { "-" },
            kind = CouiTextKind.ItemSummary,
            color = colors.onSurfaceVariant,
        )
    }
    if (expanded) {
        CouiRowDivider()
        Column(Modifier.fillMaxWidth().padding(
            horizontal = CouiPageDefaults.rowPadding,
            vertical = CouiPageDefaults.contentPadding,
        )) {
            library.licenses.forEach { license ->
                Text(
                    text = license.name,
                    kind = CouiTextKind.ItemTitle,
                )
                Text(
                    text = license.url ?: stringResource(R.string.open_source_license),
                    kind = CouiTextKind.ItemSummary,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}
