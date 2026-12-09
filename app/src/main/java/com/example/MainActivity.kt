package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.BusinessType
import com.example.data.model.UiState
import com.example.data.remote.signOutUser
import com.example.data.repository.BizLedgerRepository
import com.example.ui.components.BusinessHeaderSwitcher
import com.example.ui.screens.AddOrEditBusinessDialog
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GoogleCloudAuthScreen
import com.example.ui.screens.ParlourAppointmentsScreen
import com.example.ui.screens.ParlourBookingsScreen
import com.example.ui.screens.ParlourStudentsScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.VendorsScreen
import com.example.ui.screens.WorkspaceSelectorScreen
import com.example.ui.screens.WorkspaceSettingsScreen
import com.example.ui.theme.BizLedgerTheme
import com.example.ui.theme.WorkspaceThemeMode
import com.example.ui.viewmodel.AppStage
import com.example.ui.viewmodel.BizLedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppRootContent()
        }
    }
}

@Composable
private fun AppRootContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        BizLedgerTheme(workspaceMode = WorkspaceThemeMode.INTERIOR) {
            GoogleCloudAuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedBizLedgerApp(
                currentUserId = uid,
                googleEmail = user.email.orEmpty()
            )
        }
    }
}

private data class NavTabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun AuthenticatedBizLedgerApp(
    currentUserId: String,
    googleEmail: String
) {
    val viewModel: BizLedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                BizLedgerViewModel(BizLedgerRepository(app), currentUserId)
            }
        }
    )

    val appStage by viewModel.appStage.collectAsStateWithLifecycle()
    val userProfileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val businessesUi by viewModel.businessesState.collectAsStateWithLifecycle()
    val selectedBusiness by viewModel.selectedBusiness.collectAsStateWithLifecycle()
    val clientsUi by viewModel.clientsState.collectAsStateWithLifecycle()
    val vendorsUi by viewModel.vendorsState.collectAsStateWithLifecycle()
    val vendorProjectsUi by viewModel.vendorProjectsState.collectAsStateWithLifecycle()
    val paymentsUi by viewModel.paymentsState.collectAsStateWithLifecycle()
    val bookingsUi by viewModel.parlourBookingsState.collectAsStateWithLifecycle()
    val appointmentsUi by viewModel.parlourAppointmentsState.collectAsStateWithLifecycle()
    val studentsUi by viewModel.parlourStudentsState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val themeMode = when (selectedBusiness?.businessType) {
        BusinessType.PARLOUR -> WorkspaceThemeMode.PARLOUR
        BusinessType.CUSTOM -> WorkspaceThemeMode.CUSTOM
        else -> WorkspaceThemeMode.INTERIOR
    }

    val businesses = (businessesUi as? UiState.Success)?.data ?: emptyList()
    val profile = (userProfileUi as? UiState.Success)?.data

    BizLedgerTheme(workspaceMode = themeMode) {
        when (appStage) {
            AppStage.WORKSPACE_SELECTOR -> {
                WorkspaceSelectorScreen(
                    businesses = businesses,
                    isLoading = businessesUi is UiState.Loading,
                    onSelectBusiness = { bizId -> viewModel.selectWorkspaceFromWelcome(bizId) },
                    onAddBusiness = { name, type, addr, phone, email, tagline ->
                        viewModel.addBusiness(name, type, addr, phone, email, tagline, selectImmediately = true)
                    }
                )
            }

            AppStage.PIN_GATE -> {
                if (userProfileUi is UiState.Loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    PinLockScreen(
                        selectedBusiness = selectedBusiness,
                        profile = profile,
                        defaultEmail = googleEmail.ifBlank { "psahani423@gmail.com" },
                        isBusy = isBusy,
                        onBackToSelector = { viewModel.openWorkspaceSelector() },
                        onSetupFirstTimePin = { phone, email, pin, onErr ->
                            viewModel.setupFirstTimePin(phone, email, pin, onErr)
                        },
                        onVerifyPin = { prof, phone, pin, onErr ->
                            viewModel.verifyMobileAndPin(prof, phone, pin, onErr)
                        },
                        onResetPin = { prof, phone, email, newPin, onOk, onErr ->
                            viewModel.resetPinWithRecoveryEmail(prof, phone, email, newPin, onOk, onErr)
                        }
                    )
                }
            }

            AppStage.MAIN_APP -> {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }

                val isParlour = selectedBusiness?.businessType == BusinessType.PARLOUR
                var selectedTab by remember(isParlour) { mutableIntStateOf(0) }
                var selectedVendorId by remember(selectedBusiness?.id) { mutableStateOf<String?>(null) }
                var showSettingsScreen by remember { mutableStateOf(false) }
                var showAddBusinessDialog by remember { mutableStateOf(false) }
                var fabTrigger by remember { mutableStateOf(false) }

                val tabs = remember(isParlour) {
                    if (isParlour) {
                        listOf(
                            NavTabItem("Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "tab_dashboard"),
                            NavTabItem("Bookings", Icons.Filled.Spa, Icons.Outlined.Spa, "tab_bookings"),
                            NavTabItem("Schedule", Icons.Filled.EventAvailable, Icons.Outlined.EventAvailable, "tab_appointments"),
                            NavTabItem("Students", Icons.Filled.School, Icons.Outlined.School, "tab_students"),
                            NavTabItem("Payments", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "tab_payments")
                        )
                    } else {
                        listOf(
                            NavTabItem("Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "tab_dashboard"),
                            NavTabItem("Clients", Icons.Filled.People, Icons.Outlined.People, "tab_clients"),
                            NavTabItem("Payments", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "tab_payments"),
                            NavTabItem("Vendors", Icons.Filled.Handyman, Icons.Outlined.Handyman, "tab_vendors")
                        )
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavRail && !showSettingsScreen) {
                            NavigationRail(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .windowInsetsPadding(WindowInsets.statusBars)
                            ) {
                                tabs.forEachIndexed { index, item ->
                                    val selected = selectedTab == index
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            selectedTab = index
                                            if (index != 3) selectedVendorId = null
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            topBar = {
                                if (!showSettingsScreen) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 2.dp
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .windowInsetsPadding(WindowInsets.statusBars)
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            BusinessHeaderSwitcher(
                                                currentBusiness = selectedBusiness,
                                                businesses = businesses,
                                                onSelectBusiness = { bizId ->
                                                    selectedVendorId = null
                                                    viewModel.switchBusiness(bizId)
                                                },
                                                onAddNewBusiness = { showAddBusinessDialog = true },
                                                onOpenSettings = { showSettingsScreen = true },
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { showSettingsScreen = true },
                                                modifier = Modifier.testTag("top_settings_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Settings,
                                                    contentDescription = "Settings & Cloud Backup"
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            bottomBar = {
                                if (!useNavRail && !showSettingsScreen) {
                                    NavigationBar(
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        tabs.forEachIndexed { index, item ->
                                            val selected = selectedTab == index
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    selectedTab = index
                                                    if (index != 3) selectedVendorId = null
                                                },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                        contentDescription = item.label
                                                    )
                                                },
                                                label = { Text(item.label, maxLines = 1, softWrap = false) },
                                                modifier = Modifier.testTag(item.testTag)
                                            )
                                        }
                                    }
                                }
                            },
                            floatingActionButton = {
                                if (!showSettingsScreen && selectedTab != 0) {
                                    val fabDesc = when {
                                        isParlour && selectedTab == 1 -> "Add Booking"
                                        isParlour && selectedTab == 2 -> "Schedule Appointment"
                                        isParlour && selectedTab == 3 -> "Enroll Student"
                                        isParlour && selectedTab == 4 -> "Record Payment"
                                        !isParlour && selectedTab == 1 -> "Add Client"
                                        !isParlour && selectedTab == 2 -> "Record Payment"
                                        else -> if (selectedVendorId != null) "Add Client Work" else "Add Vendor"
                                    }
                                    FloatingActionButton(
                                        onClick = { fabTrigger = true },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag("main_fab")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = fabDesc)
                                    }
                                }
                            }
                        ) { innerPadding ->
                            val contentModifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .then(
                                    if (showSettingsScreen) Modifier.windowInsetsPadding(WindowInsets.statusBars)
                                    else Modifier
                                )

                            if (showSettingsScreen) {
                                WorkspaceSettingsScreen(
                                    business = selectedBusiness,
                                    profile = profile,
                                    googleEmail = googleEmail,
                                    onBack = { showSettingsScreen = false },
                                    onUpdateBusiness = { id, name, type, addr, phone, email, tag, done ->
                                        viewModel.updateBusiness(id, name, type, addr, phone, email, tag, done)
                                    },
                                    onUpdateSecurity = { phone, email, newPin, done ->
                                        viewModel.updateSecuritySettings(phone, email, newPin, done)
                                    },
                                    onOpenWorkspaceSelector = {
                                        showSettingsScreen = false
                                        viewModel.openWorkspaceSelector()
                                    },
                                    onLockNow = {
                                        showSettingsScreen = false
                                        viewModel.lockWorkspace()
                                    },
                                    onSignOut = {
                                        showSettingsScreen = false
                                        signOutUser(credentialManager, scope)
                                    },
                                    modifier = contentModifier
                                )
                            } else {
                                val clients = (clientsUi as? UiState.Success)?.data ?: emptyList()
                                val vendors = (vendorsUi as? UiState.Success)?.data ?: emptyList()
                                val vendorProjects = (vendorProjectsUi as? UiState.Success)?.data ?: emptyList()
                                val payments = (paymentsUi as? UiState.Success)?.data ?: emptyList()
                                val bookings = (bookingsUi as? UiState.Success)?.data ?: emptyList()
                                val appointments = (appointmentsUi as? UiState.Success)?.data ?: emptyList()
                                val students = (studentsUi as? UiState.Success)?.data ?: emptyList()

                                if (isParlour) {
                                    when (selectedTab) {
                                        0 -> DashboardScreen(
                                            business = selectedBusiness,
                                            metrics = metrics,
                                            onYearSelected = viewModel::setSelectedYear,
                                            onMonthSelected = viewModel::setSelectedMonth,
                                            modifier = contentModifier
                                        )
                                        1 -> ParlourBookingsScreen(
                                            business = selectedBusiness,
                                            bookings = bookings,
                                            onSaveBooking = viewModel::saveParlourBooking,
                                            onAddExtraService = viewModel::addExtraServiceToBooking,
                                            onUpdateStatus = viewModel::updateBookingStatus,
                                            onDeleteBooking = viewModel::deleteParlourBookingCascade,
                                            onQuickAddPayment = viewModel::addPayment,
                                            showAddDialogTrigger = fabTrigger,
                                            onConsumeAddDialogTrigger = { fabTrigger = false },
                                            modifier = contentModifier
                                        )
                                        2 -> ParlourAppointmentsScreen(
                                            business = selectedBusiness,
                                            appointments = appointments,
                                            onSaveAppointment = viewModel::saveParlourAppointment,
                                            onAddExtraService = viewModel::addExtraServiceToAppointment,
                                            onUpdateStatus = viewModel::updateAppointmentStatus,
                                            onDeleteAppointment = viewModel::deleteParlourAppointmentCascade,
                                            onQuickAddPayment = viewModel::addPayment,
                                            showAddDialogTrigger = fabTrigger,
                                            onConsumeAddDialogTrigger = { fabTrigger = false },
                                            modifier = contentModifier
                                        )
                                        3 -> ParlourStudentsScreen(
                                            business = selectedBusiness,
                                            students = students,
                                            onSaveStudent = viewModel::saveParlourStudent,
                                            onAddExtraCourseFee = viewModel::addExtraCourseFeeToStudent,
                                            onUpdateStatus = viewModel::updateStudentStatus,
                                            onDeleteStudent = viewModel::deleteParlourStudentCascade,
                                            onQuickAddPayment = viewModel::addPayment,
                                            showAddDialogTrigger = fabTrigger,
                                            onConsumeAddDialogTrigger = { fabTrigger = false },
                                            modifier = contentModifier
                                        )
                                        else -> PaymentsScreen(
                                            business = selectedBusiness,
                                            payments = payments,
                                            clients = clients,
                                            vendors = vendors,
                                            vendorProjects = vendorProjects,
                                            bookings = bookings,
                                            appointments = appointments,
                                            students = students,
                                            onAddPayment = viewModel::addPayment,
                                            onUpdatePayment = viewModel::updatePayment,
                                            onDeletePayment = viewModel::deletePayment,
                                            showAddDialogTrigger = fabTrigger,
                                            onConsumeAddDialogTrigger = { fabTrigger = false },
                                            modifier = contentModifier
                                        )
                                    }
                                } else {
                                    when (selectedTab) {
                                        0 -> DashboardScreen(
                                            business = selectedBusiness,
                                            metrics = metrics,
                                            onYearSelected = viewModel::setSelectedYear,
                                            onMonthSelected = viewModel::setSelectedMonth,
                                            modifier = contentModifier
                                        )
                                        1 -> ClientsScreen(
                                            business = selectedBusiness,
                                            clients = clients,
                                            onSaveClient = viewModel::saveClient,
                                            onAddExtraWork = viewModel::addExtraWorkToClient,
                                            onUpdateStatus = viewModel::updateClientStatus,
                                            onDeleteClient = viewModel::deleteClientCascade,
                                            onQuickAddPayment = viewModel::addPayment,
                                            showAddDialogTrigger = fabTrigger,
                                            onConsumeAddDialogTrigger = { fabTrigger = false },
                                            modifier = contentModifier
                                        )
                                        2 -> PaymentsScreen(
                                            business = selectedBusiness,
                                            payments = payments,
                                            clients = clients,
                                            vendors = vendors,
                                            vendorProjects = vendorProjects,
                                            bookings = bookings,
                                            appointments = appointments,
                                            students = students,
                                            onAddPayment = viewModel::addPayment,
                                            onUpdatePayment = viewModel::updatePayment,
                                            onDeletePayment = viewModel::deletePayment,
                                            showAddDialogTrigger = fabTrigger,
                                            onConsumeAddDialogTrigger = { fabTrigger = false },
                                            modifier = contentModifier
                                        )
                                        else -> VendorsScreen(
                                            business = selectedBusiness,
                                            vendors = vendors,
                                            vendorProjects = vendorProjects,
                                            clients = clients,
                                            selectedVendorId = selectedVendorId,
                                            onSelectVendor = { selectedVendorId = it },
                                            onSaveVendor = viewModel::saveVendor,
                                            onDeleteVendor = viewModel::deleteVendorCascade,
                                            onSaveVendorProject = viewModel::saveVendorProject,
                                            onUpdateProjectStatus = viewModel::updateVendorProjectStatus,
                                            onDeleteVendorProject = viewModel::deleteVendorProjectCascade,
                                            onQuickPayVendor = viewModel::addPayment,
                                            showAddDialogTrigger = fabTrigger,
                                            onConsumeAddDialogTrigger = { fabTrigger = false },
                                            modifier = contentModifier
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showAddBusinessDialog) {
                    AddOrEditBusinessDialog(
                        initialBusiness = null,
                        onDismiss = { showAddBusinessDialog = false },
                        onSave = { name, type, addr, phone, email, tagline ->
                            viewModel.addBusiness(name, type, addr, phone, email, tagline, selectImmediately = true) {
                                showAddBusinessDialog = false
                            }
                        }
                    )
                }
            }
        }
    }
}
