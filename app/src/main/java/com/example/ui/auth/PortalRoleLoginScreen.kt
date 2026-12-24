package com.example.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppLanguage
import com.example.ui.components.LanguageTogglePill
import com.example.ui.strings.portalStrings
import com.example.viewmodel.PortalViewModel

@Composable
fun PortalRoleLoginScreen(
  language: AppLanguage,
  onLanguageChange: (AppLanguage) -> Unit,
  userEmail: String?,
  ownPortalCode: String,
  hasOwnWorkers: Boolean,
  isLoggingIn: Boolean,
  loginError: String?,
  onClearError: () -> Unit,
  onWorkerLogin: (portalCode: String, workerId: String, password: String) -> Unit,
  onAdminLogin: (username: String, password: String) -> Unit,
  onSwitchGoogleAccount: () -> Unit
) {
  val context = LocalContext.current
  val strings = portalStrings(language)
  val savedPortalCode = remember { PortalViewModel.loadLastPortalCode(context) }
  val savedWorkerId = remember { PortalViewModel.loadLastWorkerId(context) }

  var selectedMode by remember { mutableIntStateOf(0) } // 0 = Worker, 1 = Admin
  var portalCodeInput by remember(savedPortalCode, ownPortalCode, hasOwnWorkers) {
    mutableStateOf(
      when {
        savedPortalCode.isNotBlank() -> savedPortalCode
        hasOwnWorkers && ownPortalCode.isNotBlank() -> ownPortalCode
        else -> ""
      }
    )
  }
  var workerIdInput by remember(savedWorkerId) { mutableStateOf(savedWorkerId) }
  var adminUserInput by remember { mutableStateOf("admin") }
  var passwordInput by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }

  Scaffold { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp, vertical = 12.dp),
      contentAlignment = Alignment.Center
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 520.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          TextButton(
            onClick = onSwitchGoogleAccount,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("switch_google_account_btn")
          ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(userEmail?.substringBefore("@") ?: strings.switchGoogleAccount)
          }
          LanguageTogglePill(language = language, onLanguageChange = onLanguageChange)
        }

        Image(
          painter = painterResource(id = R.drawable.img_portal_hero_1797398259801),
          contentDescription = strings.appTitle,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxWidth()
            .height(145.dp)
            .clip(RoundedCornerShape(18.dp))
        )

        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
              )
              Text(
                text = strings.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              SegmentedButton(
                selected = selectedMode == 0,
                onClick = {
                  selectedMode = 0
                  passwordInput = ""
                  onClearError()
                },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("role_tab_worker")
              ) {
                Text(strings.workerLoginTab)
              }
              SegmentedButton(
                selected = selectedMode == 1,
                onClick = {
                  selectedMode = 1
                  passwordInput = ""
                  onClearError()
                },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("role_tab_admin")
              ) {
                Text(strings.adminLoginTab)
              }
            }

            if (selectedMode == 0) {
              OutlinedTextField(
                value = portalCodeInput,
                onValueChange = {
                  portalCodeInput = it.uppercase()
                  onClearError()
                },
                label = { Text(strings.portalCodeLabel) },
                placeholder = { Text("WP1A2B3C") },
                supportingText = { Text(strings.portalCodeHint) },
                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("worker_portal_code_input")
              )
              OutlinedTextField(
                value = workerIdInput,
                onValueChange = {
                  workerIdInput = it
                  onClearError()
                },
                label = { Text(strings.workerIdLabel) },
                leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("worker_id_input")
              )
            } else {
              OutlinedTextField(
                value = adminUserInput,
                onValueChange = {
                  adminUserInput = it
                  onClearError()
                },
                label = { Text(strings.usernameLabel) },
                leadingIcon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("admin_username_input")
              )
            }

            OutlinedTextField(
              value = passwordInput,
              onValueChange = {
                passwordInput = it
                onClearError()
              },
              label = { Text(strings.passwordLabel) },
              leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
              trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                  Icon(
                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = "Toggle password visibility"
                  )
                }
              },
              visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("role_password_input")
            )

            if (selectedMode == 1) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = strings.defaultAdminHint,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(10.dp)
                )
              }
            }

            loginError?.let { err ->
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = err,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(12.dp)
                )
              }
            }

            Button(
              onClick = {
                if (selectedMode == 0) {
                  onWorkerLogin(portalCodeInput, workerIdInput, passwordInput)
                } else {
                  onAdminLogin(adminUserInput, passwordInput)
                }
              },
              enabled = !isLoggingIn,
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .minimumInteractiveComponentSize()
                .testTag("portal_login_button")
            ) {
              if (isLoggingIn) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary
                )
              } else {
                Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(Modifier.width(8.dp))
              Text(strings.loginButton)
            }
          }
        }
      }
    }
  }
}
