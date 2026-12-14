package com.example.ui.components

import android.util.Patterns
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.registerWithEmail
import com.example.auth.sendPasswordReset
import com.example.auth.signInWithEmail
import com.example.ui.theme.EditorialSerifFamily

private enum class AuthTab {
    LOGIN,
    REGISTER
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueLocalSession: (displayName: String, email: String) -> Unit,
    onPrepareInteractiveSignIn: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var activeTab by rememberSaveable { mutableStateOf(AuthTab.LOGIN) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    var isGoogleLoading by remember { mutableStateOf(false) }
    var isEmailLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val anyLoading = isGoogleLoading || isEmailLoading

    fun submitEmailForm() {
        if (anyLoading) return
        focusManager.clearFocus()
        val trimmedEmail = email.trim()
        val trimmedName = fullName.trim()
        successMessage = null

        when {
            activeTab == AuthTab.REGISTER && trimmedName.isEmpty() -> {
                errorMessage = "Masukkan nama panggilan Anda terlebih dahulu."
            }
            !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> {
                errorMessage = "Format alamat email belum valid."
            }
            password.length < 6 -> {
                errorMessage = "Kata sandi minimal 6 karakter."
            }
            else -> {
                errorMessage = null
                isEmailLoading = true
                if (activeTab == AuthTab.LOGIN) {
                    signInWithEmail(
                        email = trimmedEmail,
                        password = password,
                        scope = scope,
                        onSuccess = {
                            isEmailLoading = false
                            onAuthSuccess()
                        },
                        onOperationNotAllowedFallback = { name, em ->
                            isEmailLoading = false
                            onContinueLocalSession(name, em)
                        },
                        onError = { msg ->
                            isEmailLoading = false
                            errorMessage = msg
                        }
                    )
                } else {
                    registerWithEmail(
                        fullName = trimmedName,
                        email = trimmedEmail,
                        password = password,
                        scope = scope,
                        onSuccess = {
                            isEmailLoading = false
                            onAuthSuccess()
                        },
                        onOperationNotAllowedFallback = { name, em ->
                            isEmailLoading = false
                            onContinueLocalSession(name, em)
                        },
                        onError = { msg ->
                            isEmailLoading = false
                            errorMessage = msg
                        }
                    )
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ClaudeSparkMark(size = 42.dp, isAnimating = anyLoading)

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.tagline_free),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                AnimatedContent(
                    targetState = activeTab,
                    label = "auth_headline_transition"
                ) { tab ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (tab == AuthTab.LOGIN) {
                                "Selamat datang kembali"
                            } else {
                                "Buat akun gratis Anda"
                            },
                            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = EditorialSerifFamily),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (tab == AuthTab.LOGIN) {
                                "Masuk ke MirzzAiCode untuk mulai bikin game, animasi & kode level dewa."
                            } else {
                                "Daftar cepat bergaya Claude & ChatGPT — gratis selamanya tanpa API key."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuthModeTabButton(
                            label = "Masuk",
                            selected = activeTab == AuthTab.LOGIN,
                            onClick = {
                                activeTab = AuthTab.LOGIN
                                errorMessage = null
                                successMessage = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auth_tab_login")
                        )
                        AuthModeTabButton(
                            label = "Daftar",
                            selected = activeTab == AuthTab.REGISTER,
                            onClick = {
                                activeTab = AuthTab.REGISTER
                                errorMessage = null
                                successMessage = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auth_tab_register")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                OutlinedButton(
                    onClick = {
                        focusManager.clearFocus()
                        onPrepareInteractiveSignIn()
                        errorMessage = null
                        successMessage = null
                        isGoogleLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isGoogleLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isGoogleLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isGoogleLoading = false
                                errorMessage = "Login Google dibatalkan atau jendela Google tidak muncul. Coba lagi, daftar pakai Email, atau pilih Masuk Mode Lokal."
                            }
                        )
                    },
                    enabled = !anyLoading,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isGoogleLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.signing_in),
                            style = MaterialTheme.typography.titleSmall
                        )
                    } else {
                        GoogleLogoMark(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (activeTab == AuthTab.LOGIN) {
                                "Lanjutkan dengan Google"
                            } else {
                                "Daftar cepat dengan Google"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Text(
                        text = "atau",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedVisibility(visible = activeTab == AuthTab.REGISTER) {
                    Column {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = {
                                fullName = it
                                errorMessage = null
                            },
                            label = { Text("Nama panggilan") },
                            placeholder = { Text("Contoh: Mirza") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.Person, contentDescription = null)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("register_name_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                        successMessage = null
                    },
                    label = { Text("Alamat email") },
                    placeholder = { Text("nama@email.com") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Email, contentDescription = null)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_email_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = { Text("Kata sandi") },
                    placeholder = {
                        Text(if (activeTab == AuthTab.REGISTER) "Minimal 6 karakter" else "Masukkan kata sandi")
                    },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Lock, contentDescription = null)
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (passwordVisible) "Sembunyikan sandi" else "Lihat sandi"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitEmailForm() }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_password_input")
                )

                if (activeTab == AuthTab.LOGIN) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            enabled = !anyLoading,
                            onClick = {
                                val trimmedEmail = email.trim()
                                successMessage = null
                                if (!Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
                                    errorMessage = "Isi alamat email yang valid di atas terlebih dahulu untuk reset kata sandi."
                                } else {
                                    errorMessage = null
                                    isEmailLoading = true
                                    sendPasswordReset(
                                        email = trimmedEmail,
                                        scope = scope,
                                        onSuccess = {
                                            isEmailLoading = false
                                            successMessage = "Tautan reset kata sandi sudah dikirim ke $trimmedEmail."
                                        },
                                        onError = { msg ->
                                            isEmailLoading = false
                                            errorMessage = msg
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.testTag("forgot_password_button")
                        ) {
                            Text(
                                text = "Lupa kata sandi?",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (successMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    AuthSuccessBanner(message = successMessage.orEmpty())
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AuthErrorBanner(
                        message = errorMessage.orEmpty(),
                        showSwitchToRegister = activeTab == AuthTab.LOGIN,
                        onSwitchToRegister = {
                            activeTab = AuthTab.REGISTER
                            errorMessage = null
                        },
                        onContinueLocal = {
                            val cleanName = fullName.trim().ifEmpty {
                                email.trim().substringBefore("@").ifEmpty { "Pengguna MirzzAiCode" }
                            }
                            val cleanEmail = email.trim().ifEmpty { "Mode Lokal • Gratis" }
                            onContinueLocalSession(cleanName, cleanEmail)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { submitEmailForm() },
                    enabled = !anyLoading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag(if (activeTab == AuthTab.LOGIN) "email_sign_in_button" else "email_sign_up_button")
                ) {
                    if (isEmailLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (activeTab == AuthTab.LOGIN) "Memeriksa akun…" else "Membuat akun…",
                            style = MaterialTheme.typography.titleSmall
                        )
                    } else {
                        Text(
                            text = if (activeTab == AuthTab.LOGIN) "Masuk" else "Daftar Gratis",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                TextButton(
                    onClick = {
                        activeTab = if (activeTab == AuthTab.LOGIN) AuthTab.REGISTER else AuthTab.LOGIN
                        errorMessage = null
                        successMessage = null
                    },
                    enabled = !anyLoading,
                    modifier = Modifier.testTag("switch_auth_mode_button")
                ) {
                    Text(
                        text = if (activeTab == AuthTab.LOGIN) {
                            "Belum punya akun? Daftar gratis"
                        } else {
                            "Sudah punya akun? Masuk sekarang"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }

                TextButton(
                    onClick = {
                        onContinueLocalSession("Pengguna MirzzAiCode", "Mode Lokal • Gratis")
                    },
                    enabled = !anyLoading,
                    modifier = Modifier.testTag("continue_guest_button")
                ) {
                    Text(
                        text = stringResource(R.string.continue_without_account),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
