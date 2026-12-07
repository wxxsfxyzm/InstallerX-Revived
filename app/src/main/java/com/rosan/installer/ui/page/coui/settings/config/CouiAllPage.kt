// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.config

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiCapsuleTag
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffoldLazy
import com.rosan.installer.ui.page.coui.widgets.CouiRoundIconButton
import com.rosan.installer.ui.navigation.Route
import com.rosan.installer.ui.page.main.settings.config.all.AllViewAction
import com.rosan.installer.ui.page.main.widget.util.AllViewEventCollector
import com.rosan.installer.ui.page.main.settings.config.all.AllViewModel
import org.koin.androidx.compose.koinViewModel

/** COUI 配置档案列表页，数据与动作复用 AllViewModel（state 流名为 uiState）。 */
@Composable
fun CouiAllPage(
    viewModel: AllViewModel = koinViewModel(),
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val configs = uiState.data.configs
    val colors = CouiTheme.colorScheme

    // 编辑/应用/删除由 ViewModel 发事件驱动跳转，必须收集，否则卡片按钮全部无效
    AllViewEventCollector(
        viewModel = viewModel,
        navigator = navigator,
        onShowSnackbar = { message, _ ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
            false
        },
    )

    val scroll = rememberScrollState()
    CouiPageScaffoldLazy(
        title = stringResource(R.string.config),
        scroll = scroll,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp,
        ),
    ) {
        val defaultId = configs.minByOrNull { it.id }?.id
        items(configs, key = { it.id }) { entity ->
            CouiConfigCard(
                entity = entity,
                isDefault = entity.id == defaultId,
                onEdit = { viewModel.dispatch(AllViewAction.EditDataConfig(entity)) },
                onDelete = if (entity.id != defaultId) {
                    { viewModel.dispatch(AllViewAction.DeleteDataConfig(entity)) }
                } else null,
                onApply = if (entity.id != defaultId) {
                    { viewModel.dispatch(AllViewAction.ApplyConfig(entity)) }
                } else null,
            )
        }
    }
}

@Composable
private fun CouiConfigCard(
    entity: ConfigModel,
    isDefault: Boolean,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
    onApply: (() -> Unit)?,
) {
    val colors = CouiTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CouiPageDefaults.shape)
            .background(colors.card)
            .padding(horizontal = CouiPageDefaults.rowPadding, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = entity.name,
                kind = CouiTextKind.ItemTitle,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (isDefault) {
                CouiCapsuleTag(
                    text = stringResource(R.string.config_global_default),
                    container = colors.accent.copy(alpha = 0.15f),
                    content = colors.accent,
                )
            } else if (entity.scopeCount == 0) {
                CouiCapsuleTag(
                    text = stringResource(R.string.config_status_inactive),
                    container = colors.outlineVariant,
                    content = colors.onSurfaceVariant,
                )
            }
        }
        if (entity.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = entity.description,
                kind = CouiTextKind.ItemSummary,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CouiRoundIconButton(
                vector = Icons.Rounded.Edit,
                contentDescription = stringResource(R.string.edit),
                onClick = onEdit,
            )
            if (onDelete != null) {
                CouiRoundIconButton(
                    vector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.delete),
                    onClick = onDelete,
                )
            }
            if (onApply != null) {
                CouiRoundIconButton(
                    vector = Icons.Rounded.Done,
                    contentDescription = stringResource(R.string.apply),
                    onClick = onApply,
                )
            }
        }
    }
}
