package io.github.tankimprio.voicestudio.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tankimprio.voicestudio.R
import io.github.tankimprio.voicestudio.ui.icons.VokalIcons

/** Brand mark: blue rounded square with the waveform. */
@Composable
fun BrandMark(size: Int = 32) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 4).dp))
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            VokalIcons.Waveform,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size((size * 0.6f).dp),
        )
    }
}

/** Top bar from the design: [back] logo + name … theme toggle, menu. */
@Composable
fun VokalTopBar(
    showBack: Boolean,
    onBack: () -> Unit,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    showMenu: Boolean,
    onOpenMenu: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBack) {
                    IconButton(onClick = onBack) {
                        Icon(VokalIcons.Back, contentDescription = stringResource(R.string.cd_back))
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                BrandMark()
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        if (isDark) VokalIcons.Sun else VokalIcons.Moon,
                        contentDescription = stringResource(if (isDark) R.string.cd_light_mode else R.string.cd_dark_mode),
                    )
                }
                if (showMenu) {
                    IconButton(onClick = onOpenMenu) {
                        Icon(VokalIcons.Menu, contentDescription = stringResource(R.string.cd_open_menu))
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
fun VokalBottomBar(currentRoute: String?, onNavigate: (String) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            BottomNavItems.forEach { item ->
                NavigationBarItem(
                    selected = currentRoute == item.route ||
                        (item.route == Routes.MY_VOICES && Routes.isVoiceRoute(currentRoute)),
                    onClick = { onNavigate(item.route) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    label = { Text(stringResource(item.label), maxLines = 1) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            }
        }
    }
}

/** Full menu (☰): every workspace and management screen, grouped like the design side bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuSheet(currentRoute: String?, onNavigate: (String) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            NavGroup(stringResource(R.string.menu_group_workspace), WorkspaceItems, currentRoute, onNavigate)
            NavGroup(stringResource(R.string.menu_group_manage), ManageItems, currentRoute, onNavigate)
        }
    }
}

/** Persistent side bar for tablets and wide screens. */
@Composable
fun VokalSideBar(currentRoute: String?, onNavigate: (String) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(248.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            NavGroup(stringResource(R.string.menu_group_workspace), WorkspaceItems, currentRoute, onNavigate)
            NavGroup(
                stringResource(R.string.menu_group_manage),
                ManageItems + NavItem(Routes.SETTINGS, R.string.nav_settings, VokalIcons.Settings),
                currentRoute,
                onNavigate,
            )
        }
    }
}

@Composable
private fun NavGroup(title: String, items: List<NavItem>, currentRoute: String?, onNavigate: (String) -> Unit) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = 20.dp, top = 16.dp, bottom = 6.dp)
            .semantics { heading() },
    )
    items.forEach { item ->
        val selected = currentRoute == item.route
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab) { onNavigate(item.route) }
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                item.icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                stringResource(item.label),
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    Spacer(Modifier.height(4.dp))
}
