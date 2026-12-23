@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.hfps.reveal.feature.editor.presets

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import dev.hfps.reveal.data.preset.GroupKind
import dev.hfps.reveal.data.preset.LibraryGroup
import dev.hfps.reveal.data.preset.LibraryPreset
import dev.hfps.reveal.data.preset.PackInfo
import dev.hfps.reveal.data.preset.PresetLibrary
import dev.hfps.reveal.designsystem.components.ChecklistItem
import dev.hfps.reveal.designsystem.components.Eyebrow
import dev.hfps.reveal.designsystem.components.GhostButton
import dev.hfps.reveal.designsystem.components.HfpsChecklist
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RevealChip
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowPadding
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.editor.EditorActions
import dev.hfps.reveal.feature.editor.EditorTags
import dev.hfps.reveal.feature.editor.R
import dev.hfps.reveal.feature.editor.sheets.DeleteSheet
import dev.hfps.reveal.feature.editor.sheets.EditorSheet
import dev.hfps.reveal.feature.editor.sheets.NameSheet
import dev.hfps.reveal.feature.editor.sheets.SheetTextField
import dev.hfps.reveal.pipeline.preset.PresetFiles
import dev.hfps.reveal.pipeline.preset.PresetLimits
import dev.hfps.reveal.pipeline.preset.PresetPacks
import dev.hfps.reveal.pipeline.preset.PresetSection
import dev.hfps.reveal.pipeline.preset.SmartRules
import dev.hfps.reveal.pipeline.preset.smartRules
import dev.hfps.reveal.pipeline.recipe.Recipe

/** The string resource of a chooser section. */
@Suppress("CyclomaticComplexMethod")
internal fun sectionName(section: PresetSection): Int = when (section) {
    PresetSection.PROFILE -> R.string.presets_section_profile
    PresetSection.TREATMENT -> R.string.presets_section_treatment
    PresetSection.WHITE_BALANCE -> R.string.presets_section_white_balance
    PresetSection.EXPOSURE -> R.string.presets_section_exposure
    PresetSection.CONTRAST -> R.string.presets_section_contrast
    PresetSection.HIGHLIGHTS -> R.string.presets_section_highlights
    PresetSection.SHADOWS -> R.string.presets_section_shadows
    PresetSection.WHITES -> R.string.presets_section_whites
    PresetSection.BLACKS -> R.string.presets_section_blacks
    PresetSection.TONE_CURVE -> R.string.presets_section_tone_curve
    PresetSection.VIBRANCE -> R.string.presets_section_vibrance
    PresetSection.SATURATION -> R.string.presets_section_saturation
    PresetSection.COLOUR_MIXER -> R.string.presets_section_colour_mixer
    PresetSection.COLOUR_GRADING -> R.string.presets_section_colour_grading
    PresetSection.TEXTURE -> R.string.presets_section_texture
    PresetSection.CLARITY -> R.string.presets_section_clarity
    PresetSection.DEHAZE -> R.string.presets_section_dehaze
    PresetSection.VIGNETTE -> R.string.presets_section_vignette
    PresetSection.GRAIN -> R.string.presets_section_grain
    PresetSection.SHARPENING -> R.string.presets_section_sharpening
    PresetSection.NOISE_REDUCTION -> R.string.presets_section_noise_reduction
    PresetSection.LENS_CORRECTIONS -> R.string.presets_section_lens_corrections
    PresetSection.CHROMATIC_ABERRATION -> R.string.presets_section_chromatic_aberration
    PresetSection.DEFRINGE -> R.string.presets_section_defringe
    PresetSection.TRANSFORM -> R.string.presets_section_transform
}

/**
 * "Create preset" (docs/adr/0019 "Fields"): a name, the user group (or a new one) and the settings to include,
 * ticked from what the edit changed minus the photo-specific sections.
 */
@Suppress("LongMethod")
@Composable
internal fun CreatePresetSheet(
    draft: CreatePresetDraft,
    recipe: Recipe,
    groups: List<LibraryGroup>,
    onSave: (String, Long?, String?, Set<PresetSection>) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var groupId by rememberSaveable { mutableStateOf(groups.firstOrNull()?.rowId) }
    var newGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var sections by remember { mutableStateOf(draft.sections) }
    val changed = remember(recipe) { PresetSection.changedIn(recipe) }
    val edited = stringResource(R.string.presets_edited)
    EditorSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.presets_create),
        actions = {
            SecondaryButton(stringResource(R.string.presets_cancel), onDismiss)
            PrimaryButton(
                text = stringResource(R.string.presets_save),
                onClick = { onSave(name, groupId, newGroup, sections) },
                enabled = name.isNotBlank() && newGroup?.isBlank() != true && sections.isNotEmpty(),
                modifier = Modifier.testTag("${EditorTags.PRESET_SECTIONS}-confirm"),
            )
        },
    ) {
        SheetTextField(
            stringResource(R.string.presets_name),
            name,
            { name = it },
            EditorTags.PRESET_NAME,
            PresetLimits.NAME,
        )
        Eyebrow(
            stringResource(R.string.presets_group),
            Modifier.padding(start = RowPadding, top = 20.dp, bottom = 2.dp),
        )
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (groups.isEmpty()) {
                RevealChip(
                    label = stringResource(R.string.presets_group_default),
                    selected = newGroup == null,
                    onClick = { newGroup = null },
                )
            }
            for (group in groups) {
                RevealChip(
                    label = groupName(group),
                    selected = newGroup == null && groupId == group.rowId,
                    onClick = {
                        groupId = group.rowId
                        newGroup = null
                    },
                )
            }
            RevealChip(
                label = stringResource(R.string.presets_new_group),
                selected = newGroup != null,
                onClick = { newGroup = newGroup ?: "" },
                icon = PhosphorRegular.Plus,
                modifier = Modifier.testTag(EditorTags.PRESET_NEW_GROUP),
            )
        }
        newGroup?.let { value ->
            SheetTextField(
                stringResource(R.string.presets_new_group_name),
                value,
                { newGroup = it },
                "${EditorTags.PRESET_NEW_GROUP}-name",
                PresetLimits.NAME,
            )
        }
        HfpsChecklist(
            title = stringResource(R.string.presets_include),
            allLabel = stringResource(R.string.presets_include_all),
            items = PresetSection.entries.map { section ->
                ChecklistItem(section, stringResource(sectionName(section)), edited.takeIf { section in changed })
            },
            checked = sections,
            onCheckedChange = { sections = it },
            tagPrefix = EditorTags.PRESET_SECTIONS,
        )
    }
}

/** What the panel's ⋯ shows: its rows, or what one of them opens. */
private enum class MenuPage { MENU, RENAME, EXPORT, ABOUT, DELETE_GROUP, REMOVE_PACK }

/** The panel's ⋯: create, import, and the options of the group on screen (rename, order, export, delete; packs). */
@Suppress("LongMethod", "LongParameterList")
@Composable
internal fun PresetsMenuSheet(
    group: LibraryGroup?,
    library: PresetLibrary,
    actions: EditorActions,
    canCreate: Boolean,
    onImport: () -> Unit,
    onGroupRemove: () -> Unit,
    onImportLink: () -> Unit = actions.onImportPresetLink,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(MenuPage.MENU) }
    val rowId = group?.rowId
    if (page == MenuPage.MENU || group == null || rowId == null) {
        EditorSheet(onDismiss, title = stringResource(R.string.editor_tool_presets)) {
            HfpsGroup {
                HfpsListRow(
                    title = stringResource(R.string.presets_create),
                    icon = PhosphorRegular.Plus,
                    onClick = {
                        onDismiss()
                        actions.onCreatePreset()
                    },
                    enabled = canCreate,
                    modifier = Modifier.testTag(EditorTags.presetOption("create")),
                )
                HfpsListRow(
                    title = stringResource(R.string.presets_import),
                    icon = PhosphorRegular.UploadSimple,
                    onClick = {
                        onDismiss()
                        onImport()
                    },
                    modifier = Modifier.testTag(EditorTags.PRESET_IMPORT),
                )
                HfpsListRow(
                    title = stringResource(R.string.presets_import_link),
                    icon = PhosphorRegular.LinkSimple,
                    onClick = {
                        onDismiss()
                        onImportLink()
                    },
                    modifier = Modifier.testTag(EditorTags.PRESET_IMPORT_LINK),
                )
            }
            if (group != null && rowId != null) GroupOptions(group, rowId, library, actions) { page = it }
        }
        return
    }
    val pack = group.pack
    when (page) {
        MenuPage.RENAME -> NameSheet(
            title = stringResource(R.string.presets_rename_group),
            initial = group.name,
            confirm = stringResource(R.string.presets_save),
            tag = EditorTags.PRESET_NAME,
            maxLength = PresetLimits.NAME,
            onConfirm = { actions.onRenamePresetGroup(rowId, it) },
            onDismiss = onDismiss,
        )

        MenuPage.DELETE_GROUP -> DeleteSheet(
            title = pluralStringResource(
                R.plurals.presets_delete_group_confirm,
                group.presets.size,
                groupName(group),
                group.presets.size,
            ),
            detail = stringResource(R.string.presets_delete_detail),
            confirm = stringResource(R.string.presets_delete),
            tag = EditorTags.presetOption("confirm"),
            onConfirm = {
                actions.onDeletePresetGroup(rowId)
                onGroupRemove()
            },
            onDismiss = onDismiss,
        )

        MenuPage.REMOVE_PACK -> DeleteSheet(
            title = pluralStringResource(
                R.plurals.presets_pack_remove_confirm,
                group.presets.size,
                groupName(group),
                group.presets.size,
            ),
            detail = stringResource(R.string.presets_delete_detail),
            confirm = stringResource(R.string.presets_pack_remove),
            tag = EditorTags.presetOption("confirm"),
            onConfirm = {
                pack?.let { actions.onRemovePack(it.rowId) }
                onGroupRemove()
            },
            onDismiss = onDismiss,
        )

        MenuPage.ABOUT -> if (pack != null) PackAbout(pack, onDismiss)

        MenuPage.EXPORT -> ExportGroup(group, rowId, actions, onDismiss)

        MenuPage.MENU -> Unit
    }
}

/** The rows of the group on screen, in the panel's ⋯; what deletes is alone at the end. */
@Suppress("LongMethod")
@Composable
private fun GroupOptions(
    group: LibraryGroup,
    rowId: Long,
    library: PresetLibrary,
    actions: EditorActions,
    onPage: (MenuPage) -> Unit,
) {
    val stored = library.groups.filter { it.rowId != null }
    val index = stored.indexOfFirst { it.uuid == group.uuid }
    val pack = group.pack
    HfpsGroup(title = groupName(group)) {
        if (group.kind == GroupKind.USER) {
            HfpsListRow(
                title = stringResource(R.string.presets_rename_group),
                icon = PhosphorRegular.PencilSimple,
                onClick = { onPage(MenuPage.RENAME) },
                modifier = Modifier.testTag(EditorTags.presetOption("rename-group")),
            )
        }
        if (index > 0) {
            HfpsListRow(
                title = stringResource(R.string.presets_move_earlier),
                icon = PhosphorRegular.CaretLeft,
                onClick = { actions.onShiftPresetGroup(rowId, -1) },
            )
        }
        if (index in 0 until stored.lastIndex) {
            HfpsListRow(
                title = stringResource(R.string.presets_move_later),
                icon = PhosphorRegular.CaretRight,
                onClick = { actions.onShiftPresetGroup(rowId, 1) },
            )
        }
        if (group.kind == GroupKind.USER && group.presets.isNotEmpty()) {
            HfpsListRow(
                title = stringResource(R.string.presets_export_group),
                icon = PhosphorRegular.Export,
                onClick = { onPage(MenuPage.EXPORT) },
            )
        }
        if (pack != null) {
            HfpsListRow(
                title = stringResource(R.string.presets_pack_info),
                icon = PhosphorRegular.Info,
                onClick = { onPage(MenuPage.ABOUT) },
            )
        }
    }
    HfpsGroup {
        if (pack != null) {
            HfpsListRow(
                title = stringResource(R.string.presets_pack_remove),
                icon = PhosphorRegular.Trash,
                tone = RowTone.Danger,
                onClick = { onPage(MenuPage.REMOVE_PACK) },
                modifier = Modifier.testTag(EditorTags.presetOption("remove-pack")),
            )
        } else {
            HfpsListRow(
                title = stringResource(R.string.presets_delete_group),
                icon = PhosphorRegular.Trash,
                tone = RowTone.Danger,
                onClick = { onPage(MenuPage.DELETE_GROUP) },
                modifier = Modifier.testTag(EditorTags.presetOption("delete-group")),
            )
        }
    }
}

/** What a preset's options show: the rows, or what one of them opens. */
private enum class PresetPage { MENU, RENAME, SMART, DELETE }

/** A long-pressed preset's options: favourite, smart corrections, rename, duplicate, order, move, export, delete. */
@Composable
internal fun PresetOptionsSheet(
    preset: LibraryPreset,
    library: PresetLibrary,
    actions: EditorActions,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(PresetPage.MENU) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PresetFiles.MIME)) { uri ->
        uri?.let { actions.onExportPreset(preset.uuid, it) }
        onDismiss()
    }
    when (page) {
        PresetPage.MENU -> EditorSheet(onDismiss, title = preset.name) {
            PresetOptions(preset, actions, onDismiss) { page = it }
            PresetPlaces(preset, library, actions, onDismiss)
            HfpsGroup {
                HfpsListRow(
                    title = stringResource(R.string.presets_export),
                    icon = PhosphorRegular.Export,
                    onClick = { exporter.launch("${preset.name}.${PresetFiles.EXTENSION}") },
                    modifier = Modifier.testTag(EditorTags.presetOption("export")),
                )
            }
            if (preset.rowId != null) {
                HfpsGroup {
                    HfpsListRow(
                        title = stringResource(R.string.presets_delete),
                        icon = PhosphorRegular.Trash,
                        tone = RowTone.Danger,
                        onClick = { page = PresetPage.DELETE },
                        modifier = Modifier.testTag(EditorTags.presetOption("delete")),
                    )
                }
            }
        }

        PresetPage.RENAME -> NameSheet(
            title = stringResource(R.string.presets_rename),
            initial = preset.name,
            confirm = stringResource(R.string.presets_save),
            tag = EditorTags.PRESET_NAME,
            maxLength = PresetLimits.NAME,
            onConfirm = { actions.onRenamePreset(preset.uuid, it) },
            onDismiss = onDismiss,
        )

        PresetPage.SMART -> SmartChooser(
            initial = preset.preset.smartRules?.kinds.orEmpty(),
            onSave = {
                onDismiss()
                actions.onSetPresetSmart(preset.uuid, it)
            },
            onDismiss = onDismiss,
        )

        PresetPage.DELETE -> DeleteSheet(
            title = stringResource(R.string.presets_delete_confirm, preset.name),
            detail = stringResource(R.string.presets_delete_detail),
            confirm = stringResource(R.string.presets_delete),
            tag = EditorTags.presetOption("confirm"),
            onConfirm = { actions.onDeletePreset(preset.uuid) },
            onDismiss = onDismiss,
        )
    }
}

/** What the preset is: favourite, its smart corrections, its name, a copy of it. */
@Suppress("LongMethod")
@Composable
private fun PresetOptions(
    preset: LibraryPreset,
    actions: EditorActions,
    onDismiss: () -> Unit,
    onPage: (PresetPage) -> Unit,
) {
    val copyName = stringResource(R.string.presets_duplicate_name, preset.name)
    HfpsGroup {
        HfpsListRow(
            title = stringResource(
                if (preset.favourite) R.string.presets_unfavourite else R.string.presets_favourite,
            ),
            icon = PhosphorRegular.Star,
            onClick = {
                actions.onPresetFavourite(preset.uuid, !preset.favourite)
                onDismiss()
            },
            modifier = Modifier.testTag(EditorTags.presetOption("favourite")),
        )
        if (preset.origin.editable) {
            HfpsListRow(
                title = stringResource(R.string.presets_smart),
                subtitle = stringResource(R.string.presets_smart_detail),
                icon = PhosphorRegular.MagicWand,
                onClick = { onPage(PresetPage.SMART) },
                modifier = Modifier.testTag(EditorTags.presetOption("smart")),
            )
            if (preset.preset.smart != null) {
                HfpsListRow(
                    title = stringResource(R.string.presets_smart_remove),
                    icon = PhosphorRegular.MagicWand,
                    onClick = {
                        actions.onSetPresetSmart(preset.uuid, emptySet())
                        onDismiss()
                    },
                    modifier = Modifier.testTag(EditorTags.presetOption("smart-remove")),
                )
            }
            HfpsListRow(
                title = stringResource(R.string.presets_rename),
                icon = PhosphorRegular.PencilSimple,
                onClick = { onPage(PresetPage.RENAME) },
                modifier = Modifier.testTag(EditorTags.presetOption("rename")),
            )
        }
        HfpsListRow(
            title = stringResource(R.string.presets_duplicate),
            icon = PhosphorRegular.Copy,
            onClick = {
                actions.onDuplicatePreset(preset.uuid, copyName)
                onDismiss()
            },
            modifier = Modifier.testTag(EditorTags.presetOption("duplicate")),
        )
    }
}

/** Where the preset is: its place in the group, and the other groups it can go to. */
@Composable
private fun PresetPlaces(
    preset: LibraryPreset,
    library: PresetLibrary,
    actions: EditorActions,
    onDismiss: () -> Unit,
) {
    val group = library.groups.firstOrNull { it.uuid == preset.groupUuid }
    val index = group?.presets?.indexOfFirst { it.uuid == preset.uuid } ?: -1
    val earlier = preset.rowId != null && index > 0
    val later = preset.rowId != null && group != null && index in 0 until group.presets.lastIndex
    val targets = library.userGroups.filter {
        preset.origin.editable && it.uuid != preset.groupUuid && it.rowId != null
    }
    if (!earlier && !later && targets.isEmpty()) return
    HfpsGroup {
        if (earlier) {
            HfpsListRow(
                title = stringResource(R.string.presets_move_earlier),
                icon = PhosphorRegular.CaretLeft,
                onClick = { actions.onShiftPreset(preset.uuid, -1) },
            )
        }
        if (later) {
            HfpsListRow(
                title = stringResource(R.string.presets_move_later),
                icon = PhosphorRegular.CaretRight,
                onClick = { actions.onShiftPreset(preset.uuid, 1) },
            )
        }
        for (target in targets) {
            HfpsListRow(
                title = stringResource(R.string.presets_move_to, groupName(target)),
                icon = PhosphorRegular.Folder,
                onClick = {
                    actions.onMovePreset(preset.uuid, checkNotNull(target.rowId))
                    onDismiss()
                },
            )
        }
    }
}

/**
 * "Smart corrections" (docs/adr/0020): which of Auto's rules run on each photo before the preset's style. Saving
 * drops the style's own values for what the corrections set (exposure, tone, white balance, vibrance).
 */
@Composable
private fun SmartChooser(initial: Set<SmartRules.Kind>, onSave: (Set<SmartRules.Kind>) -> Unit, onDismiss: () -> Unit) {
    var checked by remember { mutableStateOf(initial.ifEmpty { DEFAULT_SMART }) }
    EditorSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.presets_smart_title),
        actions = {
            SecondaryButton(stringResource(R.string.presets_cancel), onDismiss)
            PrimaryButton(
                text = stringResource(R.string.presets_save),
                onClick = { onSave(checked) },
                enabled = checked.isNotEmpty(),
                modifier = Modifier.testTag("${EditorTags.PRESET_SMART}-confirm"),
            )
        },
    ) {
        HfpsChecklist(
            allLabel = stringResource(R.string.presets_include_all),
            items = SmartRules.Kind.entries.map { ChecklistItem(it, stringResource(smartName(it))) },
            checked = checked,
            onCheckedChange = { checked = it },
            tagPrefix = EditorTags.PRESET_SMART,
        )
    }
}

/** Every correction but straighten (a tilt may be wanted): what "Smart corrections" starts with. */
private val DEFAULT_SMART = SmartRules.Kind.entries.toSet() - SmartRules.Kind.STRAIGHTEN

private fun smartName(kind: SmartRules.Kind): Int = when (kind) {
    SmartRules.Kind.EXPOSURE -> R.string.presets_smart_exposure
    SmartRules.Kind.TONE -> R.string.presets_smart_tone
    SmartRules.Kind.WHITE_BALANCE -> R.string.presets_smart_white_balance
    SmartRules.Kind.VIBRANCE -> R.string.presets_smart_vibrance
    SmartRules.Kind.STRAIGHTEN -> R.string.presets_smart_straighten
}

/** Exporting a user group as a pack: the author and the licence shown to importers, then the file. */
@Composable
private fun ExportGroup(group: LibraryGroup, rowId: Long, actions: EditorActions, onDismiss: () -> Unit) {
    var author by rememberSaveable { mutableStateOf("") }
    val defaultLicence = stringResource(R.string.presets_export_licence_default)
    var licence by rememberSaveable { mutableStateOf(defaultLicence) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PresetPacks.MIME)) { uri ->
        uri?.let { actions.onExportPresetGroup(rowId, it, author, licence.ifBlank { defaultLicence }) }
        onDismiss()
    }
    val name = groupName(group)
    EditorSheet(onDismiss, title = stringResource(R.string.presets_export_group)) {
        SheetTextField(
            stringResource(R.string.presets_export_author),
            author,
            { author = it },
            "preset-export-author",
            PresetLimits.NAME,
        )
        SheetTextField(
            stringResource(R.string.presets_export_licence),
            licence,
            { licence = it },
            "preset-export-licence",
            PresetLimits.NAME,
        )
        HfpsSheetActions {
            SecondaryButton(stringResource(R.string.presets_cancel), onDismiss)
            PrimaryButton(stringResource(R.string.presets_export), {
                exporter.launch("$name.${PresetPacks.EXTENSION}")
            })
        }
    }
}

/** A pack's details: name, author, licence (its text under it) and its link. */
@Composable
private fun PackAbout(pack: PackInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    EditorSheet(
        onDismissRequest = onDismiss,
        title = pack.name,
        subtitle = pack.author.takeIf { it.isNotBlank() }?.let { stringResource(R.string.presets_pack_by, it) },
    ) {
        HfpsGroup {
            HfpsListRow(
                title = stringResource(R.string.presets_pack_licence, pack.licenceName),
                subtitle = pack.licenceText.ifBlank { null },
            )
            pack.link?.let { link ->
                HfpsListRow(
                    title = stringResource(R.string.presets_pack_link),
                    subtitle = link,
                    mark = RowMark.External,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, link.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
            }
        }
    }
}

/** A pack on trial: who made it, its licence, and Keep / Remove (docs/adr/0019 "Import and export"). */
@Composable
internal fun TrialPackBanner(pack: PackInfo, onKeep: () -> Unit, onRemove: () -> Unit) {
    val c = RevealTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .background(c.muted, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            stringResource(R.string.presets_pack_trial, pack.name),
            style = RevealTheme.typography.uiMedium,
            color = c.foreground,
        )
        val detail = listOfNotNull(
            pack.author.takeIf { it.isNotBlank() }?.let { stringResource(R.string.presets_pack_by, it) },
            stringResource(R.string.presets_pack_licence, pack.licenceName),
        ).joinToString(" · ")
        Text(detail, style = RevealTheme.typography.ui, color = c.mutedForeground)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            GhostButton(
                stringResource(R.string.presets_pack_remove),
                onRemove,
                Modifier.testTag(EditorTags.PRESET_REMOVE_PACK),
            )
            PrimaryButton(
                stringResource(R.string.presets_pack_keep),
                onKeep,
                Modifier.testTag(EditorTags.PRESET_KEEP_PACK),
            )
        }
    }
}
