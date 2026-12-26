package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppLanguage
import com.example.core.signOutUser
import com.example.prefectqr.PrefectQrRepository
import com.example.prefectqr.PrefectQrViewModel
import com.example.prefectqr.pqrStringsFor
import com.example.prefectqr.ui.PqrLangButton
import com.example.prefectqr.ui.PrefectQrAuthScreen
import com.example.prefectqr.ui.PrefectQrCardsScreen
import com.example.prefectqr.ui.PrefectQrDashboardScreen
import com.example.prefectqr.ui.PrefectQrDirectoryScreen
import com.example.prefectqr.ui.PrefectQrScannerScreen
import com.example.prefectqr.ui.PrefectQrSettingsScreen
import com.example.prefectqr.ui.SchoolSetupForm
import com.example.ui.theme.CanvasOffWhite
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.UniGuildTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class PqrNavTab(
    val key: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val label: (com.example.prefectqr.PqrStrings) -> String,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrefectQrRoot()
        }
    }
}

@Composable
private fun PrefectQrRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var preAuthLang by remember { mutableStateOf(AppLanguage.SI) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        UniGuildTheme(language = preAuthLang) {
            PrefectQrAuthScreen(
                language = preAuthLang,
                onLanguageChange = { preAuthLang = it },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            )
        }
    } else {
        key(user.uid) {
            PrefectQrShell(userUid = user.uid, initialLanguage = preAuthLang)
        }
    }
}

@Composable
private fun PrefectQrShell(userUid: String, initialLanguage: AppLanguage) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: PrefectQrViewModel = viewModel(
        key = "pqr_$userUid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                PrefectQrViewModel(
                    repository = PrefectQrRepository(FirebaseFirestore.getInstance(dbId)),
                    initialLanguage = initialLanguage,
                )
            }
        },
    )

    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    UniGuildTheme(language = state.language) {
        val s = pqrStringsFor(state.language)

        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize().background(CanvasOffWhite), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = EmeraldPrimary)
            }
            return@UniGuildTheme
        }

        // First-time School Setup Gate
        if (state.school == null) {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CanvasOffWhite)
                        .padding(inner)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 500.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.setupTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                            PqrLangButton(state.language, viewModel::setLanguage)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(s.setupSubtitle, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                        Spacer(modifier = Modifier.height(14.dp))
                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = PureWhite)) {
                            Box(modifier = Modifier.padding(18.dp)) {
                                SchoolSetupForm(existing = null, s = s, onSave = viewModel::saveSchool)
                            }
                        }
                    }
                }
            }
            return@UniGuildTheme
        }

        var currentTab by remember { mutableIntStateOf(0) }
        var triggerAddLeader by remember { mutableStateOf(false) }

        BackHandler(enabled = currentTab != 0) { currentTab = 0 }

        val tabs = remember {
            listOf(
                PqrNavTab("dash", Icons.Rounded.Home, Icons.Outlined.Home) { it.navHome },
                PqrNavTab("dir", Icons.Rounded.Groups, Icons.Outlined.Groups) { it.navDirectory },
                PqrNavTab("cards", Icons.Rounded.Badge, Icons.Outlined.Badge) { it.navCards },
                PqrNavTab("scan", Icons.Rounded.QrCodeScanner, Icons.Outlined.QrCodeScanner) { it.navScan },
                PqrNavTab("settings", Icons.Rounded.Settings, Icons.Outlined.Settings) { it.navSettings },
            )
        }

        val renderContent: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod.fillMaxSize()) {
                when (currentTab) {
                    0 -> PrefectQrDashboardScreen(
                        state = state,
                        onLanguageChange = viewModel::setLanguage,
                        onQuickAddLeader = {
                            triggerAddLeader = true
                            currentTab = 1
                        },
                        onExportAllPdf = { viewModel.exportAllA4(context, openPrint = false) },
                        onPrintA4 = { viewModel.exportAllA4(context, openPrint = true) },
                        onDownloadPng = { viewModel.exportPng(context, it) },
                    )

                    1 -> PrefectQrDirectoryScreen(
                        state = state,
                        openAddImmediately = triggerAddLeader,
                        onConsumeAddTrigger = { triggerAddLeader = false },
                        onSaveLeader = viewModel::saveLeader,
                        onRegenerateQr = viewModel::regenerateQr,
                        onSetStatus = viewModel::setLeaderStatus,
                        onExportPng = { viewModel.exportPng(context, it) },
                        onExportPdf = { viewModel.exportPdf(context, it) },
                    )

                    2 -> PrefectQrCardsScreen(
                        state = state,
                        onExportPng = { viewModel.exportPng(context, it) },
                        onExportPdf = { viewModel.exportPdf(context, it) },
                        onExportAllA4Pdf = { viewModel.exportAllA4(context, openPrint = false) },
                        onPrintA4 = { viewModel.exportAllA4(context, openPrint = true) },
                    )

                    3 -> PrefectQrScannerScreen(
                        state = state,
                        onVerifyToken = viewModel::verifyQr,
                    )

                    4 -> PrefectQrSettingsScreen(
                        state = state,
                        onLanguageChange = viewModel::setLanguage,
                        onSaveSchool = viewModel::saveSchool,
                        onSignOut = { signOutUser(credentialManager, scope) },
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp
            if (useRail) {
                Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }, contentWindowInsets = WindowInsets.safeDrawing) { inner ->
                    Row(modifier = Modifier.fillMaxSize().padding(inner)) {
                        NavigationRail(containerColor = PureWhite) {
                            tabs.forEachIndexed { idx, tab ->
                                val selected = currentTab == idx
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = idx },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label(s)) },
                                    label = { Text(tab.label(s)) },
                                    modifier = Modifier.testTag("pqr_rail_${tab.key}"),
                                )
                            }
                        }
                        renderContent(Modifier.weight(1f))
                    }
                }
            } else {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        NavigationBar(containerColor = PureWhite) {
                            tabs.forEachIndexed { idx, tab ->
                                val selected = currentTab == idx
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = idx },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label(s)) },
                                    label = { Text(tab.label(s), maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = EmeraldPrimary,
                                        selectedTextColor = EmeraldPrimary,
                                        indicatorColor = EmeraldSoft,
                                        unselectedIconColor = InkSecondary,
                                        unselectedTextColor = InkSecondary,
                                    ),
                                    modifier = Modifier.testTag("pqr_tab_${tab.key}"),
                                )
                            }
                        }
                    },
                ) { inner ->
                    renderContent(Modifier.padding(inner))
                }
            }
        }
    }
}
