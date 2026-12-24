package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.model.AppLanguage
import com.example.model.AttendanceStatus
import com.example.model.WageCalculation
import com.example.model.Worker
import com.example.ui.theme.AbsentRed
import com.example.ui.theme.AbsentRedContainer
import com.example.ui.theme.HalfDayAmber
import com.example.ui.theme.HalfDayAmberContainer
import com.example.ui.theme.LeaveBlue
import com.example.ui.theme.LeaveBlueContainer
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PresentGreen
import com.example.ui.theme.PresentGreenContainer
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun LanguageTogglePill(
  language: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(50))
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .padding(3.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    AppLanguage.entries.forEach { item ->
      val selected = item == language
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(50))
          .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
          .clickable { onLanguageChange(item) }
          .padding(horizontal = 12.dp, vertical = 6.dp)
          .testTag("lang_toggle_${item.code}"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = item.label,
          style = MaterialTheme.typography.labelMedium,
          color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
      }
    }
  }
}

@Composable
fun StatCard(
  title: String,
  value: String,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  Card(
    modifier = modifier,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = accentColor,
          modifier = Modifier.size(20.dp)
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
fun StatusBadge(statusCode: String, modifier: Modifier = Modifier) {
  val st = AttendanceStatus.fromCode(statusCode)
  val (bg, fg) = when (st) {
    AttendanceStatus.P, AttendanceStatus.WOP -> PresentGreenContainer to PresentGreen
    AttendanceStatus.A -> AbsentRedContainer to AbsentRed
    AttendanceStatus.H -> HalfDayAmberContainer to HalfDayAmber
    else -> LeaveBlueContainer to LeaveBlue
  }
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = bg
  ) {
    Text(
      text = st.code,
      style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
      color = fg,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerSelectorDropdown(
  label: String,
  workers: List<Worker>,
  selectedWorker: Worker?,
  onSelect: (Worker) -> Unit,
  tagPrefix: String,
  modifier: Modifier = Modifier
) {
  var expanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { if (workers.isNotEmpty()) expanded = !expanded },
    modifier = modifier
  ) {
    OutlinedTextField(
      value = selectedWorker?.let { "${it.name} (${it.workerId})" } ?: "",
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier = Modifier
        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        .fillMaxWidth()
        .testTag("${tagPrefix}_worker_dropdown"),
      singleLine = true
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false }
    ) {
      workers.forEach { w ->
        DropdownMenuItem(
          text = { Text("${w.name} (${w.workerId})") },
          onClick = {
            onSelect(w)
            expanded = false
          },
          modifier = Modifier.testTag("${tagPrefix}_worker_item_${w.workerId}")
        )
      }
    }
  }
}

@Composable
fun MonthSelectorBar(
  month: String,
  label: String,
  onMonthChange: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    IconButton(
      onClick = { onMonthChange(shiftMonth(month, -1)) },
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("prev_month_btn")
    ) {
      Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
    }
    OutlinedTextField(
      value = month,
      onValueChange = { if (it.length <= 7) onMonthChange(it) },
      label = { Text(label) },
      singleLine = true,
      modifier = Modifier
        .weight(1f)
        .testTag("month_input")
    )
    IconButton(
      onClick = { onMonthChange(shiftMonth(month, 1)) },
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("next_month_btn")
    ) {
      Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
    }
  }
}

private fun shiftMonth(month: String, delta: Int): String {
  return try {
    val fmt = SimpleDateFormat("yyyy-MM", Locale.ROOT).apply { isLenient = false }
    val date = fmt.parse(month) ?: return month
    val cal = Calendar.getInstance().apply {
      time = date
      add(Calendar.MONTH, delta)
    }
    fmt.format(cal.time)
  } catch (_: Exception) {
    month
  }
}

@Composable
fun StatutoryWageSlipPreviewCard(
  calc: WageCalculation,
  modifier: Modifier = Modifier
) {
  Card(
    modifier = modifier
      .fillMaxWidth()
      .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "FORM XIX — WAGE SLIP (See Rule 78(2))",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
      )
      HorizontalDivider()
      SlipInfoLine("Contractor", "${calc.contractorName}, ${calc.contractorAddress}")
      SlipInfoLine("Principal Employer", calc.principalEmployer)
      SlipInfoLine("Site Office", calc.siteOffice)
      SlipInfoLine("Workman", "${calc.worker.name} (${calc.worker.workerId})")
      SlipInfoLine("Nature & Location", calc.nature.ifBlank { "-" })
      SlipInfoLine("Month Ending", calc.month)

      HorizontalDivider()
      Text(
        text = "EARNINGS & ALLOWANCES",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
      )
      SlipAmountRow("Basic (${format2(calc.paidDays)} days × ₹${format2(calc.worker.dailyRate)})", calc.basicPay)
      SlipAmountRow("Overtime (${format2(calc.otHours)} hrs × ₹${format2(calc.worker.otRate)})", calc.otPay)
      SlipAmountRow("Amount of Holiday (PH: ${calc.phCount} × 2× Rate)", calc.phPay)
      SlipAmountRow("Earned Leave Pay (${format2(calc.elDays)} days)", calc.elPay)
      calc.allowanceLines.filter { it.enabled }.forEach { line ->
        SlipAmountRow(line.name, line.amount)
      }
      SlipAmountRow("Other Monthly Allow.", calc.otherAllow)
      HorizontalDivider()
      SlipAmountRow("TOTAL GROSS WAGES", calc.grossWages, bold = true)

      Spacer(Modifier.height(4.dp))
      Text(
        text = "DEDUCTIONS",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.error,
        fontWeight = FontWeight.Bold
      )
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          SlipAmountRow("Advance", calc.advance)
          SlipAmountRow("Prof. Tax", calc.profTax)
          SlipAmountRow("P.F.", calc.pf)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          SlipAmountRow("ESIC", calc.esic)
          SlipAmountRow("Canteen", calc.canteen)
          SlipAmountRow("LWF", calc.lwf)
        }
      }
      HorizontalDivider()
      SlipAmountRow("TOTAL DEDUCTIONS", calc.totalDeductions, bold = true)
      Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "NET PAYMENT OF WAGES",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "₹${format2(calc.netPayment)}",
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold
          )
        }
      }
      Spacer(Modifier.height(6.dp))
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Workman Sign.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("For ${calc.contractorName.take(24)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
private fun SlipInfoLine(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      text = "$label:",
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.width(120.dp)
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      modifier = Modifier.weight(1f)
    )
  }
}

@Composable
private fun SlipAmountRow(label: String, amount: Double, bold: Boolean = false) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      style = if (bold) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
      modifier = Modifier.weight(1f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Text(
      text = "₹${format2(amount)}",
      style = MaterialTheme.typography.bodySmall.copy(
        fontFamily = MonoFontFamily,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
      )
    )
  }
}

fun format2(value: Double): String = String.format(Locale.ROOT, "%.2f", value)

object FileExportHelper {
  fun sharePdf(context: Context, pdfFile: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/pdf")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
      type = "application/pdf"
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(viewIntent, pdfFile.name).apply {
      putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(shareIntent))
    }
    context.startActivity(chooser)
  }

  fun shareBytesFile(context: Context, fileName: String, mimeType: String, bytes: ByteArray) {
    val file = File(context.cacheDir, fileName)
    FileOutputStream(file).use { it.write(bytes) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, fileName))
  }
}
