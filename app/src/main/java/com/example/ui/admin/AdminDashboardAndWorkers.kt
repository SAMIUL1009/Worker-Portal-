package com.example.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.model.AdminTab
import com.example.model.Worker
import com.example.ui.components.StatCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.format2
import com.example.ui.strings.PortalStrings
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.viewmodel.PortalSnapshot

@Composable
fun AdminDashboardTab(
  snapshot: PortalSnapshot,
  selectedMonth: String,
  strings: PortalStrings,
  onNavigateTab: (AdminTab) -> Unit,
  onShowMessage: (String) -> Unit
) {
  val context = LocalContext.current
  val portalCode = snapshot.profile?.portalCode.orEmpty()
  val thisMonthEntries = remember(snapshot.attendance, selectedMonth) {
    snapshot.attendance.filter { it.month == selectedMonth }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    if (portalCode.isNotBlank()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text(strings.adminPortalCodeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              }
              Text(
                text = portalCode,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("dashboard_portal_code_value")
              )
              Text(
                text = strings.adminPortalCodeSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Spacer(Modifier.width(10.dp))
            FilledTonalButton(
              onClick = {
                copyAdminClipboard(context, "Portal Code", portalCode)
                onShowMessage("${strings.copiedToClipboard}: $portalCode")
              },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("dashboard_copy_portal_code_btn")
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
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        StatCard(
          title = strings.totalWorkers,
          value = snapshot.workers.size.toString(),
          icon = Icons.Default.Groups,
          accentColor = NavyPrimary,
          modifier = Modifier
            .weight(1f)
            .testTag("stat_total_workers")
        )
        StatCard(
          title = strings.attendanceEntries,
          value = snapshot.attendance.size.toString(),
          icon = Icons.Default.FactCheck,
          accentColor = TealSecondary,
          modifier = Modifier
            .weight(1f)
            .testTag("stat_total_attendance")
        )
        StatCard(
          title = "${strings.thisMonthEntries} ($selectedMonth)",
          value = thisMonthEntries.size.toString(),
          icon = Icons.Default.CalendarMonth,
          accentColor = AmberTertiary,
          modifier = Modifier
            .weight(1f)
            .testTag("stat_month_attendance")
        )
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
          Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            FilledTonalButton(
              onClick = { onNavigateTab(AdminTab.WORKERS) },
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
            ) {
              Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.tabWorkers, maxLines = 1)
            }
            FilledTonalButton(
              onClick = { onNavigateTab(AdminTab.ATTENDANCE) },
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
            ) {
              Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.tabAttendance, maxLines = 1)
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            FilledTonalButton(
              onClick = { onNavigateTab(AdminTab.WAGES) },
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
            ) {
              Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.tabWages, maxLines = 1)
            }
            FilledTonalButton(
              onClick = { onNavigateTab(AdminTab.CLIP_SYNC) },
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
            ) {
              Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.tabClipSync, maxLines = 1)
            }
          }
        }
      }
    }

    item {
      Text(
        text = "${strings.tabAttendance} ($selectedMonth)",
        style = MaterialTheme.typography.titleMedium
      )
    }

    if (thisMonthEntries.isEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
          Text(
            text = strings.noAttendanceFound,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
          )
        }
      }
    } else {
      items(thisMonthEntries.take(12), key = { it.id.ifBlank { "${it.workerId}_${it.date}" } }) { entry ->
        val workerName = snapshot.workers.firstOrNull { it.workerId == entry.workerId }?.name ?: entry.workerId
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("$workerName (${entry.workerId})", style = MaterialTheme.typography.titleSmall)
              Text(
                text = "${entry.date}  •  In: ${entry.inTime.ifBlank { "-" }}  •  Out: ${entry.outTime.ifBlank { "-" }}  •  OT: ${format2(entry.otHours)}h",
                style = MaterialTheme.typography.bodySmall,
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

@Composable
fun AdminWorkersTab(
  snapshot: PortalSnapshot,
  strings: PortalStrings,
  onSaveWorker: (
    existingDocId: String?,
    workerId: String,
    name: String,
    plainPasswordOrBlank: String,
    existingPasswordHash: String?,
    dailyRate: Double,
    otRate: Double,
    otherAllow: Double,
    nature: String
  ) -> Unit,
  onDeleteWorker: (String) -> Unit,
  onShowMessage: (String) -> Unit
) {
  val context = LocalContext.current
  val portalCode = snapshot.profile?.portalCode.orEmpty()
  var showDialog by remember { mutableStateOf(false) }
  var editingWorker by remember { mutableStateOf<Worker?>(null) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "${strings.tabWorkers} (${snapshot.workers.size})",
          style = MaterialTheme.typography.titleLarge
        )
        Button(
          onClick = {
            editingWorker = null
            showDialog = true
          },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("add_worker_button")
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(strings.addWorker)
        }
      }
    }

    if (portalCode.isNotBlank()) {
      item {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.adminPortalCodeTitle, style = MaterialTheme.typography.labelMedium)
              Text(
                text = portalCode,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
              )
            }
            OutlinedButton(
              onClick = {
                copyAdminClipboard(context, "Portal Code", portalCode)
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

    if (snapshot.workers.isEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              Icons.Default.Groups,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(44.dp)
            )
            Text(strings.noWorkersMessage, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    } else {
      items(snapshot.workers, key = { it.id.ifBlank { it.workerId } }) { w ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          modifier = Modifier.testTag("worker_card_${w.workerId}")
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(w.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  text = "ID: ${w.workerId}",
                  style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                  color = MaterialTheme.colorScheme.primary
                )
              }
              Row {
                if (portalCode.isNotBlank()) {
                  IconButton(
                    onClick = {
                      val info = "Worker Portal Login\nPortal Code: $portalCode\nWorker ID: ${w.workerId}"
                      copyAdminClipboard(context, "Worker Login Info", info)
                      onShowMessage("${strings.copiedToClipboard}: ${w.workerId} ($portalCode)")
                    },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("share_worker_${w.workerId}")
                  ) {
                    Icon(Icons.Default.Share, contentDescription = strings.shareWorkerInviteBtn)
                  }
                }
                IconButton(
                  onClick = {
                    editingWorker = w
                    showDialog = true
                  },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("edit_worker_${w.workerId}")
                ) {
                  Icon(Icons.Default.Edit, contentDescription = strings.edit)
                }
                IconButton(
                  onClick = { onDeleteWorker(w.id.ifBlank { w.workerId }) },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_worker_${w.workerId}")
                ) {
                  Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                }
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f)
              ) {
                Text(
                  text = "${strings.dailyWageLabel}: ₹${format2(w.dailyRate)}",
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.padding(8.dp)
                )
              }
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f)
              ) {
                Text(
                  text = "${strings.otRateLabel}: ₹${format2(w.otRate)}",
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.padding(8.dp)
                )
              }
            }
            Text(
              text = "${strings.otherAllowLabel}: ₹${format2(w.otherAllow)}  •  ${w.nature.ifBlank { "-" }}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }

  if (showDialog) {
    WorkerEditorDialog(
      existing = editingWorker,
      strings = strings,
      onDismiss = { showDialog = false },
      onSave = { workerId, name, pw, daily, ot, other, nature ->
        onSaveWorker(
          editingWorker?.id,
          workerId,
          name,
          pw,
          editingWorker?.passwordHash,
          daily,
          ot,
          other,
          nature
        )
        showDialog = false
      }
    )
  }
}

@Composable
private fun WorkerEditorDialog(
  existing: Worker?,
  strings: PortalStrings,
  onDismiss: () -> Unit,
  onSave: (String, String, String, Double, Double, Double, String) -> Unit
) {
  var workerId by remember { mutableStateOf(existing?.workerId ?: "") }
  var name by remember { mutableStateOf(existing?.name ?: "") }
  var password by remember { mutableStateOf("") }
  var dailyRate by remember { mutableStateOf(existing?.dailyRate?.toString() ?: "500") }
  var otRate by remember { mutableStateOf(existing?.otRate?.toString() ?: "65") }
  var otherAllow by remember { mutableStateOf(existing?.otherAllow?.toString() ?: "0") }
  var nature by remember { mutableStateOf(existing?.nature ?: "") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) strings.addWorker else strings.editWorker) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = workerId,
          onValueChange = { workerId = it; errorText = null },
          label = { Text(strings.workerIdLabel) },
          enabled = existing == null,
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("dialog_worker_id")
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it; errorText = null },
          label = { Text(strings.workerNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("dialog_worker_name")
        )
        OutlinedTextField(
          value = password,
          onValueChange = { password = it; errorText = null },
          label = {
            Text(
              if (existing == null) "${strings.passwordLabel} (min 6)"
              else "${strings.passwordLabel} (leave blank to keep)"
            )
          },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("dialog_worker_password")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = dailyRate,
            onValueChange = { dailyRate = it },
            label = { Text(strings.dailyWageLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("dialog_worker_daily")
          )
          OutlinedTextField(
            value = otRate,
            onValueChange = { otRate = it },
            label = { Text(strings.otRateLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("dialog_worker_ot")
          )
        }
        OutlinedTextField(
          value = otherAllow,
          onValueChange = { otherAllow = it },
          label = { Text(strings.otherAllowLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("dialog_worker_other")
        )
        OutlinedTextField(
          value = nature,
          onValueChange = { nature = it },
          label = { Text(strings.natureWorkLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("dialog_worker_nature")
        )
        errorText?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (workerId.isBlank() || name.isBlank()) {
            errorText = "Worker ID and Name are required."
            return@Button
          }
          if ((existing == null && password.length < 6) || (password.isNotEmpty() && password.length < 6)) {
            errorText = strings.passwordMin6Error
            return@Button
          }
          onSave(
            workerId.trim(),
            name.trim(),
            password,
            dailyRate.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
            otRate.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
            otherAllow.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
            nature.trim()
          )
        },
        modifier = Modifier.testTag("dialog_save_worker_btn")
      ) {
        Text(strings.saveWorker)
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) {
        Text(strings.cancel)
      }
    }
  )
}

private fun copyAdminClipboard(context: Context, label: String, text: String) {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
