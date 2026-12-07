// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.rosan.installer.R
import com.rosan.installer.domain.history.model.OperationHistoryModel
import com.rosan.installer.domain.history.model.OperationStatus
import com.rosan.installer.ui.page.coui.widgets.CouiCapsuleTag
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffoldLazy
import com.rosan.installer.ui.page.main.settings.history.HistoryBadgeType
import com.rosan.installer.ui.page.main.settings.history.HistoryViewModel
import com.rosan.installer.ui.page.main.settings.history.historyBadgeType
import com.rosan.installer.ui.page.main.settings.history.labelRes
import java.text.DateFormat
import org.koin.androidx.compose.koinViewModel

/** COUI 安装历史列表页，数据与动作复用 HistoryViewModel。 */
@Composable
fun CouiHistoryPage(
    viewModel: HistoryViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = CouiTheme.colorScheme

    when {
        state.isLoading && state.records.isEmpty() -> {
            Column(
                Modifier.fillMaxSize().padding(top = 160.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.loading),
                    kind = CouiTextKind.ItemSummary,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        !state.isHistoryEnabled || state.records.isEmpty() -> {
            Column(
                Modifier.fillMaxSize().padding(top = 160.dp, start = 24.dp, end = 24.dp),
            ) {
                Text(
                    text = stringResource(
                        if (!state.isHistoryEnabled) R.string.history_disabled_title else R.string.history_empty_title,
                    ),
                    kind = CouiTextKind.ItemTitle,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        if (!state.isHistoryEnabled) R.string.history_disabled_desc else R.string.history_empty_desc,
                    ),
                    kind = CouiTextKind.ItemSummary,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        else -> {
            val scroll = rememberScrollState()
            CouiPageScaffoldLazy(
                title = stringResource(R.string.history),
                scroll = scroll,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            ) {
                itemsIndexed(state.records, key = { _, r -> r.id }) { _, record ->
                    CouiHistoryCard(record = record)
                }
            }
        }
    }
}

@Composable
private fun CouiHistoryCard(record: OperationHistoryModel) {
    val colors = CouiTheme.colorScheme
    val badge = record.historyBadgeType()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CouiPageDefaults.shape)
            .background(colors.card)
            .padding(horizontal = CouiPageDefaults.rowPadding, vertical = CouiPageDefaults.contentPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = record.appLabel ?: record.packageName,
                kind = CouiTextKind.ItemTitle,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(record.status.labelRes()),
                kind = CouiTextKind.ItemValue,
                color = if (record.status == OperationStatus.SUCCESS) colors.accent else colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = record.packageName,
                kind = CouiTextKind.ItemSummary,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (badge != null) {
                CouiCapsuleTag(
                    text = stringResource(badge.labelRes()),
                    container = colors.accent.copy(alpha = 0.12f),
                    content = colors.accent,
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(java.util.Date(record.timestamp)),
            kind = CouiTextKind.ItemSummary,
            color = colors.onSurfaceVariant,
        )
    }
}

/** 历史徽标推导需要自身包名来判定自更新。 */
@Composable
private fun OperationHistoryModel.historyBadgeType(): HistoryBadgeType? =
    historyBadgeType(androidx.compose.ui.platform.LocalContext.current.packageName)
