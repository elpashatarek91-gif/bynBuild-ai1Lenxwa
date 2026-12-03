package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LinkCategory
import com.example.model.LinkPlatform
import com.example.model.SavedLink
import com.example.model.UiState
import com.example.security.LinkInspectionReport
import com.example.security.LinkSecurity
import com.example.ui.components.QrCodeDialog
import com.example.viewmodel.LinkBuilderFormState

enum class LenxwaTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    LINKS(R.string.nav_links, Icons.Filled.Link, Icons.Outlined.Link),
    CREATE(R.string.nav_create, Icons.Filled.AddLink, Icons.Outlined.AddLink),
    SECURITY(R.string.nav_security, Icons.Filled.Shield, Icons.Outlined.Shield)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LenxwaWorkspaceScaffold(
    allLinksState: UiState<List<SavedLink>>,
    filteredLinksState: UiState<List<SavedLink>>,
    searchQuery: String,
    selectedCategory: LinkCategory,
    formState: LinkBuilderFormState,
    inspectorInput: String,
    inspectorReport: LinkInspectionReport?,
    toastMessage: String?,
    userDisplayName: String?,
    userEmail: String?,
    userId: String,
    isGuestMode: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (LinkCategory) -> Unit,
    onStartNewWithPlatform: (LinkPlatform) -> Unit,
    onStartEditing: (SavedLink) -> Unit,
    onCancelEditing: () -> Unit,
    onSelectPlatform: (LinkPlatform) -> Unit,
    onTitleChange: (String) -> Unit,
    onRawTargetChange: (String) -> Unit,
    onExtraParamChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onToggleFormPinned: (Boolean) -> Unit,
    onUtmSourceChange: (String) -> Unit,
    onUtmMediumChange: (String) -> Unit,
    onUtmCampaignChange: (String) -> Unit,
    onAutoFillForm: () -> Unit,
    onAutoCreateInstant: (LinkPlatform?, String) -> Unit,
    onSaveClick: (onSaved: () -> Unit) -> Unit,
    onTogglePin: (SavedLink) -> Unit,
    onDeleteLink: (SavedLink) -> Unit,
    onRecordLinkUsed: (SavedLink) -> Unit,
    onInspectorInputChange: (String) -> Unit,
    onInspectClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    onClearMessage: () -> Unit,
    onSignOutOrExit: () -> Unit,
    onUpgradeToGoogleSignIn: () -> Unit = {},
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(LenxwaTab.LINKS) }
    var qrTargetLink by remember { mutableStateOf<SavedLink?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearMessage()
    }

    if (currentTab != LenxwaTab.LINKS) {
        BackHandler {
            if (currentTab == LenxwaTab.CREATE && formState.editingLinkId != null) {
                onCancelEditing()
            }
            currentTab = LenxwaTab.LINKS
        }
    }

    fun copyUrlSecurely(url: String, linkToCount: SavedLink? = null) {
        if (!LinkSecurity.isSafeToOpenExternally(url)) {
            onShowMessage("تم منع نسخ رابط غير آمن.")
            return
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Lenxwa Link", url))
        linkToCount?.let { onRecordLinkUsed(it) }
        onShowMessage(context.getString(R.string.link_copied_toast))
    }

    fun shareLinkSecurely(link: SavedLink) {
        if (!LinkSecurity.isSafeToOpenExternally(link.url)) {
            onShowMessage("تم منع مشاركة رابط غير آمن.")
            return
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, link.title)
            putExtra(Intent.EXTRA_TEXT, "${link.title}\n${link.url}")
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.share_link)))
            onRecordLinkUsed(link)
        } catch (_: ActivityNotFoundException) {
            onShowMessage("لا يوجد تطبيق متاح للمشاركة.")
        }
    }

    fun openLinkSafely(link: SavedLink) {
        if (!LinkSecurity.isSafeToOpenExternally(link.url)) {
            onShowMessage("تم حظر فتح الرابط لعدم استيفاء شروط الأمان (HTTPS).")
            return
        }
        val parsedUri = Uri.parse(link.url)
        val scheme = parsedUri.scheme?.lowercase()
        if (scheme != "https" && scheme != "mailto") {
            onShowMessage("تم حظر فتح الرابط لعدم أمان البروتوكول.")
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, parsedUri)
        try {
            context.startActivity(intent)
            onRecordLinkUsed(link)
        } catch (_: ActivityNotFoundException) {
            onShowMessage("لا يوجد تطبيق أو متصفح لفتح هذا الرابط.")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.lenxwa_logo),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        if (isGuestMode) {
                            FilledTonalButton(
                                onClick = onUpgradeToGoogleSignIn,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .testTag("topbar_upgrade_google_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.guest_mode_badge),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        LenxwaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentTab == LenxwaTab.LINKS) {
                    FloatingActionButton(
                        onClick = {
                            onCancelEditing()
                            currentTab = LenxwaTab.CREATE
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_create_link")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.create_new_link)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        LenxwaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        LenxwaTab.LINKS -> {
                            LinksHomeScreen(
                                allLinksState = allLinksState,
                                filteredLinksState = filteredLinksState,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                onSearchQueryChange = onSearchQueryChange,
                                onSelectCategory = onSelectCategory,
                                onAutoCreateInstant = onAutoCreateInstant,
                                onQuickCreate = { platform ->
                                    onStartNewWithPlatform(platform)
                                    currentTab = LenxwaTab.CREATE
                                },
                                onCopyLink = { link -> copyUrlSecurely(link.url, link) },
                                onShareLink = ::shareLinkSecurely,
                                onShowQr = { link -> qrTargetLink = link },
                                onOpenLink = ::openLinkSafely,
                                onEditLink = { link ->
                                    onStartEditing(link)
                                    currentTab = LenxwaTab.CREATE
                                },
                                onTogglePin = onTogglePin,
                                onDeleteLink = onDeleteLink
                            )
                        }

                        LenxwaTab.CREATE -> {
                            CreateLinkScreen(
                                formState = formState,
                                onSelectPlatform = onSelectPlatform,
                                onTitleChange = onTitleChange,
                                onRawTargetChange = onRawTargetChange,
                                onExtraParamChange = onExtraParamChange,
                                onNoteChange = onNoteChange,
                                onTogglePinned = onToggleFormPinned,
                                onUtmSourceChange = onUtmSourceChange,
                                onUtmMediumChange = onUtmMediumChange,
                                onUtmCampaignChange = onUtmCampaignChange,
                                onAutoFillForm = onAutoFillForm,
                                onSaveClick = {
                                    onSaveClick {
                                        currentTab = LenxwaTab.LINKS
                                    }
                                },
                                onCancelEdit = {
                                    onCancelEditing()
                                    currentTab = LenxwaTab.LINKS
                                }
                            )
                        }

                        LenxwaTab.SECURITY -> {
                            SecurityScreen(
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                userId = userId,
                                inspectorInput = inspectorInput,
                                inspectorReport = inspectorReport,
                                onInspectorInputChange = onInspectorInputChange,
                                onInspectClick = onInspectClick,
                                onCopyCleanUrl = { cleanUrl -> copyUrlSecurely(cleanUrl) },
                                onSignOutClick = onSignOutOrExit,
                                isGuestMode = isGuestMode,
                                onUpgradeToGoogleSignIn = onUpgradeToGoogleSignIn
                            )
                        }
                    }
                }
            }
        }
    }

    qrTargetLink?.let { target ->
        QrCodeDialog(
            link = target,
            onCopy = { link -> copyUrlSecurely(link.url, link) },
            onDismiss = { qrTargetLink = null }
        )
    }
}
