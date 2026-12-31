package com.openwind.app.feature.login

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceResponse
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.openwind.app.MainActivity
import com.openwind.app.core.auth.config.AuthConfig

@Composable
fun LoginScreen(
    onBackClick: () -> Unit = {},
    onResetPasswordClick: () -> Unit = {},
    onRegisterClick: () -> Unit = {},
    onSignInSuccess: () -> Unit = {},
    viewModel: LoginViewModel = viewModel(
        factory = LoginViewModel.Factory(LocalContext.current)
    )
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var showConfigDialog by remember { mutableStateOf(false) }
    var showInAppLogin by remember { mutableStateOf(false) }
    var inAppAuthUrl by remember { mutableStateOf("") }

    // Initialize AuthConfig from SharedPreferences on first composition
    LaunchedEffect(Unit) {
        AuthConfig.initFromContext(context)
    }

    // Activity Result Launcher to receive AppAuth Custom Tab redirect callback (if external browser is used)
    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.data != null) {
            viewModel.handleAuthResult(result.data, onSignInSuccess)
        }
    }

    // Also listen to MainActivity's onNewIntent redirect dispatch (handles singleTask callbacks directly)
    LaunchedEffect(Unit) {
        MainActivity.authRedirectFlow.collect { redirectIntent ->
            showInAppLogin = false
            viewModel.handleAuthResult(redirectIntent, onSignInSuccess)
        }
    }

    // Auto-navigate if already authenticated
    LaunchedEffect(uiState.isAuthenticated) {
        if (uiState.isAuthenticated) {
            onSignInSuccess()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFAFAFA))
    ) {
        // Top Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color(0xFF111111),
                    modifier = Modifier.size(24.dp)
                )
            }

            IconButton(
                onClick = { showConfigDialog = true },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Auth & Server Settings",
                    tint = Color(0xFF4B5563),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Center Login Content Card
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Brand Logo Box
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(color = Color(0xFF7C3AED), shape = RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "W",
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Welcome to OpenWind",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF111111)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Enterprise service desk and workflow orchestration. Sign in with your organization's Zitadel Single Sign-On account.",
                fontSize = 14.sp,
                color = Color(0xFF6B7280),
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Error Banner (displayed upon authentication or access verification failure)
            if (uiState.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(Color(0xFFFCA5A5))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Error",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier
                                .size(20.dp)
                                .padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            if (!uiState.errorCode.isNullOrBlank()) {
                                Text(
                                    text = uiState.errorCode!!,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                            Text(
                                text = uiState.errorMessage!!,
                                fontSize = 13.sp,
                                color = Color(0xFF991B1B),
                                lineHeight = 18.sp
                            )
                        }
                        IconButton(
                            onClick = { viewModel.clearError() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = Color(0xFF991B1B),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Loading Status Card
            if (uiState.isLoading) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF3F4F6),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = Color(0xFF7C3AED),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = uiState.loadingMessage.ifBlank { "Authenticating..." },
                            fontSize = 14.sp,
                            color = Color(0xFF374151),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Primary Action Button: In-App Zitadel Login (No external browser needed!)
            Button(
                onClick = {
                    try {
                        inAppAuthUrl = viewModel.getAuthorizationUrl()
                        showInAppLogin = true
                    } catch (e: Exception) {
                        // Fallback to intent launch if needed
                        viewModel.startLogin { intent -> authLauncher.launch(intent) }
                    }
                },
                enabled = !uiState.isLoading && !uiState.isLoginInProgress,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF7C3AED),
                    disabledContainerColor = Color(0xFFC4B5FD)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Login,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (uiState.isLoading) "Signing In..." else "Sign In with Zitadel",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Secondary Option: Open in External Browser / Custom Tab
            TextButton(
                onClick = {
                    viewModel.startLogin { intent ->
                        authLauncher.launch(intent)
                    }
                },
                enabled = !uiState.isLoading && !uiState.isLoginInProgress,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = Color(0xFF6B7280),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Or sign in using external browser",
                    color = Color(0xFF6B7280),
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Security Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Secure",
                    tint = Color(0xFF10B981),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "OAuth 2.0 PKCE • End-to-End Enterprise Auth",
                    fontSize = 12.sp,
                    color = Color(0xFF6B7280)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Secondary Assistance Link
            OutlinedButton(
                onClick = onRegisterClick,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text(
                    text = "Request Account / Contact Admin",
                    color = Color(0xFF374151),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Fixed Footer
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Powered by ",
                    fontSize = 12.sp,
                    color = Color(0xFF9CA3AF)
                )
                Text(
                    text = "OpenWind & Zitadel",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4B5563)
                )
            }
        }
    }

    // In-App Zitadel Login Screen (keeps user 100% inside the Android app)
    if (showInAppLogin && inAppAuthUrl.isNotBlank()) {
        InAppZitadelLoginDialog(
            authUrl = inAppAuthUrl,
            onDismiss = { showInAppLogin = false },
            onRedirectReceived = { redirectIntent ->
                showInAppLogin = false
                viewModel.handleAuthResult(redirectIntent, onSignInSuccess)
            }
        )
    }

    // Server & Auth Configuration Dialog
    if (showConfigDialog) {
        ServerConfigDialog(
            onDismiss = { showConfigDialog = false },
            onTestConnection = { url, callback ->
                viewModel.testEndpoint(url, callback)
            }
        )
    }
}

/**
 * In-App Authentication Screen embedding Zitadel's login UI directly within the Android App.
 * Intercepts the OAuth redirect callback instantly and routes directly to the native Dashboard.
 */
@Composable
private fun InAppZitadelLoginDialog(
    authUrl: String,
    onDismiss: () -> Unit,
    onRedirectReceived: (Intent) -> Unit
) {
    var isPageLoading by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF111827))
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Sign In with Zitadel",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF111827)
                            )
                        }
                        Text(
                            text = "owzitadel.rokkalabs.com",
                            fontSize = 11.sp,
                            color = Color(0xFF6B7280)
                        )
                    }
                }

                if (isPageLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF7C3AED)
                    )
                }

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            // Clean up User-Agent so Zitadel doesn't detect restrictive webview
                            val defaultUA = settings.userAgentString
                            settings.userAgentString = defaultUA
                                .replace("; wv", "")
                                .replace("Version/4.0 ", "")
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            var hasHandledCallback = false

                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                    Log.d("OpenWindAuth", "WebView JS [${consoleMessage?.messageLevel()}]: ${consoleMessage?.message()} (line ${consoleMessage?.lineNumber()} of ${consoleMessage?.sourceId()})")
                                    return true
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    isPageLoading = true
                                    Log.d("OpenWindAuth", "WebView onPageStarted: $url")
                                    CookieManager.getInstance().flush()
                                    checkRedirect(view, url)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    isPageLoading = false
                                    Log.d("OpenWindAuth", "WebView onPageFinished: $url")
                                    CookieManager.getInstance().flush()
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val url = request?.url?.toString()
                                    Log.d("OpenWindAuth", "WebView shouldOverrideUrlLoading: $url")
                                    return checkRedirect(view, url)
                                }

                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    super.onReceivedError(view, request, error)
                                    Log.e("OpenWindAuth", "WebView onReceivedError: code=${error?.errorCode}, desc=${error?.description}, url=${request?.url}")
                                }

                                override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                                    super.onReceivedHttpError(view, request, errorResponse)
                                    Log.e("OpenWindAuth", "WebView onReceivedHttpError: status=${errorResponse?.statusCode}, reason=${errorResponse?.reasonPhrase}, url=${request?.url}")
                                }

                                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                                    Log.e("OpenWindAuth", "WebView onReceivedSslError: $error, url=${error?.url}")
                                    super.onReceivedSslError(view, handler, error)
                                }

                                private fun checkRedirect(view: WebView?, url: String?): Boolean {
                                    if (url == null) return false
                                    val uri = Uri.parse(url)
                                    val isAuthCallback = (uri.scheme == "https" || uri.scheme == "http") &&
                                            (uri.host == "openwind.rokkalabs.com" || uri.host == "localhost" || uri.host == "10.0.2.2") &&
                                            uri.path?.contains("auth/callback") == true ||
                                            uri.scheme == "com.business.jmv.openwind"

                                    if (isAuthCallback) {
                                        Log.i("OpenWindAuth", "OAuth callback intercepted: $url")
                                        if (!hasHandledCallback) {
                                            hasHandledCallback = true
                                            view?.stopLoading()
                                            val intent = Intent().apply { data = uri }
                                            onRedirectReceived(intent)
                                        }
                                        return true
                                    }
                                    return false
                                }
                            }

                            Log.d("OpenWindAuth", "Loading auth URL in WebView: $authUrl")
                            loadUrl(authUrl)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ServerConfigDialog(
    onDismiss: () -> Unit,
    onTestConnection: (String, (Boolean, String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val currentConfig = AuthConfig.current()

    var issuerUrl by remember { mutableStateOf(currentConfig.issuerUrl) }
    var clientId by remember { mutableStateOf(currentConfig.clientId) }
    var openWindUrl by remember { mutableStateOf(currentConfig.openWindApiBaseUrl) }
    var redirectUri by remember { mutableStateOf(currentConfig.redirectUri) }

    var testStatus by remember { mutableStateOf<String?>(null) }
    var isTestSuccessful by remember { mutableStateOf<Boolean?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Server & Auth Config",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color(0xFF111827)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF6B7280))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Configure Zitadel IdP and OpenWind backend endpoints. Tap presets below for quick switching.",
                    fontSize = 12.sp,
                    color = Color(0xFF6B7280),
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Quick Preset Buttons
                Text(
                    text = "Quick Presets:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF374151)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            issuerUrl = AuthConfig.DEFAULT_ISSUER_URL
                            clientId = AuthConfig.DEFAULT_CLIENT_ID
                            redirectUri = AuthConfig.DEFAULT_REDIRECT_URI
                            openWindUrl = AuthConfig.DEFAULT_OPENWIND_API_BASE_URL
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text("★ Live Production (openwind.rokkalabs.com)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                issuerUrl = AuthConfig.LOCAL_ISSUER_URL
                                openWindUrl = AuthConfig.LOCAL_OPENWIND_API_BASE_URL
                                redirectUri = AuthConfig.NATIVE_REDIRECT_URI
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) {
                            Text("Localhost (ADB)", fontSize = 11.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                issuerUrl = AuthConfig.EMULATOR_ISSUER_URL
                                openWindUrl = AuthConfig.EMULATOR_OPENWIND_API_BASE_URL
                                redirectUri = AuthConfig.NATIVE_REDIRECT_URI
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) {
                            Text("Emulator (10.0.2.2)", fontSize = 11.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Zitadel Issuer URL
                OutlinedTextField(
                    value = issuerUrl,
                    onValueChange = { issuerUrl = it },
                    label = { Text("Zitadel Issuer URL", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Zitadel Client ID
                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text("Zitadel Client ID", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // OpenWind API Base URL
                OutlinedTextField(
                    value = openWindUrl,
                    onValueChange = { openWindUrl = it },
                    label = { Text("OpenWind API Base URL", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Redirect URI
                OutlinedTextField(
                    value = redirectUri,
                    onValueChange = { redirectUri = it },
                    label = { Text("OAuth Redirect URI", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Test Connection Button & Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = {
                            isTesting = true
                            testStatus = null
                            isTestSuccessful = null
                            onTestConnection(issuerUrl) { success, message ->
                                isTesting = false
                                isTestSuccessful = success
                                testStatus = message
                            }
                        },
                        enabled = !isTesting,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Test Zitadel Reachability", fontSize = 12.sp)
                    }
                }

                if (testStatus != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isTestSuccessful == true) Color(0xFFF0FDF4) else Color(0xFFFEF2F2),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isTestSuccessful == true) Icons.Default.CheckCircle else Icons.Default.Error,
                                contentDescription = null,
                                tint = if (isTestSuccessful == true) Color(0xFF16A34A) else Color(0xFFDC2626),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = testStatus!!,
                                fontSize = 12.sp,
                                color = if (isTestSuccessful == true) Color(0xFF166534) else Color(0xFF991B1B)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Info Box with ADB reverse instructions
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF3F4F6),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "💡 For Physical Device or Local Docker:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFF374151)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Run on your PC terminal:\nadb reverse tcp:8080 tcp:8080\nadb reverse tcp:3000 tcp:3000\nThen use 'http://localhost:8080'.",
                            fontSize = 11.sp,
                            color = Color(0xFF4B5563),
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val newConfig = AuthConfig(
                                issuerUrl = issuerUrl.trim(),
                                clientId = clientId.trim(),
                                openWindApiBaseUrl = openWindUrl.trim(),
                                redirectUri = redirectUri.trim(),
                                scopes = AuthConfig.DEFAULT_SCOPES,
                                audience = AuthConfig.DEFAULT_AUDIENCE,
                                useDiscovery = false
                            )
                            AuthConfig.save(context, newConfig)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Save & Apply", color = Color.White)
                    }
                }
            }
        }
    }
}
