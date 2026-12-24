package com.example.ui.admin

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.example.domain.WageCalculator
import com.example.domain.WageSlipPdfGenerator
import com.example.model.Worker
import com.example.ui.components.FileExportHelper
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatutoryWageSlipPreviewCard
import com.example.ui.components.WorkerSelectorDropdown
import com.example.ui.components.format2
import com.example.ui.strings.PortalStrings
import com.example.ui.theme.MonoFontFamily
import com.example.viewmodel.PortalSnapshot

@Composable
fun AdminWagesTab(
  snapshot: PortalSnapshot,
  selectedMonth: String,
  payWorkerId: String?,
  strings: PortalStrings,
  onSelectMonth: (String) -> Unit,
  onSelectPayWorker: (String) -> Unit,
  onSaveElRecord: (workerId: String, month: String, elDays: Double, elRate: Double) -> Unit,
  onSaveAllowanceOverride: (workerId: String, ruleId: String, enabled: Boolean, customValue: Double) -> Unit,
  onSaveSlipEdit: (
    worker: Worker,
    month: String,
    nature: String,
    advance: Double,
    profTax: Double,
    pf: Double,
    esic: Double,
    canteen: Double,
    lwf: Double,
    contractorName: String,
    contractorAddress: String,
    principalEmployer: String,
    siteOffice: String
  ) -> Unit,
  onShowMessage: (String) -> Unit
) {
  val context = LocalContext.current
  val workers = snapshot.workers
  val selectedWorker: Worker? = remember(workers, payWorkerId) {
    if (workers.isEmpty()) null
    else workers.firstOrNull { it.workerId == payWorkerId } ?: workers.first()
  }

  var showSlipPreview by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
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
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          if (workers.isEmpty()) {
            Text(strings.noWorkersMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
          } else {
            WorkerSelectorDropdown(
              label = strings.selectWorker,
              workers = workers,
              selectedWorker = selectedWorker,
              onSelect = { onSelectPayWorker(it.workerId) },
              tagPrefix = "pay"
            )
            MonthSelectorBar(
              month = selectedMonth,
              label = strings.monthLabel,
              onMonthChange = onSelectMonth
            )
          }
        }
      }
    }

    if (selectedWorker != null) {
      val elRecord = snapshot.elRecords.firstOrNull {
        it.workerId == selectedWorker.workerId && it.month == selectedMonth
      }
      val slipEdit = snapshot.slipEdits.firstOrNull {
        it.workerId == selectedWorker.workerId && it.month == selectedMonth
      }
      val calc = WageCalculator.calculate(
        worker = selectedWorker,
        month = selectedMonth,
        attendance = snapshot.attendance,
        elRecord = elRecord,
        slipEdit = slipEdit,
        rules = snapshot.allowanceRules,
        overrides = snapshot.allowanceOverrides,
        profile = snapshot.profile
      )

      // Summary & Actions Card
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
            Text("${strings.monthlySummaryTitle} — ${selectedWorker.name}", style = MaterialTheme.typography.titleMedium)
            SummaryMetricRow(strings.paidDaysLabel, "${format2(calc.paidDays)} (P:${calc.presentCount}, H:${calc.halfDayCount}, WOP:${calc.wopCount})")
            SummaryMetricRow(strings.basicPayLabel, "₹${format2(calc.basicPay)}")
            SummaryMetricRow("${strings.otPayLabel} (${format2(calc.otHours)}h)", "₹${format2(calc.otPay)}")
            SummaryMetricRow("${strings.holidayPayLabel} (${calc.phCount})", "₹${format2(calc.phPay)}")
            SummaryMetricRow("${strings.elPayLabel} (${format2(calc.elDays)}d)", "₹${format2(calc.elPay)}")
            SummaryMetricRow(strings.grossWagesLabel, "₹${format2(calc.grossWages)}", bold = true)
            SummaryMetricRow(strings.totalDeductionsLabel, "₹${format2(calc.totalDeductions)}")
            HorizontalDivider()
            SummaryMetricRow(strings.netPaymentLabel, "₹${format2(calc.netPayment)}", bold = true, highlight = true)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              FilledTonalButton(
                onClick = { showSlipPreview = !showSlipPreview },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("admin_toggle_wage_slip_btn")
              ) {
                Icon(
                  if (showSlipPreview) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (showSlipPreview) strings.hideWageSlipBtn else strings.viewWageSlipBtn, maxLines = 1)
              }
              Button(
                onClick = {
                  val pdfFile = WageSlipPdfGenerator.generatePdfFile(context, calc)
                  FileExportHelper.sharePdf(context, pdfFile)
                  onShowMessage("${strings.pdfGeneratedMsg}: ${pdfFile.name}")
                },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("admin_download_pdf_btn")
              ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.downloadPdfBtn, maxLines = 1)
              }
            }
            OutlinedButton(
              onClick = { WageSlipPdfGenerator.printWageSlip(context, calc) },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("admin_print_slip_btn")
            ) {
              Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.printBtn)
            }
          }
        }
      }

      // Toggleable Statutory Wage Slip Preview
      item {
        AnimatedVisibility(visible = showSlipPreview) {
          StatutoryWageSlipPreviewCard(calc = calc)
        }
      }

      // Earned Leave (EL) Card
      item(key = "el_${selectedWorker.workerId}_$selectedMonth") {
        var elDaysInput by remember(selectedWorker.workerId, selectedMonth, elRecord) {
          mutableStateOf((elRecord?.elDays ?: 0.0).toString())
        }
        var elRateInput by remember(selectedWorker.workerId, selectedMonth, elRecord) {
          mutableStateOf((elRecord?.elRate?.takeIf { it > 0 } ?: selectedWorker.dailyRate).toString())
        }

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
            Text(strings.elPayLabel, style = MaterialTheme.typography.titleMedium)
            if (calc.elFromAttendanceCount > 0) {
              Text(
                text = "Auto-detected ${calc.elFromAttendanceCount} EL days from attendance for $selectedMonth.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = if (calc.elFromAttendanceCount > 0) calc.elFromAttendanceCount.toString() else elDaysInput,
                onValueChange = { elDaysInput = it },
                enabled = calc.elFromAttendanceCount == 0,
                label = { Text(strings.elDaysLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("el_days_input")
              )
              OutlinedTextField(
                value = elRateInput,
                onValueChange = { elRateInput = it },
                label = { Text(strings.elRateLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("el_rate_input")
              )
            }
            OutlinedButton(
              onClick = {
                val days = if (calc.elFromAttendanceCount > 0) calc.elFromAttendanceCount.toDouble()
                else elDaysInput.toDoubleOrNull()?.coerceIn(0.0, 31.0) ?: 0.0
                val rate = elRateInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: selectedWorker.dailyRate
                onSaveElRecord(selectedWorker.workerId, selectedMonth, days, rate)
              },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("save_el_btn")
            ) {
              Text(strings.saveElBtn)
            }
          }
        }
      }

      // Allowance Breakdown & Per-Worker Overrides Card
      item(key = "allow_${selectedWorker.workerId}_$selectedMonth") {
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
            Text(strings.allowanceBreakdownTitle, style = MaterialTheme.typography.titleMedium)
            calc.allowanceLines.forEach { line ->
              var customVal by remember(selectedWorker.workerId, line.ruleId, line.effectiveValue) {
                mutableStateOf(line.effectiveValue.toString())
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Switch(
                  checked = line.enabled,
                  onCheckedChange = { checked ->
                    onSaveAllowanceOverride(
                      selectedWorker.workerId,
                      line.ruleId,
                      checked,
                      customVal.toDoubleOrNull() ?: line.effectiveValue
                    )
                  }
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(line.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                  Text(
                    text = if (line.ruleType == "percent") "${format2(line.effectiveValue)}% / day → ₹${format2(line.amount)}"
                    else "₹${format2(line.effectiveValue)} / day → ₹${format2(line.amount)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                OutlinedTextField(
                  value = customVal,
                  onValueChange = { customVal = it },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  modifier = Modifier.width(86.dp)
                )
                OutlinedButton(
                  onClick = {
                    val v = customVal.toDoubleOrNull()?.coerceAtLeast(0.0) ?: line.effectiveValue
                    onSaveAllowanceOverride(selectedWorker.workerId, line.ruleId, line.enabled, v)
                  },
                  modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                  Icon(Icons.Default.Save, contentDescription = "Save override", modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }
      }

      // Per-worker Nature & Deductions Editor Card
      item(key = "slip_edit_${selectedWorker.workerId}_$selectedMonth") {
        var natureInput by remember(selectedWorker.workerId, selectedMonth, calc.nature) {
          mutableStateOf(calc.nature)
        }
        var advanceInput by remember(selectedWorker.workerId, selectedMonth, slipEdit) {
          mutableStateOf((slipEdit?.advance ?: 0.0).toString())
        }
        var profTaxInput by remember(selectedWorker.workerId, selectedMonth, slipEdit) {
          mutableStateOf((slipEdit?.profTax ?: 0.0).toString())
        }
        var pfInput by remember(selectedWorker.workerId, selectedMonth, slipEdit) {
          mutableStateOf((slipEdit?.pf ?: 0.0).toString())
        }
        var esicInput by remember(selectedWorker.workerId, selectedMonth, slipEdit) {
          mutableStateOf((slipEdit?.esic ?: 0.0).toString())
        }
        var canteenInput by remember(selectedWorker.workerId, selectedMonth, slipEdit) {
          mutableStateOf((slipEdit?.canteen ?: 0.0).toString())
        }
        var lwfInput by remember(selectedWorker.workerId, selectedMonth, slipEdit) {
          mutableStateOf((slipEdit?.lwf ?: 0.0).toString())
        }
        var contractorName by remember(selectedWorker.workerId, selectedMonth, calc.contractorName) {
          mutableStateOf(calc.contractorName)
        }
        var contractorAddress by remember(selectedWorker.workerId, selectedMonth, calc.contractorAddress) {
          mutableStateOf(calc.contractorAddress)
        }
        var principalEmployer by remember(selectedWorker.workerId, selectedMonth, calc.principalEmployer) {
          mutableStateOf(calc.principalEmployer)
        }
        var siteOffice by remember(selectedWorker.workerId, selectedMonth, calc.siteOffice) {
          mutableStateOf(calc.siteOffice)
        }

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
            Text("${strings.deductionsTitle} — ${selectedWorker.name}", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
              value = natureInput,
              onValueChange = { natureInput = it },
              label = { Text("${strings.natureWorkLabel} (${selectedWorker.workerId})") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("slip_nature_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = advanceInput,
                onValueChange = { advanceInput = it },
                label = { Text(strings.advanceLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
              OutlinedTextField(
                value = profTaxInput,
                onValueChange = { profTaxInput = it },
                label = { Text(strings.profTaxLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = pfInput,
                onValueChange = { pfInput = it },
                label = { Text(strings.pfLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
              OutlinedTextField(
                value = esicInput,
                onValueChange = { esicInput = it },
                label = { Text(strings.esicLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = canteenInput,
                onValueChange = { canteenInput = it },
                label = { Text(strings.canteenLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
              OutlinedTextField(
                value = lwfInput,
                onValueChange = { lwfInput = it },
                label = { Text(strings.lwfLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
            }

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

            Button(
              onClick = {
                onSaveSlipEdit(
                  selectedWorker,
                  selectedMonth,
                  natureInput,
                  advanceInput.toDoubleOrNull() ?: 0.0,
                  profTaxInput.toDoubleOrNull() ?: 0.0,
                  pfInput.toDoubleOrNull() ?: 0.0,
                  esicInput.toDoubleOrNull() ?: 0.0,
                  canteenInput.toDoubleOrNull() ?: 0.0,
                  lwfInput.toDoubleOrNull() ?: 0.0,
                  contractorName,
                  contractorAddress,
                  principalEmployer,
                  siteOffice
                )
              },
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("save_slip_nature_btn")
            ) {
              Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(strings.saveSlipNatureBtn)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryMetricRow(
  label: String,
  value: String,
  bold: Boolean = false,
  highlight: Boolean = false
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
      color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = MonoFontFamily,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
      ),
      color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    )
  }
}
