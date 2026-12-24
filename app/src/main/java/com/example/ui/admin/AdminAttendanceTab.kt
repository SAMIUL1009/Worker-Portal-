package com.example.ui.admin

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.unit.dp
import com.example.domain.ExcelTimesheetParser
import com.example.model.AttendanceStatus
import com.example.model.ImportedAttendanceRow
import com.example.model.Worker
import com.example.ui.components.FileExportHelper
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.WorkerSelectorDropdown
import com.example.ui.components.format2
import com.example.ui.strings.PortalStrings
import com.example.ui.theme.AbsentRed
import com.example.ui.theme.AbsentRedContainer
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PresentGreen
import com.example.ui.theme.PresentGreenContainer
import com.example.viewmodel.PortalSnapshot
import com.example.viewmodel.PortalViewModel
import java.io.InputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAttendanceTab(
  snapshot: PortalSnapshot,
  selectedMonth: String,
  attWorkerId: String?,
  importedPreview: List<ImportedAttendanceRow>,
  strings: PortalStrings,
  onSelectMonth: (String) -> Unit,
  onSelectAttWorker: (String) -> Unit,
  onSaveManualAttendance: (workerId: String, date: String, status: String, inTime: String, outTime: String, otHours: Double) -> Unit,
  onDeleteAttendance: (entryId: String) -> Unit,
  onParseTimesheetFile: (InputStream, String) -> Unit,
  onSaveAllMatched: () -> Unit,
  onClearImportPreview: () -> Unit,
  onShowMessage: (String) -> Unit
) {
  val context = LocalContext.current
  val workers = snapshot.workers
  val selectedWorker: Worker? = remember(workers, attWorkerId) {
    if (workers.isEmpty()) null
    else workers.firstOrNull { it.workerId == attWorkerId } ?: workers.first()
  }

  var entryDate by remember(selectedMonth) {
    val today = PortalViewModel.todayDateString()
    mutableStateOf(if (today.startsWith(selectedMonth)) today else "$selectedMonth-01")
  }
  var selectedStatus by remember { mutableStateOf(AttendanceStatus.P) }
  var statusExpanded by remember { mutableStateOf(false) }
  var inTimeInput by remember { mutableStateOf("08:00") }
  var outTimeInput by remember { mutableStateOf("17:00") }
  var otHoursInput by remember { mutableStateOf("0") }

  val filePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) {
      val name = resolveFileName(context, uri) ?: "timesheet.xlsx"
      context.contentResolver.openInputStream(uri)?.use { stream ->
        onParseTimesheetFile(stream, name)
      }
    }
  }

  val filteredEntries = remember(snapshot.attendance, selectedMonth, selectedWorker) {
    snapshot.attendance.filter {
      it.month == selectedMonth && (selectedWorker == null || it.workerId == selectedWorker.workerId)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Manual Entry Card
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
          Text(strings.manualEntrySection, style = MaterialTheme.typography.titleMedium)

          if (workers.isEmpty()) {
            Text(strings.noWorkersMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
          } else {
            WorkerSelectorDropdown(
              label = strings.selectWorker,
              workers = workers,
              selectedWorker = selectedWorker,
              onSelect = { onSelectAttWorker(it.workerId) },
              tagPrefix = "att"
            )

            MonthSelectorBar(
              month = selectedMonth,
              label = strings.monthLabel,
              onMonthChange = onSelectMonth
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = entryDate,
                onValueChange = { entryDate = it },
                label = { Text(strings.dateLabel) },
                singleLine = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("att_date_input")
              )
              ExposedDropdownMenuBox(
                expanded = statusExpanded,
                onExpandedChange = { statusExpanded = !statusExpanded },
                modifier = Modifier.weight(1f)
              ) {
                OutlinedTextField(
                  value = selectedStatus.code,
                  onValueChange = {},
                  readOnly = true,
                  label = { Text(strings.statusLabel) },
                  trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded) },
                  modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("att_status_dropdown")
                )
                ExposedDropdownMenu(
                  expanded = statusExpanded,
                  onDismissRequest = { statusExpanded = false }
                ) {
                  AttendanceStatus.entries.forEach { st ->
                    DropdownMenuItem(
                      text = { Text(st.enLabel) },
                      onClick = {
                        selectedStatus = st
                        statusExpanded = false
                      }
                    )
                  }
                }
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = inTimeInput,
                onValueChange = { inTimeInput = it },
                label = { Text(strings.inTimeLabel) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("att_in_time_input")
              )
              OutlinedTextField(
                value = outTimeInput,
                onValueChange = { outTimeInput = it },
                label = { Text(strings.outTimeLabel) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("att_out_time_input")
              )
              OutlinedTextField(
                value = otHoursInput,
                onValueChange = { otHoursInput = it },
                label = { Text(strings.otHoursLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(0.9f).testTag("att_ot_input")
              )
            }

            Button(
              onClick = {
                val w = selectedWorker ?: return@Button
                onSaveManualAttendance(
                  w.workerId,
                  entryDate.trim(),
                  selectedStatus.code,
                  inTimeInput.trim(),
                  outTimeInput.trim(),
                  otHoursInput.toDoubleOrNull()?.coerceIn(0.0, 24.0) ?: 0.0
                )
              },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("save_attendance_btn")
            ) {
              Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(strings.saveAttendance)
            }
          }
        }
      }
    }

    // Excel / CLIP Import Card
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
          Text(strings.excelImportSection, style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Supports CLIP Timesheet (.xlsx, .xls, .csv), Row-wise, and Matrix (1..31 / P+2) sheets.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = {
                filePickerLauncher.launch(
                  arrayOf(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/vnd.ms-excel",
                    "text/csv",
                    "text/comma-separated-values",
                    "*/*"
                  )
                )
              },
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("upload_excel_btn")
            ) {
              Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.uploadExcelBtn, maxLines = 1)
            }
            OutlinedButton(
              onClick = {
                val bytes = ExcelTimesheetParser.generateSampleXlsxBytes(workers, selectedMonth)
                FileExportHelper.shareBytesFile(
                  context = context,
                  fileName = "Sample_CLIP_Timesheet_${selectedMonth}.xlsx",
                  mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                  bytes = bytes
                )
                onShowMessage(strings.sampleExcelSavedMsg)
              },
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("download_sample_excel_btn")
            ) {
              Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.downloadSampleExcelBtn, maxLines = 1)
            }
          }

          if (importedPreview.isNotEmpty()) {
            HorizontalDivider()
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Preview (${importedPreview.count { it.matched }}/${importedPreview.size} ${strings.matchedLabel})",
                style = MaterialTheme.typography.titleSmall
              )
              OutlinedButton(onClick = onClearImportPreview) {
                Text(strings.cancel)
              }
            }

            Column(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Row(modifier = Modifier.padding(vertical = 4.dp)) {
                Text(strings.matchStatusCol, Modifier.width(86.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(strings.workerNameLabel, Modifier.width(130.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(strings.dateLabel, Modifier.width(96.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(strings.inTimeLabel, Modifier.width(72.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(strings.outTimeLabel, Modifier.width(72.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(strings.statusLabel, Modifier.width(60.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(strings.otHoursLabel, Modifier.width(56.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
              }
              HorizontalDivider()
              importedPreview.take(50).forEach { row ->
                Row(
                  modifier = Modifier.padding(vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Surface(
                    color = if (row.matched) PresentGreenContainer else AbsentRedContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.width(82.dp)
                  ) {
                    Text(
                      text = if (row.matched) strings.matchedLabel else strings.notFoundLabel,
                      color = if (row.matched) PresentGreen else AbsentRed,
                      style = MaterialTheme.typography.labelSmall,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                  }
                  Spacer(Modifier.width(4.dp))
                  Text(row.matchedWorkerName ?: row.rawIdOrName, Modifier.width(130.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                  Text(row.date, Modifier.width(96.dp), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                  Text(row.inTime.ifBlank { "-" }, Modifier.width(72.dp), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                  Text(row.outTime.ifBlank { "-" }, Modifier.width(72.dp), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                  StatusBadge(row.status, Modifier.width(56.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(format2(row.otHours), Modifier.width(56.dp), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                }
              }
            }

            Button(
              onClick = onSaveAllMatched,
              enabled = importedPreview.any { it.matched },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("save_all_matched_btn")
            ) {
              Text(strings.saveAllMatchedBtn)
            }
          }
        }
      }
    }

    // Saved Attendance Table
    item {
      Text(
        text = "${strings.tabAttendance} (${filteredEntries.size})",
        style = MaterialTheme.typography.titleMedium
      )
    }

    if (filteredEntries.isEmpty()) {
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
      items(filteredEntries, key = { it.id.ifBlank { "${it.workerId}_${it.date}" } }) { entry ->
        val wName = workers.firstOrNull { it.workerId == entry.workerId }?.name ?: entry.workerId
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("${entry.date}  •  $wName", style = MaterialTheme.typography.titleSmall)
              Text(
                text = "In: ${entry.inTime.ifBlank { "-" }}  |  Out: ${entry.outTime.ifBlank { "-" }}  |  OT: ${format2(entry.otHours)}h",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              StatusBadge(entry.status)
              IconButton(
                onClick = { onDeleteAttendance(entry.id.ifBlank { "${entry.workerId}_${entry.date}" }) },
                modifier = Modifier.minimumInteractiveComponentSize()
              ) {
                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
              }
            }
          }
        }
      }
    }
  }
}

private fun resolveFileName(context: android.content.Context, uri: Uri): String? {
  var name: String? = null
  context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
    if (idx >= 0 && cursor.moveToFirst()) {
      name = cursor.getString(idx)
    }
  }
  return name ?: uri.lastPathSegment
}
