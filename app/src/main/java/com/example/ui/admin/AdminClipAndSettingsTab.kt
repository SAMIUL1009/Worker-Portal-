package com.example.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.AttendanceEntry
import com.example.model.Worker
import com.example.ui.components.FileExportHelper
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.WorkerSelectorDropdown
import com.example.ui.components.format2
import com.example.ui.strings.PortalStrings
import com.example.ui.theme.MonoFontFamily
import com.example.viewmodel.PortalSnapshot
import java.nio.charset.StandardCharsets

@Composable
fun AdminClipSyncTab(
  snapshot: PortalSnapshot,
  selectedMonth: String,
  strings: PortalStrings,
  onSelectMonth: (String) -> Unit,
  buildJson: (List<AttendanceEntry>, List<Worker>) -> String,
  buildConsoleScript: (List<AttendanceEntry>, List<Worker>) -> String,
  buildCsv: (List<AttendanceEntry>, List<Worker>) -> String,
  onShowMessage: (String) -> Unit
) {
  val context = LocalContext.current
  var filterWorker by remember { mutableStateOf<Worker?>(null) }

  val filteredEntries = remember(snapshot.attendance, selectedMonth, filterWorker) {
    snapshot.attendance.filter {
      it.month == selectedMonth && (filterWorker == null || it.workerId == filterWorker!!.workerId)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(strings.clipFilterTitle, style = MaterialTheme.typography.titleMedium)

          MonthSelectorBar(
            month = selectedMonth,
            label = strings.monthLabel,
            onMonthChange = onSelectMonth
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            WorkerSelectorDropdown(
              label = "${strings.selectWorker} (Optional)",
              workers = snapshot.workers,
              selectedWorker = filterWorker,
              onSelect = { filterWorker = it },
              tagPrefix = "clip",
              modifier = Modifier.weight(1f)
            )
            if (filterWorker != null) {
              OutlinedButton(onClick = { filterWorker = null }) {
                Text("All")
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            FilledTonalButton(
              onClick = {
                copyText(context, "CLIP JSON", buildJson(filteredEntries, snapshot.workers))
                onShowMessage(strings.copiedToClipboard)
              },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("clip_copy_json_btn")
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.copyJsonBtn, maxLines = 1)
            }
            FilledTonalButton(
              onClick = {
                copyText(context, "CLIP Console Script", buildConsoleScript(filteredEntries, snapshot.workers))
                onShowMessage(strings.copiedToClipboard)
              },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("clip_copy_script_btn")
            ) {
              Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.copyConsoleScriptBtn, maxLines = 1)
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = {
                val csv = buildCsv(filteredEntries, snapshot.workers)
                FileExportHelper.shareBytesFile(
                  context = context,
                  fileName = "CLIP_Attendance_${selectedMonth}.csv",
                  mimeType = "text/csv",
                  bytes = csv.toByteArray(StandardCharsets.UTF_8)
                )
              },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("clip_export_csv_btn")
            ) {
              Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.exportCsvBtn, maxLines = 1)
            }
            Button(
              onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://clip.utclconnect.com"))
                context.startActivity(intent)
              },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("clip_open_portal_btn")
            ) {
              Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.openClipPortalBtn, maxLines = 1)
            }
          }
        }
      }
    }

    item {
      Text("Records (${filteredEntries.size})", style = MaterialTheme.typography.titleMedium)
    }

    items(filteredEntries, key = { it.id.ifBlank { "${it.workerId}_${it.date}" } }) { entry ->
      val name = snapshot.workers.firstOrNull { it.workerId == entry.workerId }?.name ?: entry.workerId
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("$name (${entry.workerId})", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "${entry.date}  •  ${entry.inTime.ifBlank { "-" }} - ${entry.outTime.ifBlank { "-" }}  •  OT: ${format2(entry.otHours)}h",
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

@Composable
fun AdminSettingsTab(
  snapshot: PortalSnapshot,
  language: AppLanguage,
  strings: PortalStrings,
  onLanguageChange: (AppLanguage) -> Unit,
  onUpdateAdminPassword: (String) -> Unit,
  onUpdateContractorDefaults: (String, String, String, String) -> Unit,
  onSaveAllowanceRule: (ruleId: String?, name: String, ruleType: String, value: Double, sortOrder: Long) -> Unit,
  onDeleteAllowanceRule: (String) -> Unit,
  onShowMessage: (String) -> Unit
) {
  val context = LocalContext.current
  val portalCode = snapshot.profile?.portalCode.orEmpty()
  var newAdminPw by remember { mutableStateOf("") }
  var contractorName by remember(snapshot.profile) {
    mutableStateOf(snapshot.profile?.contractorName ?: "")
  }
  var contractorAddress by remember(snapshot.profile) {
    mutableStateOf(snapshot.profile?.contractorAddress ?: "")
  }
  var principalEmployer by remember(snapshot.profile) {
    mutableStateOf(snapshot.profile?.principalEmployer ?: "")
  }
  var siteOffice by remember(snapshot.profile) {
    mutableStateOf(snapshot.profile?.siteOffice ?: "")
  }

  var newRuleName by remember { mutableStateOf("") }
  var newRuleType by remember { mutableStateOf("fixed") }
  var newRuleValue by remember { mutableStateOf("0") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    if (portalCode.isNotBlank()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.adminPortalCodeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                text = portalCode,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
              )
            }
            OutlinedButton(
              onClick = {
                copyText(context, "Portal Code", portalCode)
                onShowMessage("${strings.copiedToClipboard}: $portalCode")
              },
              modifier = Modifier.minimumInteractiveComponentSize()
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.copyPortalCodeBtn)
            }
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Language / ভাষা", style = MaterialTheme.typography.titleMedium)
          LanguageTogglePill(language = language, onLanguageChange = onLanguageChange)
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(strings.changeAdminPasswordTitle, style = MaterialTheme.typography.titleMedium)
          OutlinedTextField(
            value = newAdminPw,
            onValueChange = { newAdminPw = it },
            label = { Text(strings.newPasswordLabel) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_admin_password_input")
          )
          Button(
            onClick = {
              if (newAdminPw.length >= 4) {
                onUpdateAdminPassword(newAdminPw)
                newAdminPw = ""
              }
            },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("settings_update_password_btn")
          ) {
            Text(strings.updatePasswordBtn)
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("Wage Slip Defaults", style = MaterialTheme.typography.titleMedium)
          OutlinedTextField(
            value = contractorName,
            onValueChange = { contractorName = it },
            label = { Text(strings.contractorNameLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = contractorAddress,
            onValueChange = { contractorAddress = it },
            label = { Text(strings.contractorAddressLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = principalEmployer,
            onValueChange = { principalEmployer = it },
            label = { Text(strings.principalEmployerLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = siteOffice,
            onValueChange = { siteOffice = it },
            label = { Text(strings.siteOfficeLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedButton(
            onClick = {
              onUpdateContractorDefaults(contractorName, contractorAddress, principalEmployer, siteOffice)
            },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
          ) {
            Text(strings.saveDefaultsBtn)
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(strings.globalAllowanceRulesTitle, style = MaterialTheme.typography.titleMedium)

          OutlinedTextField(
            value = newRuleName,
            onValueChange = { newRuleName = it },
            label = { Text(strings.ruleNameLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("new_rule_name_input")
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
              selected = newRuleType == "fixed",
              onClick = { newRuleType = "fixed" },
              shape = SegmentedButtonDefaults.itemShape(0, 2)
            ) {
              Text(strings.fixedPerDayLabel)
            }
            SegmentedButton(
              selected = newRuleType == "percent",
              onClick = { newRuleType = "percent" },
              shape = SegmentedButtonDefaults.itemShape(1, 2)
            ) {
              Text(strings.percentDailyWageLabel)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = newRuleValue,
              onValueChange = { newRuleValue = it },
              label = { Text(strings.ruleValueLabel) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("new_rule_value_input")
            )
            Button(
              onClick = {
                if (newRuleName.isNotBlank()) {
                  onSaveAllowanceRule(
                    null,
                    newRuleName.trim(),
                    newRuleType,
                    newRuleValue.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                    snapshot.allowanceRules.size.toLong()
                  )
                  newRuleName = ""
                  newRuleValue = "0"
                }
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("add_rule_btn")
            ) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(strings.addRuleBtn)
            }
          }
        }
      }
    }

    items(snapshot.allowanceRules, key = { it.id.ifBlank { it.name } }) { rule ->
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
          Column(modifier = Modifier.weight(1f)) {
            Text(rule.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
              text = if (rule.ruleType == "percent") "${format2(rule.value)}% of Daily Wage / day"
              else "Fixed ₹${format2(rule.value)} / day",
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(
            onClick = { onDeleteAllowanceRule(rule.id) },
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
          }
        }
      }
    }
  }
}

private fun copyText(context: Context, label: String, text: String) {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
