package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AdminTab
import com.example.model.AppLanguage
import com.example.model.ImportedAttendanceRow
import com.example.ui.components.LanguageTogglePill
import com.example.ui.strings.portalStrings
import com.example.viewmodel.PortalSnapshot
import com.example.viewmodel.PortalViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPortalScaffold(
  viewModel: PortalViewModel,
  snapshot: PortalSnapshot,
  activeTab: AdminTab,
  selectedMonth: String,
  attWorkerId: String?,
  payWorkerId: String?,
  importedPreview: List<ImportedAttendanceRow>,
  actionMessage: String?,
  language: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  onLogout: () -> Unit
) {
  val strings = portalStrings(language)
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val showSnackbar: (String) -> Unit = { msg ->
    scope.launch { snackbarHostState.showSnackbar(msg) }
  }

  LaunchedEffect(actionMessage) {
    if (!actionMessage.isNullOrBlank()) {
      snackbarHostState.showSnackbar(actionMessage)
      viewModel.clearActionMessage()
    }
  }

  BackHandler(enabled = activeTab != AdminTab.DASHBOARD) {
    viewModel.selectTab(AdminTab.DASHBOARD)
  }

  val navItems = listOf(
    Triple(AdminTab.DASHBOARD, strings.tabDashboard, Icons.Default.Dashboard),
    Triple(AdminTab.WORKERS, strings.tabWorkers, Icons.Default.Groups),
    Triple(AdminTab.ATTENDANCE, strings.tabAttendance, Icons.Default.FactCheck),
    Triple(AdminTab.WAGES, strings.tabWages, Icons.Default.ReceiptLong),
    Triple(AdminTab.CLIP_SYNC, strings.tabClipSync, Icons.Default.Sync),
    Triple(AdminTab.SETTINGS, strings.tabSettings, Icons.Default.Settings)
  )

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 700.dp

    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      topBar = {
        TopAppBar(
          title = {
            Text(
              text = strings.appTitle,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          },
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.primary
          ),
          actions = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(end = 4.dp)
            ) {
              LanguageTogglePill(language = language, onLanguageChange = onLanguageChange)
              IconButton(
                onClick = onLogout,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("admin_logout_btn")
              ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = strings.logout)
              }
            }
          }
        )
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar {
            navItems.forEach { (tab, label, icon) ->
              NavigationBarItem(
                selected = activeTab == tab,
                onClick = { viewModel.selectTab(tab) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
              )
            }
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
            navItems.forEach { (tab, label, icon) ->
              NavigationRailItem(
                selected = activeTab == tab,
                onClick = { viewModel.selectTab(tab) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, maxLines = 1) },
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
              )
            }
          }
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
          contentAlignment = Alignment.TopCenter
        ) {
          Box(
            modifier = Modifier
              .widthIn(max = 900.dp)
              .fillMaxSize()
          ) {
            when (activeTab) {
              AdminTab.DASHBOARD -> AdminDashboardTab(
                snapshot = snapshot,
                selectedMonth = selectedMonth,
                strings = strings,
                onNavigateTab = { viewModel.selectTab(it) },
                onShowMessage = showSnackbar
              )
              AdminTab.WORKERS -> AdminWorkersTab(
                snapshot = snapshot,
                strings = strings,
                onSaveWorker = viewModel::saveWorker,
                onDeleteWorker = viewModel::deleteWorker,
                onShowMessage = showSnackbar
              )
              AdminTab.ATTENDANCE -> AdminAttendanceTab(
                snapshot = snapshot,
                selectedMonth = selectedMonth,
                attWorkerId = attWorkerId,
                importedPreview = importedPreview,
                strings = strings,
                onSelectMonth = viewModel::setMonth,
                onSelectAttWorker = viewModel::setAttWorkerId,
                onSaveManualAttendance = { wId, date, status, inT, outT, ot ->
                  viewModel.saveManualAttendance(wId, date, status, inT, outT, ot, strings.attendanceSavedMsg)
                },
                onDeleteAttendance = viewModel::deleteAttendance,
                onParseTimesheetFile = { stream, name ->
                  viewModel.parseTimesheetFile(stream, name, snapshot.workers)
                },
                onSaveAllMatched = { viewModel.saveAllMatchedAttendance(strings.attendanceSavedMsg) },
                onClearImportPreview = viewModel::clearImportPreview,
                onShowMessage = showSnackbar
              )
              AdminTab.WAGES -> AdminWagesTab(
                snapshot = snapshot,
                selectedMonth = selectedMonth,
                payWorkerId = payWorkerId,
                strings = strings,
                onSelectMonth = viewModel::setMonth,
                onSelectPayWorker = viewModel::setPayWorkerId,
                onSaveElRecord = viewModel::saveElRecord,
                onSaveAllowanceOverride = viewModel::saveAllowanceOverride,
                onSaveSlipEdit = viewModel::saveSlipEditForWorker,
                onShowMessage = showSnackbar
              )
              AdminTab.CLIP_SYNC -> AdminClipSyncTab(
                snapshot = snapshot,
                selectedMonth = selectedMonth,
                strings = strings,
                onSelectMonth = viewModel::setMonth,
                buildJson = viewModel::buildClipJsonPayload,
                buildConsoleScript = viewModel::buildClipConsoleScript,
                buildCsv = viewModel::buildClipCsv,
                onShowMessage = showSnackbar
              )
              AdminTab.SETTINGS -> AdminSettingsTab(
                snapshot = snapshot,
                language = language,
                strings = strings,
                onLanguageChange = onLanguageChange,
                onUpdateAdminPassword = viewModel::updateAdminPassword,
                onUpdateContractorDefaults = viewModel::updateContractorDefaults,
                onSaveAllowanceRule = viewModel::saveAllowanceRule,
                onDeleteAllowanceRule = viewModel::deleteAllowanceRule,
                onShowMessage = showSnackbar
              )
            }
          }
        }
      }
    }
  }
}
