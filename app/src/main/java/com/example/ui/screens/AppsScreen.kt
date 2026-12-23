package com.example.ui.screens

import com.example.ui.components.dpadKeyboardOnOk
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.launcher.InstalledAppInfo
import com.example.data.launcher.InstalledAppsRepository
import com.example.i18n.AppLanguage
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.orbitingGoldenFocusGlow
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SoftGold

private enum class AppsFilterMode { ALL, PINNED, RECENT, TV, HIDDEN }

@Composable
fun AppsScreen(
    language: AppLanguage,
    installedApps: List<InstalledAppInfo>,
    pinnedPackages: List<String>,
    hiddenPackages: Set<String>,
    recentPackages: List<String>,
    isDefaultLauncher: Boolean,
    onRefreshApps: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleHide: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    appSortMode: String = "ALPHA",
    appFoldersJson: String = "",
    appUsageCountsJson: String = "",
    manualAppOrder: List<String> = emptyList(),
    lockedPackages: Set<String> = emptySet(),
    parentalPinConfigured: Boolean = false,
    onUpdateSortMode: (String) -> Unit = {},
    onUpdateFoldersJson: (String) -> Unit = {},
    onToggleLockApp: (String) -> Unit = {},
    onStatusMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(AppsFilterMode.ALL) }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var folderAssignTarget by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val pinnedSet = remember(pinnedPackages) { pinnedPackages.toSet() }
    val recentOrder = remember(recentPackages) { recentPackages.withIndex().associate { it.value to it.index } }
    val manualOrderMap = remember(manualAppOrder) { manualAppOrder.withIndex().associate { it.value to it.index } }
    val usageCounts = remember(appUsageCountsJson) {
        com.example.data.launcher.AppFolderDefaults.parseUsageCounts(appUsageCountsJson)
    }
    val folders = remember(appFoldersJson, language) {
        com.example.data.launcher.AppFolderDefaults.parseFolders(appFoldersJson, language)
    }
    val activeSortMode = remember(appSortMode) {
        runCatching { com.example.data.launcher.AppSortMode.valueOf(appSortMode) }
            .getOrDefault(com.example.data.launcher.AppSortMode.ALPHA)
    }

    val filteredApps = remember(installedApps, searchQuery, filterMode, selectedFolderId, folders, pinnedSet, hiddenPackages, recentOrder, manualOrderMap, usageCounts, activeSortMode) {
        val q = searchQuery.trim().lowercase()
        val folderPkgs = selectedFolderId?.let { id -> folders.firstOrNull { it.id == id }?.packages?.toSet() }
        val base = when (filterMode) {
            AppsFilterMode.ALL -> installedApps.filter { it.packageName !in hiddenPackages }
            AppsFilterMode.PINNED -> installedApps.filter { it.packageName in pinnedSet }
            AppsFilterMode.RECENT -> installedApps
                .filter { it.packageName in recentOrder && it.packageName !in hiddenPackages }
                .sortedBy { recentOrder[it.packageName] ?: Int.MAX_VALUE }
            AppsFilterMode.TV -> installedApps.filter { it.isTvApp && it.packageName !in hiddenPackages }
            AppsFilterMode.HIDDEN -> installedApps.filter { it.packageName in hiddenPackages }
        }.let { list ->
            if (selectedFolderId == null) list
            else list.filter { app ->
                (folderPkgs?.contains(app.packageName) == true) ||
                    com.example.data.launcher.AppFolderDefaults.suggestFolderId(app) == selectedFolderId
            }
        }
        val searched = if (q.isEmpty()) base
        else base.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }

        if (filterMode == AppsFilterMode.RECENT) searched
        else when (activeSortMode) {
            com.example.data.launcher.AppSortMode.ALPHA -> searched.sortedBy { it.label.lowercase() }
            com.example.data.launcher.AppSortMode.MOST_USED -> searched.sortedByDescending { usageCounts[it.packageName] ?: 0 }
            com.example.data.launcher.AppSortMode.RECENTLY_ADDED -> searched.sortedBy { recentOrder[it.packageName] ?: Int.MAX_VALUE }
            com.example.data.launcher.AppSortMode.MANUAL -> searched.sortedBy { manualOrderMap[it.packageName] ?: Int.MAX_VALUE }
        }
    }

    val titleText = when (language) {
        AppLanguage.AR -> "التطبيقات المثبتة"
        AppLanguage.EN -> "Installed Apps"
        AppLanguage.FR -> "Applications installées"
    }
    val launcherTitle = when (language) {
        AppLanguage.AR -> if (isDefaultLauncher) "ROKHOU هو المشغّل الافتراضي" else "تعيين كشاشة رئيسية افتراضية"
        AppLanguage.EN -> if (isDefaultLauncher) "ROKHOU is your Default Home" else "Set as Default Home Launcher"
        AppLanguage.FR -> if (isDefaultLauncher) "ROKHOU est votre écran d'accueil" else "Définir comme Launcher par défaut"
    }
    val launcherAction = when (language) {
        AppLanguage.AR -> if (isDefaultLauncher) "إعدادات الرئيسية" else "اختيار المشغّل"
        AppLanguage.EN -> if (isDefaultLauncher) "Home Settings" else "Choose Home"
        AppLanguage.FR -> if (isDefaultLauncher) "Paramètres accueil" else "Choisir l'accueil"
    }
    val searchHint = when (language) {
        AppLanguage.AR -> "ابحث عن تطبيق..."
        AppLanguage.EN -> "Search apps..."
        AppLanguage.FR -> "Rechercher une application..."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("apps_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Apps, contentDescription = null, tint = SoftGold, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.headlineSmall,
                        color = SilverCrisp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${installedApps.size} apps • ${pinnedPackages.size} ${
                            when (language) {
                                AppLanguage.AR -> "مثبتة"
                                AppLanguage.EN -> "pinned"
                                AppLanguage.FR -> "épinglées"
                            }
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = SkyBlueBright
                    )
                }
            }
            IconButton(
                onClick = onRefreshApps,
                modifier = Modifier.testTag("apps_refresh_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh apps", tint = SilverCrisp)
            }
        }

        Spacer(Modifier.height(10.dp))

        // Official Android Home Launcher status card
        RoyalGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("default_launcher_card"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isDefaultLauncher) Icons.Default.CheckCircle else Icons.Default.Home,
                        contentDescription = null,
                        tint = if (isDefaultLauncher) SkyBlueBright else SoftGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = launcherTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = SilverCrisp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (language) {
                                AppLanguage.AR -> "يستخدم آلية اختيار الشاشة الرئيسية الرسمية في Android"
                                AppLanguage.EN -> "Uses Android's official Home app chooser"
                                AppLanguage.FR -> "Utilise le sélecteur officiel d'écran d'accueil Android"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted,
                            maxLines = 2
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onOpenHomeSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDefaultLauncher) RoyalSurfaceElevated else RoyalBluePrimary,
                        contentColor = if (isDefaultLauncher) SkyBlueBright else SilverCrisp
                    ),
                    modifier = Modifier.testTag("set_default_launcher_button")
                ) {
                    Text(launcherAction, maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SkyBlueBright) },
            trailingIcon = {
                com.example.ui.components.VoiceSearchIconButton(
                    language = language,
                    onResultText = { searchQuery = it },
                    onStatusMessage = onStatusMessage
                )
            },
            placeholder = { Text(searchHint, color = SilverMuted) },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SoftGold,
                unfocusedBorderColor = SilverBorder,
                focusedTextColor = SilverCrisp,
                unfocusedTextColor = SilverCrisp,
                focusedContainerColor = RoyalBlueDeep.copy(alpha = 0.72f),
                unfocusedContainerColor = RoyalBlueDeep.copy(alpha = 0.56f)
            ),
            modifier = Modifier.dpadKeyboardOnOk()
                .fillMaxWidth()
                .testTag("apps_search_input")
        )

        Spacer(Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.focusGroup().fillMaxWidth()
        ) {
            val modes = listOf(
                AppsFilterMode.ALL to when (language) { AppLanguage.AR -> "الكل"; AppLanguage.EN -> "All"; AppLanguage.FR -> "Toutes" },
                AppsFilterMode.PINNED to when (language) { AppLanguage.AR -> "المثبتة"; AppLanguage.EN -> "Pinned"; AppLanguage.FR -> "Épinglées" },
                AppsFilterMode.RECENT to when (language) { AppLanguage.AR -> "الأخيرة"; AppLanguage.EN -> "Recent"; AppLanguage.FR -> "Récentes" },
                AppsFilterMode.TV to "TV",
                AppsFilterMode.HIDDEN to when (language) { AppLanguage.AR -> "المخفية"; AppLanguage.EN -> "Hidden"; AppLanguage.FR -> "Masquées" }
            )
            items(modes) { (mode, label) ->
                FilterChip(
                    selected = filterMode == mode,
                    onClick = { filterMode = mode },
                    label = { Text(label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SoftGold.copy(alpha = 0.24f),
                        selectedLabelColor = SoftGold,
                        labelColor = SilverCrisp
                    ),
                    modifier = Modifier.testTag("apps_filter_${mode.name.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Smart Folders row + Create Folder button
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.focusGroup().fillMaxWidth().testTag("apps_folders_row")
        ) {
            items(folders, key = { it.id }) { folder ->
                FilterChip(
                    selected = selectedFolderId == folder.id,
                    onClick = { selectedFolderId = if (selectedFolderId == folder.id) null else folder.id },
                    label = { Text(folder.name, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SkyBlueBright.copy(alpha = 0.24f),
                        selectedLabelColor = SkyBlueBright,
                        labelColor = SilverCrisp
                    ),
                    modifier = Modifier.testTag("apps_folder_${folder.id}")
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = {
                        newFolderName = ""
                        showCreateFolderDialog = true
                    },
                    label = { Text("+") },
                    modifier = Modifier.testTag("apps_add_folder_btn")
                )
            }
        }

        // Sort Modes row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.focusGroup().fillMaxWidth().testTag("apps_sort_row")
        ) {
            items(com.example.data.launcher.AppSortMode.entries) { mode ->
                FilterChip(
                    selected = activeSortMode == mode,
                    onClick = { onUpdateSortMode(mode.name) },
                    label = { Text(mode.label(language), style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SoftGold.copy(alpha = 0.20f),
                        selectedLabelColor = SoftGold,
                        labelColor = SilverMuted
                    ),
                    modifier = Modifier.testTag("apps_sort_${mode.name.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filteredApps.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = when (language) {
                        AppLanguage.AR -> "لا توجد تطبيقات مطابقة في هذا التصنيف."
                        AppLanguage.EN -> "No matching apps in this view."
                        AppLanguage.FR -> "Aucune application correspondante dans cette vue."
                    },
                    color = SilverMuted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(bottom = 88.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    var focused by remember { mutableStateOf(false) }
                    val isPinned = app.packageName in pinnedSet
                    val isHidden = app.packageName in hiddenPackages
                    var iconBitmap by remember(app.packageName) { mutableStateOf<ImageBitmap?>(null) }

                    LaunchedEffect(app.packageName) {
                        iconBitmap = InstalledAppsRepository.getAppIcon(context, app.packageName)
                    }

                    Surface(
                        color = RoyalSurfaceElevated.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .orbitingGoldenFocusGlow(focused = focused, cornerRadius = 16.dp, strokeWidth = 2.dp)
                            .onFocusChanged { focused = it.isFocused }
                            .clickable { onLaunchApp(app) }
                            .testTag("installed_app_${app.packageName}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(RoyalBlueDeep.copy(alpha = 0.7f)),
                                contentAlignment = Alignment.Center
                            ) {
                                val bmp = iconBitmap
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(44.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.Apps, contentDescription = app.label, tint = SkyBlueBright)
                                }
                                if (app.isTvApp) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .clip(CircleShape)
                                            .background(RoyalBluePrimary)
                                            .padding(2.dp)
                                    ) {
                                        Icon(Icons.Default.Tv, contentDescription = "TV app", tint = SoftGold, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = SilverCrisp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onTogglePin(app.packageName) },
                                    modifier = Modifier.testTag("pin_app_${app.packageName}")
                                ) {
                                    Icon(
                                        imageVector = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = if (isPinned) "Unpin app" else "Pin app",
                                        tint = if (isPinned) SoftGold else SilverMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleHide(app.packageName) },
                                    modifier = Modifier.testTag("hide_app_${app.packageName}")
                                ) {
                                    Icon(
                                        imageVector = if (isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = if (isHidden) "Show app" else "Hide app",
                                        tint = if (isHidden) SkyBlueBright else SilverMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { folderAssignTarget = app },
                                    modifier = Modifier.testTag("folder_app_${app.packageName}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Apps,
                                        contentDescription = "Assign folder",
                                        tint = if (app.packageName in lockedPackages) SoftGold else SilverMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onOpenAppInfo(app.packageName) },
                                    modifier = Modifier.testTag("info_app_${app.packageName}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = "App info",
                                        tint = SilverMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = {
                Text(when (language) { AppLanguage.AR -> "إنشاء مجلد جديد"; AppLanguage.EN -> "Create Folder"; AppLanguage.FR -> "Nouveau dossier" })
            },
            text = {
                OutlinedTextField(
                modifier = Modifier.dpadKeyboardOnOk(),
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    singleLine = true,
                    placeholder = { Text(when (language) { AppLanguage.AR -> "اسم المجلد"; AppLanguage.EN -> "Folder name"; AppLanguage.FR -> "Nom" }) }
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val clean = newFolderName.trim().take(28)
                        if (clean.isNotEmpty()) {
                            val id = "custom_${System.currentTimeMillis()}"
                            val updated = folders + com.example.data.launcher.AppFolder(id, clean, "OTHER")
                            onUpdateFoldersJson(com.example.data.launcher.AppFolderDefaults.serializeFolders(updated))
                        }
                        showCreateFolderDialog = false
                    }
                ) {
                    Text(when (language) { AppLanguage.AR -> "إنشاء"; AppLanguage.EN -> "Create"; AppLanguage.FR -> "Créer" })
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text(when (language) { AppLanguage.AR -> "إلغاء"; AppLanguage.EN -> "Cancel"; AppLanguage.FR -> "Annuler" })
                }
            }
        )
    }

    folderAssignTarget?.let { targetApp ->
        val isLocked = targetApp.packageName in lockedPackages
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { folderAssignTarget = null },
            title = { Text(targetApp.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        when (language) { AppLanguage.AR -> "اختر مجلداً أو قفل التطبيق:"; AppLanguage.EN -> "Assign folder or lock app:"; AppLanguage.FR -> "Dossier ou verrouillage:" },
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverMuted
                    )
                    folders.forEach { folder ->
                        val contains = targetApp.packageName in folder.packages
                        androidx.compose.material3.TextButton(
                            onClick = {
                                val updated = folders.map { f ->
                                    if (f.id == folder.id) {
                                        val nextPkgs = if (contains) f.packages - targetApp.packageName else f.packages + targetApp.packageName
                                        f.copy(packages = nextPkgs)
                                    } else f
                                }
                                onUpdateFoldersJson(com.example.data.launcher.AppFolderDefaults.serializeFolders(updated))
                                folderAssignTarget = null
                            }
                        ) {
                            Text(if (contains) "✓ ${folder.name}" else folder.name, color = if (contains) SoftGold else SilverCrisp)
                        }
                    }
                    if (parentalPinConfigured) {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                onToggleLockApp(targetApp.packageName)
                                folderAssignTarget = null
                            }
                        ) {
                            Text(
                                when (language) {
                                    AppLanguage.AR -> if (isLocked) "إلغاء قفل التطبيق بـ PIN" else "قفل التطبيق بـ PIN"
                                    AppLanguage.EN -> if (isLocked) "Unlock App (PIN)" else "Lock App with PIN"
                                    AppLanguage.FR -> if (isLocked) "Déverrouiller (PIN)" else "Verrouiller (PIN)"
                                },
                                color = SkyBlueBright
                            )
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { folderAssignTarget = null }) {
                    Text(when (language) { AppLanguage.AR -> "إغلاق"; AppLanguage.EN -> "Close"; AppLanguage.FR -> "Fermer" })
                }
            }
        )
    }
}
