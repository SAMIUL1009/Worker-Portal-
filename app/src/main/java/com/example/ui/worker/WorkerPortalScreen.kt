package com.example.ui.worker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.WageCalculator
import com.example.domain.WageSlipPdfGenerator
import com.example.model.AppLanguage
import com.example.model.Worker
import com.example.ui.components.FileExportHelper
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.format2
import com.example.ui.strings.portalStrings
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PresentGreen
import com.example.ui.theme.TealSecondary
import com.example.viewmodel.PortalSnapshot
import kotlinx.coroutines.launch

/**
 * Worker Panel strictly shows monthly summary stats, Download PDF (A4 Portrait), Print,
 * and My Attendance table (Date, Status, In Time, Out Time, OT Hours).
 * Allowance Breakdown and View Wage Slip preview toggle are intentionally hidden here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerPortalScreen(
  worker: Worker,
  snapshot: PortalSnapshot,
  selectedMonth: String,
  language: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  onSelectMonth: (String) -> Unit,
  onLogout: () -> Unit
) {
  val context = LocalContext.current
  val strings = portalStrings(language)
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  BackHandler { onLogout() }

  val elRecord = snapshot.elRecords.firstOrNull {
    it.workerId == worker.workerId && it.month == selectedMonth
  }
  val slipEdit = snapshot.slipEdits.firstOrNull {
    it.workerId == worker.workerId && it.month == selectedMonth
  }
  val calc = remember(worker, selectedMonth, snapshot) {
    WageCalculator.calculate(
      worker = worker,
      month = selectedMonth,
      attendance = snapshot.attendance,
      elRecord = elRecord,
      slipEdit = slipEdit,
      rules = snapshot.allowanceRules,
      overrides = snapshot.allowanceOverrides,
      profile = snapshot.profile
    )
  }

  val myEntries = remember(snapshot.attendance, worker.workerId, selectedMonth) {
    snapshot.attendance.filter { it.workerId == worker.workerId && it.month == selectedMonth }
  }

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(worker.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              text = "ID: ${worker.workerId}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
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
                .testTag("worker_logout_btn")
            ) {
              Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = strings.logout)
            }
          }
        }
      )
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter
    ) {
      LazyColumn(
        modifier = Modifier
          .widthIn(max = 780.dp)
          .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              MonthSelectorBar(
                month = selectedMonth,
                label = strings.monthLabel,
                onMonthChange = onSelectMonth
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Button(
                  onClick = {
                    val pdfFile = WageSlipPdfGenerator.generatePdfFile(context, calc)
                    FileExportHelper.sharePdf(context, pdfFile)
                    scope.launch {
                      snackbarHostState.showSnackbar("${strings.pdfGeneratedMsg}: ${pdfFile.name}")
                    }
                  },
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("worker_download_pdf_btn")
                ) {
                  Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(strings.downloadPdfBtn, maxLines = 1)
                }
                OutlinedButton(
                  onClick = { WageSlipPdfGenerator.printWageSlip(context, calc) },
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("worker_print_btn")
                ) {
                  Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(strings.printBtn, maxLines = 1)
                }
              }
            }
          }
        }

        // Monthly Summary Stats (NO Allowance Breakdown, NO View Wage Slip preview toggle)
        item {
          Text(strings.monthlySummaryTitle, style = MaterialTheme.typography.titleMedium)
        }
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            StatCard(
              title = strings.paidDaysLabel,
              value = format2(calc.paidDays),
              icon = Icons.Default.CalendarToday,
              accentColor = NavyPrimary,
              modifier = Modifier.weight(1f).testTag("worker_stat_paid_days")
            )
            StatCard(
              title = strings.otHoursLabel,
              value = format2(calc.otHours),
              icon = Icons.Default.Schedule,
              accentColor = AmberTertiary,
              modifier = Modifier.weight(1f).testTag("worker_stat_ot")
            )
          }
        }
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            StatCard(
              title = strings.grossWagesLabel,
              value = "₹${format2(calc.grossWages)}",
              icon = Icons.Default.AccountBalanceWallet,
              accentColor = TealSecondary,
              modifier = Modifier.weight(1f).testTag("worker_stat_gross")
            )
            StatCard(
              title = strings.netPaymentLabel,
              value = "₹${format2(calc.netPayment)}",
              icon = Icons.Default.Payments,
              accentColor = PresentGreen,
              modifier = Modifier.weight(1f).testTag("worker_stat_net")
            )
          }
        }

        // My Attendance Table
        item {
          Text(
            text = "${strings.myAttendanceTitle} (${myEntries.size})",
            style = MaterialTheme.typography.titleMedium
          )
        }

        if (myEntries.isEmpty()) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
              Text(
                text = strings.noAttendanceFound,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp)
              )
            }
          }
        } else {
          items(myEntries, key = { it.id.ifBlank { "${it.workerId}_${it.date}" } }) { entry ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = entry.date,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.Bold
                  )
                  Text(
                    text = "${strings.inTimeLabel}: ${entry.inTime.ifBlank { "-" }}  •  ${strings.outTimeLabel}: ${entry.outTime.ifBlank { "-" }}  •  OT: ${format2(entry.otHours)}h",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                StatusBadge(entry.status)
              }
            }
          }
        }
      }
    }
  }
}
