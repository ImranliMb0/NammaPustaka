package com.nammapustaka.ui.screens

import android.Manifest
import android.net.Uri
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.nammapustaka.data.entities.*
import com.nammapustaka.viewmodel.*
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────────────────────
// Design tokens — Linear-inspired clean white palette
// ─────────────────────────────────────────────────────────────
private val NpWhite        = Color(0xFFFFFFFF)
private val NpBackground   = Color(0xFFF7F7F8)   // barely-off-white page bg
private val NpSurface      = Color(0xFFFFFFFF)
private val NpBorder       = Color(0xFFE5E5E7)   // subtle dividers & borders
private val NpTextPrimary  = Color(0xFF0F0F10)   // near-black
private val NpTextSecond   = Color(0xFF6B6B72)   // muted grey
private val NpTextTertiary = Color(0xFFAEAEB8)
private val NpAccent       = Color(0xFF5E5CE6)   // Linear's purple-indigo accent
private val NpAccentSoft   = Color(0xFFEEEDFD)   // tinted accent bg
private val NpGreen        = Color(0xFF1AA251)
private val NpGreenSoft    = Color(0xFFE3F8EC)
private val NpRed          = Color(0xFFD93526)
private val NpRedSoft      = Color(0xFFFDECEA)
private val NpAmber        = Color(0xFFF5A623)
private val NpAmberSoft    = Color(0xFFFFF4E0)

// ─────────────────────────────────────────────────────────────
// Shared tiny components
// ─────────────────────────────────────────────────────────────
@Composable
private fun NpTag(
    text: String,
    background: Color = NpAccentSoft,
    textColor: Color = NpAccent
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = background
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            letterSpacing = 0.2.sp
        )
    }
}

@Composable
private fun NpDivider() {
    HorizontalDivider(color = NpBorder, thickness = 0.8.dp)
}

@Composable
private fun NpCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .shadow(elevation = 0.dp, shape = RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = NpSurface,
        border = androidx.compose.foundation.BorderStroke(0.8.dp, NpBorder)
    ) {
        Column(content = content)
    }
}

// ═══════════════════════════════════════════════════════════════
// QR SCANNER COMPOSABLE (shared)
// ═══════════════════════════════════════════════════════════════
@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
fun QrScannerView(modifier: Modifier = Modifier, onQrScanned: (String) -> Unit) {
    val context        = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView    = remember { PreviewView(context) }

    AndroidView(factory = { previewView }, modifier = modifier) { view ->
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview  = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
            val analysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(1280, 720))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            val scanner = BarcodeScanning.getClient()
            analysis.setAnalyzer(ContextCompat.getMainExecutor(context)) { proxy ->
                val mediaImage = proxy.image
                if (mediaImage != null) {
                    val img = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                    scanner.process(img)
                        .addOnSuccessListener { barcodes ->
                            barcodes.firstOrNull { it.rawValue != null }
                                ?.rawValue?.let { onQrScanned(it) }
                        }
                        .addOnCompleteListener { proxy.close() }
                } else {
                    proxy.close()
                }
            }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
            } catch (_: Exception) {}
        }, ContextCompat.getMainExecutor(context))
    }
}

// ═══════════════════════════════════════════════════════════════
// LOGIN SCREEN  — Tab: Student (Firebase) | Librarian (PIN)
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onNavigateToSignUp: () -> Unit,
    vm: AuthViewModel = hiltViewModel()
) {
    val authState by vm.authState.collectAsState()

    LaunchedEffect(authState) {
        if (authState is AuthState.Success) {
            onLoginSuccess()
        }
    }
    var selectedTab   by remember { mutableIntStateOf(0) }
    var email    by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passVis  by remember { mutableStateOf(false) }
    var libId    by remember { mutableStateOf("") }
    var libPin   by remember { mutableStateOf("") }
    var libPinVis by remember { mutableStateOf(false) }

    val isLoading = authState is AuthState.Loading
    val errorMsg  = (authState as? AuthState.Error)?.message

    LaunchedEffect(errorMsg) {
        if (errorMsg != null) {
            kotlinx.coroutines.delay(5000)
            vm.clearAuthError()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NpBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Spacer(Modifier.height(48.dp))

            // Logo mark
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(NpAccent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.AutoStories, null,
                    modifier = Modifier.size(28.dp),
                    tint = Color.White
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "ನಮ್ಮ ಪುಸ್ತಕ",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = NpTextPrimary,
                letterSpacing = (-0.5).sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Smart Library Assistant",
                style = MaterialTheme.typography.bodyMedium,
                color = NpTextSecond
            )

            Spacer(Modifier.height(32.dp))

            // Card
            NpCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {

                    // Pill tab switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NpBackground)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Student", "Librarian").forEachIndexed { idx, label ->
                            val selected = selectedTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) NpSurface else Color.Transparent)
                                    .clickable { selectedTab = idx; vm.clearAuthError() }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) NpTextPrimary else NpTextSecond
                                )
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        // ── Student login ──────────────────────────
                        NpTextField(
                            value = email,
                            onValueChange = { email = it; vm.clearAuthError() },
                            label = "Email",
                            leadingIcon = Icons.Default.Email,
                            keyboardType = KeyboardType.Email
                        )

                        NpTextField(
                            value = password,
                            onValueChange = { password = it; vm.clearAuthError() },
                            label = "Password",
                            leadingIcon = Icons.Default.Lock,
                            isPassword = true,
                            passwordVisible = passVis,
                            onPasswordToggle = { passVis = !passVis }
                        )

                        NpButton(
                            label = "Sign in",
                            onClick = { vm.loginWithEmail(email, password) },
                            isLoading = isLoading
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "No account? ",
                                style = MaterialTheme.typography.bodySmall,
                                color = NpTextSecond
                            )
                            Text(
                                "Sign up",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = NpAccent,
                                modifier = Modifier.clickable(onClick = onNavigateToSignUp)
                            )
                        }
                    } else {
                        // ── Librarian PIN login ────────────────────
                        NpTextField(
                            value = libId,
                            onValueChange = { libId = it; vm.clearAuthError() },
                            label = "Librarian ID",
                            leadingIcon = Icons.Default.Badge,
                            placeholder = "lib01"
                        )

                        NpTextField(
                            value = libPin,
                            onValueChange = { libPin = it; vm.clearAuthError() },
                            label = "PIN",
                            leadingIcon = Icons.Default.Lock,
                            isPassword = true,
                            passwordVisible = libPinVis,
                            onPasswordToggle = { libPinVis = !libPinVis },
                            keyboardType = KeyboardType.NumberPassword
                        )

                        NpButton(
                            label = "Login as Librarian",
                            onClick = { vm.loginAsLibrarian(libId, libPin) },
                            isLoading = isLoading
                        )
                    }

                    // Error banner
                    AnimatedVisibility(
                        visible = errorMsg != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(NpRedSoft)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, null, Modifier.size(16.dp), tint = NpRed)
                            Text(
                                errorMsg ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = NpRed
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// SIGN UP SCREEN
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignUpScreen(
    onSignUpSuccess: () -> Unit,
    onNavigateBack: () -> Unit,
    vm: AuthViewModel = hiltViewModel()
) {
    val authState by vm.authState.collectAsState()

    var name     by remember { mutableStateOf("") }
    var email    by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm  by remember { mutableStateOf("") }
    var passVis  by remember { mutableStateOf(false) }
    var confVis  by remember { mutableStateOf(false) }

    val isLoading = authState is AuthState.Loading
    val errorMsg  = (authState as? AuthState.Error)?.message

    LaunchedEffect(authState) {
        if (authState is AuthState.Success) {
            onSignUpSuccess()
        }
    }

    LaunchedEffect(errorMsg) {
        if (errorMsg != null) { kotlinx.coroutines.delay(5000); vm.clearAuthError() }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(NpBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Spacer(Modifier.height(20.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.Default.ArrowBack, null, tint = NpTextPrimary)
                }
                Text(
                    "Create account",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NpTextPrimary,
                    letterSpacing = (-0.3).sp
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                "Join Namma Pustaka to start borrowing books.",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = NpTextSecond
            )

            Spacer(Modifier.height(24.dp))

            NpCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {

                    NpTextField(
                        value = name, onValueChange = { name = it },
                        label = "Full Name", leadingIcon = Icons.Default.Person
                    )
                    NpTextField(
                        value = email, onValueChange = { email = it },
                        label = "Email", leadingIcon = Icons.Default.Email,
                        keyboardType = KeyboardType.Email
                    )
                    NpTextField(
                        value = password, onValueChange = { password = it },
                        label = "Password", leadingIcon = Icons.Default.Lock,
                        isPassword = true, passwordVisible = passVis,
                        onPasswordToggle = { passVis = !passVis }
                    )
                    NpTextField(
                        value = confirm, onValueChange = { confirm = it },
                        label = "Confirm Password", leadingIcon = Icons.Default.LockOpen,
                        isPassword = true, passwordVisible = confVis,
                        onPasswordToggle = { confVis = !confVis }
                    )

                    AnimatedVisibility(visible = errorMsg != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(NpRedSoft)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, null, Modifier.size(16.dp), tint = NpRed)
                            Text(errorMsg ?: "", style = MaterialTheme.typography.bodySmall, color = NpRed)
                        }
                    }

                    NpButton(
                        label = "Create account",
                        onClick = { vm.signUp(name, email, password, confirm) },
                        isLoading = isLoading
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("Already have an account? ", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
                        Text(
                            "Sign in",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = NpAccent,
                            modifier = Modifier.clickable(onClick = onNavigateBack)
                        )
                    }
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Shared form components
// ─────────────────────────────────────────────────────────────
@Composable
private fun NpTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordToggle: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = NpTextSecond, style = MaterialTheme.typography.bodySmall) },
        placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder, color = NpTextTertiary) }) else null,
        leadingIcon = { Icon(leadingIcon, null, Modifier.size(18.dp), tint = NpTextSecond) },
        trailingIcon = if (isPassword && onPasswordToggle != null) ({
            IconButton(onClick = onPasswordToggle) {
                Icon(
                    if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    null, Modifier.size(18.dp), tint = NpTextSecond
                )
            }
        }) else null,
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NpAccent,
            unfocusedBorderColor = NpBorder,
            focusedLabelColor = NpAccent,
            cursorColor = NpAccent,
            unfocusedContainerColor = NpBackground,
            focusedContainerColor = NpSurface
        )
    )
}

@Composable
private fun NpButton(
    label: String,
    onClick: () -> Unit,
    isLoading: Boolean = false,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = NpAccent,
            contentColor = Color.White,
            disabledContainerColor = NpAccent.copy(alpha = 0.4f)
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Text(label, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp)
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// QR BORROW SCREEN
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun QrBorrowScreen(
    txVm: TransactionViewModel = hiltViewModel(),
    authVm: AuthViewModel      = hiltViewModel(),
    bookVm: BookViewModel      = hiltViewModel()
) {
    val scope       = rememberCoroutineScope()
    val camPerm     = rememberPermissionState(Manifest.permission.CAMERA)
    val currentUser by authVm.currentUser.collectAsState()
    val studentId   = currentUser?.userId ?: 0L

    var scannedRaw     by remember { mutableStateOf<String?>(null) }
    var resultMsg      by remember { mutableStateOf("") }
    var resultIsGood   by remember { mutableStateOf(true) }
    var showCoverPicker by remember { mutableStateOf(false) }
    var pendingBookId   by remember { mutableLongStateOf(0L) }

    val context = LocalContext.current
    val coverPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            // Take persistable permission so the URI stays readable
            // when the ViewModel coroutine opens the stream on a background thread
            try {
                context.contentResolver.takePersistableUriPermission(
                    it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some providers don't support persistable permissions — that's OK,
                // the ViewModel copies bytes immediately in the callback thread
            }
            bookVm.uploadCover(pendingBookId, it, context)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NpBackground)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))

        Text(
            "Scan & Borrow",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = NpTextPrimary,
            letterSpacing = (-0.3).sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Point at a QR code to borrow or register a book",
            style = MaterialTheme.typography.bodySmall,
            color = NpTextSecond,
            textAlign = TextAlign.Center
        )

        currentUser?.let { user ->
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(NpAccentSoft)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Person, null, Modifier.size(14.dp), tint = NpAccent)
                Text(user.name, style = MaterialTheme.typography.labelMedium, color = NpAccent)
            }
        }

        Spacer(Modifier.height(16.dp))

        if (camPerm.status != PermissionStatus.Granted) {
            NpCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(NpAccentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.CameraAlt, null, Modifier.size(28.dp), tint = NpAccent)
                    }
                    Text(
                        "Camera access needed to scan QR codes.",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NpTextSecond
                    )
                    NpButton("Grant Permission", onClick = { camPerm.launchPermissionRequest() })
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                QrScannerView(modifier = Modifier.fillMaxSize(), onQrScanned = { raw ->
                    if (scannedRaw != raw && resultMsg.isBlank()) {
                        scannedRaw = raw
                        scope.launch {
                            val bookId = raw.toLongOrNull()
                            if (bookId != null) {
                                val existing = bookVm.getBookById(bookId)
                                if (existing != null) {
                                    val ok = txVm.issueBook(bookId, studentId)
                                    resultIsGood = ok
                                    resultMsg = if (ok)
                                        "\"${existing.title}\" issued to ${currentUser?.name}!\nDue in 14 days."
                                    else "\"${existing.title}\" is already checked out."
                                } else {
                                    val book = txVm.registerBookFromQr(raw, studentId)
                                    pendingBookId  = book.bookId
                                    showCoverPicker = true
                                    resultIsGood = true
                                    resultMsg = "New book registered!\nBorrowed by: ${currentUser?.name}\nDue in 14 days."
                                }
                            } else {
                                val book = txVm.registerBookFromQr(raw, studentId)
                                pendingBookId  = book.bookId
                                showCoverPicker = true
                                resultIsGood = true
                                resultMsg = "New book registered!\nBorrowed by: ${currentUser?.name}\nDue in 14 days."
                            }
                        }
                    }
                })
                // Viewfinder overlay corners
                Box(
                    Modifier.size(180.dp).align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    // Simple corner brackets drawn with Boxes
                    val cornerColor = Color.White.copy(0.8f)
                    val thickness   = 3.dp
                    val cornerLen   = 24.dp
                    // Top-left
                    Box(Modifier.align(Alignment.TopStart)) {
                        Box(Modifier.size(cornerLen, thickness).background(cornerColor))
                        Box(Modifier.size(thickness, cornerLen).background(cornerColor))
                    }
                    // Top-right
                    Box(Modifier.align(Alignment.TopEnd)) {
                        Box(Modifier.size(cornerLen, thickness).background(cornerColor).align(Alignment.TopEnd))
                        Box(Modifier.size(thickness, cornerLen).background(cornerColor).align(Alignment.TopEnd))
                    }
                    // Bottom-left
                    Box(Modifier.align(Alignment.BottomStart)) {
                        Box(Modifier.size(cornerLen, thickness).background(cornerColor).align(Alignment.BottomStart))
                        Box(Modifier.size(thickness, cornerLen).background(cornerColor).align(Alignment.BottomStart))
                    }
                    // Bottom-right
                    Box(Modifier.align(Alignment.BottomEnd)) {
                        Box(Modifier.size(cornerLen, thickness).background(cornerColor).align(Alignment.BottomEnd))
                        Box(Modifier.size(thickness, cornerLen).background(cornerColor).align(Alignment.BottomEnd))
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Result banner
        AnimatedVisibility(
            visible = resultMsg.isNotBlank(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (resultIsGood) NpGreenSoft else NpRedSoft)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    if (resultIsGood) Icons.Default.CheckCircle else Icons.Default.Warning,
                    null,
                    Modifier.size(18.dp),
                    tint = if (resultIsGood) NpGreen else NpRed
                )
                Text(
                    resultMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (resultIsGood) NpGreen else NpRed
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Cover upload prompt
        AnimatedVisibility(visible = showCoverPicker) {
            NpCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Add a cover photo?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = NpTextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showCoverPicker = false },
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(0.8.dp, NpBorder)
                        ) { Text("Skip", color = NpTextSecond) }
                        Button(
                            onClick = { coverPickerLauncher.launch("image/*"); showCoverPicker = false },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NpAccent)
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Photo")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (resultMsg.isNotBlank()) {
            OutlinedButton(
                onClick = { resultMsg = ""; scannedRaw = null; showCoverPicker = false },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(0.8.dp, NpBorder)
            ) {
                Icon(Icons.Default.QrCodeScanner, null, Modifier.size(16.dp), tint = NpAccent)
                Spacer(Modifier.width(8.dp))
                Text("Scan Another Book", color = NpAccent)
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// LEADERBOARD SCREEN
// ═══════════════════════════════════════════════════════════════
@Composable
fun LeaderboardScreen(vm: LeaderboardViewModel = hiltViewModel()) {
    val leaderboard = vm.leaderboard.collectAsState().value
    val medalColors = listOf(Color(0xFFFFD700), Color(0xFFC0C0C0), Color(0xFFCD7F32))
    val medals      = listOf("🥇", "🥈", "🥉")

    Column(modifier = Modifier.fillMaxSize().background(NpBackground)) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(NpSurface)
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Text(
                "Leaderboard",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = NpTextPrimary,
                letterSpacing = (-0.3).sp
            )
            Text(
                "Most books borrowed this month",
                style = MaterialTheme.typography.bodySmall,
                color = NpTextSecond
            )
        }
        NpDivider()

        if (leaderboard.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier.size(72.dp).clip(CircleShape).background(NpAccentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.EmojiEvents, null, Modifier.size(36.dp), tint = NpAccent)
                    }
                    Text("No data yet", style = MaterialTheme.typography.titleMedium, color = NpTextPrimary)
                    Text("Start borrowing books to appear here!", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(leaderboard) { index, user ->
                    val isPodium = index < 3
                    NpCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Rank
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isPodium) medalColors[index].copy(0.2f) else NpBackground),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isPodium) Text(medals[index], fontSize = 16.sp)
                                else Text(
                                    "${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = NpTextSecond
                                )
                            }
                            // Avatar
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(NpAccentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                if (user.profileImageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = user.profileImageUrl, contentDescription = null,
                                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(
                                        user.name.firstOrNull()?.uppercase() ?: "?",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = NpAccent
                                    )
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    user.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NpTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (user.grade.isNotBlank()) {
                                    Text(
                                        "Grade ${user.grade}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NpTextSecond
                                    )
                                }
                            }
                            NpTag("${user.totalBooksBorrowed} books", background = NpAccentSoft, textColor = NpAccent)
                        }
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// PROFILE SCREEN
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    authVm: AuthViewModel       = hiltViewModel(),
    profileVm: ProfileViewModel = hiltViewModel(),
    bookVm: BookViewModel       = hiltViewModel(),
    onSignOut: () -> Unit
) {
    val currentUser  by authVm.currentUser.collectAsState()
    val profileUser  by profileVm.profileUser.collectAsState()
    val borrowedBooks by profileVm.borrowedBooks.collectAsState()
    val saveSuccess  by profileVm.saveSuccess.collectAsState()

    var editMode by remember { mutableStateOf(false) }
    var name     by remember { mutableStateOf("") }
    var phone    by remember { mutableStateOf("") }
    var grade    by remember { mutableStateOf("") }

    LaunchedEffect(currentUser) { currentUser?.let { profileVm.loadUser(it.userId) } }
    LaunchedEffect(profileUser) {
        profileUser?.let { u -> name = u.name; phone = u.phone; grade = u.grade }
    }
    LaunchedEffect(saveSuccess) {
        if (saveSuccess) { editMode = false; profileVm.clearSaveSuccess() }
    }

    val user = profileUser ?: currentUser

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NpBackground)
            .verticalScroll(rememberScrollState())
    ) {
        // Header card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(NpSurface)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(80.dp).clip(CircleShape).background(NpAccentSoft),
                contentAlignment = Alignment.Center
            ) {
                if (user?.profileImageUrl?.isNotBlank() == true) {
                    AsyncImage(
                        model = user.profileImageUrl, contentDescription = null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        user?.name?.firstOrNull()?.uppercase() ?: "?",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = NpAccent
                    )
                }
            }
            Text(
                user?.name ?: "",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = NpTextPrimary
            )
            NpTag(
                user?.role?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "",
                background = NpAccentSoft,
                textColor = NpAccent
            )
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                StatItem("${user?.totalBooksBorrowed ?: 0}", "Borrowed")
                StatItem("${user?.totalPagesRead ?: 0}", "Pages")
            }
        }
        NpDivider()

        Spacer(Modifier.height(16.dp))

        // Details card
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NpCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Personal Details",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = NpTextPrimary
                        )
                        IconButton(onClick = { editMode = !editMode }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (editMode) Icons.Default.Close else Icons.Default.Edit,
                                null,
                                Modifier.size(16.dp),
                                tint = NpTextSecond
                            )
                        }
                    }
                    NpDivider()

                    if (editMode) {
                        NpTextField(value = name, onValueChange = { name = it }, label = "Name", leadingIcon = Icons.Default.Person)
                        NpTextField(value = phone, onValueChange = { phone = it }, label = "Phone", leadingIcon = Icons.Default.Phone, keyboardType = KeyboardType.Phone)
                        NpTextField(value = grade, onValueChange = { grade = it }, label = "Grade / Class", leadingIcon = Icons.Default.School)
                        NpButton("Save changes", onClick = {
                            user?.let { profileVm.saveProfile(it.userId, name, phone, grade) }
                        })
                    } else {
                        InfoRow("Phone", user?.phone?.ifBlank { "Not set" } ?: "Not set")
                        InfoRow("Grade", user?.grade?.ifBlank { "Not set" } ?: "Not set")
                    }
                }
            }

            // Borrowed books
            NpCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "My Borrowed Books",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = NpTextPrimary
                    )
                    NpDivider()

                    if (borrowedBooks.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No borrowed books yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NpTextSecond
                            )
                        }
                    } else {
                        borrowedBooks.forEachIndexed { i, (tx, book) ->
                            BorrowedBookRow(tx, book)
                            if (i < borrowedBooks.lastIndex) NpDivider()
                        }
                    }
                }
            }

            // Sign out
            OutlinedButton(
                onClick = { authVm.logout(); onSignOut() },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(0.8.dp, NpRed.copy(0.4f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NpRed)
            ) {
                Icon(Icons.Default.Logout, null, Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign out", fontWeight = FontWeight.Medium)
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = NpTextPrimary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = NpTextPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BorrowedBookRow(
    tx: com.nammapustaka.data.entities.BookTransaction,
    book: com.nammapustaka.data.entities.Book?
) {
    val isReturned = tx.returnDate != null
    val statusColor = when {
        isReturned   -> NpGreen
        tx.isOverdue -> NpRed
        else         -> NpAccent
    }
    val statusBg = when {
        isReturned   -> NpGreenSoft
        tx.isOverdue -> NpRedSoft
        else         -> NpAccentSoft
    }
    val statusLabel = when {
        isReturned   -> "Returned"
        tx.isOverdue -> "Overdue"
        else         -> "Active"
    }

    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(width = 32.dp, height = 46.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(NpBackground),
            contentAlignment = Alignment.Center
        ) {
            val url = book?.coverImageUrl?.takeIf { it.isNotBlank() } ?: book?.coverImagePath?.takeIf { it.isNotBlank() }
            if (url != null) {
                AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Default.MenuBook, null, Modifier.size(16.dp), tint = NpTextTertiary)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                book?.title ?: "Unknown Book",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = NpTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text("Due: ${tx.dueDate}", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
        }
        NpTag(statusLabel, background = statusBg, textColor = statusColor)
    }
}

// ═══════════════════════════════════════════════════════════════
// LIBRARIAN DASHBOARD
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarianDashboardScreen(
    vm: LibrarianViewModel = hiltViewModel(),
    authVm: AuthViewModel  = hiltViewModel(),
    onSignOut: () -> Unit,
    onAddBook: () -> Unit = {}
) {
    val students      by vm.allStudents.collectAsState()
    val allTx         by vm.allTransactions.collectAsState()
    val bookMap       by vm.bookMap.collectAsState()
    val userMap       by vm.userMap.collectAsState()
    val allBooks      by vm.allBooks.collectAsState()
    var selectedTab   by remember { mutableIntStateOf(0) }
    val activeTx      = allTx.filter { it.returnDate == null }
    val overdueTx     = activeTx.filter { it.isOverdue }

    Column(modifier = Modifier.fillMaxSize().background(NpBackground)) {
        // Top bar
        Column(
            modifier = Modifier.fillMaxWidth().background(NpSurface).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Dashboard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = NpTextPrimary, letterSpacing = (-0.3).sp)
                    Text("ನಮ್ಮ ಪುಸ್ತಕ Library", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Add Book FAB-style button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NpAccentSoft)
                            .clickable { onAddBook() }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, null, Modifier.size(14.dp), tint = NpAccent)
                            Text("Add Book", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = NpAccent)
                        }
                    }
                    IconButton(
                        onClick = { authVm.logout(); onSignOut() },
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(NpRedSoft)
                    ) {
                        Icon(Icons.Default.Logout, "Sign out", Modifier.size(16.dp), tint = NpRed)
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DashStatTile("Students",   "${students.size}",  Icons.Default.Group,    Modifier.weight(1f))
                DashStatTile("Active",     "${activeTx.size}",  Icons.Default.MenuBook, Modifier.weight(1f))
                DashStatTile("Overdue",    "${overdueTx.size}", Icons.Default.Warning,  Modifier.weight(1f), highlight = overdueTx.isNotEmpty())
            }
        }
        NpDivider()

        // Pill tabs
        Row(
            modifier = Modifier.fillMaxWidth().background(NpSurface).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Students", "Borrows", "Overdue", "Books").forEachIndexed { idx, label ->
                val sel = selectedTab == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) NpAccentSoft else Color.Transparent)
                        .clickable { selectedTab = idx }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel) NpAccent else NpTextSecond
                    )
                }
            }
        }
        NpDivider()

        when (selectedTab) {
            0 -> StudentListTab(students, allTx, bookMap)
            1 -> TransactionListTab(allTx, bookMap, userMap)
            2 -> TransactionListTab(overdueTx, bookMap, userMap, highlightOverdue = true)
            3 -> BooksTab(allBooks, allTx, onAddBook)
        }
    }
}

@Composable
private fun DashStatTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val bg    = if (highlight) NpRedSoft else NpBackground
    val color = if (highlight) NpRed else NpAccent

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = color)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = NpTextSecond)
    }
}

@Composable
private fun StudentListTab(
    students: List<User>,
    allTx: List<BookTransaction>,
    bookMap: Map<Long, Book>
) {
    if (students.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No students registered.", color = NpTextSecond)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(students) { student ->
            val studentTx = allTx.filter { it.studentId == student.userId }
            val activeTx  = studentTx.filter { it.returnDate == null }
            var expanded  by remember { mutableStateOf(false) }

            NpCard(modifier = Modifier.fillMaxWidth(), onClick = { expanded = !expanded }) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(NpAccentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                student.name.firstOrNull()?.uppercase() ?: "?",
                                style = MaterialTheme.typography.labelLarge,
                                color = NpAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(student.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = NpTextPrimary)
                            if (student.grade.isNotBlank()) {
                                Text("Grade ${student.grade}", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${student.totalBooksBorrowed} borrowed", style = MaterialTheme.typography.labelSmall, color = NpAccent, fontWeight = FontWeight.SemiBold)
                            Text("${activeTx.size} active", style = MaterialTheme.typography.labelSmall,
                                color = if (activeTx.any { it.isOverdue }) NpRed else NpTextSecond)
                        }
                        Icon(
                            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            null, Modifier.size(18.dp), tint = NpTextSecond
                        )
                    }

                    AnimatedVisibility(visible = expanded) {
                        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NpDivider()
                            if (activeTx.isEmpty()) {
                                Text("No active borrows.", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
                            } else {
                                Text("Currently Borrowed", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = NpTextPrimary)
                                activeTx.forEach { tx ->
                                    val book = bookMap[tx.bookId]
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            book?.title ?: "Book #${tx.bookId}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NpTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        NpTag(
                                            "Due ${tx.dueDate}",
                                            background = if (tx.isOverdue) NpRedSoft else NpBackground,
                                            textColor = if (tx.isOverdue) NpRed else NpTextSecond
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionListTab(
    transactions: List<BookTransaction>,
    bookMap: Map<Long, Book>,
    userMap: Map<Long, User>,
    highlightOverdue: Boolean = false
) {
    if (transactions.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(NpGreenSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.CheckCircle, null, Modifier.size(32.dp), tint = NpGreen)
                }
                Text(
                    if (highlightOverdue) "No overdue books! 🎉" else "No transactions yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NpTextSecond
                )
            }
        }
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(transactions) { tx ->
            val book    = bookMap[tx.bookId]
            val student = userMap[tx.studentId]
            NpCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(width = 36.dp, height = 50.dp).clip(RoundedCornerShape(6.dp)).background(NpBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        val url = book?.coverImageUrl?.takeIf { it.isNotBlank() } ?: book?.coverImagePath?.takeIf { it.isNotBlank() }
                        if (url != null) AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Icon(Icons.Default.MenuBook, null, Modifier.size(18.dp), tint = NpTextTertiary)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(book?.title ?: "Book #${tx.bookId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = NpTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(student?.name ?: "Student #${tx.studentId}", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
                        Text("${tx.issueDate} → ${tx.dueDate}", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
                        if (tx.returnDate != null) Text("Returned ${tx.returnDate}", style = MaterialTheme.typography.bodySmall, color = NpGreen)
                    }
                    if (tx.isOverdue && tx.returnDate == null) {
                        NpTag("Overdue", background = NpRedSoft, textColor = NpRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun BooksTab(
    books: List<Book>,
    allTx: List<BookTransaction>,
    onAddBook: () -> Unit
) {
    if (books.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(NpAccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.AutoStories, null, Modifier.size(36.dp), tint = NpAccent)
                }
                Text("No books in the catalog yet.", style = MaterialTheme.typography.bodyMedium, color = NpTextSecond)
                Button(
                    onClick = onAddBook,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NpAccent)
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add First Book", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Summary header
        item {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${books.size} book${if (books.size != 1) "s" else ""} in catalog",
                    style = MaterialTheme.typography.labelMedium,
                    color = NpTextSecond
                )
                val availableCount = books.count { it.isAvailable }
                NpTag("$availableCount available", background = NpGreenSoft, textColor = NpGreen)
            }
        }

        items(books, key = { it.bookId }) { book ->
            val activeBorrow = allTx.find { it.bookId == book.bookId && it.returnDate == null }

            NpCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Cover thumbnail
                    Box(
                        Modifier
                            .size(width = 44.dp, height = 60.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(NpAccentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        val url = book.coverImageUrl.takeIf { it.isNotBlank() }
                            ?: book.coverImagePath.takeIf { it.isNotBlank() }
                        if (url != null) {
                            AsyncImage(
                                model = url, contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Default.MenuBook, null, Modifier.size(22.dp), tint = NpAccent)
                        }
                    }

                    // Info
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            book.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = NpTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "by ${book.author}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NpTextSecond,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NpTag(
                                book.category.name.lowercase().replaceFirstChar { it.uppercase() },
                                background = NpAccentSoft, textColor = NpAccent
                            )
                            if (book.totalPages > 0) {
                                NpTag(
                                    "${book.totalPages}p",
                                    background = NpBackground, textColor = NpTextSecond
                                )
                            }
                        }
                    }

                    // Status column
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NpTag(
                            if (book.isAvailable) "Available" else "Borrowed",
                            background = if (book.isAvailable) NpGreenSoft else NpRedSoft,
                            textColor  = if (book.isAvailable) NpGreen else NpRed
                        )
                        if (!book.isAvailable && activeBorrow != null) {
                            Text(
                                "Due ${activeBorrow.dueDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeBorrow.isOverdue) NpRed else NpTextSecond
                            )
                        }
                        if (book.ratingCount > 0) {
                            Text(
                                "★ ${"%.1f".format(book.averageRating)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NpAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// CHATBOT SCREEN
// ═══════════════════════════════════════════════════════════════
@Composable
fun ChatbotScreen(vm: ChatViewModel = hiltViewModel()) {
    val messages  by vm.messages.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val useKan    by vm.useKannada.collectAsState()
    var input     by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope     = rememberCoroutineScope()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(Modifier.fillMaxSize().background(NpBackground)) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().background(NpSurface).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(NpAccentSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.SmartToy, null, Modifier.size(18.dp), tint = NpAccent)
            }
            Column(Modifier.weight(1f)) {
                Text("Library Assistant", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = NpTextPrimary)
                Text("Ask me anything about books", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (useKan) NpAccentSoft else NpBackground)
                    .clickable { vm.toggleLanguage() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    if (useKan) "ಕನ್ನಡ" else "English",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (useKan) NpAccent else NpTextSecond
                )
            }
        }
        NpDivider()

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { msg ->
                val isUser = msg.isUser
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 16.dp, topEnd = 16.dp,
                            bottomStart = if (isUser) 16.dp else 4.dp,
                            bottomEnd   = if (isUser) 4.dp else 16.dp
                        ),
                        color = if (isUser) NpAccent else NpSurface,
                        border = if (!isUser) androidx.compose.foundation.BorderStroke(0.8.dp, NpBorder) else null,
                        modifier = Modifier.widthIn(max = 280.dp)
                    ) {
                        Text(
                            msg.text,
                            Modifier.padding(12.dp),
                            color = if (isUser) Color.White else NpTextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 22.sp
                        )
                    }
                }
            }
            if (isLoading) {
                item {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(NpSurface)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(Modifier.size(14.dp), color = NpAccent, strokeWidth = 2.dp)
                        Text("Thinking…", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
                    }
                }
            }
        }

        // Input
        NpDivider()
        Row(
            modifier = Modifier.background(NpSurface).padding(12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask about books…", color = NpTextTertiary) },
                modifier = Modifier.weight(1f),
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NpAccent,
                    unfocusedBorderColor = NpBorder,
                    cursorColor = NpAccent,
                    unfocusedContainerColor = NpBackground,
                    focusedContainerColor = NpSurface
                )
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (input.isNotBlank() && !isLoading) NpAccent else NpBackground)
                    .clickable(enabled = input.isNotBlank() && !isLoading) {
                        vm.sendMessage(input); input = ""
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send, null,
                    Modifier.size(18.dp),
                    tint = if (input.isNotBlank() && !isLoading) Color.White else NpTextTertiary
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// ADD BOOK SCREEN — FIXED: uses addBookSuspend to get real ID for cover upload
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBookScreen(
    onBookAdded: () -> Unit,
    vm: BookViewModel = hiltViewModel()
) {
    var title    by remember { mutableStateOf("") }
    var author   by remember { mutableStateOf("") }
    var pages    by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(BookCategory.STORY) }
    val scope    = rememberCoroutineScope()
    var showSuccess by remember { mutableStateOf(false) }
    var isSaving    by remember { mutableStateOf(false) }

    // Cover image URI picked by user
    var coverUri    by remember { mutableStateOf<Uri?>(null) }

    val context = LocalContext.current
    val coverPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? -> coverUri = uri }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add New Book", fontWeight = FontWeight.Bold, color = NpTextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBookAdded) { Icon(Icons.Default.Close, null, tint = NpTextSecond) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NpSurface)
            )
        },
        containerColor = NpBackground
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(visible = showSuccess) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(NpGreenSoft)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, null, Modifier.size(16.dp), tint = NpGreen)
                    Text("Book added successfully!", style = MaterialTheme.typography.bodyMedium, color = NpGreen)
                }
            }

            NpCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

                    NpTextField(value = title, onValueChange = { title = it }, label = "Book Title *", leadingIcon = Icons.Default.Book)
                    NpTextField(value = author, onValueChange = { author = it }, label = "Author *", leadingIcon = Icons.Default.Person)
                    NpTextField(
                        value = pages, onValueChange = { pages = it }, label = "Total Pages",
                        leadingIcon = Icons.Default.Numbers, keyboardType = KeyboardType.Number
                    )

                    Text("Category", style = MaterialTheme.typography.labelMedium, color = NpTextSecond)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BookCategory.entries.forEach { cat ->
                            val selected = category == cat
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) NpAccentSoft else NpBackground)
                                    .clickable { category = cat }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    cat.name.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) NpAccent else NpTextSecond
                                )
                            }
                        }
                    }

                    // Cover picker
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NpBackground)
                            .clickable { coverPickerLauncher.launch("image/*") }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (coverUri != null) {
                            AsyncImage(
                                model = coverUri, contentDescription = null,
                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(NpAccentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(24.dp), tint = NpAccent)
                            }
                        }
                        Column {
                            Text(
                                if (coverUri != null) "Cover selected ✓" else "Add Cover Photo",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (coverUri != null) NpGreen else NpTextPrimary
                            )
                            Text("Tap to pick from gallery", style = MaterialTheme.typography.bodySmall, color = NpTextSecond)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            NpButton(
                label = if (isSaving) "Saving…" else "Save Book",
                onClick = {
                    if (title.isNotBlank() && author.isNotBlank() && !isSaving) {
                        scope.launch {
                            isSaving = true
                            val book = Book(
                                title      = title.trim(),
                                author     = author.trim(),
                                category   = category,
                                totalPages = pages.toIntOrNull() ?: 0
                            )
                            // Use suspending variant so we get the real generated bookId
                            val newBookId = vm.addBookSuspend(book)
                            // Now upload cover if one was picked — this works because we have the real ID
                            coverUri?.let { vm.uploadCover(newBookId, it, context) }

                            showSuccess = true
                            title = ""; author = ""; pages = ""; coverUri = null
                            isSaving = false
                        }
                    }
                },
                enabled = title.isNotBlank() && author.isNotBlank(),
                isLoading = isSaving
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// REVIEW SCREEN
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(bookId: Long, onReviewSubmitted: () -> Unit) {
    var stars      by remember { mutableIntStateOf(0) }
    var reviewText by remember { mutableStateOf("") }
    var submitted  by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Write a Review", fontWeight = FontWeight.Bold, color = NpTextPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NpSurface)
            )
        },
        containerColor = NpBackground
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedVisibility(visible = submitted) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NpGreenSoft).padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, null, Modifier.size(16.dp), tint = NpGreen)
                    Text("Review submitted! Thank you.", color = NpGreen)
                }
            }

            NpCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Your Rating", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = NpTextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1..5).forEach { n ->
                            IconButton(onClick = { stars = n }, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    if (n <= stars) Icons.Default.Star else Icons.Default.StarBorder,
                                    "Star $n",
                                    tint = if (n <= stars) NpAmber else NpBorder,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                    if (stars > 0) {
                        NpTag(
                            when (stars) { 1 -> "Poor"; 2 -> "Fair"; 3 -> "Good"; 4 -> "Very Good"; else -> "Excellent!" },
                            background = NpAmberSoft,
                            textColor = NpAmber
                        )
                    }

                    NpDivider()

                    OutlinedTextField(
                        value = reviewText,
                        onValueChange = { if (it.length <= 150) reviewText = it },
                        label = { Text("Your thoughts (optional)", color = NpTextSecond) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4,
                        shape = RoundedCornerShape(10.dp),
                        supportingText = { Text("${reviewText.length}/150", color = NpTextTertiary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NpAccent,
                            unfocusedBorderColor = NpBorder,
                            cursorColor = NpAccent
                        )
                    )

                    NpButton(
                        label = "Submit Review",
                        onClick = { submitted = true },
                        enabled = stars > 0 && !submitted
                    )

                    if (submitted) {
                        OutlinedButton(
                            onClick = onReviewSubmitted,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(0.8.dp, NpBorder)
                        ) {
                            Text("Back to Book", color = NpTextSecond)
                        }
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// BOOK DETAIL SCREEN
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    bookId: Long,
    onReviewClick: () -> Unit,
    onBack: () -> Unit,
    authVm: AuthViewModel,
    vm: BookViewModel = hiltViewModel(),
    txVm: TransactionViewModel = hiltViewModel()
) {
    var book by remember { mutableStateOf<Book?>(null) }
    var borrowResult by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    val currentUser by authVm.currentUser.collectAsState()
    LaunchedEffect(bookId) { book = vm.getBookById(bookId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(book?.title ?: "Book Detail", fontWeight = FontWeight.Bold, color = NpTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = NpTextPrimary) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NpSurface)
            )
        },
        containerColor = NpBackground
    ) { padding ->
        book?.let { b ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Cover image (full-bleed, taller)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .background(NpAccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    val url = b.coverImageUrl.takeIf { it.isNotBlank() } ?: b.coverImagePath.takeIf { it.isNotBlank() }
                    if (url != null) {
                        AsyncImage(model = url, contentDescription = b.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Icon(Icons.Default.AutoStories, null, Modifier.size(80.dp), tint = NpAccent)
                    }
                }

                Column(
                    Modifier.fillMaxWidth().background(NpSurface).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(b.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = NpTextPrimary, letterSpacing = (-0.3).sp)
                    Text("by ${b.author}", style = MaterialTheme.typography.bodyMedium, color = NpTextSecond)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        NpTag(b.category.name.lowercase().replaceFirstChar { it.uppercase() })
                        NpTag("${b.totalPages} pages", background = NpBackground, textColor = NpTextSecond)
                        if (b.ratingCount > 0) {
                            NpTag("★ ${"%.1f".format(b.averageRating)} (${b.ratingCount})", background = NpAmberSoft, textColor = NpAmber)
                        }
                    }
                }

                NpDivider()

                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Availability
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (b.isAvailable) NpGreenSoft else NpRedSoft)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (b.isAvailable) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            null, Modifier.size(18.dp),
                            tint = if (b.isAvailable) NpGreen else NpRed
                        )
                        Text(
                            if (b.isAvailable) "Available to borrow" else "Currently checked out",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (b.isAvailable) NpGreen else NpRed
                        )
                    }

                    // Borrow result feedback banner
                    borrowResult?.let { success ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (success) NpGreenSoft else NpRedSoft)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                null, Modifier.size(16.dp),
                                tint = if (success) NpGreen else NpRed
                            )
                            Text(
                                if (success) "Book borrowed! Due in 14 days." else "Could not borrow — already checked out.",
                                color = if (success) NpGreen else NpRed,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Borrow button — students only, available books only, before first borrow attempt
                    val user = currentUser
                    if (b.isAvailable && user != null && user.role == UserRole.STUDENT && borrowResult == null) {
                        NpButton(
                            label = "Borrow this Book",
                            onClick = {
                                scope.launch {
                                    val ok = txVm.issueBook(b.bookId, user.userId)
                                    borrowResult = ok
                                    if (ok) book = vm.getBookById(bookId) // refresh availability badge
                                }
                            }
                        )
                    }

                    NpButton("Write a Review", onClick = onReviewClick)
                }
            }
        } ?: Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NpAccent)
        }
    }
}