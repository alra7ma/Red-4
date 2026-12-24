package com.example.ui.vip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.vip.VipTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VipEmbeddedTopHeader(
    activeTab: VipTab,
    vaultBadge: Int,
    onSelectTab: (VipTab) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {

            PrimaryTabRow(
                selectedTabIndex = VipTab.entries.indexOf(activeTab).coerceAtLeast(0),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                VipTab.entries.forEach { tab ->
                    val badgeCount = when (tab) {
                        VipTab.VAULT -> vaultBadge
                        else -> 0
                    }
                    Tab(
                        selected = activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("vip_tab_${tab.name}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = tab.arabicTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (badgeCount > 0) {
                                Badge {
                                    Text(
                                        text = if (badgeCount > 999) "999+" else badgeCount.toString(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        }
    }
}

internal fun VipTab.iconVector() = when (this) {
    VipTab.EXTRACT -> AppIcons.Filled.TravelExplore
    VipTab.REGISTRY -> AppIcons.AutoMirrored.Filled.ListAlt
    VipTab.FAMILIES -> AppIcons.Filled.Layers
    VipTab.STATS -> AppIcons.Filled.Analytics
    VipTab.VAULT -> AppIcons.Filled.Bookmarks
}
