package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LinkRepository
import com.example.model.LinkCategory
import com.example.model.LinkPlatform
import com.example.model.SavedLink
import com.example.model.UiState
import com.example.security.LinkAutoGenerator
import com.example.security.LinkBuildResult
import com.example.security.LinkInspectionReport
import com.example.security.LinkSecurity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LinkBuilderFormState(
    val editingLinkId: String? = null,
    val platform: LinkPlatform = LinkPlatform.TELEGRAM_CHANNEL,
    val title: String = "",
    val rawTarget: String = "",
    val extraParam: String = "",
    val note: String = "",
    val pinned: Boolean = false,
    val utmSource: String = "",
    val utmMedium: String = "",
    val utmCampaign: String = "",
    val isSaving: Boolean = false,
    val formError: String? = null,
) {
    val livePreview: LinkBuildResult
        get() = LinkSecurity.buildAndValidateLink(
            platform = platform,
            rawInput = rawTarget,
            extraParam = extraParam,
            utmSource = utmSource,
            utmMedium = utmMedium,
            utmCampaign = utmCampaign
        )
}

class LinksViewModel(
    private val repository: LinkRepository,
    private val currentUserId: String,
) : ViewModel() {

    val linksState: StateFlow<UiState<List<SavedLink>>> = repository.observeLinks(currentUserId)
        .map<List<SavedLink>, UiState<List<SavedLink>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.localizedMessage ?: "تعذّر تحميل الروابط من السحابة."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(LinkCategory.ALL)
    val selectedCategory: StateFlow<LinkCategory> = _selectedCategory.asStateFlow()

    val filteredLinksState: StateFlow<UiState<List<SavedLink>>> = combine(
        linksState,
        _searchQuery,
        _selectedCategory
    ) { state, query, category ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = state.data.filter { item ->
                    val matchesCategory = category == LinkCategory.ALL ||
                        item.resolvedPlatform.category == category
                    val matchesQuery = q.isEmpty() ||
                        item.title.lowercase().contains(q) ||
                        item.url.lowercase().contains(q) ||
                        item.handleOrTarget.lowercase().contains(q) ||
                        item.resolvedPlatform.arabicName.lowercase().contains(q)
                    matchesCategory && matchesQuery
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    private val _formState = MutableStateFlow(LinkBuilderFormState())
    val formState: StateFlow<LinkBuilderFormState> = _formState.asStateFlow()

    private val _inspectorInput = MutableStateFlow("")
    val inspectorInput: StateFlow<String> = _inspectorInput.asStateFlow()

    private val _inspectorReport = MutableStateFlow<LinkInspectionReport?>(null)
    val inspectorReport: StateFlow<LinkInspectionReport?> = _inspectorReport.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: LinkCategory) {
        _selectedCategory.value = category
    }

    fun selectPlatform(platform: LinkPlatform) {
        _formState.update {
            it.copy(
                platform = platform,
                extraParam = if (it.platform == platform) it.extraParam else "",
                formError = null
            )
        }
    }

    fun startNewWithPlatform(platform: LinkPlatform) {
        _formState.value = LinkBuilderFormState(platform = platform)
    }

    fun startEditing(link: SavedLink) {
        _formState.value = LinkBuilderFormState(
            editingLinkId = link.id,
            platform = link.resolvedPlatform,
            title = link.title,
            rawTarget = if (link.resolvedPlatform == LinkPlatform.CUSTOM_HTTPS) link.url else link.handleOrTarget,
            extraParam = "",
            note = link.note,
            pinned = link.pinned
        )
    }

    fun cancelEditing() {
        _formState.value = LinkBuilderFormState()
    }

    fun updateTitle(value: String) {
        _formState.update { it.copy(title = value.take(80), formError = null) }
    }

    fun updateRawTarget(value: String) {
        _formState.update { it.copy(rawTarget = value.take(300), formError = null) }
    }

    fun updateExtraParam(value: String) {
        _formState.update { it.copy(extraParam = value.take(240), formError = null) }
    }

    fun updateNote(value: String) {
        _formState.update { it.copy(note = value.take(240), formError = null) }
    }

    fun toggleFormPinned(pinned: Boolean) {
        _formState.update { it.copy(pinned = pinned) }
    }

    fun updateUtmSource(value: String) {
        _formState.update { it.copy(utmSource = value.take(40), formError = null) }
    }

    fun updateUtmMedium(value: String) {
        _formState.update { it.copy(utmMedium = value.take(40), formError = null) }
    }

    fun updateUtmCampaign(value: String) {
        _formState.update { it.copy(utmCampaign = value.take(40), formError = null) }
    }

    fun autoFillForm(targetPlatform: LinkPlatform? = null) {
        val current = _formState.value
        val draft = LinkAutoGenerator.generateDraft(
            platform = targetPlatform ?: current.platform,
            topicOrTitle = current.title
        )
        _formState.update {
            it.copy(
                platform = draft.platform,
                title = it.title.trim().ifEmpty { draft.title },
                rawTarget = draft.rawTarget,
                extraParam = draft.extraParam,
                note = it.note.trim().ifEmpty { draft.note },
                formError = null
            )
        }
    }

    fun autoCreateAndSaveLink(
        platform: LinkPlatform? = null,
        topicOrTitle: String = "",
    ) {
        val draft = LinkAutoGenerator.generateDraft(
            platform = platform,
            topicOrTitle = topicOrTitle
        )
        val buildResult = LinkSecurity.buildAndValidateLink(
            platform = draft.platform,
            rawInput = draft.rawTarget,
            extraParam = draft.extraParam
        )
        if (buildResult !is LinkBuildResult.Valid || !LinkSecurity.isSafeToOpenExternally(buildResult.url)) {
            _toastMessage.value = "تعذّر توليد رابط آمن."
            return
        }

        val safeTarget = buildResult.normalizedTarget.take(300).ifEmpty { buildResult.url.take(300) }
        viewModelScope.launch {
            _formState.update { it.copy(isSaving = true, formError = null) }
            val result = repository.createLink(
                title = draft.title.take(80),
                platform = draft.platform,
                url = buildResult.url,
                handleOrTarget = safeTarget,
                note = draft.note.take(240),
                pinned = false
            )
            _formState.update { it.copy(isSaving = false) }
            result.onSuccess {
                _toastMessage.value = "تم إنشاء الرابط تلقائياً وتأمينه (${draft.platform.shortBadge})"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "تعذّر حفظ الرابط التلقائي."
            }
        }
    }

    fun saveLink(onSaved: () -> Unit) {
        val initial = _formState.value
        val current = if (initial.rawTarget.isBlank()) {
            val draft = LinkAutoGenerator.generateDraft(
                platform = initial.platform,
                topicOrTitle = initial.title
            )
            initial.copy(
                title = initial.title.trim().ifEmpty { draft.title },
                rawTarget = draft.rawTarget,
                extraParam = initial.extraParam.ifBlank { draft.extraParam },
                note = initial.note.trim().ifEmpty { draft.note }
            )
        } else {
            initial
        }

        val buildResult = current.livePreview
        if (buildResult is LinkBuildResult.Invalid) {
            _formState.update { it.copy(formError = buildResult.reason) }
            return
        }
        val valid = buildResult as LinkBuildResult.Valid
        if (!LinkSecurity.isSafeToOpenExternally(valid.url)) {
            _formState.update { it.copy(formError = "الرابط الناتج غير مستوفٍ لشروط الأمان.") }
            return
        }
        val resolvedTitle = current.title.trim().ifEmpty {
            "${current.platform.shortBadge} • ${valid.normalizedTarget}".take(80)
        }
        val safeNote = current.note.trim().take(240)
        val safeTarget = valid.normalizedTarget.take(300).ifEmpty { valid.url.take(300) }

        viewModelScope.launch {
            _formState.update { it.copy(isSaving = true, formError = null) }
            val result = if (current.editingLinkId == null) {
                repository.createLink(
                    title = resolvedTitle,
                    platform = current.platform,
                    url = valid.url,
                    handleOrTarget = safeTarget,
                    note = safeNote,
                    pinned = current.pinned
                )
            } else {
                repository.updateLink(
                    linkId = current.editingLinkId,
                    title = resolvedTitle,
                    platform = current.platform,
                    url = valid.url,
                    handleOrTarget = safeTarget,
                    note = safeNote,
                    pinned = current.pinned
                )
            }
            result.onSuccess {
                val msg = if (current.editingLinkId == null) {
                    "تم إنشاء الرابط وحفظه بأمان"
                } else {
                    "تم تحديث الرابط بنجاح"
                }
                _formState.value = LinkBuilderFormState()
                _toastMessage.value = msg
                onSaved()
            }.onFailure { err ->
                _formState.update {
                    it.copy(
                        isSaving = false,
                        formError = err.localizedMessage ?: "تعذّر حفظ الرابط، تحقق من الاتصال."
                    )
                }
            }
        }
    }

    fun togglePinned(link: SavedLink) {
        viewModelScope.launch {
            repository.togglePinned(link.id, !link.pinned)
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "تعذّر تحديث التثبيت."
                }
        }
    }

    fun recordLinkUsed(link: SavedLink) {
        if (link.id.isBlank()) return
        viewModelScope.launch {
            repository.incrementClickCount(link.id)
        }
    }

    fun deleteLink(link: SavedLink) {
        viewModelScope.launch {
            repository.deleteLink(link.id)
                .onSuccess {
                    _toastMessage.value = "تم حذف الرابط"
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "تعذّر حذف الرابط."
                }
        }
    }

    fun updateInspectorInput(value: String) {
        _inspectorInput.value = value.take(1000)
    }

    fun runUrlInspection() {
        _inspectorReport.value = LinkSecurity.inspectAnyUrl(_inspectorInput.value)
    }

    fun inspectSpecificUrl(url: String) {
        _inspectorInput.value = url
        _inspectorReport.value = LinkSecurity.inspectAnyUrl(url)
    }

    fun showMessage(message: String) {
        _toastMessage.value = message
    }

    fun clearMessage() {
        _toastMessage.value = null
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
