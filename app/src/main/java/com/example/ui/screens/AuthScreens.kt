package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.supabase.AuthValidators
import com.example.data.supabase.SupabaseConfig
import com.example.ui.components.InfoBanner
import com.example.ui.components.KhataCard
import com.example.ui.components.OpenKhataLogoMark
import com.example.ui.theme.LocalFinancialColors

@Composable
fun SessionCheckingSplash() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            OpenKhataLogoMark(size = 64.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "OpenKhata",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Checking your secure session…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun AuthScreenContainer(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val fin = LocalFinancialColors.current
    val configError = remember { SupabaseConfig.configurationError() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("auth_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            } else {
                Spacer(Modifier.height(16.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OpenKhataLogoMark(size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "OpenKhata",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Cloud Accounting • GST Ready",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (configError != null) {
                Spacer(Modifier.height(14.dp))
                InfoBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    text = configError,
                    containerColor = fin.dangerContainer,
                    contentColor = fin.danger,
                )
            }

            Spacer(Modifier.height(18.dp))
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun SignInScreen(
    isLoading: Boolean,
    authError: String?,
    bannerMessage: String?,
    onClearMessages: () -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onNavigateToSignUp: () -> Unit,
    onNavigateToForgotPassword: () -> Unit,
) {
    val fin = LocalFinancialColors.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    fun attemptSignIn() {
        if (isLoading) return
        val eErr = AuthValidators.validateEmail(email)
        val pErr = AuthValidators.validatePassword(password, isSignUp = false)
        emailError = eErr
        passwordError = pErr
        if (eErr == null && pErr == null) {
            onClearMessages()
            onSignIn(email.trim(), password)
        }
    }

    AuthScreenContainer(
        title = "Welcome back",
        subtitle = "Sign in to access your cloud books securely from anywhere.",
    ) {
        if (!bannerMessage.isNullOrBlank()) {
            InfoBanner(
                icon = Icons.Outlined.MarkEmailRead,
                text = bannerMessage,
                containerColor = fin.positiveContainer,
                contentColor = fin.positive,
            )
            Spacer(Modifier.height(12.dp))
        }

        KhataCard(contentPadding = 18.dp) {
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    emailError = null
                    if (authError != null) onClearMessages()
                },
                label = { Text("Email address") },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                isError = emailError != null,
                supportingText = emailError?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signin_email_input"),
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    passwordError = null
                    if (authError != null) onClearMessages()
                },
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.testTag("signin_password_toggle"),
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = passwordError != null,
                supportingText = passwordError?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { attemptSignIn() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signin_password_input"),
            )

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                    onClick = {
                        onClearMessages()
                        onNavigateToForgotPassword()
                    },
                    enabled = !isLoading,
                    modifier = Modifier.testTag("signin_forgot_password_button"),
                ) {
                    Text("Forgot password?")
                }
            }

            if (!authError.isNullOrBlank()) {
                InfoBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    text = authError,
                    containerColor = fin.dangerContainer,
                    contentColor = fin.danger,
                )
                Spacer(Modifier.height(12.dp))
            }

            Button(
                onClick = ::attemptSignIn,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("signin_submit_button"),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Signing in…")
                } else {
                    Text("Sign In")
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "New to OpenKhata?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    onClearMessages()
                    onNavigateToSignUp()
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("signin_create_account_link"),
            ) {
                Text("Create Account")
            }
        }
    }
}

@Composable
fun SignUpScreen(
    isLoading: Boolean,
    authError: String?,
    onClearMessages: () -> Unit,
    onSignUp: (fullName: String, email: String, password: String) -> Unit,
    onNavigateToSignIn: () -> Unit,
) {
    BackHandler(enabled = !isLoading) {
        onClearMessages()
        onNavigateToSignIn()
    }
    val fin = LocalFinancialColors.current

    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    var termsAccepted by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmError by remember { mutableStateOf<String?>(null) }
    var termsError by remember { mutableStateOf<String?>(null) }

    fun attemptSignUp() {
        if (isLoading) return
        val nErr = AuthValidators.validateFullName(fullName)
        val eErr = AuthValidators.validateEmail(email)
        val pErr = AuthValidators.validatePassword(password, isSignUp = true)
        val cErr = when {
            confirmPassword.isEmpty() -> "Please confirm your password."
            confirmPassword != password -> "Passwords do not match."
            else -> null
        }
        val tErr = if (!termsAccepted) "Please accept the Terms to create an account." else null

        nameError = nErr
        emailError = eErr
        passwordError = pErr
        confirmError = cErr
        termsError = tErr

        if (nErr == null && eErr == null && pErr == null && cErr == null && tErr == null) {
            onClearMessages()
            onSignUp(fullName.trim(), email.trim(), password)
        }
    }

    AuthScreenContainer(
        title = "Create your account",
        subtitle = "Start managing your invoices, GST, inventory, and ledgers in the cloud.",
        onBack = {
            if (!isLoading) {
                onClearMessages()
                onNavigateToSignIn()
            }
        },
    ) {
        KhataCard(contentPadding = 18.dp) {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; nameError = null; if (authError != null) onClearMessages() },
                label = { Text("Full name") },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                isError = nameError != null,
                supportingText = nameError?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_name_input"),
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; emailError = null; if (authError != null) onClearMessages() },
                label = { Text("Email address") },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                isError = emailError != null,
                supportingText = emailError?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_email_input"),
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; passwordError = null; if (authError != null) onClearMessages() },
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = passwordError != null,
                supportingText = {
                    Text(passwordError ?: "At least 8 characters with letters and numbers.")
                },
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_password_input"),
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; confirmError = null; if (authError != null) onClearMessages() },
                label = { Text("Confirm password") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { confirmVisible = !confirmVisible }) {
                        Icon(
                            imageVector = if (confirmVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (confirmVisible) "Hide password" else "Show password",
                        )
                    }
                },
                visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = confirmError != null,
                supportingText = confirmError?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { attemptSignUp() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_confirm_password_input"),
            )

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isLoading) {
                        termsAccepted = !termsAccepted
                        termsError = null
                    },
            ) {
                Checkbox(
                    checked = termsAccepted,
                    onCheckedChange = {
                        termsAccepted = it
                        termsError = null
                    },
                    enabled = !isLoading,
                    modifier = Modifier.testTag("signup_terms_checkbox"),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "I accept the ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Terms & Cloud Privacy Notice",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { showTermsDialog = true },
                )
            }
            if (termsError != null) {
                Text(
                    text = termsError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = fin.danger,
                    modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
                )
            }

            if (!authError.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                InfoBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    text = authError,
                    containerColor = fin.dangerContainer,
                    contentColor = fin.danger,
                )
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = ::attemptSignUp,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("signup_submit_button"),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Creating account…")
                } else {
                    Text("Create Account")
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Already have an account?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    onClearMessages()
                    onNavigateToSignIn()
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("signup_signin_link"),
            ) {
                Text("Sign In")
            }
        }
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text("Terms & Cloud Data Notice") },
            text = {
                Text(
                    "OpenKhata stores your business records, GST invoices, inventory, and ledgers securely in your connected Supabase PostgreSQL project. " +
                        "An active internet connection is required to view or save business records. Each business is isolated so only authorized members can access its records.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(onClick = { showTermsDialog = false }) { Text("Understood") }
            },
        )
    }
}

@Composable
fun EmailVerificationScreen(
    email: String,
    isLoading: Boolean,
    authError: String?,
    bannerMessage: String?,
    onResendEmail: () -> Unit,
    onBackToSignIn: () -> Unit,
) {
    BackHandler { onBackToSignIn() }
    val fin = LocalFinancialColors.current

    AuthScreenContainer(
        title = "Verify your email",
        subtitle = "Confirm your email address to activate your OpenKhata account.",
        onBack = onBackToSignIn,
    ) {
        KhataCard(contentPadding = 20.dp) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.MarkEmailRead,
                    contentDescription = "Email verification sent",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "We sent a confirmation link to:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = email,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Open the email on this device and tap the verification link. It will bring you straight back into OpenKhata.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (!bannerMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    InfoBanner(
                        icon = Icons.Outlined.MarkEmailRead,
                        text = bannerMessage,
                        containerColor = fin.positiveContainer,
                        contentColor = fin.positive,
                    )
                }

                if (!authError.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    InfoBanner(
                        icon = Icons.Outlined.ErrorOutline,
                        text = authError,
                        containerColor = fin.dangerContainer,
                        contentColor = fin.danger,
                    )
                }

                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onResendEmail,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("verify_resend_button"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Resend Verification Email")
                }

                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onBackToSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("verify_back_to_signin_button"),
                ) {
                    Text("Back to Sign In")
                }
            }
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    isLoading: Boolean,
    authError: String?,
    bannerMessage: String?,
    onClearMessages: () -> Unit,
    onSendReset: (String) -> Unit,
    onBackToSignIn: () -> Unit,
) {
    BackHandler(enabled = !isLoading) {
        onClearMessages()
        onBackToSignIn()
    }
    val fin = LocalFinancialColors.current
    var email by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (isLoading) return
        val err = AuthValidators.validateEmail(email)
        emailError = err
        if (err == null) {
            onClearMessages()
            onSendReset(email.trim())
        }
    }

    AuthScreenContainer(
        title = "Reset your password",
        subtitle = "Enter your account email and we will send you a password reset link.",
        onBack = {
            if (!isLoading) {
                onClearMessages()
                onBackToSignIn()
            }
        },
    ) {
        KhataCard(contentPadding = 18.dp) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; emailError = null; if (authError != null) onClearMessages() },
                label = { Text("Email address") },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                isError = emailError != null,
                supportingText = emailError?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("forgot_email_input"),
            )

            if (!bannerMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                InfoBanner(
                    icon = Icons.Outlined.MarkEmailRead,
                    text = bannerMessage,
                    containerColor = fin.positiveContainer,
                    contentColor = fin.positive,
                )
            }

            if (!authError.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                InfoBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    text = authError,
                    containerColor = fin.dangerContainer,
                    contentColor = fin.danger,
                )
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = ::submit,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("forgot_submit_button"),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Sending…")
                } else {
                    Text("Send Reset Link")
                }
            }

            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = {
                    onClearMessages()
                    onBackToSignIn()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Back to Sign In")
            }
        }
    }
}

@Composable
fun ResetPasswordScreen(
    isLoading: Boolean,
    authError: String?,
    onClearMessages: () -> Unit,
    onUpdatePassword: (String) -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler(enabled = !isLoading) { onCancel() }
    val fin = LocalFinancialColors.current
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    var passError by remember { mutableStateOf<String?>(null) }
    var confirmError by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (isLoading) return
        val pErr = AuthValidators.validatePassword(newPassword, isSignUp = true)
        val cErr = when {
            confirmPassword.isEmpty() -> "Please confirm your new password."
            confirmPassword != newPassword -> "Passwords do not match."
            else -> null
        }
        passError = pErr
        confirmError = cErr
        if (pErr == null && cErr == null) {
            onClearMessages()
            onUpdatePassword(newPassword)
        }
    }

    AuthScreenContainer(
        title = "Choose a new password",
        subtitle = "Enter a strong password for your OpenKhata account.",
        onBack = { if (!isLoading) onCancel() },
    ) {
        KhataCard(contentPadding = 18.dp) {
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it; passError = null },
                label = { Text("New password") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { passVisible = !passVisible }) {
                        Icon(
                            if (passVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passVisible) "Hide password" else "Show password",
                        )
                    }
                },
                visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = passError != null,
                supportingText = { Text(passError ?: "At least 8 characters with letters and numbers.") },
                singleLine = true,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_new_password_input"),
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; confirmError = null },
                label = { Text("Confirm new password") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { confirmVisible = !confirmVisible }) {
                        Icon(
                            if (confirmVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (confirmVisible) "Hide password" else "Show password",
                        )
                    }
                },
                visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                isError = confirmError != null,
                supportingText = confirmError?.let { err -> { Text(err) } },
                singleLine = true,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_confirm_password_input"),
            )

            if (!authError.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                InfoBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    text = authError,
                    containerColor = fin.dangerContainer,
                    contentColor = fin.danger,
                )
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = ::submit,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("reset_submit_button"),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Updating…")
                } else {
                    Text("Update Password")
                }
            }

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onCancel, enabled = !isLoading, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }
    }
}

@Composable
fun CloudConnectionErrorScreen(
    errorMessage: String,
    userEmail: String,
    isRetrying: Boolean,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
) {
    val fin = LocalFinancialColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        KhataCard(
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
            contentPadding = 22.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = "Cloud connection unavailable",
                    tint = fin.danger,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Unable to load your cloud books",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                if (userEmail.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Signed in as $userEmail",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(12.dp))
                InfoBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    text = errorMessage,
                    containerColor = fin.dangerContainer,
                    contentColor = fin.danger,
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onRetry,
                    enabled = !isRetrying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cloud_error_retry_button"),
                ) {
                    if (isRetrying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(if (isRetrying) "Retrying…" else "Retry Connection")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cloud_error_signout_button"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
