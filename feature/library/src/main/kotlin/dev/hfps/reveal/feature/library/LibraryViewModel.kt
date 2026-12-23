package dev.hfps.reveal.feature.library

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hfps.reveal.data.db.PhotoRow
import dev.hfps.reveal.data.edit.CopySource
import dev.hfps.reveal.data.edit.EditClipboard
import dev.hfps.reveal.data.edit.EditRepository
import dev.hfps.reveal.data.edit.HistoryWriter
import dev.hfps.reveal.data.edit.VersionRepository
import dev.hfps.reveal.data.handoff.GalleryAccess
import dev.hfps.reveal.data.handoff.GalleryAccessState
import dev.hfps.reveal.data.library.AddSourceResult
import dev.hfps.reveal.data.library.LibraryRepository
import dev.hfps.reveal.data.library.XmpDestination
import dev.hfps.reveal.data.library.XmpExport
import dev.hfps.reveal.data.library.XmpGrants
import dev.hfps.reveal.data.model.LibraryScope
import dev.hfps.reveal.data.model.PhotoFilters
import dev.hfps.reveal.data.model.PhotoListCodec
import dev.hfps.reveal.data.model.PhotoQuery
import dev.hfps.reveal.data.model.PickFlag
import dev.hfps.reveal.data.model.SourceFilter
import dev.hfps.reveal.data.preset.PresetLibrary
import dev.hfps.reveal.data.preset.PresetRepository
import dev.hfps.reveal.data.storage.AppStart
import dev.hfps.reveal.data.storage.StorageVolumes
import dev.hfps.reveal.data.thumb.ThumbnailRepository
import dev.hfps.reveal.feature.library.presets.PresetBatchWorker
import dev.hfps.reveal.feature.library.xmpexport.XmpExportWorker
import dev.hfps.reveal.pipeline.recipe.HistoryAction
import dev.hfps.reveal.pipeline.recipe.Recipe
import dev.hfps.reveal.pipeline.recipe.RecipeGroup
import dev.hfps.reveal.sync.SyncRepository
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One-off messages, shown by the app's message host. */
sealed interface LibraryMessage {

    data class Removed(val count: Int) : LibraryMessage

    data object AddFailed : LibraryMessage

    data object AlreadyAdded : LibraryMessage

    data object Copied : LibraryMessage

    /** The conflict on show was already resolved on another device: nothing changed. */
    data object ConflictResolved : LibraryMessage

    /** Edits pasted onto [count] photos (the others already had them). */
    data class Pasted(val count: Int) : LibraryMessage

    /** Edits reset on [count] photos. */
    data class Reset(val count: Int) : LibraryMessage

    /** Photos [count] became readable again and [still] stay unavailable (after "Try again"). */
    data class Rechecked(val readable: Int, val still: Int) : LibraryMessage

    /** [count] unavailable photos forgotten ("Remove from Reveal"). */
    data class Forgotten(val count: Int) : LibraryMessage

    /** A preset is being applied to [count] photos in the background. */
    data class PresetQueued(val name: String, val count: Int) : LibraryMessage

    /** Export XMP was queued for [count] photos (ADR 0026). */
    data class XmpQueued(val count: Int) : LibraryMessage

    /** [count] photos deleted from the sync server ("Delete from server"). */
    data class DeletedFromServer(val count: Int) : LibraryMessage

    /** [count] files "Delete from server" left there: Hoard's phone backup holds them (`409 mirror`, ADR 0018 "R1"). */
    data class KeptByPhoneBackup(val count: Int) : LibraryMessage

    /** [count] virtual copies made (docs/adr/0025). */
    data class CopiesCreated(val count: Int) : LibraryMessage

    /** [count] virtual copies deleted. */
    data class CopiesDeleted(val count: Int) : LibraryMessage
}

/**
 * The library screen (ADR 0006, FIX/L): one home grid of every photo with combinable filters, sort and search (an
 * observed Room query, so indexing results stream in), the Recent view, Folders, the sync status, selection
 * and its actions. The filters survive process death (SavedStateHandle) and restarts (`meta`).
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@Suppress("LongParameterList")
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val library: LibraryRepository,
    val thumbnails: ThumbnailRepository,
    private val volumes: StorageVolumes,
    private val edits: EditRepository,
    private val writer: HistoryWriter,
    private val sync: SyncRepository,
    private val presets: PresetRepository,
    private val gallery: GalleryAccess,
    private val unavailable: UnavailableHelper,
    private val versions: VersionRepository,
    private val xmpExport: XmpExport,
    private val xmpGrants: XmpGrants,
) : ViewModel() {
    /** An offer was answered in this screen's lifetime: no second one until a later visit. */
    private val galleryAnswered = MutableStateFlow(false)

    /**
     * The "Photos and videos" offer to show now, if any (ADR 0011 "Gallery access", "Amendment W4"): Hoard handed over
     * its MediaStore copies and access is not FULL ([GalleryOffer.HOARD], its own flag), or a photo the gallery shared
     * can no longer be read and Reveal has no gallery access ([GalleryOffer.SHARED]); each is answered once. Once one
     * is answered, the other waits for a later visit (never two sheets back to back).
     */
    val galleryOffer: StateFlow<GalleryOffer?> =
        combine(
            library.unreadableHandoffs(),
            gallery.hoardMedia,
            gallery.state,
            gallery.asked,
            gallery.mediaAsked,
        ) { unreadable, hoardMedia, state, asked, mediaAsked ->
            when {
                GalleryAccess.shouldOfferForMedia(hoardMedia, state, mediaAsked) -> GalleryOffer.HOARD
                GalleryAccess.shouldOffer(unreadable, state, asked) -> GalleryOffer.SHARED
                else -> null
            }
        }.combine(galleryAnswered) { offer, answered -> offer.takeUnless { answered } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    /** The offer explains that only the selected photos stay readable (Android 14+ "Allow limited access"). */
    val galleryPartial: StateFlow<Boolean> = gallery.state.map { it == GalleryAccessState.PARTIAL }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

    /** "Not now": remembered, never offered again (Settings can turn it on). */
    fun declineGalleryAccess(offer: GalleryOffer) = answer(offer)

    private fun answer(offer: GalleryOffer?) {
        galleryAnswered.value = true
        when (offer) {
            GalleryOffer.HOARD -> gallery.setMediaAsked()
            GalleryOffer.SHARED, null -> gallery.setAsked()
        }
    }

    /**
     * The system dialog answered ([askedBy] = the offer that launched it, null from the unavailable photo's sheet):
     * only that offer's answer is kept (the Hoard media offer's `mediaAsked` is never set by another), and the
     * documents it opened are readable again (thumbnails, export, backup).
     */
    fun onGalleryAccessResult(askedBy: GalleryOffer?) {
        answer(askedBy)
        gallery.refresh()
        library.scheduleAccessCheck(again = true)
    }

    /** The app came back (the permission may have changed in the system settings). */
    fun onResumed() {
        if (gallery.refresh()) library.scheduleAccessCheck(again = true)
    }

    /** The preset library, for "Apply preset" on the selection (docs/adr/0019 "Batch"). */
    val presetLibrary: StateFlow<PresetLibrary> =
        presets.library().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), PresetLibrary())

    /** Applies the preset [uuid] at [strength] to the selected photos in the background; clears the selection. */
    fun applyPreset(context: android.content.Context, uuid: String, strength: Float) {
        viewModelScope.launch {
            val versions = selectedVersions()
            if (versions.isEmpty()) return@launch
            val name = presetLibrary.value[uuid]?.name ?: presets.preset(uuid)?.name ?: return@launch
            PresetBatchWorker.enqueue(context.applicationContext, uuid, strength, versions)
            messages.send(LibraryMessage.PresetQueued(name, versions.size))
            setSelected(emptySet())
        }
    }

    /** Opens the Export XMP sheet for [request] (ADR 0026 "Export XMP"); nothing opens for an empty set. */
    fun openXmpExport(request: XmpExportRequest) {
        viewModelScope.launch {
            val ids = when (request) {
                XmpExportRequest.Selection -> _state.value.selectedPhotoIds

                XmpExportRequest.Results -> _state.value.photoIds

                is XmpExportRequest.Folder ->
                    library.photoList(PhotoQuery.ofSource(request.sourceId)).map { it.id }.distinct()
            }
            if (ids.isEmpty()) return@launch
            _state.update { it.copy(xmpExport = XmpExportSheetState(ids, xmpExport.analyse(ids))) }
        }
    }

    fun dismissXmpExport() = _state.update { it.copy(xmpExport = null) }

    /**
     * Queues the export of the open sheet's photos to [destination]; the notification reports the result. A picked
     * folder gets a persisted READ|WRITE grant for the job's lifetime (the job releases it when it ends); a tree picked
     * for "next to the photos" must be, or contain, that folder, else nothing starts and the user is told.
     */
    fun runXmpExport(context: android.content.Context, destination: XmpDestination) {
        val sheet = _state.value.xmpExport ?: return
        val app = context.applicationContext
        viewModelScope.launch {
            if (destination is XmpDestination.NextToPhotos) {
                val isChild = XmpGrants.providerChild(app.contentResolver)
                val wrong = withContext(Dispatchers.IO) {
                    destination.oneOff.any { (sourceId, tree) -> !xmpExport.covers(sourceId, tree, isChild) }
                }
                if (wrong) {
                    // Said in the sheet, which stays open: a message would be behind it.
                    _state.update { it.copy(xmpExport = it.xmpExport?.copy(wrongFolder = true)) }
                    return@launch
                }
            }
            XmpExportWorker.enqueue(app, sheet.photoIds, destination) { xmpGrants.take(it) }
            _state.update { it.copy(xmpExport = null, selected = emptySet()) }
            messages.send(LibraryMessage.XmpQueued(sheet.photoIds.size))
        }
    }

    /** True when the route asked to open on "Opened from other apps" (a hand-off of several photos, ADR 0011). */
    private val fromApps: Boolean = savedState.get<Boolean>(KEY_FROM_APPS) == true

    private val _state = MutableStateFlow(
        LibraryUiState(
            query = restoreQuery(),
            tab = savedState.get<String>(KEY_TAB)?.let(LibraryTab::valueOf) ?: LibraryTab.Photos,
        ).let { it.copy(searchOpen = it.query.search.isNotEmpty()) },
    )
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    private val messages = Channel<LibraryMessage>(Channel.BUFFERED)
    val events: Flow<LibraryMessage> = messages.receiveAsFlow()

    init {
        LibraryMetrics.selected(SystemClock.elapsedRealtime())
    }

    init {
        // "Delete from server" answers later (the deletes go after the push): files Hoard's phone backup keeps are
        // told once, where the deletion reported its result (ADR 0018 "R1").
        viewModelScope.launch {
            sync.mirrorKept.collect { count ->
                if (count > 0) messages.send(LibraryMessage.KeptByPhoneBackup(count))
            }
        }
    }

    init {
        viewModelScope.launch {
            // A fresh start shows the filters the library had last (the process-death state wins when present); a
            // hand-off of several photos opens on "Opened from other apps".
            if (savedState.get<String>(KEY_QUERY) == null) {
                val start = if (fromApps) PhotoFilters.FROM_APPS else library.lastFilters()
                if (start != null) setFilters(start)
            }
            var known: Set<Long>? = null
            library.sources().collect { sources ->
                _state.update { it.copy(sources = sources, sourcesLoaded = true) }
                // A removed folder leaves the filters: one that was listed and is gone, or, on the first list, one
                // that no longer exists (never a folder just added whose row has not been listed yet).
                val ids = sources.mapTo(HashSet()) { it.id }
                val gone = known?.minus(ids)
                val filters = _state.value.filters
                val kept = if (gone ==
                    null
                ) {
                    filters.withFolders(ids)
                } else {
                    filters.withFolders(filters.folderIds() - gone)
                }
                if (kept != filters) setFilters(kept)
                known = ids
            }
        }
        viewModelScope.launch {
            combine(sync.account, sync.status) { account, status -> (account != null) to status }
                .collect { (paired, status) ->
                    _state.update { it.copy(paired = paired, syncBadge = SyncBadge.of(paired, status)) }
                    // Unpaired: the Sync group goes (a later pairing starts without it).
                    if (!paired && _state.value.filters.sync.isNotEmpty()) {
                        setFilters(_state.value.filters.copy(sync = emptySet()))
                    }
                }
        }
        viewModelScope.launch {
            library.filterCounts().collect { counts -> _state.update { it.copy(counts = counts) } }
        }
        // The Camera, Lens and Date choices and their counts (W3/D): aggregates over every photo, asked only while the
        // filter sheet shows them (indexing changes the photos many times a second).
        viewModelScope.launch {
            _state.map { it.filtersOpen }.distinctUntilChanged().collectLatest { open ->
                if (!open) return@collectLatest
                combine(library.cameras(), library.lenses(), library.dateCounts()) { cameras, lenses, dates ->
                    Triple(cameras, lenses, dates)
                }.collect { (cameras, lenses, dates) ->
                    _state.update { it.copy(cameras = cameras, lenses = lenses, dateCounts = dates) }
                }
            }
        }
        viewModelScope.launch {
            val saved = library.dateGrouping()?.let { name -> DateGrouping.entries.firstOrNull { it.name == name } }
            if (saved != null) _state.update { it.copy(grouping = saved) }
        }
        viewModelScope.launch {
            _state.map { it.gridQuery to it.grouping }.distinctUntilChanged().collectLatest { (query, grouping) ->
                // While indexing, rows arrive in batches: coalesce to a few updates per second.
                library.photos(query).conflate().debounceAfterFirst(GRID_DEBOUNCE_MS)
                    .map { rows -> rows to buildGrid(rows, query, grouping) }
                    .flowOn(Dispatchers.Default)
                    .collect { (rows, grid) ->
                        LibraryMetrics.firstRows(SystemClock.elapsedRealtime(), rows.size)
                        _state.update { s ->
                            val visible = rows.mapTo(HashSet(rows.size)) { it.versionId }
                            s.copy(
                                entries = grid.entries,
                                entriesQuery = query,
                                kindMark = grid.kindMark,
                                dateIndex = grid.dateIndex,
                                photoCount = rows.size,
                                photosLoaded = true,
                                selected = s.selected.filterTo(HashSet()) { it in visible },
                            )
                        }
                    }
            }
        }
        // The hand-offs and the files marked unreadable are checked by one paced background pass after the app
        // settled (ADR 0018 "W3/C"): never at start, never per grid query (that opened every file in a burst).
        library.scheduleAccessCheck()
        // Volumes coming and going (SD card, USB drive) re-check the sources and index what came back.
        viewModelScope.launch {
            volumes.changes().drop(1).debounce(VOLUME_DEBOUNCE_MS).collect {
                library.refresh()
                library.scheduleAccessCheck(again = true)
            }
        }
        // The folders' incremental walk waits for the first frame (nothing reads files before it).
        viewModelScope.launch {
            AppStart.awaitSettled()
            library.refresh()
        }
        viewModelScope.launch {
            edits.clipboard().collect { clip -> _state.update { it.copy(clipboard = clip?.recipe) } }
        }
    }

    // ------------------------------------------------------------------ copy / paste edits

    /** The selected versions (virtual copies are cells of their own), in grid order, for the export sheet. */
    suspend fun selectedVersions(): List<Long> = _state.value.selectedVersions

    /** Copies the whole edit of the one selected cell (the paste chooser picks the groups). */
    fun copyEdits() {
        val versionId = _state.value.selected.singleOrNull() ?: return
        viewModelScope.launch {
            writer.flush()
            edits.copy(edits.recipe(versionId))
            messages.send(LibraryMessage.Copied)
        }
    }

    /** "Delete conflict copies" on the selection: asks first. */
    fun deleteConflictCopies() {
        val copies = _state.value.selectedConflictCopies
        if (copies.isNotEmpty()) _state.update { it.copy(deleteConflictsPrompt = copies) }
    }

    fun dismissDeleteConflicts() = _state.update { it.copy(deleteConflictsPrompt = null) }

    /** Deletes the asked-about conflict copies (ADR 0018), here and, through sync, everywhere. */
    fun confirmDeleteConflicts() {
        val versions = _state.value.deleteConflictsPrompt ?: return
        dismissDeleteConflicts()
        viewModelScope.launch {
            writer.flush()
            versions.forEach { sync.deleteVersion(it) }
        }
    }

    // ------------------------------------------------------------------ virtual copies (docs/adr/0025)

    /**
     * A virtual copy of every selected cell's current edit, named by [nameFor] ("Copy 1"); the copies appear next to
     * their photo in the grid. Clears the selection.
     */
    fun createCopies(nameFor: (Int) -> String) {
        val selected = _state.value.selectedVersions
        if (selected.isEmpty()) return
        viewModelScope.launch {
            writer.flush()
            val made = versions.createCopies(selected, CopySource.CURRENT, nameFor)
            setSelected(emptySet())
            messages.send(LibraryMessage.CopiesCreated(made.size))
        }
    }

    /** "Delete copy" on the selection: asks first (a copy's edit, history and snapshots go with it). */
    fun deleteCopies() {
        val copies = _state.value.selectedCopies
        if (copies.isNotEmpty()) _state.update { it.copy(deleteCopiesPrompt = copies) }
    }

    fun dismissDeleteCopies() = _state.update { it.copy(deleteCopiesPrompt = null) }

    /** Deletes the asked-about virtual copies (never a photo's last version), here and through sync everywhere. */
    fun confirmDeleteCopies() {
        val copies = _state.value.deleteCopiesPrompt ?: return
        _state.update { it.copy(deleteCopiesPrompt = null) }
        viewModelScope.launch {
            writer.flush()
            val deleted = copies.count { versions.delete(it) }
            _state.update { s -> s.copy(selected = s.selected - copies.toSet()) }
            messages.send(LibraryMessage.CopiesDeleted(deleted))
        }
    }

    /** Resets every selected photo to the original: one "Reset all" history step per edited photo (undoable). */
    fun resetEdits() {
        val ids = _state.value.selectedVersions
        if (ids.isEmpty()) return
        viewModelScope.launch {
            writer.flush()
            val all = RecipeGroup.entries.toSet()
            val changed = edits.paste(
                ids,
                EditClipboard(Recipe.DEFAULT),
                all,
                HistoryAction.RESET_ALL,
            )
            messages.send(LibraryMessage.Reset(changed))
        }
    }

    /** Opens the paste chooser on the last choice of groups. */
    fun openPaste() {
        if (_state.value.clipboard == null || _state.value.selected.isEmpty()) return
        viewModelScope.launch {
            val groups = edits.pasteGroups()
            _state.update { it.copy(pasteChooser = groups) }
        }
    }

    fun setPasteGroups(groups: Set<RecipeGroup>) =
        _state.update { it.copy(pasteChooser = groups.takeIf { _ -> it.pasteChooser != null }) }

    fun dismissPaste() = _state.update { it.copy(pasteChooser = null) }

    /** Pastes the chosen groups onto every selected photo: one history step per photo the paste changes. */
    fun confirmPaste() {
        val groups = _state.value.pasteChooser ?: return
        val ids = _state.value.selectedVersions
        dismissPaste()
        if (groups.isEmpty() || ids.isEmpty()) return
        viewModelScope.launch {
            val clip = edits.currentClipboard() ?: return@launch
            edits.setPasteGroups(groups)
            writer.flush()
            val changed = edits.paste(ids, clip, groups)
            messages.send(LibraryMessage.Pasted(changed))
        }
    }

    /** New filters for the home: remembered (`meta`) for the next start, and across process death. */
    fun setFilters(filters: PhotoFilters) {
        if (filters == _state.value.filters) return
        LibraryMetrics.selected(SystemClock.elapsedRealtime())
        setQuery(_state.value.query.copy(filters = filters))
        viewModelScope.launch { library.setLastFilters(filters) }
    }

    /** Sort and search (the filters go through [setFilters]). */
    fun setQuery(query: PhotoQuery) {
        savedState[KEY_QUERY] = PhotoListCodec.encode(query)
        _state.update { it.copy(query = query) }
    }

    fun setFiltersOpen(open: Boolean) = _state.update { it.copy(filtersOpen = open) }

    /** Month headers only, or with day sub-headers (W3/D): remembered for the next start. */
    fun setGrouping(grouping: DateGrouping) {
        if (grouping == _state.value.grouping) return
        _state.update { it.copy(grouping = grouping) }
        viewModelScope.launch { library.setDateGrouping(grouping.name) }
    }

    fun setDateJumpOpen(open: Boolean) = _state.update { it.copy(dateJumpOpen = open) }

    fun setDateRangeOpen(open: Boolean) = _state.update { it.copy(dateRangeOpen = open) }

    /** Another destination: a selection ends; the search of Photos stays for when it is back. */
    fun setTab(tab: LibraryTab) {
        val before = _state.value
        if (tab == before.tab) return
        savedState[KEY_TAB] = tab.name
        val sameGrid = before.recent == (tab == LibraryTab.Recent)
        if (!sameGrid) LibraryMetrics.selected(SystemClock.elapsedRealtime())
        _state.update { it.copy(tab = tab, selected = emptySet(), photosLoaded = sameGrid && it.photosLoaded) }
    }

    /** Photos narrowed to [source] alone (a row of Folders, a folder just added). */
    fun showSource(source: SourceFilter) {
        setTab(LibraryTab.Photos)
        setSearchOpen(false)
        setFilters(PhotoFilters(sources = setOf(source)))
        _state.update { it.copy(toTop = it.toTop + 1) }
    }

    /** A folder's backup mode (FIX/V): every photo, or only the photos you edit. */
    fun setFolderBackup(sourceId: Long, everything: Boolean) {
        viewModelScope.launch { library.setBackup(sourceId, everything) }
    }

    fun setSearchOpen(open: Boolean) {
        if (!open) setQuery(_state.value.query.copy(search = ""))
        _state.update { it.copy(searchOpen = open) }
    }

    fun setSelected(ids: Set<Long>) = _state.update { it.copy(selected = ids) }

    /**
     * A folder picked in the system's picker. While paired with a sync server it first asks what the folder backs up
     * ([chooseFolderBackup]); otherwise it is added with the default, only edited photos (FIX/V).
     */
    fun addFolder(treeUri: Uri) {
        if (sync.paired) {
            _state.update { it.copy(addFolderPrompt = treeUri.toString()) }
        } else {
            add(treeUri, everything = false)
        }
    }

    /** The backup choice of the folder being added. */
    fun chooseFolderBackup(everything: Boolean) {
        val uri = _state.value.addFolderPrompt ?: return
        _state.update { it.copy(addFolderPrompt = null) }
        add(uri.toUri(), everything)
    }

    /** The backup sheet was dismissed: nothing is added. */
    fun dismissAddFolder() = _state.update { it.copy(addFolderPrompt = null) }

    private fun add(treeUri: Uri, everything: Boolean) {
        viewModelScope.launch {
            when (val result = library.addSource(treeUri, backup = everything)) {
                is AddSourceResult.Added -> showSource(SourceFilter.Folder(result.sourceId))

                is AddSourceResult.AlreadyAdded -> {
                    showSource(SourceFilter.Folder(result.sourceId))
                    messages.send(LibraryMessage.AlreadyAdded)
                }

                AddSourceResult.Unreadable -> messages.send(LibraryMessage.AddFailed)
            }
        }
    }

    fun rescan(sourceId: Long) {
        viewModelScope.launch {
            library.refresh(reindex = false)
            library.index(sourceId)
        }
    }

    /** Asks before removing a folder (and, while paired, whether its photos leave the server too). */
    fun removeSource(sourceId: Long) {
        val source = _state.value.sources.firstOrNull { it.id == sourceId } ?: return
        viewModelScope.launch {
            val paired = sync.paired
            val edited = if (paired) sync.editedInFolder(sourceId) else 0
            _state.update { it.copy(removePrompt = RemovePrompt(sourceId, source.name, paired, edited)) }
        }
    }

    fun dismissRemove() = _state.update { it.copy(removePrompt = null) }

    /** Removes the prompted folder; its photos stay on the server unless [deleteFromServer] (ADR 0018, FIX/V). */
    fun confirmRemove(deleteFromServer: Boolean) {
        val prompt = _state.value.removePrompt ?: return
        _state.update { it.copy(removePrompt = null) }
        viewModelScope.launch {
            writer.flush()
            if (prompt.server) sync.removeFolder(prompt.sourceId, deleteFromServer)
            library.removeSource(prompt.sourceId)
        }
    }

    /** [LibraryMessage.KeptByPhoneBackup] was on screen: it is not told again. */
    fun keptByPhoneBackupTold() {
        viewModelScope.launch { sync.mirrorKeptTold() }
    }

    /** "Delete from server" for the selected Server photos: asks first. */
    fun deleteFromServer() {
        val ids = _state.value.selectedRemote
        if (ids.isNotEmpty()) _state.update { it.copy(deleteServerPrompt = ids) }
    }

    fun dismissDeleteFromServer() = _state.update { it.copy(deleteServerPrompt = null) }

    fun confirmDeleteFromServer() {
        val ids = _state.value.deleteServerPrompt ?: return
        dismissDeleteFromServer()
        viewModelScope.launch {
            writer.flush()
            val count = sync.deleteFromServer(ids)
            _state.update { s -> s.copy(selected = s.selected - s.versionsOfPhotos(ids)) }
            messages.send(LibraryMessage.DeletedFromServer(count))
        }
    }

    fun rate(rating: Int) = act { ids -> library.setRating(ids, rating) }

    fun flag(flag: PickFlag) = act { ids -> library.setFlag(ids, flag) }

    /** Rates or flags one photo (the viewer). */
    fun rateOne(photoId: Long, rating: Int) = act(listOf(photoId)) { ids -> library.setRating(ids, rating) }

    // ------------------------------------------------------------------ unavailable photos (FIX/U)

    /** A tap on an unavailable photo: explains why and what to do. */
    fun explain(row: PhotoRow) {
        viewModelScope.launch {
            unavailable.info(row.id)?.let { info -> _state.update { it.copy(unavailableInfo = info) } }
        }
    }

    fun dismissUnavailable() = _state.update { it.copy(unavailableInfo = null) }

    /** A conflict copy was tapped: both versions side by side (ADR 0018 FIX/W). */
    fun openConflict(row: PhotoRow) {
        viewModelScope.launch {
            writer.flush()
            sync.conflict(row.versionId)?.let { pair ->
                _state.update { it.copy(conflictChoice = ConflictChoice(row.name, pair)) }
            }
        }
    }

    /** "Keep this one": the other version goes here and, through sync, on every device. */
    fun keepConflict(keepCopy: Boolean) {
        val choice = _state.value.conflictChoice ?: return
        _state.update { it.copy(conflictChoice = null) }
        viewModelScope.launch {
            writer.flush()
            if (!sync.keep(choice.pair, keepCopy)) messages.send(LibraryMessage.ConflictResolved)
        }
    }

    fun dismissConflict() = _state.update { it.copy(conflictChoice = null) }

    fun openSender() {
        _state.value.unavailableInfo?.let(unavailable::openApp)
        dismissUnavailable()
    }

    /** Re-checks access to [ids] now (not rate limited) and says what changed. */
    fun tryAgain(ids: List<Long>) {
        if (ids.isEmpty()) return
        dismissUnavailable()
        viewModelScope.launch {
            library.recheckAccess(ids, force = true)
            val still = library.photoList(PhotoQuery(unavailableOnly = true)).mapTo(HashSet()) { it.id }
                .count { it in ids }
            messages.send(LibraryMessage.Rechecked((ids.size - still).coerceAtLeast(0), still))
        }
    }

    /** "Remove from Reveal": asks, and says whether edits go too. */
    fun forget(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val prompt = unavailable.forgetPrompt(ids)
            _state.update { it.copy(forgetPrompt = prompt, unavailableInfo = null) }
        }
    }

    fun confirmForget() {
        val prompt = _state.value.forgetPrompt ?: return
        _state.update { it.copy(forgetPrompt = null) }
        viewModelScope.launch { doForget(prompt.ids) }
    }

    fun dismissForget() = _state.update { it.copy(forgetPrompt = null) }

    private suspend fun doForget(ids: List<Long>) {
        library.forget(ids)
        _state.update { s ->
            s.copy(selected = s.selected - s.versionsOfPhotos(ids))
        }
        messages.send(LibraryMessage.Forgotten(ids.size))
    }

    /** "Remove from library" on the selection: asks first. */
    fun removeSelected() {
        val ids = _state.value.selectedPhotoIds
        if (ids.isNotEmpty()) _state.update { it.copy(removePhotosPrompt = ids) }
    }

    fun dismissRemovePhotos() = _state.update { it.copy(removePhotosPrompt = null) }

    fun confirmRemovePhotos() {
        val ids = _state.value.removePhotosPrompt ?: return
        dismissRemovePhotos()
        viewModelScope.launch {
            library.removeFromLibrary(ids)
            _state.update { s -> s.copy(selected = s.selected - s.versionsOfPhotos(ids)) }
            messages.send(LibraryMessage.Removed(ids.size))
        }
    }

    private fun act(ids: List<Long> = _state.value.selectedPhotoIds, block: suspend (List<Long>) -> Unit) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            block(ids)
        }
    }

    /** First-frame and indexing measurements read by the instrumented test. */
    fun onGridDraw(count: Int) = LibraryMetrics.firstGridFrame(SystemClock.elapsedRealtime(), count)

    private fun PhotoFilters.folderIds(): Set<Long> =
        sources.filterIsInstance<SourceFilter.Folder>().mapTo(HashSet()) { it.sourceId }

    private fun restoreQuery(): PhotoQuery = savedState.get<String>(KEY_QUERY)?.let(PhotoListCodec::decode)
        ?.takeIf { it.scope == LibraryScope.All } ?: PhotoQuery()

    companion object {
        private const val KEY_QUERY = "query"
        private const val KEY_TAB = "tab"
        private const val KEY_FROM_APPS = "fromApps"
        private const val GRID_DEBOUNCE_MS = 250L
        private const val VOLUME_DEBOUNCE_MS = 500L
        private const val STOP_TIMEOUT = 5_000L
    }
}

/** The first emission passes at once (first grid frame), later ones are debounced (indexing batches). */
@OptIn(FlowPreview::class)
private fun <T> Flow<T>.debounceAfterFirst(ms: Long): Flow<T> {
    var first = true
    return debounce {
        if (first) {
            first = false
            0L
        } else {
            ms
        }
    }
}

/**
 * Timings of the library for the instrumented measurement (logcat tag `REVEAL_LIBRARY`): from the moment a grid is
 * asked for (screen start or a source chosen) to its first rows from Room and to its first drawn frame.
 */
object LibraryMetrics {
    private const val TAG = "REVEAL_LIBRARY"

    @Volatile
    private var since: Long = 0

    @Volatile
    var firstRowsMs: Long = -1
        private set

    @Volatile
    var firstGridFrameMs: Long = -1
        private set

    internal fun selected(now: Long) {
        since = now
    }

    internal fun firstRows(now: Long, count: Int) {
        if (firstRowsMs < 0 && count > 0) {
            firstRowsMs = now - since
            Log.i(TAG, "first rows: $count in $firstRowsMs ms")
        }
    }

    internal fun firstGridFrame(now: Long, count: Int) {
        if (firstGridFrameMs < 0 && count > 0) {
            firstGridFrameMs = now - since
            Log.i(TAG, "first grid frame: $count photos, $firstGridFrameMs ms after the grid was asked for")
        }
    }

    /** The fast scroller's track in window pixels (left, top, right, bottom), null until shown (W3/D, measurements). */
    @Volatile
    var scrollerTrack: IntArray? = null
        private set

    private val jumpTimes = java.util.concurrent.ConcurrentLinkedQueue<Long>()

    /** How long each scroller jump took, from the drag to the frame that shows it (µs, W3/D, measurements). */
    val jumpsMicros: List<Long> get() = jumpTimes.toList()

    internal fun scrollerTrack(left: Int, top: Int, right: Int, bottom: Int) {
        scrollerTrack = intArrayOf(left, top, right, bottom)
    }

    internal fun jump(micros: Long) {
        jumpTimes += micros
        while (jumpTimes.size > MAX_JUMPS) jumpTimes.poll()
    }

    private const val MAX_JUMPS = 2_000

    /** Resets for a new measurement (tests). */
    fun reset() {
        firstRowsMs = -1
        firstGridFrameMs = -1
        jumpTimes.clear()
    }
}
