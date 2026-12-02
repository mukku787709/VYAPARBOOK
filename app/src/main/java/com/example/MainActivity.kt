package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.model.UiState
import com.example.data.repository.VyaparRepository
import com.example.ui.VyaparViewModel
import com.example.ui.screens.AppTab
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GstEwayScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.KhataScreen
import com.example.ui.screens.StaffPayrollScreen
import com.example.ui.theme.VyaparKhataTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      VyaparKhataTheme {
        AppContent()
      }
    }
  }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
  var currentUser by remember { mutableStateOf(auth.currentUser) }
  DisposableEffect(auth) {
    val listener = FirebaseAuth.AuthStateListener { fbAuth ->
      currentUser = fbAuth.currentUser
    }
    auth.addAuthStateListener(listener)
    onDispose { auth.removeAuthStateListener(listener) }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      onAuthSuccess = { currentUser = Firebase.auth.currentUser },
    )
  } else {
    val uid = user.uid
    key(uid) {
      MainAppShell(
        currentUserId = uid,
        userEmail = user.email,
      )
    }
  }
}

private data class NavItem(
  val tab: AppTab,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
  currentUserId: String,
  userEmail: String?,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember { CredentialManager.create(context) }

  val vm: VyaparViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        VyaparViewModel(VyaparRepository(db), currentUserId)
      }
    },
  )

  val profileState by vm.profileState.collectAsStateWithLifecycle()
  val inventoryState by vm.inventoryState.collectAsStateWithLifecycle()
  val staffState by vm.staffState.collectAsStateWithLifecycle()
  val attendanceState by vm.attendanceState.collectAsStateWithLifecycle()
  val khataPartiesState by vm.khataPartiesState.collectAsStateWithLifecycle()
  val khataEntriesState by vm.khataEntriesState.collectAsStateWithLifecycle()
  val ewayBillsState by vm.ewayBillsState.collectAsStateWithLifecycle()
  val selectedDateKey by vm.selectedDateKey.collectAsStateWithLifecycle()
  val selectedMonthKey by vm.selectedMonthKey.collectAsStateWithLifecycle()
  val ewayDraft by vm.ewayDraft.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(vm) {
    vm.toastMessages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  var currentTab by remember { mutableStateOf(AppTab.HOME) }

  val navItems = remember {
    listOf(
      NavItem(AppTab.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
      NavItem(AppTab.STOCK, "Stock", Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_stock"),
      NavItem(AppTab.STAFF, "Staff", Icons.Filled.Badge, Icons.Outlined.Badge, "nav_staff"),
      NavItem(AppTab.KHATA, "Khata", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_khata"),
      NavItem(AppTab.GST_EWAY, "GST/E-Way", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_gst_eway"),
    )
  }

  val profile = (profileState as? UiState.Success)?.data
  val businessName = profile?.businessName?.ifBlank { "VyaparKhata" } ?: "VyaparKhata"
  val inventoryItems = (inventoryState as? UiState.Success)?.data.orEmpty()

  val topBarTitle = when (currentTab) {
    AppTab.HOME -> "VyaparKhata"
    AppTab.STOCK -> "Inventory & Stock"
    AppTab.STAFF -> "Attendance & Payroll"
    AppTab.KHATA -> "Khata Book Ledger"
    AppTab.GST_EWAY -> "GST & E-Way Bill"
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      topBar = {
        TopAppBar(
          title = {
            Text(
              text = topBarTitle,
              style = MaterialTheme.typography.titleLarge,
            )
          },
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
        )
      },
      bottomBar = {
        if (!useNavRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            navItems.forEach { item ->
              val selected = currentTab == item.tab
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = item.tab },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(item.label, maxLines = 1) },
                modifier = Modifier.testTag(item.tag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            navItems.forEach { item ->
              val selected = currentTab == item.tab
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = item.tab },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.tag),
              )
            }
          }
        }

        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            when (currentTab) {
              AppTab.HOME -> DashboardScreen(
                profileState = profileState,
                inventoryState = inventoryState,
                staffState = staffState,
                attendanceState = attendanceState,
                khataState = khataPartiesState,
                ewayState = ewayBillsState,
                userEmail = userEmail,
                onNavigateTab = { currentTab = it },
                onSaveProfile = vm::saveProfile,
                onSignOut = { signOut(credentialManager, scope) },
              )

              AppTab.STOCK -> InventoryScreen(
                businessName = businessName,
                inventoryState = inventoryState,
                onSaveItem = vm::saveInventoryItem,
                onAdjustQuantity = vm::adjustStockQuantity,
                onDeleteItem = vm::deleteInventoryItem,
              )

              AppTab.STAFF -> StaffPayrollScreen(
                businessName = businessName,
                staffState = staffState,
                attendanceState = attendanceState,
                selectedDateKey = selectedDateKey,
                selectedMonthKey = selectedMonthKey,
                onShiftDate = vm::shiftSelectedDate,
                onTodayDate = vm::setTodayDate,
                onShiftMonth = vm::shiftSelectedMonth,
                onMarkAttendance = vm::markAttendance,
                onSaveStaff = vm::saveStaffMember,
                onDeleteStaff = vm::deleteStaffMember,
              )

              AppTab.KHATA -> KhataScreen(
                businessName = businessName,
                partiesState = khataPartiesState,
                entriesState = khataEntriesState,
                onSaveParty = vm::saveKhataParty,
                onDeleteParty = vm::deleteKhataParty,
                onAddEntry = vm::addKhataEntry,
                onDeleteEntry = vm::deleteKhataEntry,
              )

              AppTab.GST_EWAY -> GstEwayScreen(
                profile = profile,
                inventoryItems = inventoryItems,
                ewayBillsState = ewayBillsState,
                ewayDraft = ewayDraft,
                onPrepareEWayFromGst = { breakdown ->
                  vm.prepareEWayFromGst(breakdown)
                },
                onClearDraft = vm::clearEWayDraft,
                onCreateEWayBill = vm::createEWayBill,
                onUpdateStatus = vm::updateEWayBillStatus,
                onDeleteBill = vm::deleteEWayBill,
              )
            }
          }
        }
      }
    }
  }
}
