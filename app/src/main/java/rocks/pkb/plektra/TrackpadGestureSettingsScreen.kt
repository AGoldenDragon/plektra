package rocks.pkb.plektra

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import rocks.pkb.plektra.inputmethod.DeviceSpecific
import rocks.pkb.plektra.inputmethod.trackpad.ShizukuTrackpadDeviceDiscovery
import rocks.pkb.plektra.inputmethod.trackpad.TrackpadInputDevice
import rocks.pkb.plektra.inputmethod.trackpad.TrackpadInputDeviceDiscovery
import kotlinx.coroutines.delay

/**
 * Settings screen for trackpad gesture suggestions.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TrackpadGestureSettingsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var trackpadGesturesEnabled by remember {
        mutableStateOf(SettingsManager.getTrackpadGesturesEnabled(context))
    }
    var trackpadGestureAddWordEnabled by remember {
        mutableStateOf(SettingsManager.getTrackpadGestureAddWordEnabled(context))
    }
    var trackpadGestureAddWordFullWidthEnabled by remember {
        mutableStateOf(SettingsManager.getTrackpadGestureAddWordFullWidthEnabled(context))
    }
    var suggestionSwipeThreshold by remember {
        mutableStateOf(SettingsManager.getTrackpadSuggestionSwipeThreshold(context))
    }
    var deleteSwipeThreshold by remember {
        mutableStateOf(SettingsManager.getTrackpadDeleteSwipeThreshold(context))
    }
    var showTutorialDialog by remember { mutableStateOf(false) }
    var showSensitivitySettings by remember { mutableStateOf(settingsChild(context, "trackpad") == "sensitivity") }
    var showCursorNavigationSettings by remember { mutableStateOf(settingsChild(context, "trackpad") == "cursor") }
    var shizukuStatus by remember { mutableStateOf(ShizukuStatus.NotConnected) }
    var trackpadProvider by remember { mutableStateOf(SettingsManager.getTrackpadProvider(context)) }
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var shizukuDevice by remember { mutableStateOf(SettingsManager.getTrackpadShizukuDevice(context)) }
    var shizukuDeviceMenuExpanded by remember { mutableStateOf(false) }
    var shizukuDevices by remember { mutableStateOf<List<TrackpadInputDevice>>(emptyList()) }
    var shizukuDeviceDiscoveryFailed by remember { mutableStateOf(false) }
    var swipeToDelete by remember { mutableStateOf(SettingsManager.getSwipeToDelete(context)) }
    var swipeToDeleteProvider by remember { mutableStateOf(SettingsManager.getSwipeToDeleteProvider(context)) }
    var swipeToDeleteProviderMenuExpanded by remember { mutableStateOf(false) }
    val highlightedSettingId = LocalSettingHighlightId.current
    val trackpadProviderOptions = listOf(
        SettingsManager.TRACKPAD_PROVIDER_NATIVE_IME to stringResource(R.string.trackpad_provider_native_ime),
        SettingsManager.TRACKPAD_PROVIDER_SHIZUKU to stringResource(R.string.trackpad_provider_shizuku)
    )
    val swipeToDeleteProviderOptions = listOf(
        SettingsManager.SWIPE_TO_DELETE_PROVIDER_NATIVE_IME to stringResource(R.string.swipe_to_delete_provider_native_ime),
        SettingsManager.SWIPE_TO_DELETE_PROVIDER_TITAN2_KEYCODE to stringResource(R.string.swipe_to_delete_provider_titan2_keycode)
    )


    LaunchedEffect(highlightedSettingId) {
        when (highlightedSettingId) {
            SettingLinkIds.TRACKPAD_SUGGESTION_SWIPE_THRESHOLD,
            SettingLinkIds.TRACKPAD_DELETE_SWIPE_THRESHOLD -> showSensitivitySettings = true
            "trackpad.add_word",
            "trackpad.add_word_full_width",
            "trackpad.swipe_to_delete",
            "trackpad.swipe_to_delete_provider",
            SettingLinkIds.TRACKPAD_GESTURES_ENABLED,
            SettingLinkIds.TRACKPAD_PROVIDER,
            SettingLinkIds.TRACKPAD_SHIZUKU_DEVICE,
            SettingLinkIds.TRACKPAD_SENSITIVITY,
            SettingLinkIds.TRACKPAD_CURSOR_NAVIGATION -> {
                showSensitivitySettings = false
                showCursorNavigationSettings = true
            }
            SettingLinkIds.TRACKPAD_CURSOR_NAVIGATION_ENABLED,
            SettingLinkIds.TRACKPAD_CURSOR_ACTIVATION,
            SettingLinkIds.TRACKPAD_CURSOR_MODIFIER,
            SettingLinkIds.TRACKPAD_CURSOR_HORIZONTAL_SENSITIVITY,
            SettingLinkIds.TRACKPAD_CURSOR_VERTICAL_SENSITIVITY,
            SettingLinkIds.TRACKPAD_CURSOR_ACCELERATION,
            SettingLinkIds.TRACKPAD_CURSOR_INVERT_HORIZONTAL,
            SettingLinkIds.TRACKPAD_CURSOR_INVERT_VERTICAL,
            SettingLinkIds.TRACKPAD_CURSOR_WORD_MODIFIER,
            SettingLinkIds.TRACKPAD_CURSOR_SELECTION_MODIFIER -> {
                showSensitivitySettings = false
                showCursorNavigationSettings = true
            }
            SettingLinkIds.TRACKPAD_DEBUG -> {
                showSensitivitySettings = false
                showCursorNavigationSettings = false
            }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            shizukuStatus = resolveShizukuStatus()
            delay(2000)
        }
    }
    LaunchedEffect(trackpadProvider, shizukuStatus) {
        if (
            trackpadProvider == SettingsManager.TRACKPAD_PROVIDER_SHIZUKU &&
            shizukuStatus == ShizukuStatus.Connected
        ) {
            runCatching { ShizukuTrackpadDeviceDiscovery.discover() }
                .onSuccess { devices ->
                    shizukuDevices = TrackpadInputDeviceDiscovery.selectableDevices(devices)
                    shizukuDeviceDiscoveryFailed = false
                }
                .onFailure {
                    shizukuDevices = emptyList()
                    shizukuDeviceDiscoveryFailed = true
                }
        }
    }

    Scaffold(
        topBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars),
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            when {
                                showCursorNavigationSettings -> {
                                    context.settingsActivity().finish()
                                }
                                showSensitivitySettings -> {
                                    context.settingsActivity().finish()
                                }
                                else -> onBack()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.settings_back_content_description)
                        )
                    }
                    Text(
                        text = stringResource(
                            when {
                                showCursorNavigationSettings -> R.string.trackpad_cursor_navigation_title
                                showSensitivitySettings -> R.string.trackpad_sensitivity_title
                                else -> R.string.trackpad_gestures_title
                            }
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
        ) {
            if (showCursorNavigationSettings) {
                TrackpadCursorNavigationSettings()
                return@Column
            }

            if (showSensitivitySettings) {
                TrackpadSensitivitySettings(
                    suggestionSwipeThreshold = suggestionSwipeThreshold,
                    onSuggestionSwipeThresholdChange = { newValue ->
                        suggestionSwipeThreshold = newValue
                        SettingsManager.setTrackpadSuggestionSwipeThreshold(context, newValue)
                    },
                    deleteSwipeThreshold = deleteSwipeThreshold,
                    onDeleteSwipeThresholdChange = { newValue ->
                        deleteSwipeThreshold = newValue
                        SettingsManager.setTrackpadDeleteSwipeThreshold(context, newValue)
                    }
                )
                return@Column
            }

            // Enable/Disable Toggle
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .settingRow(SettingLinkIds.TRACKPAD_GESTURES_ENABLED)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.trackpad_gestures_enabled_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.trackpad_gestures_enabled_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    FeatureStatusIcon(FeatureStatus.Experimental)
                    Switch(
                        checked = trackpadGesturesEnabled,
                        onCheckedChange = { enabled ->
                            trackpadGesturesEnabled = enabled
                            SettingsManager.setTrackpadGesturesEnabled(context, enabled)
                        }
                    )
                }
            }

            if (DeviceSpecific.isTitan2EliteDevice()) {
                Text(
                    text = stringResource(R.string.trackpad_titan2_elite_scroll_assistant_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .settingRow("trackpad.add_word")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Spacer(modifier = Modifier.width(24.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.trackpad_gesture_add_word_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.trackpad_gesture_add_word_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    Switch(
                        checked = trackpadGestureAddWordEnabled,
                        enabled = trackpadGesturesEnabled,
                        onCheckedChange = { enabled ->
                            trackpadGestureAddWordEnabled = enabled
                            SettingsManager.setTrackpadGestureAddWordEnabled(context, enabled)
                        }
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .settingRow("trackpad.add_word_full_width")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Spacer(modifier = Modifier.width(24.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.trackpad_gesture_add_word_full_width_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.trackpad_gesture_add_word_full_width_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    Switch(
                        checked = trackpadGestureAddWordFullWidthEnabled,
                        enabled = trackpadGesturesEnabled && trackpadGestureAddWordEnabled,
                        onCheckedChange = { enabled ->
                            trackpadGestureAddWordFullWidthEnabled = enabled
                            SettingsManager.setTrackpadGestureAddWordFullWidthEnabled(context, enabled)
                        }
                    )
                }
            }

            val providerTitle = stringResource(R.string.trackpad_provider_title)
            Text(
                text = providerTitle,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            ExposedDropdownMenuBox(
                expanded = providerMenuExpanded,
                onExpandedChange = { providerMenuExpanded = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .settingRow(SettingLinkIds.TRACKPAD_PROVIDER)
            ) {
                OutlinedTextField(
                    value = trackpadProviderOptions.firstOrNull { it.first == trackpadProvider }?.second ?: trackpadProvider,
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerMenuExpanded) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .semantics { contentDescription = providerTitle }
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = providerMenuExpanded,
                    onDismissRequest = { providerMenuExpanded = false }
                ) {
                    trackpadProviderOptions.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                trackpadProvider = value
                                SettingsManager.setTrackpadProvider(context, value)
                                providerMenuExpanded = false
                            },
                            leadingIcon = {
                                if (trackpadProvider == value) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null
                                    )
                                }
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
            }

            if (trackpadProvider == SettingsManager.TRACKPAD_PROVIDER_SHIZUKU) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val (statusIcon, statusTint, statusText) = when (shizukuStatus) {
                            ShizukuStatus.Connected -> Triple(Icons.Filled.CheckCircle, MaterialTheme.colorScheme.primary, stringResource(R.string.trackpad_gestures_shizuku_connected))
                            ShizukuStatus.NotAuthorized -> Triple(Icons.Filled.Warning, MaterialTheme.colorScheme.tertiary, stringResource(R.string.trackpad_gestures_shizuku_not_authorized))
                            ShizukuStatus.NotConnected -> Triple(Icons.Filled.Error, MaterialTheme.colorScheme.error, stringResource(R.string.trackpad_gestures_shizuku_not_connected))
                        }
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusTint
                        )
                    }

                    val automaticLabel = stringResource(R.string.trackpad_shizuku_device_automatic)
                    val automaticDevice = TrackpadInputDeviceDiscovery.selectAutomatic(shizukuDevices)
                    val selectedDeviceLabel = when (shizukuDevice) {
                        SettingsManager.TRACKPAD_SHIZUKU_DEVICE_AUTO -> automaticDevice?.let {
                            "$automaticLabel · ${it.displayName}"
                        } ?: automaticLabel
                        else -> shizukuDevices.firstOrNull { it.path == shizukuDevice }?.displayName
                            ?: stringResource(R.string.trackpad_shizuku_device_unavailable, shizukuDevice)
                    }
                    val deviceSupportingText: (@Composable () -> Unit)? = when {
                        shizukuDeviceDiscoveryFailed -> {
                            { Text(stringResource(R.string.trackpad_shizuku_device_discovery_failed)) }
                        }
                        shizukuStatus == ShizukuStatus.Connected &&
                            shizukuDevice == SettingsManager.TRACKPAD_SHIZUKU_DEVICE_AUTO &&
                            automaticDevice == null -> {
                            { Text(stringResource(R.string.trackpad_shizuku_device_no_candidate)) }
                        }
                        else -> null
                    }
                    ExposedDropdownMenuBox(
                        expanded = shizukuDeviceMenuExpanded,
                        onExpandedChange = { shizukuDeviceMenuExpanded = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .settingRow(SettingLinkIds.TRACKPAD_SHIZUKU_DEVICE)
                    ) {
                        OutlinedTextField(
                            value = selectedDeviceLabel,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            enabled = shizukuStatus == ShizukuStatus.Connected ||
                                shizukuDevice != SettingsManager.TRACKPAD_SHIZUKU_DEVICE_AUTO,
                            label = { Text(stringResource(R.string.trackpad_shizuku_device_title)) },
                            supportingText = deviceSupportingText,
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = shizukuDeviceMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = shizukuDeviceMenuExpanded,
                            onDismissRequest = { shizukuDeviceMenuExpanded = false }
                        ) {
                            val choices = buildList {
                                add(SettingsManager.TRACKPAD_SHIZUKU_DEVICE_AUTO to automaticLabel)
                                addAll(shizukuDevices.map { it.path to it.displayName })
                                if (
                                    shizukuDevice != SettingsManager.TRACKPAD_SHIZUKU_DEVICE_AUTO &&
                                    none { it.first == shizukuDevice }
                                ) {
                                    add(
                                        shizukuDevice to context.getString(
                                            R.string.trackpad_shizuku_device_unavailable,
                                            shizukuDevice
                                        )
                                    )
                                }
                            }
                            choices.forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        shizukuDevice = value
                                        SettingsManager.setTrackpadShizukuDevice(context, value)
                                        shizukuDeviceMenuExpanded = false
                                    },
                                    leadingIcon = {
                                        if (shizukuDevice == value) {
                                            Icon(Icons.Filled.Check, contentDescription = null)
                                        }
                                    },
                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                )
                            }
                        }
                    }
                }
            }

            if (trackpadProvider == SettingsManager.TRACKPAD_PROVIDER_NATIVE_IME) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.trackpad_provider_native_ime_status),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            ExposedDropdownMenuBox(
                expanded = swipeToDeleteProviderMenuExpanded,
                onExpandedChange = { swipeToDeleteProviderMenuExpanded = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .settingRow("trackpad.swipe_to_delete_provider")
            ) {
                OutlinedTextField(
                    value = swipeToDeleteProviderOptions.firstOrNull { it.first == swipeToDeleteProvider }?.second ?: swipeToDeleteProvider,
                    onValueChange = {},
                    readOnly = true,
                    enabled = swipeToDelete,
                    singleLine = true,
                    label = { Text(stringResource(R.string.swipe_to_delete_provider_title)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = swipeToDeleteProviderMenuExpanded) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = swipeToDeleteProviderMenuExpanded,
                    onDismissRequest = { swipeToDeleteProviderMenuExpanded = false }
                ) {
                    swipeToDeleteProviderOptions.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                swipeToDeleteProvider = value
                                SettingsManager.setSwipeToDeleteProvider(context, value)
                                swipeToDeleteProviderMenuExpanded = false
                            },
                            leadingIcon = {
                                if (swipeToDeleteProvider == value) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null
                                    )
                                }
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .settingRow("trackpad.swipe_to_delete")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.swipe_to_delete_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.swipe_to_delete_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    Switch(
                        checked = swipeToDelete,
                        onCheckedChange = { enabled ->
                            swipeToDelete = enabled
                            SettingsManager.setSwipeToDelete(context, enabled)
                        }
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .settingRow(SettingLinkIds.TRACKPAD_SENSITIVITY) {
                        openSettingsChild(context, "trackpad", "sensitivity")
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.trackpad_sensitivity_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.trackpad_sensitivity_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    Text(
                        text = "${suggestionSwipeThreshold.toInt()} / ${deleteSwipeThreshold.toInt()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .settingRow(SettingLinkIds.TRACKPAD_CURSOR_NAVIGATION) {
                        openSettingsChild(context, "trackpad", "cursor")
                        showCursorNavigationSettings = true
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.trackpad_cursor_navigation_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.trackpad_cursor_navigation_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .settingRow(SettingLinkIds.TRACKPAD_DEBUG) {
                        context.startActivity(Intent(context, TrackpadDebugActivity::class.java))
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.trackpad_debug_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.trackpad_debug_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Show Tutorial Button
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clickable { showTutorialDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.trackpad_gestures_show_tutorial),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.trackpad_gestures_tutorial_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (trackpadProvider == SettingsManager.TRACKPAD_PROVIDER_SHIZUKU) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clickable {
                            val url = context.getString(R.string.trackpad_gestures_shizuku_url)
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            context.startActivity(intent)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.trackpad_gestures_install_shizuku),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            Text(
                                text = stringResource(R.string.trackpad_gestures_install_shizuku_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Tutorial Dialog
    if (showTutorialDialog) {
        TrackpadTutorialDialog(
            onDismiss = { showTutorialDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackpadCursorNavigationSettings() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(SettingsManager.getTrackpadCursorNavigationEnabled(context)) }
    var activation by remember { mutableStateOf(SettingsManager.getTrackpadCursorActivation(context)) }
    var modifier by remember { mutableStateOf(SettingsManager.getTrackpadCursorModifier(context)) }
    var charactersPerSwipe by remember {
        mutableStateOf(SettingsManager.getTrackpadCursorCharactersPerSwipe(context))
    }
    var linesPerSwipe by remember {
        mutableStateOf(SettingsManager.getTrackpadCursorLinesPerSwipe(context))
    }
    var acceleration by remember { mutableStateOf(SettingsManager.getTrackpadCursorAcceleration(context)) }
    var invertHorizontal by remember {
        mutableStateOf(SettingsManager.getTrackpadCursorInvertHorizontal(context))
    }
    var invertVertical by remember {
        mutableStateOf(SettingsManager.getTrackpadCursorInvertVertical(context))
    }
    var keepFocus by remember {
        mutableStateOf(SettingsManager.getTrackpadCursorKeepFocus(context))
    }
    var wordModifier by remember { mutableStateOf(SettingsManager.getTrackpadCursorWordModifier(context)) }
    var selectionModifier by remember {
        mutableStateOf(SettingsManager.getTrackpadCursorSelectionModifier(context))
    }
    var activationMenuExpanded by remember { mutableStateOf(false) }
    var modifierMenuExpanded by remember { mutableStateOf(false) }

    val activationOptions = listOf(
        SettingsManager.TRACKPAD_CURSOR_ACTIVATION_ALWAYS to
            stringResource(R.string.trackpad_cursor_activation_always),
        SettingsManager.TRACKPAD_CURSOR_ACTIVATION_MODIFIER to
            stringResource(R.string.trackpad_cursor_activation_modifier)
    )
    val modifierOptions = listOf(
        SettingsManager.TRACKPAD_CURSOR_MODIFIER_CTRL to
            stringResource(R.string.trackpad_cursor_modifier_ctrl),
        SettingsManager.TRACKPAD_CURSOR_MODIFIER_ALT to
            stringResource(R.string.trackpad_cursor_modifier_alt)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        TrackpadSettingSwitchRow(
            title = stringResource(R.string.trackpad_cursor_navigation_enabled_title),
            description = stringResource(R.string.trackpad_cursor_navigation_enabled_description),
            linkId = SettingLinkIds.TRACKPAD_CURSOR_NAVIGATION_ENABLED,
            checked = enabled,
            enabled = true,
            onCheckedChange = { value ->
                enabled = value
                SettingsManager.setTrackpadCursorNavigationEnabled(context, value)
            }
        )
        TrackpadSettingMenuRow(
            title = stringResource(R.string.trackpad_cursor_activation_title),
            description = stringResource(R.string.trackpad_cursor_activation_description),
            linkId = SettingLinkIds.TRACKPAD_CURSOR_ACTIVATION,
            selectedLabel = activationOptions.firstOrNull { it.first == activation }?.second ?: activation,
            options = activationOptions,
            expanded = activationMenuExpanded,
            enabled = enabled,
            onExpandedChange = { activationMenuExpanded = it },
            onSelect = { value ->
                activation = value
                SettingsManager.setTrackpadCursorActivation(context, value)
                activationMenuExpanded = false
            }
        )
        TrackpadSettingMenuRow(
            title = stringResource(R.string.trackpad_cursor_modifier_title),
            description = stringResource(R.string.trackpad_cursor_modifier_description),
            linkId = SettingLinkIds.TRACKPAD_CURSOR_MODIFIER,
            selectedLabel = modifierOptions.firstOrNull { it.first == modifier }?.second ?: modifier,
            options = modifierOptions,
            expanded = modifierMenuExpanded,
            enabled = enabled && activation == SettingsManager.TRACKPAD_CURSOR_ACTIVATION_MODIFIER,
            onExpandedChange = { modifierMenuExpanded = it },
            onSelect = { value ->
                modifier = value
                SettingsManager.setTrackpadCursorModifier(context, value)
                modifierMenuExpanded = false
            }
        )
        TrackpadSensitivitySlider(
            title = stringResource(R.string.trackpad_cursor_horizontal_sensitivity_title),
            description = stringResource(R.string.trackpad_cursor_horizontal_sensitivity_description),
            value = charactersPerSwipe,
            linkId = SettingLinkIds.TRACKPAD_CURSOR_HORIZONTAL_SENSITIVITY,
            valueRange = SettingsManager.getMinTrackpadCursorCharactersPerSwipe()..
                SettingsManager.getMaxTrackpadCursorCharactersPerSwipe(),
            steps = 8,
            onValueChange = { value ->
                charactersPerSwipe = value
                SettingsManager.setTrackpadCursorCharactersPerSwipe(context, value)
            }
        )
        TrackpadSensitivitySlider(
            title = stringResource(R.string.trackpad_cursor_vertical_sensitivity_title),
            description = stringResource(R.string.trackpad_cursor_vertical_sensitivity_description),
            value = linesPerSwipe,
            linkId = SettingLinkIds.TRACKPAD_CURSOR_VERTICAL_SENSITIVITY,
            valueRange = SettingsManager.getMinTrackpadCursorLinesPerSwipe()..
                SettingsManager.getMaxTrackpadCursorLinesPerSwipe(),
            steps = 8,
            onValueChange = { value ->
                linesPerSwipe = value
                SettingsManager.setTrackpadCursorLinesPerSwipe(context, value)
            }
        )
        TrackpadSettingSwitchRow(
            title = stringResource(R.string.trackpad_cursor_acceleration_title),
            description = stringResource(R.string.trackpad_cursor_acceleration_description),
            linkId = SettingLinkIds.TRACKPAD_CURSOR_ACCELERATION,
            checked = acceleration,
            enabled = enabled,
            onCheckedChange = { value ->
                acceleration = value
                SettingsManager.setTrackpadCursorAcceleration(context, value)
            }
        )
        TrackpadSettingSwitchRow(
            title = stringResource(R.string.trackpad_cursor_invert_horizontal_title),
            description = stringResource(R.string.trackpad_cursor_invert_horizontal_description),
            linkId = SettingLinkIds.TRACKPAD_CURSOR_INVERT_HORIZONTAL,
            checked = invertHorizontal,
            enabled = enabled,
            onCheckedChange = { value ->
                invertHorizontal = value
                SettingsManager.setTrackpadCursorInvertHorizontal(context, value)
            }
        )
        TrackpadSettingSwitchRow(
            title = stringResource(R.string.trackpad_cursor_invert_vertical_title),
            description = stringResource(R.string.trackpad_cursor_invert_vertical_description),
            linkId = SettingLinkIds.TRACKPAD_CURSOR_INVERT_VERTICAL,
            checked = invertVertical,
            enabled = enabled,
            onCheckedChange = { value ->
                invertVertical = value
                SettingsManager.setTrackpadCursorInvertVertical(context, value)
            }
        )
        TrackpadSettingSwitchRow(
            title = stringResource(R.string.trackpad_cursor_keep_focus_title),
            description = stringResource(R.string.trackpad_cursor_keep_focus_description),
            linkId = SettingLinkIds.TRACKPAD_CURSOR_KEEP_FOCUS,
            checked = keepFocus,
            enabled = enabled,
            onCheckedChange = { value ->
                keepFocus = value
                SettingsManager.setTrackpadCursorKeepFocus(context, value)
            }
        )
        TrackpadSettingSwitchRow(
            title = stringResource(R.string.trackpad_cursor_word_modifier_title),
            description = stringResource(R.string.trackpad_cursor_word_modifier_description),
            linkId = SettingLinkIds.TRACKPAD_CURSOR_WORD_MODIFIER,
            checked = wordModifier,
            enabled = enabled,
            onCheckedChange = { value ->
                wordModifier = value
                SettingsManager.setTrackpadCursorWordModifier(context, value)
            }
        )
        TrackpadSettingSwitchRow(
            title = stringResource(R.string.trackpad_cursor_selection_modifier_title),
            description = stringResource(R.string.trackpad_cursor_selection_modifier_description),
            linkId = SettingLinkIds.TRACKPAD_CURSOR_SELECTION_MODIFIER,
            checked = selectionModifier,
            enabled = enabled,
            onCheckedChange = { value ->
                selectionModifier = value
                SettingsManager.setTrackpadCursorSelectionModifier(context, value)
            }
        )
    }
}

@Composable
private fun TrackpadSettingSwitchRow(
    title: String,
    description: String,
    linkId: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .settingRow(linkId)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackpadSettingMenuRow(
    title: String,
    description: String,
    linkId: String,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    expanded: Boolean,
    enabled: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .settingRow(linkId)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { if (enabled) onExpandedChange(it) }
            ) {
                OutlinedTextField(
                    value = selectedLabel,
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    enabled = enabled,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { onExpandedChange(false) }
                ) {
                    options.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = { onSelect(value) },
                            leadingIcon = {
                                if (label == selectedLabel) {
                                    Icon(Icons.Filled.Check, contentDescription = null)
                                }
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackpadSensitivitySettings(
    suggestionSwipeThreshold: Float,
    onSuggestionSwipeThresholdChange: (Float) -> Unit,
    deleteSwipeThreshold: Float,
    onDeleteSwipeThresholdChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        TrackpadSensitivitySlider(
            title = stringResource(R.string.trackpad_suggestion_swipe_threshold_title),
            description = stringResource(R.string.trackpad_suggestion_swipe_threshold_description),
            value = suggestionSwipeThreshold,
            linkId = SettingLinkIds.TRACKPAD_SUGGESTION_SWIPE_THRESHOLD,
            onValueChange = onSuggestionSwipeThresholdChange
        )
        TrackpadSensitivitySlider(
            title = stringResource(R.string.trackpad_delete_swipe_threshold_title),
            description = stringResource(R.string.trackpad_delete_swipe_threshold_description),
            value = deleteSwipeThreshold,
            linkId = SettingLinkIds.TRACKPAD_DELETE_SWIPE_THRESHOLD,
            onValueChange = onDeleteSwipeThresholdChange
        )
    }
}

@Composable
private fun TrackpadSensitivitySlider(
    title: String,
    description: String,
    value: Float,
    linkId: String,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> =
        SettingsManager.getMinTrackpadSwipeThreshold()..SettingsManager.getMaxTrackpadSwipeThreshold(),
    steps: Int = 10
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .settingRow(linkId)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Text(
                    text = value.toInt().toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps
            )
        }
    }
}

/**
 * Tutorial dialog for trackpad gestures.
 */
@Composable
fun TrackpadTutorialDialog(
    onDismiss: () -> Unit
) {
    var currentPage by remember { mutableStateOf(0) }
    val pages = listOf(
        TutorialPage(
            title = stringResource(R.string.trackpad_tutorial_welcome_title),
            description = stringResource(R.string.trackpad_tutorial_welcome_description),
            icon = Icons.Filled.TouchApp
        ),
        TutorialPage(
            title = stringResource(R.string.trackpad_tutorial_how_it_works_title),
            description = stringResource(R.string.trackpad_tutorial_how_it_works_description),
            icon = Icons.Filled.Swipe
        ),
        TutorialPage(
            title = stringResource(R.string.trackpad_tutorial_shizuku_required_title),
            description = stringResource(R.string.trackpad_tutorial_shizuku_required_description),
            icon = Icons.Filled.Security
        ),
        TutorialPage(
            title = stringResource(R.string.trackpad_tutorial_tips_title),
            description = stringResource(R.string.trackpad_tutorial_tips_description),
            icon = Icons.Filled.Lightbulb
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.trackpad_tutorial_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = pages[currentPage].icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = pages[currentPage].title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pages[currentPage].description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Page indicator
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    pages.indices.forEach { index ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    if (index == currentPage) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = androidx.compose.foundation.shape.CircleShape
                                )
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (currentPage < pages.size - 1) {
                        currentPage++
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(
                    text = if (currentPage < pages.size - 1)
                        stringResource(R.string.trackpad_tutorial_next)
                    else
                        stringResource(R.string.trackpad_tutorial_complete)
                )
            }
        },
        dismissButton = if (currentPage > 0) {
            {
                TextButton(onClick = { currentPage-- }) {
                    Text(text = stringResource(R.string.trackpad_tutorial_previous))
                }
            }
        } else null
    )
}

/**
 * Data class representing a tutorial page.
 */
private data class TutorialPage(
    val title: String,
    val description: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
