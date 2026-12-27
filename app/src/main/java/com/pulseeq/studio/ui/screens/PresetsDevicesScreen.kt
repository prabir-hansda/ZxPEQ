package com.pulseeq.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseeq.studio.model.AudioPreset
import com.pulseeq.studio.model.AudioSettings
import com.pulseeq.studio.model.DeviceKind
import com.pulseeq.studio.model.DeviceProfile
import com.pulseeq.studio.ui.components.StudioCard
import com.pulseeq.studio.ui.theme.StudioColors
import com.pulseeq.studio.ui.theme.StudioFonts

@Composable
fun PresetsDevicesScreen(
    workingPreset: AudioPreset,
    builtInPresets: List<AudioPreset>,
    customPresets: List<AudioPreset>,
    devices: List<DeviceProfile>,
    settings: AudioSettings,
    onSelectPreset: (AudioPreset) -> Unit,
    onSaveNew: (String) -> Unit,
    onOverwrite: (AudioPreset) -> Unit,
    onRename: (AudioPreset, String) -> Unit,
    onDelete: (AudioPreset) -> Unit,
    onMoveCustom: (Int, Int) -> Unit,
    onSharePreset: (AudioPreset) -> Unit,
    onPasteImport: () -> Unit,
    onUpdateDevice: (String, String, DeviceKind, String?) -> Unit,
    onAddDevice: (String, DeviceKind, String?) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Presets, 1 = Devices
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<AudioPreset?>(null) }
    var renameText by remember { mutableStateOf("") }
    var pendingSelect by remember { mutableStateOf<AudioPreset?>(null) }
    var editingDevice by remember { mutableStateOf<DeviceProfile?>(null) }
    var showAddDevice by remember { mutableStateOf(false) }

    val allPresets = remember(builtInPresets, customPresets) { customPresets + builtInPresets }
    val categories = listOf("All", "Custom", "Studio", "Bass", "Vocal", "Genre", "Utility", "Imported")
    val filtered = remember(allPresets, query, category) {
        allPresets.filter { p ->
            (category == "All" || p.category.equals(category, true)) &&
                (query.isBlank() || p.name.contains(query, true) || p.category.contains(query, true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.Obsidian)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + Segment tabs
        Text(
            text = "LIBRARY & AUTO-PROFILES",
            fontSize = 10.sp,
            fontFamily = StudioFonts.Mono,
            letterSpacing = 1.6.sp,
            color = StudioColors.Cyan
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.SurfaceStroke, RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            listOf("Presets (${allPresets.size})", "Devices (${devices.size})").forEachIndexed { idx, label ->
                val sel = tab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) StudioColors.Cyan else StudioColors.SurfaceCard)
                        .clickable { tab = idx }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (sel) StudioColors.Obsidian else StudioColors.TextSecondary
                    )
                }
            }
        }

        if (tab == 0) {
            // Actions bar: Save, Overwrite, Paste JSON
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { saveName = ""; showSaveDialog = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.Obsidian)
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save New", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onOverwrite(workingPreset) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Save, null, modifier = Modifier.size(16.dp), tint = StudioColors.Amber)
                    Spacer(Modifier.width(4.dp))
                    Text("Update", fontSize = 12.sp, color = StudioColors.TextPrimary)
                }
                OutlinedButton(
                    onClick = onPasteImport,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(16.dp), tint = StudioColors.Emerald)
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search presets...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = StudioColors.TextMuted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    val sel = category == cat
                    FilterChip(
                        selected = sel,
                        onClick = { category = cat },
                        label = { Text(cat, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioColors.Cyan.copy(alpha = 0.22f),
                            selectedLabelColor = StudioColors.Cyan,
                            containerColor = StudioColors.SurfaceCard,
                            labelColor = StudioColors.TextSecondary
                        )
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(filtered, key = { _, p -> p.id }) { idx, p ->
                    val isActive = settings.activePresetId == p.id
                    val customIdx = if (!p.isBuiltIn) customPresets.indexOfFirst { it.id == p.id } else -1
                    StudioCard(
                        borderColor = if (isActive) StudioColors.Cyan else StudioColors.SurfaceStroke,
                        modifier = Modifier.clickable {
                            if (settings.confirmPresetChange && !isActive) pendingSelect = p
                            else onSelectPreset(p)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isActive) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = StudioColors.Cyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = p.name,
                                        color = if (isActive) StudioColors.Cyan else StudioColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                val flags = buildList {
                                    add(p.category)
                                    add("${p.bandMode.bandCount}B")
                                    if (p.bassBoostEnabled) add("BBS")
                                    if (p.virtualizerEnabled) add("3D")
                                    if (p.mbcEnabled) add("MBC")
                                    if (p.peqEnabled) add("PEQ")
                                }.joinToString(" · ")
                                Text(flags, fontSize = 10.sp, fontFamily = StudioFonts.Mono, color = StudioColors.TextMuted)
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onSharePreset(p) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Share, "Share", tint = StudioColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                                if (!p.isBuiltIn) {
                                    if (customIdx > 0) {
                                        IconButton(onClick = { onMoveCustom(customIdx, -1) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.ArrowUpward, "Move Up", tint = StudioColors.TextSecondary, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    if (customIdx in 0 until customPresets.lastIndex) {
                                        IconButton(onClick = { onMoveCustom(customIdx, 1) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.ArrowDownward, "Move Down", tint = StudioColors.TextSecondary, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    IconButton(onClick = { renameTarget = p; renameText = p.name }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Edit, "Rename", tint = StudioColors.Amber, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { onDelete(p) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Delete, "Delete", tint = StudioColors.Coral, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Device Profiles tab
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Auto-switches preset when output connects",
                    fontSize = 12.sp,
                    color = StudioColors.TextSecondary
                )
                OutlinedButton(onClick = { showAddDevice = true }, shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(15.dp), tint = StudioColors.Cyan)
                    Spacer(Modifier.width(4.dp))
                    Text("Add", fontSize = 11.sp, color = StudioColors.Cyan)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(devices, key = { _, d -> d.id }) { _, dev ->
                    val linkedName = allPresets.firstOrNull { it.id == dev.linkedPresetId }?.name ?: "None (keep current)"
                    StudioCard(
                        borderColor = if (dev.isConnected) StudioColors.Emerald else StudioColors.SurfaceStroke,
                        modifier = Modifier.clickable { editingDevice = dev }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (dev.isConnected) StudioColors.Emerald.copy(alpha = 0.16f) else StudioColors.SurfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        deviceIconFor(dev.kind),
                                        null,
                                        tint = if (dev.isConnected) StudioColors.Emerald else StudioColors.TextSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(dev.displayName, color = StudioColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        if (dev.isConnected) {
                                            Spacer(Modifier.width(6.dp))
                                            Text("ACTIVE", fontSize = 9.sp, fontFamily = StudioFonts.Mono, color = StudioColors.Emerald, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Text("${dev.kind.label} · Preset: $linkedName", fontSize = 11.sp, color = StudioColors.TextSecondary)
                                }
                            }
                            Icon(Icons.Rounded.Edit, null, tint = StudioColors.TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save New Preset") },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    label = { Text("Preset Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = { onSaveNew(saveName); showSaveDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Preset") },
            text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = { onRename(target, renameText); renameTarget = null }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    pendingSelect?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingSelect = null },
            title = { Text("Switch Preset?") },
            text = { Text("Apply \"${target.name}\" and replace current EQ settings?") },
            confirmButton = {
                Button(onClick = { onSelectPreset(target); pendingSelect = null }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { pendingSelect = null }) { Text("Cancel") } }
        )
    }

    editingDevice?.let { dev ->
        DeviceEditDialog(
            title = "Edit Device Profile",
            initialName = dev.displayName,
            initialKind = dev.kind,
            initialPresetId = dev.linkedPresetId,
            presets = allPresets,
            onDismiss = { editingDevice = null },
            onSave = { name, kind, pid ->
                onUpdateDevice(dev.id, name, kind, pid)
                editingDevice = null
            }
        )
    }

    if (showAddDevice) {
        DeviceEditDialog(
            title = "Add Device Profile",
            initialName = "My Headphones",
            initialKind = DeviceKind.BLUETOOTH,
            initialPresetId = settings.activePresetId,
            presets = allPresets,
            onDismiss = { showAddDevice = false },
            onSave = { name, kind, pid ->
                onAddDevice(name, kind, pid)
                showAddDevice = false
            }
        )
    }
}

@Composable
private fun DeviceEditDialog(
    title: String,
    initialName: String,
    initialKind: DeviceKind,
    initialPresetId: String?,
    presets: List<AudioPreset>,
    onDismiss: () -> Unit,
    onSave: (String, DeviceKind, String?) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var kind by remember { mutableStateOf(initialKind) }
    var linkedId by remember { mutableStateOf(initialPresetId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Device Name") }, singleLine = true)
                Text("Device Icon / Type", fontSize = 11.sp, color = StudioColors.TextSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeviceKind.entries.forEach { dk ->
                        FilterChip(
                            selected = kind == dk,
                            onClick = { kind = dk },
                            label = { Text(dk.label.substringBefore(" "), fontSize = 10.sp) },
                            leadingIcon = { Icon(deviceIconFor(dk), null, modifier = Modifier.size(14.dp)) }
                        )
                    }
                }
                Text("Auto-Link Preset", fontSize = 11.sp, color = StudioColors.TextSecondary)
                LazyColumn(modifier = Modifier.height(150.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    item {
                        val sel = linkedId == null
                        Text(
                            "None (keep current preset)",
                            fontSize = 12.sp,
                            color = if (sel) StudioColors.Cyan else StudioColors.TextSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) StudioColors.Cyan.copy(alpha = 0.14f) else StudioColors.SurfaceElevated)
                                .clickable { linkedId = null }
                                .padding(8.dp)
                        )
                    }
                    itemsIndexed(presets) { _, p ->
                        val sel = linkedId == p.id
                        Text(
                            p.name,
                            fontSize = 12.sp,
                            color = if (sel) StudioColors.Cyan else StudioColors.TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) StudioColors.Cyan.copy(alpha = 0.14f) else StudioColors.SurfaceElevated)
                                .clickable { linkedId = p.id }
                                .padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(name, kind, linkedId) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
