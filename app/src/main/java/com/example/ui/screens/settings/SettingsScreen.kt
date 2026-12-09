package com.example.ui.screens.settings

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.core.LocaleHelper
import com.example.core.ProfilePhotoManager
import com.example.data.local.entity.ShopEntity
import com.example.data.preferences.AppThemeMode
import com.example.data.repository.DatabaseIntegrityReport
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaNavListRow
import com.example.ui.components.KiranaSectionHeader
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKiranaColors
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SettingsScreen(
    shop: ShopEntity?,
    currentLanguage: String,
    allowNegativeStock: Boolean = false,
    isTaxInclusivePricing: Boolean = false,
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    compactDisplay: Boolean = false,
    isAppLockEnabled: Boolean = false,
    profilePhotoPath: String = "",
    integrityReport: DatabaseIntegrityReport? = null,
    onBack: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onToggleCompactDisplay: (Boolean) -> Unit = {},
    onToggleAllowNegativeStock: (Boolean) -> Unit = {},
    onToggleTaxInclusivePricing: (Boolean) -> Unit = {},
    onUpdateProfilePhotoPath: (String) -> Unit = {},
    onUpdateShop: (
        shopName: String,
        ownerName: String,
        mobile: String,
        address: String,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit,
    onOpenSecurity: () -> Unit = {},
    onOpenCategories: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenExports: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onRefreshIntegrityCheck: () -> Unit = {},
) {
    val context = LocalContext.current
    val semantic = LocalKiranaColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val photoUpdatedMsg = stringResource(R.string.settings_profile_photo_updated)
    val photoRemovedMsg = stringResource(R.string.settings_profile_photo_removed)

    val registryOwner = LocalActivityResultRegistryOwner.current
    val photoPickerLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val savedPath = ProfilePhotoManager.saveProfilePhotoFromUri(context, uri)
                    if (savedPath != null) {
                        onUpdateProfilePhotoPath(savedPath)
                        snackbarHostState.showSnackbar(photoUpdatedMsg)
                    }
                }
            }
        }
    } else null

    var initialized by rememberSaveable { mutableStateOf(false) }
    var shopName by rememberSaveable { mutableStateOf("") }
    var ownerName by rememberSaveable { mutableStateOf("") }
    var mobile by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(shop) {
        if (shop != null && !initialized) {
            shopName = shop.shopName
            ownerName = shop.ownerName
            mobile = shop.mobileNumber
            address = shop.address
            initialized = true
        }
    }

    val updatedMsg = stringResource(R.string.settings_shop_updated)
    val errShopReq = stringResource(R.string.error_shop_name_required)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.p6_settings_subtitle),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. SHOP SETTINGS (Language, Shop Profile, Currency)
            KiranaSectionHeader(
                title = stringResource(R.string.p6_settings_group_shop),
                icon = Icons.Default.Store,
            )

            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_language_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = currentLanguage == LocaleHelper.LANG_TELUGU,
                            onClick = { onSelectLanguage(LocaleHelper.LANG_TELUGU) },
                            label = { Text(stringResource(R.string.language_telugu)) },
                            modifier = Modifier.testTag("settings_lang_te"),
                        )
                        FilterChip(
                            selected = currentLanguage == LocaleHelper.LANG_ENGLISH,
                            onClick = { onSelectLanguage(LocaleHelper.LANG_ENGLISH) },
                            label = { Text(stringResource(R.string.language_english)) },
                            modifier = Modifier.testTag("settings_lang_en"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.p6_settings_currency_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StatusBadge(
                            text = stringResource(R.string.p6_settings_currency_value),
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    }

                    // Profile Photo Selector (Zero-permission Android Photo Picker)
                    val photoFile = remember(profilePhotoPath) {
                        profilePhotoPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .clickable {
                                    photoPickerLauncher?.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("settings_profile_photo_avatar"),
                        ) {
                            if (photoFile != null) {
                                AsyncImage(
                                    model = photoFile,
                                    contentDescription = stringResource(R.string.settings_profile_photo_title),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_kirana_logo_clean),
                                        contentDescription = stringResource(R.string.cd_app_logo),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_profile_photo_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher?.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("settings_update_photo_button"),
                                ) {
                                    Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.settings_profile_photo_update))
                                }
                                if (photoFile != null) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                ProfilePhotoManager.clearProfilePhoto(context, profilePhotoPath)
                                                onUpdateProfilePhotoPath("")
                                                snackbarHostState.showSnackbar(photoRemovedMsg)
                                            }
                                        },
                                        modifier = Modifier.testTag("settings_remove_photo_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = stringResource(R.string.settings_profile_photo_remove),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it },
                        label = { Text(stringResource(R.string.field_shop_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text(stringResource(R.string.field_owner_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it.filter { ch -> ch.isDigit() }.take(10) },
                        label = { Text(stringResource(R.string.field_mobile)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(stringResource(R.string.field_address)) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = {
                            if (shopName.isBlank() || ownerName.isBlank()) {
                                scope.launch { snackbarHostState.showSnackbar(errShopReq) }
                                return@Button
                            }
                            onUpdateShop(shopName, ownerName, mobile, address) { res ->
                                if (res is OperationResult.Success) {
                                    scope.launch { snackbarHostState.showSnackbar(updatedMsg) }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_save_shop_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(stringResource(R.string.settings_save_shop))
                    }
                }
            }

            KiranaNavListRow(
                icon = Icons.Default.Category,
                title = stringResource(R.string.p61_cat_mgmt_title),
                subtitle = stringResource(R.string.p61_cat_mgmt_subtitle),
                onClick = onOpenCategories,
                modifier = Modifier.testTag("settings_categories_card"),
            )

            // 2. APPEARANCE (Light / Dark / System + Compact Display)
            KiranaSectionHeader(
                title = stringResource(R.string.p6_settings_group_appearance),
                icon = Icons.Default.Palette,
            )

            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.p6_theme_mode_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = themeMode == AppThemeMode.LIGHT,
                            onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
                            leadingIcon = { Icon(Icons.Default.LightMode, contentDescription = null) },
                            label = { Text(stringResource(R.string.p6_theme_light)) },
                            modifier = Modifier.testTag("settings_theme_light"),
                        )
                        FilterChip(
                            selected = themeMode == AppThemeMode.DARK,
                            onClick = { onSelectThemeMode(AppThemeMode.DARK) },
                            leadingIcon = { Icon(Icons.Default.DarkMode, contentDescription = null) },
                            label = { Text(stringResource(R.string.p6_theme_dark)) },
                            modifier = Modifier.testTag("settings_theme_dark"),
                        )
                        FilterChip(
                            selected = themeMode == AppThemeMode.SYSTEM,
                            onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) },
                            leadingIcon = { Icon(Icons.Default.SettingsBrightness, contentDescription = null) },
                            label = { Text(stringResource(R.string.p6_theme_system)) },
                            modifier = Modifier.testTag("settings_theme_system"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.p6_compact_display_label),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.p6_compact_display_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = compactDisplay,
                            onCheckedChange = onToggleCompactDisplay,
                            modifier = Modifier.testTag("settings_compact_switch"),
                        )
                    }
                }
            }

            // 3. SECURITY (PIN Lock, Biometric Unlock, Auto-Lock)
            KiranaSectionHeader(
                title = stringResource(R.string.p6_settings_group_security),
                icon = Icons.Default.Security,
            )

            KiranaNavListRow(
                icon = Icons.Default.Security,
                title = stringResource(R.string.p6_security_title),
                subtitle = stringResource(R.string.p6_security_subtitle),
                badgeText = stringResource(if (isAppLockEnabled) R.string.p6_status_enabled else R.string.p6_status_off),
                badgeBg = if (isAppLockEnabled) semantic.creditBg else MaterialTheme.colorScheme.surfaceVariant,
                badgeFg = if (isAppLockEnabled) semantic.creditFg else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onOpenSecurity,
                modifier = Modifier.testTag("settings_security_card"),
            )

            // 4. DATA & BILLING CONTROLS (Backup, Export, Data Integrity, Billing Rule)
            KiranaSectionHeader(
                title = stringResource(R.string.p6_settings_group_data),
                icon = Icons.Default.Storage,
            )

            KiranaNavListRow(
                icon = Icons.Default.Backup,
                title = stringResource(R.string.settings_backup_title),
                subtitle = stringResource(R.string.settings_backup_desc),
                onClick = onOpenBackup,
                modifier = Modifier.testTag("settings_backup_card"),
            )

            KiranaNavListRow(
                icon = Icons.Default.FileDownload,
                title = stringResource(R.string.p5_export_center_title),
                subtitle = stringResource(R.string.p6_menu_exports_desc),
                onClick = onOpenExports,
                modifier = Modifier.testTag("settings_export_card"),
            )

            // Live SQLite Data Integrity Status Card
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = if (integrityReport?.isHealthy != false) semantic.creditFg else semantic.debitFg,
                            )
                            Text(
                                text = stringResource(R.string.p6_data_integrity_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(
                            onClick = onRefreshIntegrityCheck,
                            modifier = Modifier.testTag("settings_integrity_check_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.p6_data_integrity_recheck),
                            )
                        }
                    }
                    if (integrityReport != null) {
                        val sizeKb = (integrityReport.databaseFileSizeBytes / 1024L).coerceAtLeast(1L)
                        Text(
                            text = stringResource(
                                if (integrityReport.isHealthy) R.string.p6_data_integrity_ok else R.string.p6_data_integrity_issue,
                                integrityReport.schemaVersion,
                                integrityReport.totalCoreRecords,
                                sizeKb,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (integrityReport.isHealthy) semantic.creditFg else semantic.debitFg,
                            fontWeight = FontWeight.Medium,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.p6_data_integrity_checking),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Inventory & Billing Rules Card
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_inventory_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.settings_allow_negative_stock),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.settings_allow_negative_stock_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = allowNegativeStock,
                            onCheckedChange = onToggleAllowNegativeStock,
                            modifier = Modifier.testTag("settings_negative_stock_switch"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.p62_settings_tax_inclusive_label),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.p62_settings_tax_inclusive_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = isTaxInclusivePricing,
                            onCheckedChange = onToggleTaxInclusivePricing,
                            modifier = Modifier.testTag("settings_tax_inclusive_switch"),
                        )
                    }
                }
            }

            // 5. NOTIFICATIONS
            KiranaSectionHeader(
                title = stringResource(R.string.p6_settings_group_notifications),
                icon = Icons.Default.NotificationsActive,
            )

            KiranaNavListRow(
                icon = Icons.Default.NotificationsActive,
                title = stringResource(R.string.settings_reminders_title),
                subtitle = stringResource(R.string.settings_reminders_desc),
                onClick = onOpenReminders,
                modifier = Modifier.testTag("settings_reminders_card"),
            )

            // 6. ABOUT & PLAN
            KiranaSectionHeader(
                title = stringResource(R.string.p6_settings_group_about),
                icon = Icons.Default.Info,
            )

            KiranaNavListRow(
                icon = Icons.Default.WorkspacePremium,
                title = stringResource(R.string.settings_premium_title),
                subtitle = stringResource(R.string.settings_premium_desc),
                onClick = onOpenPremium,
                modifier = Modifier.testTag("settings_premium_card"),
            )

            KiranaNavListRow(
                icon = Icons.Default.Info,
                title = stringResource(R.string.p6_about_title),
                subtitle = stringResource(
                    R.string.p6_about_version_format,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE,
                ),
                onClick = onOpenAbout,
                modifier = Modifier.testTag("settings_about_card"),
            )
        }
    }
}
