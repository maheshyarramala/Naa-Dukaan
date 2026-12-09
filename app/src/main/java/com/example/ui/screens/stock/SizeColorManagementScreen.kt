package com.example.ui.screens.stock

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.entity.ColorOptionEntity
import com.example.data.local.entity.SizeOptionEntity
import com.example.data.local.entity.SizeSystemEntity
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.SizeSystemWithOptions
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitRed
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SizeColorManagementScreen(
    sizeSystems: List<SizeSystemWithOptions>,
    colors: List<ColorOptionEntity>,
    languageCode: String,
    initialTab: String = "SIZES",
    onBack: () -> Unit,
    onAddSizeSystem: (name: String, teluguName: String, onResult: (OperationResult<SizeSystemEntity>) -> Unit) -> Unit,
    onAddSizeOption: (systemId: String, label: String, teluguLabel: String, onResult: (OperationResult<SizeOptionEntity>) -> Unit) -> Unit,
    onDeleteCustomSizeOption: (sizeId: String, onResult: (OperationResult<Unit>) -> Unit) -> Unit,
    onDeleteCustomSizeSystem: (systemId: String, onResult: (OperationResult<Unit>) -> Unit) -> Unit,
    onAddColorOption: (name: String, teluguName: String, hexCode: String, imageUri: String, onResult: (OperationResult<ColorOptionEntity>) -> Unit) -> Unit,
    onUpdateColorOption: (id: String, name: String, teluguName: String, hexCode: String, imageUri: String, isActive: Boolean, onResult: (OperationResult<ColorOptionEntity>) -> Unit) -> Unit,
    onDeleteCustomColorOption: (colorId: String, onResult: (OperationResult<Unit>) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedTab by remember {
        mutableIntStateOf(if (initialTab.equals("COLORS", ignoreCase = true)) 1 else 0)
    }

    var showAddSystemDialog by remember { mutableStateOf(false) }
    var addSizeTargetSystem by remember { mutableStateOf<SizeSystemEntity?>(null) }
    var showColorDialog by remember { mutableStateOf(false) }
    var editingColor by remember { mutableStateOf<ColorOptionEntity?>(null) }

    fun showError(res: OperationResult.Error) {
        val msg = context.getString(clothingFailureMessageRes(res.reason))
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.clothing_size_color_manager_title),
                onBack = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        showAddSystemDialog = true
                    } else {
                        editingColor = null
                        showColorDialog = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag(
                    if (selectedTab == 0) "add_size_system_button" else "add_color_option_button"
                ),
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(
                        if (selectedTab == 0) R.string.clothing_add_size_system else R.string.clothing_add_color_dialog_title
                    ),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.clothing_tab_sizes)) },
                    modifier = Modifier.testTag("tab_size_systems"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.clothing_tab_colors)) },
                    modifier = Modifier.testTag("tab_color_options"),
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("size_systems_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(sizeSystems, key = { it.system.id }) { sysWithSizes ->
                        val sys = sysWithSizes.system
                        KiranaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = sys.displayName(languageCode),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            if (sys.isDefault) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                StatusBadge(
                                                    text = stringResource(R.string.categories_default_badge),
                                                    backgroundColor = KiranaCreditContainer,
                                                    contentColor = KiranaCreditGreen,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${sys.teluguName} • ${sys.name}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(
                                            onClick = { addSizeTargetSystem = sys },
                                            modifier = Modifier.testTag("add_size_option_button_${sys.code}"),
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(stringResource(R.string.clothing_add_size_short))
                                        }
                                        if (!sys.isDefault) {
                                            IconButton(
                                                onClick = {
                                                    onDeleteCustomSizeSystem(sys.id) { res ->
                                                        if (res is OperationResult.Error) showError(res)
                                                    }
                                                },
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = stringResource(R.string.action_delete),
                                                    tint = KiranaDebitRed,
                                                )
                                            }
                                        }
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    sysWithSizes.sizes.forEach { size ->
                                        InputChip(
                                            selected = false,
                                            onClick = {},
                                            label = { Text(size.displayLabel(languageCode), fontWeight = FontWeight.SemiBold) },
                                            trailingIcon = if (!size.isDefault) {
                                                {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = stringResource(R.string.action_delete),
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clickable {
                                                                onDeleteCustomSizeOption(size.id) { res ->
                                                                    if (res is OperationResult.Error) showError(res)
                                                                }
                                                            },
                                                    )
                                                }
                                            } else null,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("color_options_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(colors, key = { it.id }) { color ->
                        KiranaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ColorSwatchDot(
                                    hexCode = color.hexCode,
                                    imageUri = color.imageUri,
                                    size = 34.dp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = color.displayName(languageCode),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (color.isDefault) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            StatusBadge(
                                                text = stringResource(R.string.categories_default_badge),
                                                backgroundColor = KiranaCreditContainer,
                                                contentColor = KiranaCreditGreen,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${color.teluguName} • ${color.name} • ${color.hexCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingColor = color
                                        showColorDialog = true
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                                }
                                if (!color.isDefault) {
                                    IconButton(
                                        onClick = {
                                            onDeleteCustomColorOption(color.id) { res ->
                                                if (res is OperationResult.Error) showError(res)
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = KiranaDebitRed,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSystemDialog) {
        AddSizeSystemDialog(
            onDismiss = { showAddSystemDialog = false },
            onSave = { name, teName ->
                onAddSizeSystem(name, teName) { res ->
                    when (res) {
                        is OperationResult.Success -> showAddSystemDialog = false
                        is OperationResult.Error -> showError(res)
                    }
                }
            },
        )
    }

    addSizeTargetSystem?.let { targetSys ->
        AddSizeOptionDialog(
            systemName = targetSys.displayName(languageCode),
            onDismiss = { addSizeTargetSystem = null },
            onSave = { label, teLabel ->
                onAddSizeOption(targetSys.id, label, teLabel) { res ->
                    when (res) {
                        is OperationResult.Success -> addSizeTargetSystem = null
                        is OperationResult.Error -> showError(res)
                    }
                }
            },
        )
    }

    if (showColorDialog) {
        ColorOptionEditorDialog(
            existing = editingColor,
            onDismiss = { showColorDialog = false },
            onSave = { name, teName, hex, imageUri ->
                val target = editingColor
                if (target == null) {
                    onAddColorOption(name, teName, hex, imageUri) { res ->
                        when (res) {
                            is OperationResult.Success -> showColorDialog = false
                            is OperationResult.Error -> showError(res)
                        }
                    }
                } else {
                    onUpdateColorOption(target.id, name, teName, hex, imageUri, target.isActive) { res ->
                        when (res) {
                            is OperationResult.Success -> showColorDialog = false
                            is OperationResult.Error -> showError(res)
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun AddSizeSystemDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, teluguName: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var teName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.clothing_add_size_system)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.clothing_size_system_name_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("size_system_name_input"),
                )
                OutlinedTextField(
                    value = teName,
                    onValueChange = { teName = it },
                    label = { Text(stringResource(R.string.clothing_size_system_telugu_optional)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("size_system_telugu_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onSave(name.trim(), teName.trim()) },
                modifier = Modifier.testTag("size_system_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun AddSizeOptionDialog(
    systemName: String,
    onDismiss: () -> Unit,
    onSave: (label: String, teluguLabel: String) -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var teLabel by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = { Text("${stringResource(R.string.clothing_add_size_dialog_title)} ($systemName)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.clothing_size_label_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("size_option_label_input"),
                )
                OutlinedTextField(
                    value = teLabel,
                    onValueChange = { teLabel = it },
                    label = { Text(stringResource(R.string.clothing_size_telugu_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = label.isNotBlank(),
                onClick = { onSave(label.trim(), teLabel.trim()) },
                modifier = Modifier.testTag("size_option_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorOptionEditorDialog(
    existing: ColorOptionEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, teluguName: String, hexCode: String, imageUri: String) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var teName by remember { mutableStateOf(existing?.teluguName ?: "") }
    var hexCode by remember { mutableStateOf(existing?.hexCode ?: "#2563EB") }
    var imageUri by remember { mutableStateOf(existing?.imageUri ?: "") }
    val validHex = ClothingCatalogRepository.normalizeHexColor(hexCode) != null

    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val photoPicker = if (activityResultRegistryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri != null) {
                imageUri = uri.toString()
            }
        }
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = {
            Text(
                stringResource(
                    if (existing == null) R.string.clothing_add_color_dialog_title
                    else R.string.clothing_edit_color_dialog_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.clothing_color_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("color_option_name_input"),
                )
                OutlinedTextField(
                    value = teName,
                    onValueChange = { teName = it },
                    label = { Text(stringResource(R.string.clothing_color_telugu_optional)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("color_option_telugu_input"),
                )
                OutlinedTextField(
                    value = hexCode,
                    onValueChange = { hexCode = it },
                    label = { Text(stringResource(R.string.clothing_color_hex_label)) },
                    leadingIcon = { ColorSwatchDot(hexCode = hexCode, imageUri = imageUri, size = 22.dp) },
                    isError = !validHex,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("color_option_hex_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ClothingCatalogPresets.quickSwatchHexPalette.forEach { preset ->
                        val selected = preset.equals(hexCode.trim(), ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parseHexColorSafe(preset))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable { hexCode = preset },
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        photoPicker?.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (imageUri.isBlank()) R.string.clothing_color_pick_image
                            else R.string.clothing_color_change_image
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && validHex,
                onClick = { onSave(name.trim(), teName.trim(), hexCode.trim(), imageUri.trim()) },
                modifier = Modifier.testTag("color_option_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
