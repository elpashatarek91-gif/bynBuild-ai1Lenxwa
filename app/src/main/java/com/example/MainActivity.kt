package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.LinkRepository
import com.example.model.LinkCategory
import com.example.model.LinkPlatform
import com.example.model.SavedLink
import com.example.model.UiState
import com.example.security.LinkAutoGenerator
import com.example.security.LinkBuildResult
import com.example.security.LinkInspectionReport
import com.example.security.LinkSecurity
import com.example.ui.screens.LenxwaWorkspaceScaffold
import com.example.ui.theme.LenxwaTheme
import com.example.viewmodel.LinkBuilderFormState
import com.example.viewmodel.LinksViewModel
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LenxwaTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by rememberSaveable { mutableStateOf(false) }
    var guestLinks by remember { mutableStateOf<List<SavedLink>>(emptyList()) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            currentUser = user
            if (user != null) {
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            val uid = user.uid
            key(uid) {
                LenxwaAuthenticatedShell(
                    currentUserId = uid,
                    userDisplayName = user.displayName,
                    userEmail = user.email,
                    pendingGuestLinks = guestLinks,
                    onPendingLinksMigrated = { guestLinks = emptyList() }
                )
            }
        }

        isGuestMode -> {
            LenxwaGuestShell(
                guestLinks = guestLinks,
                onGuestLinksChange = { guestLinks = it },
                onExitGuestMode = {
                    guestLinks = emptyList()
                    isGuestMode = false
                },
                onGoogleSignInSuccess = {
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                }
            )
        }

        else -> {
            AuthScreen(
                onAuthSuccess = {
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                },
                onQuickGuestEnter = {
                    isGuestMode = true
                }
            )
        }
    }
}

@Composable
private fun LenxwaAuthenticatedShell(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    pendingGuestLinks: List<SavedLink>,
    onPendingLinksMigrated: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val repository = remember(currentUserId, context) {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        LinkRepository(FirebaseFirestore.getInstance(databaseId))
    }

    val viewModel: LinksViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LinksViewModel(LinkRepository(db), currentUserId)
            }
        }
    )

    // Migrate any temporary guest-session links safely into the user's Firestore account
    LaunchedEffect(currentUserId, pendingGuestLinks.size) {
        if (pendingGuestLinks.isNotEmpty()) {
            var migratedCount = 0
            pendingGuestLinks.forEach { link ->
                if (LinkSecurity.isSafeToOpenExternally(link.url)) {
                    val res = repository.createLink(
                        title = link.title,
                        platform = link.resolvedPlatform,
                        url = link.url,
                        handleOrTarget = link.handleOrTarget,
                        note = link.note,
                        pinned = link.pinned
                    )
                    if (res.isSuccess) migratedCount++
                }
            }
            onPendingLinksMigrated()
            if (migratedCount > 0) {
                viewModel.showMessage("تم حفظ $migratedCount روابط من الجلسة المؤقتة في حسابك السحابي")
            }
        }
    }

    val allLinksState by viewModel.linksState.collectAsStateWithLifecycle()
    val filteredLinksState by viewModel.filteredLinksState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val inspectorInput by viewModel.inspectorInput.collectAsStateWithLifecycle()
    val inspectorReport by viewModel.inspectorReport.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    LenxwaWorkspaceScaffold(
        allLinksState = allLinksState,
        filteredLinksState = filteredLinksState,
        searchQuery = searchQuery,
        selectedCategory = selectedCategory,
        formState = formState,
        inspectorInput = inspectorInput,
        inspectorReport = inspectorReport,
        toastMessage = toastMessage,
        userDisplayName = userDisplayName,
        userEmail = userEmail,
        userId = currentUserId,
        isGuestMode = false,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectCategory = viewModel::selectCategory,
        onStartNewWithPlatform = viewModel::startNewWithPlatform,
        onStartEditing = viewModel::startEditing,
        onCancelEditing = viewModel::cancelEditing,
        onSelectPlatform = viewModel::selectPlatform,
        onTitleChange = viewModel::updateTitle,
        onRawTargetChange = viewModel::updateRawTarget,
        onExtraParamChange = viewModel::updateExtraParam,
        onNoteChange = viewModel::updateNote,
        onToggleFormPinned = viewModel::toggleFormPinned,
        onUtmSourceChange = viewModel::updateUtmSource,
        onUtmMediumChange = viewModel::updateUtmMedium,
        onUtmCampaignChange = viewModel::updateUtmCampaign,
        onAutoFillForm = { viewModel.autoFillForm() },
        onAutoCreateInstant = { platform, topic -> viewModel.autoCreateAndSaveLink(platform, topic) },
        onSaveClick = { onSaved -> viewModel.saveLink(onSaved) },
        onTogglePin = viewModel::togglePinned,
        onDeleteLink = viewModel::deleteLink,
        onRecordLinkUsed = viewModel::recordLinkUsed,
        onInspectorInputChange = viewModel::updateInspectorInput,
        onInspectClick = viewModel::runUrlInspection,
        onShowMessage = viewModel::showMessage,
        onClearMessage = viewModel::clearMessage,
        onSignOutOrExit = { signOut(credentialManager, scope) }
    )
}

@Composable
private fun LenxwaGuestShell(
    guestLinks: List<SavedLink>,
    onGuestLinksChange: (List<SavedLink>) -> Unit,
    onExitGuestMode: () -> Unit,
    onGoogleSignInSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(LinkCategory.ALL) }
    var formState by remember { mutableStateOf(LinkBuilderFormState()) }
    var inspectorInput by remember { mutableStateOf("") }
    var inspectorReport by remember { mutableStateOf<LinkInspectionReport?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    val sortedLinks = remember(guestLinks) {
        guestLinks.sortedWith(
            compareByDescending<SavedLink> { it.pinned }
                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
        )
    }

    val filteredLinks = remember(sortedLinks, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        sortedLinks.filter { item ->
            val matchesCategory = selectedCategory == LinkCategory.ALL ||
                item.resolvedPlatform.category == selectedCategory
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.url.lowercase().contains(q) ||
                item.handleOrTarget.lowercase().contains(q) ||
                item.resolvedPlatform.arabicName.lowercase().contains(q)
            matchesCategory && matchesQuery
        }
    }

    fun triggerGoogleUpgrade() {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onGoogleSignInSuccess,
            onAuthError = { msg -> toastMessage = msg },
            scope = scope,
            onAuthCancelled = { toastMessage = "تم إلغاء تسجيل الدخول بـ Google" }
        )
    }

    LenxwaWorkspaceScaffold(
        allLinksState = UiState.Success(sortedLinks),
        filteredLinksState = UiState.Success(filteredLinks),
        searchQuery = searchQuery,
        selectedCategory = selectedCategory,
        formState = formState,
        inspectorInput = inspectorInput,
        inspectorReport = inspectorReport,
        toastMessage = toastMessage,
        userDisplayName = null,
        userEmail = null,
        userId = "guest",
        isGuestMode = true,
        onSearchQueryChange = { searchQuery = it },
        onSelectCategory = { selectedCategory = it },
        onStartNewWithPlatform = { platform ->
            formState = LinkBuilderFormState(platform = platform)
        },
        onStartEditing = { link ->
            formState = LinkBuilderFormState(
                editingLinkId = link.id,
                platform = link.resolvedPlatform,
                title = link.title,
                rawTarget = if (link.resolvedPlatform == LinkPlatform.CUSTOM_HTTPS) link.url else link.handleOrTarget,
                extraParam = "",
                note = link.note,
                pinned = link.pinned
            )
        },
        onCancelEditing = { formState = LinkBuilderFormState() },
        onSelectPlatform = { platform ->
            formState = formState.copy(
                platform = platform,
                extraParam = if (formState.platform == platform) formState.extraParam else "",
                formError = null
            )
        },
        onTitleChange = { formState = formState.copy(title = it.take(80), formError = null) },
        onRawTargetChange = { formState = formState.copy(rawTarget = it.take(300), formError = null) },
        onExtraParamChange = { formState = formState.copy(extraParam = it.take(240), formError = null) },
        onNoteChange = { formState = formState.copy(note = it.take(240), formError = null) },
        onToggleFormPinned = { formState = formState.copy(pinned = it) },
        onUtmSourceChange = { formState = formState.copy(utmSource = it.take(40), formError = null) },
        onUtmMediumChange = { formState = formState.copy(utmMedium = it.take(40), formError = null) },
        onUtmCampaignChange = { formState = formState.copy(utmCampaign = it.take(40), formError = null) },
        onAutoFillForm = {
            val draft = LinkAutoGenerator.generateDraft(
                platform = formState.platform,
                topicOrTitle = formState.title
            )
            formState = formState.copy(
                title = formState.title.trim().ifEmpty { draft.title },
                rawTarget = draft.rawTarget,
                extraParam = draft.extraParam,
                note = formState.note.trim().ifEmpty { draft.note },
                formError = null
            )
        },
        onAutoCreateInstant = { platform, topic ->
            val draft = LinkAutoGenerator.generateDraft(platform = platform, topicOrTitle = topic)
            val built = LinkSecurity.buildAndValidateLink(
                platform = draft.platform,
                rawInput = draft.rawTarget,
                extraParam = draft.extraParam
            )
            if (built is LinkBuildResult.Valid && LinkSecurity.isSafeToOpenExternally(built.url)) {
                val now = Timestamp.now()
                val safeTarget = built.normalizedTarget.take(300).ifEmpty { built.url.take(300) }
                val newLink = SavedLink(
                    id = "guest_${UUID.randomUUID()}",
                    userId = "guest",
                    title = draft.title.take(80),
                    platform = draft.platform.name,
                    url = built.url,
                    handleOrTarget = safeTarget,
                    note = draft.note.take(240),
                    pinned = false,
                    clickCount = 0L,
                    createdAt = now,
                    updatedAt = now
                )
                onGuestLinksChange(listOf(newLink) + guestLinks)
                toastMessage = "تم إنشاء الرابط تلقائياً وتأمينه (${draft.platform.shortBadge})"
            } else {
                toastMessage = "تعذّر توليد رابط آمن."
            }
        },
        onSaveClick = { onSaved ->
            val effectiveForm = if (formState.rawTarget.isBlank()) {
                val draft = LinkAutoGenerator.generateDraft(
                    platform = formState.platform,
                    topicOrTitle = formState.title
                )
                formState.copy(
                    title = formState.title.trim().ifEmpty { draft.title },
                    rawTarget = draft.rawTarget,
                    extraParam = formState.extraParam.ifBlank { draft.extraParam },
                    note = formState.note.trim().ifEmpty { draft.note }
                )
            } else {
                formState
            }
            val preview = effectiveForm.livePreview
            if (preview is LinkBuildResult.Invalid) {
                formState = effectiveForm.copy(formError = preview.reason)
            } else {
                val valid = preview as LinkBuildResult.Valid
                if (!LinkSecurity.isSafeToOpenExternally(valid.url)) {
                    formState = effectiveForm.copy(formError = "الرابط غير مستوفٍ لشروط الأمان.")
                } else {
                    val resolvedTitle = effectiveForm.title.trim().ifEmpty {
                        "${effectiveForm.platform.shortBadge} • ${valid.normalizedTarget}".take(80)
                    }
                    val safeNote = effectiveForm.note.trim().take(240)
                    val safeTarget = valid.normalizedTarget.take(300).ifEmpty { valid.url.take(300) }
                    val now = Timestamp.now()
                    val editingId = effectiveForm.editingLinkId
                    if (editingId == null) {
                        val newLink = SavedLink(
                            id = "guest_${UUID.randomUUID()}",
                            userId = "guest",
                            title = resolvedTitle,
                            platform = effectiveForm.platform.name,
                            url = valid.url,
                            handleOrTarget = safeTarget,
                            note = safeNote,
                            pinned = effectiveForm.pinned,
                            clickCount = 0L,
                            createdAt = now,
                            updatedAt = now
                        )
                        onGuestLinksChange(listOf(newLink) + guestLinks)
                        toastMessage = "تم إنشاء الرابط مؤقتاً في جلستك"
                    } else {
                        onGuestLinksChange(
                            guestLinks.map { existing ->
                                if (existing.id == editingId) {
                                    existing.copy(
                                        title = resolvedTitle,
                                        platform = effectiveForm.platform.name,
                                        url = valid.url,
                                        handleOrTarget = safeTarget,
                                        note = safeNote,
                                        pinned = effectiveForm.pinned,
                                        updatedAt = now
                                    )
                                } else existing
                            }
                        )
                        toastMessage = "تم تحديث الرابط المؤقت"
                    }
                    formState = LinkBuilderFormState()
                    onSaved()
                }
            }
        },
        onTogglePin = { link ->
            onGuestLinksChange(
                guestLinks.map { if (it.id == link.id) it.copy(pinned = !it.pinned) else it }
            )
        },
        onDeleteLink = { link ->
            onGuestLinksChange(guestLinks.filterNot { it.id == link.id })
            toastMessage = "تم حذف الرابط"
        },
        onRecordLinkUsed = { link ->
            onGuestLinksChange(
                guestLinks.map { if (it.id == link.id) it.copy(clickCount = it.clickCount + 1L) else it }
            )
        },
        onInspectorInputChange = { inspectorInput = it.take(1000) },
        onInspectClick = { inspectorReport = LinkSecurity.inspectAnyUrl(inspectorInput) },
        onShowMessage = { toastMessage = it },
        onClearMessage = { toastMessage = null },
        onSignOutOrExit = onExitGuestMode,
        onUpgradeToGoogleSignIn = ::triggerGoogleUpgrade
    )
}
