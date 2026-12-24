package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.PortalRepository
import com.example.model.AppLanguage
import com.example.model.PortalRole
import com.example.model.UiState
import com.example.ui.admin.AdminPortalScaffold
import com.example.ui.auth.GoogleAuthScreen
import com.example.ui.auth.PortalRoleLoginScreen
import com.example.ui.auth.signOutGoogle
import com.example.ui.strings.portalStrings
import com.example.ui.theme.WorkerPortalTheme
import com.example.ui.worker.WorkerPortalScreen
import com.example.viewmodel.PortalSnapshot
import com.example.viewmodel.PortalViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      WorkerPortalTheme {
        AppContent()
      }
    }
  }
}

@Composable
fun AppContent() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var language by remember { mutableStateOf(PortalViewModel.loadLanguagePref(context)) }
  val onLanguageChange: (AppLanguage) -> Unit = { newLang ->
    language = newLang
    PortalViewModel.saveLanguagePref(context, newLang)
  }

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
    GoogleAuthScreen(
      language = language,
      onLanguageChange = onLanguageChange,
      onAuthSuccess = { currentUser = Firebase.auth.currentUser }
    )
  } else {
    val uid = user.uid
    key(uid) {
      val viewModel: PortalViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY]) {
              "APPLICATION_KEY missing from CreationExtras"
            }
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            PortalViewModel(
              repository = PortalRepository(db),
              currentUserId = uid,
              displayName = user.displayName ?: "Site Admin",
              email = user.email
            )
          }
        }
      )

      PortalSessionHost(
        viewModel = viewModel,
        userEmail = user.email,
        language = language,
        onLanguageChange = onLanguageChange,
        onSwitchGoogleAccount = {
          viewModel.logoutPortalRole()
          signOutGoogle(credentialManager, scope) {
            currentUser = Firebase.auth.currentUser
          }
        }
      )
    }
  }
}

@Composable
private fun PortalSessionHost(
  viewModel: PortalViewModel,
  userEmail: String?,
  language: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  onSwitchGoogleAccount: () -> Unit
) {
  val context = LocalContext.current
  val strings = portalStrings(language)
  val portalState by viewModel.portalState.collectAsStateWithLifecycle()
  val workerViewState by viewModel.workerViewState.collectAsStateWithLifecycle()
  val role by viewModel.role.collectAsStateWithLifecycle()
  val loginError by viewModel.loginError.collectAsStateWithLifecycle()
  val isLoggingIn by viewModel.isLoggingIn.collectAsStateWithLifecycle()
  val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
  val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
  val attWorkerId by viewModel.attWorkerId.collectAsStateWithLifecycle()
  val payWorkerId by viewModel.payWorkerId.collectAsStateWithLifecycle()
  val importedPreview by viewModel.importedPreview.collectAsStateWithLifecycle()
  val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

  when (role) {
    PortalRole.NONE -> {
      val ownSnapshot = (portalState as? UiState.Success)?.data
      PortalRoleLoginScreen(
        language = language,
        onLanguageChange = onLanguageChange,
        userEmail = userEmail,
        ownPortalCode = ownSnapshot?.profile?.portalCode.orEmpty(),
        hasOwnWorkers = ownSnapshot?.workers?.isNotEmpty() == true,
        isLoggingIn = isLoggingIn,
        loginError = loginError,
        onClearError = viewModel::clearLoginError,
        onWorkerLogin = { portalCode, wId, pw ->
          viewModel.loginAsWorker(
            context = context,
            portalCode = portalCode,
            workerId = wId,
            password = pw,
            invalidPortalCodeMsg = strings.invalidPortalCodeError,
            portalCodeRequiredMsg = strings.portalCodeRequiredError,
            invalidWorkerMsg = strings.invalidWorkerCredentials
          )
        },
        onAdminLogin = { user, pw ->
          viewModel.loginAsAdmin(user, pw, strings.accountInactiveError, strings.invalidAdminCredentials)
        },
        onSwitchGoogleAccount = onSwitchGoogleAccount
      )
    }

    PortalRole.ADMIN -> {
      when (val state = portalState) {
        is UiState.Loading -> {
          Scaffold { innerPadding ->
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
              contentAlignment = Alignment.Center
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                CircularProgressIndicator()
                Text(strings.loadingCloudData, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }

        is UiState.Error -> {
          Scaffold { innerPadding ->
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
              contentAlignment = Alignment.Center
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Text(
                  text = state.message,
                  color = MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = viewModel::logoutPortalRole) {
                  Text(strings.logout)
                }
              }
            }
          }
        }

        is UiState.Success -> {
          AdminPortalScaffold(
            viewModel = viewModel,
            snapshot = state.data,
            activeTab = activeTab,
            selectedMonth = selectedMonth,
            attWorkerId = attWorkerId,
            payWorkerId = payWorkerId,
            importedPreview = importedPreview,
            actionMessage = actionMessage,
            language = language,
            onLanguageChange = onLanguageChange,
            onLogout = viewModel::logoutPortalRole
          )
        }
      }
    }

    PortalRole.WORKER -> {
      when (val wState = workerViewState) {
        is UiState.Loading -> {
          Scaffold { innerPadding ->
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
              contentAlignment = Alignment.Center
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                CircularProgressIndicator()
                Text(strings.loadingCloudData, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }

        is UiState.Error -> {
          Scaffold { innerPadding ->
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
              contentAlignment = Alignment.Center
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Text(
                  text = wState.message,
                  color = MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = viewModel::logoutPortalRole) {
                  Text(strings.logout)
                }
              }
            }
          }
        }

        is UiState.Success -> {
          val viewData = wState.data
          if (viewData == null) {
            Scaffold { innerPadding ->
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(innerPadding)
                  .padding(24.dp),
                contentAlignment = Alignment.Center
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  Text(strings.loadingCloudData, style = MaterialTheme.typography.bodyMedium)
                  Button(onClick = viewModel::logoutPortalRole) {
                    Text(strings.logout)
                  }
                }
              }
            }
          } else {
            val worker = remember(viewData) { viewData.toWorker() }
            val workerSnapshot = remember(viewData) {
              PortalSnapshot(
                profile = viewData.toProfile(),
                workers = listOf(worker),
                attendance = viewData.attendance,
                elRecords = viewData.elRecords,
                slipEdits = viewData.slipEdits,
                allowanceRules = viewData.allowanceRules,
                allowanceOverrides = viewData.allowanceOverrides
              )
            }
            WorkerPortalScreen(
              worker = worker,
              snapshot = workerSnapshot,
              selectedMonth = selectedMonth,
              language = language,
              onLanguageChange = onLanguageChange,
              onSelectMonth = viewModel::setMonth,
              onLogout = viewModel::logoutPortalRole
            )
          }
        }
      }
    }
  }
}
