package com.example.ui

import android.app.Activity
import android.app.DownloadManager
import android.os.Environment
import android.database.Cursor
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.composed
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import coil.compose.AsyncImage
import com.example.model.*
import com.example.data.ChatMessage
import com.example.R
import com.example.ui.components.VideoPlayerView
import com.example.ui.components.MoviePlayerView
import com.example.ui.components.SplashLoadingScreen
import com.example.ui.components.IntroSplashScreen
import com.example.ui.components.PackagesPanel
import com.example.ui.components.PackagesPlayerView
import com.example.ui.components.MainChannelsVideoTrackHeader

import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.withContext
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import com.example.data.ChatService

@Composable
fun ModernLineLoader(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            color = LoopRed,
            modifier = Modifier.size(36.dp),
            strokeWidth = 3.dp
        )
    }
}

@Composable
fun EmptyStateView(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Info
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SoftGreyText.copy(alpha = 0.4f),
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = message,
                color = SoftGreyText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// Predict or scan standard files properties quality
fun detectQuality(title: String, url: String): String {
    val searchStr = (title + " " + url).lowercase()
    return when {
        searchStr.contains("4k") || searchStr.contains("2160") -> "Ultra HD 4K (الدقة الفعلية)"
        searchStr.contains("1080") || searchStr.contains("fhd") -> "Full HD 1080p (الدقة الفعلية)"
        searchStr.contains("720") || searchStr.contains("hd") -> "HD 720p (الدقة الفعلية)"
        else -> "Full HD 1080p (الجودة الفعلية لمسار البث)"
    }
}

// Inspect actual video/stream link to find actual available qualities dynamically
suspend fun discoverAvailableQualities(videoUrl: String): List<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val qualities = mutableListOf<String>()
    try {
        val client = okhttp3.OkHttpClient.Builder()
            .proxy(java.net.Proxy.NO_PROXY)
            .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        val request = okhttp3.Request.Builder().url(videoUrl).build()
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val contentType = response.header("Content-Type") ?: ""
                val isM3u8 = videoUrl.contains(".m3u8", ignoreCase = true) || 
                             contentType.contains("mpegurl", ignoreCase = true) || 
                             contentType.contains("application/x-mpegURL", ignoreCase = true)
                
                if (isM3u8) {
                    val bodyStr = response.body?.string() ?: ""
                    if (bodyStr.contains("#EXTM3U")) {
                        val lines = bodyStr.split("\n")
                        for (line in lines) {
                            if (line.contains("RESOLUTION=")) {
                                val resPart = line.substringAfter("RESOLUTION=").substringBefore(",").substringBefore("\r").trim()
                                if (resPart.contains("x")) {
                                    val height = resPart.split("x").getOrNull(1)?.toIntOrNull()
                                    if (height != null) {
                                        when {
                                            height >= 2160 -> qualities.add("4K UHD (${resPart})")
                                            height >= 1080 -> qualities.add("1080p Full HD (${resPart})")
                                            height >= 720 -> qualities.add("720p HD (${resPart})")
                                            height >= 480 -> qualities.add("480p SD (${resPart})")
                                            height >= 360 -> qualities.add("360p SD (${resPart})")
                                            else -> qualities.add("${height}p (${resPart})")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } catch (e: Exception) {
        android.util.Log.e("QualityDetector", "Error checking HLS resolutions", e)
    }

    if (qualities.isEmpty()) {
        val search = videoUrl.lowercase()
        when {
            search.contains("2160") || search.contains("4k") -> qualities.add("4K UHD (2160p - الدقة الفعلية)")
            search.contains("1080") || search.contains("fhd") || search.contains("1080p") -> qualities.add("1080p Full HD (الدقة الفعلية)")
            search.contains("720") || search.contains("hd") || search.contains("720p") -> qualities.add("720p HD (الدقة الفعلية)")
            search.contains("480") || search.contains("480p") -> qualities.add("480p SD (الدقة الفعلية)")
            search.contains("360") || search.contains("360p") -> qualities.add("360p SD (الدقة الفعلية)")
            else -> {
                qualities.add("1080p Full HD (جودة المصدر الفعلية)")
                qualities.add("720p HD (جودة المصدر البديلة)")
            }
        }
    }
    return@withContext qualities.distinct()
}

// Helper extension for TV/D-Pad navigation and remote control support
fun Modifier.tvFocusable(
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp),
    glowColor: Color = Color.White,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    
    var modifier = this
        .onFocusChanged { isFocused = it.isFocused }
        .focusable()
        .border(
            width = if (isFocused) 3.dp else 0.dp,
            color = if (isFocused) glowColor else Color.Transparent,
            shape = shape
        )
        .graphicsLayer {
            scaleX = if (isFocused) 1.05f else 1.0f
            scaleY = if (isFocused) 1.05f else 1.0f
        }

    if (onClick != null) {
        modifier = modifier
            .clickable { onClick() }
            .onKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && 
                    (keyEvent.key == Key.Enter || keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.NumPadEnter)) {
                    onClick()
                    true
                } else {
                    false
                }
            }
    }
    modifier
}

// Helper method to retrieve activity from compose context context safely
private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return ctx as? Activity
}

@Composable
fun SafeAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val fallbackRes = com.example.R.drawable.logo_25_live
    val context = androidx.compose.ui.platform.LocalContext.current
    val finalModel = remember(model, context) {
        if (model == null || (model is String && model.trim().isEmpty())) {
            fallbackRes
        } else {
            coil.request.ImageRequest.Builder(context)
                .data(model)
                .crossfade(true)
                .allowHardware(true)
                .build()
        }
    }
    AsyncImage(
        model = finalModel,
        contentDescription = contentDescription,
        error = androidx.compose.ui.res.painterResource(fallbackRes),
        placeholder = androidx.compose.ui.res.painterResource(fallbackRes),
        fallback = androidx.compose.ui.res.painterResource(fallbackRes),
        modifier = modifier,
        contentScale = contentScale
    )
}

@Composable
fun MainApp(viewModel: MainViewModel) {
    val showSplashScreen by viewModel.showSplashScreen.collectAsState()
    val accessCode by viewModel.accessCode.collectAsState()
    val playingStreamUrl by viewModel.playingStreamUrl.collectAsState()
    val playingTitle by viewModel.playingTitle.collectAsState()
    val playingIsLive by viewModel.playingIsLive.collectAsState()
    val playingUserAgent by viewModel.playingUserAgent.collectAsState()
    val autoLandscape by viewModel.autoLandscape.collectAsState()
    val showAiHelpChat by viewModel.showAiHelpChat.collectAsState()

    val isLoading by viewModel.isLoading.collectAsState()
    val isChannelsLoading by viewModel.isChannelsLoading.collectAsState()
    val isMoviesLoading by viewModel.isMoviesLoading.collectAsState()
    val isSeriesLoading by viewModel.isSeriesLoading.collectAsState()

    val context = LocalContext.current
    var splashCompleted by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ObsidianBlack
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (showSplashScreen) {
                IntroSplashScreen(onFinished = { /* Controlled by ViewModel */ })
            } else if (accessCode == null) {
                splashCompleted = false
                LoginScreen(viewModel = viewModel)
            } else if (!splashCompleted) {
                SplashLoadingScreen(
                    isLoading = isLoading,
                    isChannelsLoading = isChannelsLoading,
                    isMoviesLoading = isMoviesLoading,
                    isSeriesLoading = isSeriesLoading,
                    onFinished = { splashCompleted = true }
                )
            } else {
                DashboardScreen(viewModel = viewModel)
            }

            // High Quality Cinematic Video Player View
            playingStreamUrl?.let { url ->
                if (playingIsLive) {
                    VideoPlayerView(
                        streamUrl = url,
                        title = playingTitle,
                        isLive = true,
                        onClose = { viewModel.stopPlaying() },
                        modifier = Modifier.fillMaxSize(),
                        autoLandscape = autoLandscape,
                        userAgent = playingUserAgent,
                        viewModel = viewModel
                    )
                } else {
                    MoviePlayerView(
                        streamUrl = url,
                        title = playingTitle,
                        onClose = { viewModel.stopPlaying() },
                        modifier = Modifier.fillMaxSize(),
                        autoLandscape = autoLandscape,
                        userAgent = playingUserAgent,
                        viewModel = viewModel
                    )
                }
            }

            // High Quality Packages Video Player View
            val isPackagesPlayerFullScreen by viewModel.isPackagesPlayerFullScreen.collectAsState()
            val packagesActiveStreamUrl by viewModel.packagesActiveStreamUrl.collectAsState()
            val packagesActiveStreamName by viewModel.packagesActiveStreamName.collectAsState()
            val packagesChannelsList by viewModel.packagesChannelsList.collectAsState()

            if (isPackagesPlayerFullScreen && packagesActiveStreamUrl != null) {
                PackagesPlayerView(
                    streamUrl = packagesActiveStreamUrl!!,
                    title = packagesActiveStreamName,
                    channels = packagesChannelsList,
                    onSelectChannel = { chan ->
                        viewModel.setPackagesActiveStream(chan.url, chan.name)
                    },
                    isFullScreen = true,
                    onToggleFullScreen = {
                        viewModel.setPackagesPlayerFullScreen(false)
                    },
                    modifier = Modifier.fillMaxSize(),
                    viewModel = viewModel
                )
            }

            if (showAiHelpChat) {
                AiHelpChatScreen(
                    viewModel = viewModel,
                    onClose = { viewModel.setAiHelpChatOpen(false) }
                )
            }
        }
    }
}

@Composable
fun SegmentedCodeInput(
    value: String,
    onValueChange: (String) -> Unit,
    maxLength: Int = 6,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }

    Box(
        modifier = modifier
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                focusRequester.requestFocus()
            },
        contentAlignment = Alignment.Center
    ) {
        // Invisible input text field that spans the whole area
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = { newVal ->
                val filtered = newVal.filter { it.isLetterOrDigit() }
                if (filtered.length <= maxLength) {
                    onValueChange(filtered.uppercase())
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activation_code_input")
                .focusRequester(focusRequester)
                .graphicsLayer(alpha = 0f), // Make it invisible but still focusable
            singleLine = true
        )

        // Row of beautiful, glossy character boxes representing each digit
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            for (i in 0 until maxLength) {
                val char = value.getOrNull(i)?.toString() ?: ""
                val isFocused = value.length == i
                val isFilled = char.isNotEmpty()

                val borderAlpha by animateFloatAsState(
                    targetValue = if (isFocused) 1f else if (isFilled) 0.6f else 0.15f,
                    label = "border_alpha"
                )
                val borderColor = if (isFocused) LoopRed else if (isFilled) LoopRed.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f)
                val scale by animateFloatAsState(
                    targetValue = if (isFocused) 1.05f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "cell_scale"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f) // Square box
                        .graphicsLayer(scaleX = scale, scaleY = scale)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isFocused) ObsidianBlack else MidnightGrey.copy(alpha = 0.6f)
                        )
                        .border(
                            width = if (isFocused) 2.dp else 1.dp,
                            color = borderColor.copy(alpha = borderAlpha),
                            shape = RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (char.isNotEmpty()) {
                        Text(
                            text = char,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                    } else if (isFocused) {
                        val cursorAlpha by rememberInfiniteTransition(label = "cursor_blink").animateFloat(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(600, easing = LinearEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "cursor_blink"
                        )
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(18.dp)
                                .graphicsLayer(alpha = cursorAlpha)
                                .background(LoopRed)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LoginScreen(viewModel: MainViewModel) {
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val showXtreamDirectLogin by viewModel.showXtreamDirectLogin.collectAsState()
    
    var loginTab by remember { mutableStateOf(0) } // 0: Access Code, 1: Xtream Direct
    var inputCode by remember { mutableStateOf("") }
    
    // Direct Xtream login states
    var hostInput by remember { mutableStateOf("") }
    var usernameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedFormat by remember { mutableStateOf("") } // "" (Auto), "m3u8", "ts"

    val context = LocalContext.current

    // Aesthetic pulse glow effect in the dark
    val infiniteTransition = rememberInfiniteTransition(label = "ring_glow_transition")
    val scaleAnim by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF03050A),
                        Color(0xFF0C101F),
                        Color(0xFF03050A)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Subtle ambient background spotlight glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(LoopRed.copy(alpha = 0.14f), Color.Transparent),
                        radius = 1500f
                    )
                )
        )

        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Elegant professional logo
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .graphicsLayer {
                        scaleX = scaleAnim
                        scaleY = scaleAnim
                    }
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.Black)
                    .border(
                        border = BorderStroke(2.dp, Brush.linearGradient(listOf(LoopRed, GoldGlow))),
                        shape = RoundedCornerShape(26.dp)
                    )
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.plus_90_logo_1785542948339),
                    contentDescription = "+90 Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(23.dp))
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "مرحباً بك في منصة +90",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.5.sp,
                textAlign = TextAlign.Center
            )

            Text(
                text = "عالمك الرياضي والترفيهي المتكامل بدقة فائقة وبث فوري",
                color = SoftGreyText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Tab switcher between "Code" and "Xtream" if enabled in developer settings
            if (showXtreamDirectLogin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF090D1A))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (loginTab == 0) LoopRed else Color.Transparent)
                            .clickable { loginTab = 0 }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = null,
                                tint = if (loginTab == 0) Color.White else SoftGreyText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "كود التفعيل",
                                color = if (loginTab == 0) Color.White else SoftGreyText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (loginTab == 1) LoopRed else Color.Transparent)
                            .clickable { loginTab = 1 }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = null,
                                tint = if (loginTab == 1) Color.White else SoftGreyText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "حساب Xtream",
                                color = if (loginTab == 1) Color.White else SoftGreyText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Glassmorphic interactive input panel
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(22.dp)
                    ),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF090D1A).copy(alpha = 0.92f)),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (loginTab == 0 || !showXtreamDirectLogin) {
                        // Activation Code Tab Content
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stars,
                                contentDescription = null,
                                tint = GoldGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "رمز تفعيل الحساب",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "أدخل رمز الاشتراك المخصص لك للاتصال الفوري بمركز البث",
                            color = SoftGreyText,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        OutlinedTextField(
                            value = inputCode,
                            onValueChange = { newVal ->
                                val sanitized = newVal.filter { it.isLetterOrDigit() }.uppercase()
                                inputCode = sanitized
                                if (sanitized.matches(Regex("^A[1-9]$"))) {
                                    viewModel.loginWithCode(sanitized)
                                }
                            },
                            placeholder = {
                                Text(
                                    text = "أدخل كود التفعيل هنا (مثال: A1)...",
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.3f),
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            },
                            leadingIcon = {
                                if (inputCode.isNotEmpty()) {
                                    IconButton(onClick = { inputCode = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "مسح الكود",
                                            tint = Color.White.copy(alpha = 0.5f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.VpnKey,
                                    contentDescription = "مفتاح الدخول",
                                    tint = LoopRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                letterSpacing = 2.sp
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LoopRed,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                focusedContainerColor = Color(0xFF03050A),
                                unfocusedContainerColor = Color(0xFF03050A).copy(alpha = 0.6f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("activation_code_input")
                                .onKeyEvent { keyEvent ->
                                    if (keyEvent.type == KeyEventType.KeyDown && 
                                        (keyEvent.key == Key.Enter || keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.NumPadEnter)) {
                                        if (inputCode.trim().isNotEmpty()) {
                                            viewModel.loginWithCode(inputCode.trim())
                                        } else {
                                            Toast.makeText(context, "الرجاء إدخال كود تفعيل صالح!", Toast.LENGTH_SHORT).show()
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                }
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        errorMessage?.let { err ->
                            Text(
                                text = err,
                                color = LoopRedGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            )
                        }

                        Button(
                            onClick = {
                                if (inputCode.trim().isNotEmpty()) {
                                    viewModel.loginWithCode(inputCode.trim())
                                } else {
                                    Toast.makeText(context, "الرجاء إدخال كود تفعيل صالح!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("login_submit_btn")
                                .tvFocusable(shape = RoundedCornerShape(12.dp), glowColor = GoldGlow),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LoopRed,
                                disabledContainerColor = LoopRed.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !isLoading
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Login, contentDescription = "بوابة", tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "تسجيل الدخول والمزامنة الفورية",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    } else {
                        // Xtream Direct Account Login Tab Content
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = null,
                                tint = GoldGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "بيانات سيرفر Xtream Codes",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "أدخل رابط السيرفر واسم المستخدم وكلمة المرور للاتصال المباشر",
                            color = SoftGreyText,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Host Input
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text("رابط السيرفر / Host URL", fontSize = 11.sp) },
                            placeholder = { Text("http://example.com:8080", fontSize = 11.sp, color = Color.White.copy(alpha = 0.3f)) },
                            leadingIcon = {
                                Icon(Icons.Default.Dns, contentDescription = null, tint = LoopRed, modifier = Modifier.size(18.dp))
                            },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LoopRed,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                focusedContainerColor = Color(0xFF03050A),
                                unfocusedContainerColor = Color(0xFF03050A).copy(alpha = 0.6f),
                                focusedLabelColor = LoopRed,
                                unfocusedLabelColor = SoftGreyText
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Username Input
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text("اسم المستخدم / Username", fontSize = 11.sp) },
                            placeholder = { Text("اسم المستخدم لحسابك...", fontSize = 11.sp, color = Color.White.copy(alpha = 0.3f)) },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = LoopRed, modifier = Modifier.size(18.dp))
                            },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LoopRed,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                focusedContainerColor = Color(0xFF03050A),
                                unfocusedContainerColor = Color(0xFF03050A).copy(alpha = 0.6f),
                                focusedLabelColor = LoopRed,
                                unfocusedLabelColor = SoftGreyText
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Password Input
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("كلمة المرور / Password", fontSize = 11.sp) },
                            placeholder = { Text("كلمة المرور...", fontSize = 11.sp, color = Color.White.copy(alpha = 0.3f)) },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = LoopRed, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        tint = SoftGreyText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LoopRed,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                focusedContainerColor = Color(0xFF03050A),
                                unfocusedContainerColor = Color(0xFF03050A).copy(alpha = 0.6f),
                                focusedLabelColor = LoopRed,
                                unfocusedLabelColor = SoftGreyText
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Format selection row (Auto, m3u8, ts)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("صيغة البث المباشر:", color = SoftGreyText, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    Pair("", "تلقائي"),
                                    Pair("m3u8", "m3u8"),
                                    Pair("ts", "ts")
                                ).forEach { (fmtKey, fmtLabel) ->
                                    val isFmtSelected = selectedFormat == fmtKey
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isFmtSelected) LoopRed else Color(0xFF14192C))
                                            .clickable { selectedFormat = fmtKey }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = fmtLabel,
                                            color = if (isFmtSelected) Color.White else SoftGreyText,
                                            fontSize = 10.sp,
                                            fontWeight = if (isFmtSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        errorMessage?.let { err ->
                            Text(
                                text = err,
                                color = LoopRedGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            )
                        }

                        Button(
                            onClick = {
                                if (hostInput.trim().isEmpty() || usernameInput.trim().isEmpty() || passwordInput.trim().isEmpty()) {
                                    Toast.makeText(context, "يرجى تعبئة كافة بيانات السيرفر!", Toast.LENGTH_SHORT).show()
                                } else {
                                    viewModel.loginWithXtreamDirect(hostInput.trim(), usernameInput.trim(), passwordInput.trim(), selectedFormat)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .tvFocusable(shape = RoundedCornerShape(12.dp), glowColor = GoldGlow),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LoopRed,
                                disabledContainerColor = LoopRed.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !isLoading
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CloudSync, contentDescription = "دخول", tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "اتصال وتحميل القنوات والمكتبة",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Professional Support Notice Footer
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/jdj_q"))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "لا يمكن فتح تليجرام حالياً", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.05f)), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HeadsetMic,
                    contentDescription = "Telegram Support",
                    tint = GoldGlow,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "طلب كود تفعيل أو دعم فني فوري عبر تليجرام",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun DashboardScreen(viewModel: MainViewModel) {
    val activeAccount by viewModel.activeAccount.collectAsState()
    val channels by viewModel.channels.collectAsState()
    val movies by viewModel.movies.collectAsState()
    val series by viewModel.series.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val selectedMovie by viewModel.selectedMovie.collectAsState()
    val selectedSeries by viewModel.selectedSeries.collectAsState()

    var activeTab by remember { mutableStateOf("channels") } // "channels", "movies", "series", "favorites", "news"
    var isDrawerOpen by remember { mutableStateOf(false) }
    var librarySubTab by remember { mutableStateOf("movies") } // "movies", "series"
    val mainChannels by viewModel.mainChannels.collectAsState()

    val showNewsTabOnline by viewModel.showNewsTab.collectAsState()
    val showChatTabOnline by viewModel.showChatTab.collectAsState()
    val showMainChannelsTabOnline by viewModel.showMainChannelsTab.collectAsState()
    val showPackagesSectionOnline by viewModel.showPackagesSection.collectAsState()

    LaunchedEffect(activeAccount, showNewsTabOnline, showChatTabOnline, showMainChannelsTabOnline, showPackagesSectionOnline) {
        val allowedTypes = activeAccount?.allowedTypes ?: listOf("live", "movies", "series")
        val availableTabs = buildList {
            if (allowedTypes.contains("live")) {
                add("channels")
                if (showMainChannelsTabOnline) add("main_channels")
            }
            if (allowedTypes.contains("movies") || allowedTypes.contains("series")) {
                add("library")
            }
            add("favorites")
            if (showPackagesSectionOnline) add("packages")
            if (showNewsTabOnline) add("news")
            if (showChatTabOnline) add("chat")
        }
        if (!availableTabs.contains(activeTab) && availableTabs.isNotEmpty()) {
            activeTab = availableTabs.first()
        }
    }

    // Real quality-checking dialog and download parameters
    var showQualityDialog by remember { mutableStateOf(false) }
    var detectedQualities by remember { mutableStateOf<List<String>>(emptyList()) }
    var isCheckingQualities by remember { mutableStateOf(false) }
    var pendingDownloadData by remember { mutableStateOf<Pair<String, String>?>(null) } // Title, StreamUrl
    var pendingPosterUrl by remember { mutableStateOf("") }
    var pendingId by remember { mutableStateOf("") }
    var showDownloadDialog by remember { mutableStateOf(false) }
    
    // Smooth background automated local downloading tracking blocks
    val processingDownloadItem by viewModel.downloadingItem.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val downloadPhase by viewModel.downloadPhase.collectAsState()
    var detectedDownloadQuality by remember { mutableStateOf("") }

    LaunchedEffect(pendingDownloadData) {
        val data = pendingDownloadData
        if (data != null) {
            isCheckingQualities = true
            try {
                detectedQualities = discoverAvailableQualities(data.second)
            } catch (e: Exception) {
                detectedQualities = listOf("1080p Full HD (الدقة الفعلية المتاحة)")
            } finally {
                isCheckingQualities = false
            }
        }
    }

    val context = LocalContext.current
    val autoLandscape by viewModel.autoLandscape.collectAsState()
    val activity = remember(context) { context.findActivity() }

    LaunchedEffect(autoLandscape) {
        activity?.requestedOrientation = if (autoLandscape) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Effect showing Toast when download status changes
    LaunchedEffect(downloadPhase) {
        if (downloadPhase == "completed") {
            Toast.makeText(context, "تم تحميل الفيديو بنجاح وحفظه في قسم التحميلات!", Toast.LENGTH_LONG).show()
        } else if (downloadPhase == "failed") {
            Toast.makeText(context, "عذراً، فشل تحميل هذا الفيديو. يرجى التحقق من اتصالك بالإنترنت والسرعة.", Toast.LENGTH_LONG).show()
        }
    }

    // Tab categories filter mapping
    val currentTabCategoryType = when (activeTab) {
        "channels" -> "channel"
        "main_channels" -> "exclusive"
        "library" -> if (librarySubTab == "series") "series" else "movie"
        "movies" -> "movie"
        "series" -> "series"
        else -> "all"
    }

    val filteredCategories = remember(categories, currentTabCategoryType) {
        if (currentTabCategoryType == "all") {
            emptyList()
        } else {
            categories.filter { it.type == currentTabCategoryType }
        }
    }

    // Safely reset chosen category when tab shifts to avoid showing category items from other tabs
    LaunchedEffect(activeTab, librarySubTab) {
        viewModel.selectCategory("all")
        viewModel.updateSearchQuery("")
        if (activeTab != "channels" && activeTab != "main_channels" && viewModel.playingIsLive.value && viewModel.playingStreamUrl.value != null) {
            viewModel.setLivePlayerFullScreen(true)
        }
        if (activeTab == "library") {
            if (librarySubTab == "movies") {
                viewModel.loadMoviesOnDemand()
            } else if (librarySubTab == "series") {
                viewModel.loadSeriesOnDemand()
            }
        } else if (activeTab == "movies") {
            viewModel.loadMoviesOnDemand()
        } else if (activeTab == "series") {
            viewModel.loadSeriesOnDemand()
        }
    }

    // Filter contents dynamically based on selected tabs/searches
    val categoryName = remember(categories, selectedCategory) {
        categories.find { it.id == selectedCategory }?.name
    }

    val filteredChannels = remember(channels, selectedCategory, categoryName, searchQuery) {
        channels.filter {
            val matchesCategory = selectedCategory == "all" || 
                    it.category.trim().equals(selectedCategory.trim(), ignoreCase = true) || 
                    (categoryName != null && it.category.trim().equals(categoryName.trim(), ignoreCase = true))
            matchesCategory && (searchQuery.isEmpty() || it.name.contains(searchQuery, ignoreCase = true))
        }
    }
    val filteredMainChannels = remember(mainChannels, searchQuery) {
        mainChannels.filter {
            searchQuery.isEmpty() || it.name.contains(searchQuery, ignoreCase = true)
        }
    }
    val filteredMovies = remember(movies, selectedCategory, categoryName, searchQuery) {
        movies.filter {
            val matchesCategory = selectedCategory == "all" || 
                    it.category.trim().equals(selectedCategory.trim(), ignoreCase = true) || 
                    (categoryName != null && it.category.trim().equals(categoryName.trim(), ignoreCase = true))
            matchesCategory && (searchQuery.isEmpty() || it.title.contains(searchQuery, ignoreCase = true))
        }
    }
    val filteredSeries = remember(series, selectedCategory, categoryName, searchQuery) {
        series.filter {
            val matchesCategory = selectedCategory == "all" || 
                    it.category.trim().equals(selectedCategory.trim(), ignoreCase = true) || 
                    (categoryName != null && it.category.trim().equals(categoryName.trim(), ignoreCase = true))
            matchesCategory && (searchQuery.isEmpty() || it.title.contains(searchQuery, ignoreCase = true))
        }
    }

    // Favorites mapping
    val favoritesSet by viewModel.favorites.collectAsState()
    val favoriteChannels = remember(channels, favoritesSet) { channels.filter { favoritesSet.contains(it.id) } }
    val favoriteMovies = remember(movies, favoritesSet) { movies.filter { favoritesSet.contains(it.id) } }
    val favoriteSeries = remember(series, favoritesSet) { series.filter { favoritesSet.contains(it.id) } }

    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        topBar = {
            if (activeTab != "profile" && activeTab != "reels" && activeTab != "chat") {
                if (!isLandscape) {
                // Minimal header top layout shown in portrait
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianBlack)
                        .statusBarsPadding()
                        .padding(vertical = 4.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Left side: Three lines menu button for Settings Drawer
                            IconButton(
                                onClick = { isDrawerOpen = true },
                                modifier = Modifier
                                    .size(40.dp)
                                    .tvFocusable(shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "القائمة الجانبية",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            // Center: +90 Branding
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.Green)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "+90",
                                    color = Color.White,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.SansSerif
                                )
                            }

                            // Right side: Notifications, Favorites and Telegram
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val showNotificationIcon by viewModel.showNotificationIcon.collectAsState()
                                if (showNotificationIcon) {
                                    // Notification Bell
                                    IconButton(
                                        onClick = { activeTab = "notifications" },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(if (activeTab == "notifications") GoldGlow.copy(alpha = 0.2f) else MidnightGrey)
                                            .tvFocusable(shape = CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Notifications,
                                            contentDescription = "الإشعارات",
                                            tint = if (activeTab == "notifications") GoldGlow else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                // Favorites Button
                                IconButton(
                                    onClick = { activeTab = "favorites" },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (activeTab == "favorites") LoopRed.copy(alpha = 0.2f) else MidnightGrey)
                                        .tvFocusable(shape = CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = "المفضلة",
                                        tint = if (activeTab == "favorites") LoopRed else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Telegram Button
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF229ED9).copy(alpha = 0.12f))
                                        .tvFocusable(shape = CircleShape, onClick = {
                                            try {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/jdj_q"))
                                                context.startActivity(intent)
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "لا يمكن فتح تليجرام حالياً", Toast.LENGTH_SHORT).show()
                                            }
                                        })
                                        .padding(3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Hand-etched elegant vector plane
                                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                                        val r = size.minDimension / 2
                                        drawCircle(
                                            color = Color(0xFF229ED9),
                                            radius = r
                                        )
                                        val p = androidx.compose.ui.graphics.Path().apply {
                                            moveTo(r * 0.72f, r * 0.95f)
                                            lineTo(r * 1.45f, r * 0.60f)
                                            lineTo(r * 0.60f, r * 1.08f)
                                            close()
                                        }
                                        val p2 = androidx.compose.ui.graphics.Path().apply {
                                            moveTo(r * 0.60f, r * 1.08f)
                                            lineTo(r * 0.72f, r * 0.95f)
                                            lineTo(r * 1.15f, r * 1.25f)
                                            lineTo(r * 1.45f, r * 0.60f)
                                            lineTo(r * 0.52f, r * 0.96f)
                                            close()
                                        }
                                        drawPath(path = p, color = Color(0xFFB0DDFC))
                                        drawPath(path = p2, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Ultra compact landscape top bar as requested
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianBlack)
                        .padding(vertical = 2.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Left side: Three lines menu button for Settings Drawer (Smaller!)
                            IconButton(
                                onClick = { isDrawerOpen = true },
                                modifier = Modifier
                                    .size(32.dp)
                                    .tvFocusable(shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "القائمة الجانبية",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // Center: 25 Live Title (Smaller!)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Loop",
                                    color = LoopRed,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.SansSerif
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Live",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.SansSerif
                                )
                            }

                            // Notification Bell (Landscape)
                            val showNotificationIcon by viewModel.showNotificationIcon.collectAsState()
                            if (showNotificationIcon) {
                                IconButton(
                                    onClick = { activeTab = "notifications" },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (activeTab == "notifications") GoldGlow.copy(alpha = 0.2f) else MidnightGrey)
                                        .tvFocusable(shape = CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = "الإشعارات",
                                        tint = if (activeTab == "notifications") GoldGlow else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.width(6.dp))

                            // Right side: Telegram (Smaller!)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF229ED9).copy(alpha = 0.12f))
                                    .tvFocusable(shape = CircleShape, onClick = {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/jdj_q"))
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "لا يمكن فتح تليجرام حالياً", Toast.LENGTH_SHORT).show()
                                        }
                                    })
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                                    val r = size.minDimension / 2
                                    drawCircle(
                                        color = Color(0xFF229ED9),
                                        radius = r
                                    )
                                    val p = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(r * 0.72f, r * 0.95f)
                                        lineTo(r * 1.45f, r * 0.60f)
                                        lineTo(r * 0.60f, r * 1.08f)
                                        close()
                                    }
                                    val p2 = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(r * 0.60f, r * 1.08f)
                                        lineTo(r * 0.72f, r * 0.95f)
                                        lineTo(r * 1.15f, r * 1.25f)
                                        lineTo(r * 1.45f, r * 0.60f)
                                        lineTo(r * 0.52f, r * 0.96f)
                                        close()
                                    }
                                    drawPath(path = p, color = Color(0xFFB0DDFC))
                                    drawPath(path = p2, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
            }
        },
        bottomBar = {
            if (!isLandscape && activeTab != "profile" && activeTab != "reels" && activeTab != "chat") {
                // Highly Professional Glassmorphic-style Bottom Navigation Dock
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xEE111422), // 93% opacity dark premium blue/grey
                                        Color(0xEE080A12)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.12f),
                                        Color.White.copy(alpha = 0.04f)
                                    )
                                ),
                                shape = RoundedCornerShape(32.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val showNewsTabOnline by viewModel.showNewsTab.collectAsState()
                            val showChatTabOnline by viewModel.showChatTab.collectAsState()
                            val showMainChannelsTabOnline by viewModel.showMainChannelsTab.collectAsState()
                            val showPackagesSectionOnline by viewModel.showPackagesSection.collectAsState()
                            
                            val allowedTypes = activeAccount?.allowedTypes ?: listOf("live", "movies", "series")

                            val tabs = buildList {
                                if (allowedTypes.contains("live")) {
                                    add(Triple("channels", Icons.Default.Home, "الرئيسية"))
                                }
                                if (allowedTypes.contains("movies")) {
                                    add(Triple("movies", Icons.Default.Movie, "الأفلام"))
                                }
                                if (allowedTypes.contains("series")) {
                                    add(Triple("series", Icons.Default.Tv, "المسلسلات"))
                                }
                                if (showPackagesSectionOnline) {
                                    add(Triple("packages", Icons.Default.Dashboard, "الباقات"))
                                }
                                if (showNewsTabOnline) {
                                    add(Triple("news", Icons.Default.EmojiEvents, "المباريات"))
                                }
                                if (showChatTabOnline) {
                                    add(Triple("chat", Icons.Default.Forum, "الدردشة"))
                                }
                            }

                            val tabCount = tabs.size
                            val itemPaddingHorizontal = if (tabCount > 5) 8.dp else 12.dp
                            val itemPaddingVertical = if (tabCount > 5) 6.dp else 8.dp
                            val iconSize = if (tabCount > 5) 18.dp else 20.dp
                            val fontSize = if (tabCount > 5) 10.sp else 11.sp

                            tabs.forEach { (tabId, icon, label) ->
                                val isSelected = activeTab == tabId
                                val scale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.05f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessLow
                                    ),
                                    label = "nav_item_scale"
                                )

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(
                                            if (isSelected) LoopRed.copy(alpha = 0.15f) else Color.Transparent
                                        )
                                        .tvFocusable(shape = RoundedCornerShape(24.dp), onClick = { activeTab = tabId })
                                        .padding(horizontal = itemPaddingHorizontal, vertical = itemPaddingVertical),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (isSelected) LoopRed else Color.White.copy(alpha = 0.45f),
                                            modifier = Modifier
                                                .size(iconSize)
                                                .graphicsLayer {
                                                    scaleX = scale
                                                    scaleY = scale
                                                }
                                        )
                                        
                                        AnimatedVisibility(
                                            visible = isSelected,
                                            enter = fadeIn(animationSpec = tween(200)) + expandHorizontally(expandFrom = Alignment.Start, animationSpec = tween(200)),
                                            exit = fadeOut(animationSpec = tween(200)) + shrinkHorizontally(shrinkTowards = Alignment.Start, animationSpec = tween(200))
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = label,
                                                    color = LoopRed,
                                                    fontSize = fontSize,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Clip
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
        },
        containerColor = ObsidianBlack
    ) { padValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padValues)
                .background(ObsidianBlack)
        ) {
            if (isLandscape) {
                // Modern double-pane layout with unified navigation side bar for landscape devices
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left element of Row: Main Section Details
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        // Clean status row without statusBarsPadding to avoid extra vertical spacing
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "حساب Xtream IPTV مفعّل ونشط",
                                color = SoftGreyText,
                                fontSize = 11.sp
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            TabContent(
                                activeTab = activeTab,
                                librarySubTab = librarySubTab,
                                onLibrarySubTabChange = { librarySubTab = it },
                                filteredCategories = filteredCategories,
                                selectedCategory = selectedCategory,
                                searchQuery = searchQuery,
                                filteredChannels = filteredChannels,
                                filteredMainChannels = filteredMainChannels,
                                filteredMovies = filteredMovies,
                                filteredSeries = filteredSeries,
                                favoriteChannels = favoriteChannels,
                                favoriteMovies = favoriteMovies,
                                favoriteSeries = favoriteSeries,
                                viewModel = viewModel,
                                onBackToChannels = { activeTab = "channels" }
                            )
                        }
                    }

                    // Divider Line
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(Color.White.copy(alpha = 0.05f))
                    )

                    // Right navigation bar for landscape - designed to be small, compact, and fully scrollable
                    Column(
                        modifier = Modifier
                            .width(72.dp)
                            .fillMaxHeight()
                            .background(MidnightGrey)
                            .navigationBarsPadding()
                            .padding(vertical = 8.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val showNewsTabOnline by viewModel.showNewsTab.collectAsState()
                        val showChatTabOnline by viewModel.showChatTab.collectAsState()
                        val showMainChannelsTabOnline by viewModel.showMainChannelsTab.collectAsState()
                        val showPackagesSectionOnline by viewModel.showPackagesSection.collectAsState()
                        val showReelsSectionOnline by viewModel.showReelsSection.collectAsState()
                        
                        val allowedTypes = activeAccount?.allowedTypes ?: listOf("live", "movies", "series")

                        val tabs = buildList {
                            if (allowedTypes.contains("live")) {
                                add(Triple("channels", Icons.Default.Home, "الرئيسية"))
                            }
                            if (allowedTypes.contains("movies")) {
                                add(Triple("movies", Icons.Default.Movie, "الأفلام"))
                            }
                            if (allowedTypes.contains("series")) {
                                add(Triple("series", Icons.Default.Tv, "المسلسلات"))
                            }
                            if (showPackagesSectionOnline) {
                                add(Triple("packages", Icons.Default.Dashboard, "الباقات"))
                            }
                            add(Triple("favorites", Icons.Default.Favorite, "المفضلة"))
                            if (showNewsTabOnline) {
                                add(Triple("news", Icons.Default.EmojiEvents, "المباريات"))
                            }
                            if (showChatTabOnline) {
                                add(Triple("chat", Icons.Default.Forum, "الدردشة"))
                            }
                        }

                        tabs.forEach { (tabId, icon, label) ->
                            val isSelected = activeTab == tabId
                            val activeColor = if (isSelected) LoopRed else SoftGreyText
                            val bgAlpha = if (isSelected) 0.08f else 0f

                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = bgAlpha))
                                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = { activeTab = tabId })
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = activeColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = label,
                                    color = activeColor,
                                    fontSize = 8.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                // Portrait Main Tab content switcher
                TabContent(
                    activeTab = activeTab,
                    librarySubTab = librarySubTab,
                    onLibrarySubTabChange = { librarySubTab = it },
                    filteredCategories = filteredCategories,
                    selectedCategory = selectedCategory,
                    searchQuery = searchQuery,
                    filteredChannels = filteredChannels,
                    filteredMainChannels = filteredMainChannels,
                    filteredMovies = filteredMovies,
                    filteredSeries = filteredSeries,
                    favoriteChannels = favoriteChannels,
                    favoriteMovies = favoriteMovies,
                    favoriteSeries = favoriteSeries,
                    viewModel = viewModel,
                    onBackToChannels = { activeTab = "channels" }
                )
            }

            // Real Quality check and custom selection Dialog
            if (showQualityDialog) {
                Dialog(onDismissRequest = { showQualityDialog = false }) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MidnightGrey,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "فحص الجودة الفعلية للبث",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            if (isCheckingQualities) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(vertical = 24.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = LoopRed,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "جاري الاتصال بالسيرفر لفحص جودة الفيديو الحقيقية المتاحة...",
                                        color = SoftGreyText,
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                Text(
                                    text = "الجودات الحقيقية المتوفرة حالياً على رابط الفيديو:",
                                    color = GoldGlow,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center
                                )

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    detectedQualities.forEach { quality ->
                                        Button(
                                            onClick = {
                                                val data = pendingDownloadData
                                                if (data != null) {
                                                    detectedDownloadQuality = quality
                                                    val dl = LocalDownload(
                                                        id = pendingId,
                                                        title = data.first,
                                                        posterUrl = pendingPosterUrl,
                                                        videoUrl = data.second,
                                                        quality = quality,
                                                        timestamp = System.currentTimeMillis()
                                                    )
                                                    viewModel.startDownload(dl)
                                                    showDownloadDialog = true
                                                    showQualityDialog = false
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ObsidianBlack),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(10.dp))
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(text = quality, color = Color.White, fontSize = 11.sp)
                                                Icon(
                                                    imageVector = Icons.Default.CloudDownload,
                                                    contentDescription = null,
                                                    tint = LoopRed,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                OutlinedButton(
                                    onClick = { showQualityDialog = false },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftGreyText),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("إلغاء", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Cinematic Movie details dialog
            selectedMovie?.let { movie ->
                MovieDetailsDialog(
                    movie = movie,
                    isFavorite = favoritesSet.contains(movie.id),
                    onToggleFavorite = { viewModel.toggleFavorite(movie.id) },
                    onPlay = { viewModel.startPlaying(it, movie.title, isLive = false) },
                    onDownload = { m ->
                        pendingId = m.id
                        pendingPosterUrl = m.posterUrl
                        pendingDownloadData = Pair(m.title, m.streamUrl)
                        isCheckingQualities = true
                        showQualityDialog = true
                    },
                    onDismiss = { viewModel.selectMovie(null) }
                )
            }

            // TV Series expansion dialog
            selectedSeries?.let { series ->
                val seasons by viewModel.seasons.collectAsState()
                val episodes by viewModel.episodes.collectAsState()
                val isLoadingEpisodes by viewModel.isLoading.collectAsState()

                SeriesDetailsDialog(
                    series = series,
                    seasons = seasons,
                    episodes = episodes,
                    isLoadingEpisodes = isLoadingEpisodes,
                    isFavorite = favoritesSet.contains(series.id),
                    onToggleFavorite = { viewModel.toggleFavorite(series.id) },
                    onPlayEpisode = { ep -> viewModel.startPlaying(ep.streamUrl, ep.title, isLive = false) },
                    onDownloadEpisode = { ep ->
                        pendingId = ep.id
                        pendingPosterUrl = series.posterUrl
                        pendingDownloadData = Pair("${series.title} - ${ep.title}", ep.streamUrl)
                        isCheckingQualities = true
                        showQualityDialog = true
                    },
                    onSeasonTabSelected = { seasonId -> viewModel.loadEpisodes(series.id, seasonId) },
                    onDismiss = { viewModel.selectSeries(null) }
                )
            }

            // Download progress dialog (fully backgroundable, customizable and non-blocking)
            if (showDownloadDialog && processingDownloadItem != null) {
                Dialog(onDismissRequest = { showDownloadDialog = false }) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MidnightGrey,
                        modifier = Modifier.width(280.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier.size(80.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    progress = { if (downloadPhase == "downloading") downloadProgress else 0.1f },
                                    color = LoopRed,
                                    strokeWidth = 6.dp,
                                    modifier = Modifier.size(72.dp)
                                )
                                Icon(
                                    imageVector = if (downloadPhase == "analyzing") Icons.Default.Search else Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            Text(
                                text = if (downloadPhase == "analyzing") "جاري فحص دقة وجودة البث الفعلي..." else "جاري تحميل الملف محلياً...",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            if (downloadPhase != "analyzing") {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "${(downloadProgress * 100).toInt()}%",
                                    color = GoldGlow,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { downloadProgress },
                                    color = LoopRed,
                                    trackColor = Color.White.copy(alpha = 0.1f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = { showDownloadDialog = false },
                                colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("المتابعة في الخلفية والتصفح", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = { 
                                    viewModel.cancelDownload()
                                    showDownloadDialog = false 
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("إلغاء التحميل", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "المنفذ: آمن وسريع جداً ويبدأ تلقائياً عند الاتصال بالشبكة",
                                color = SoftGreyText,
                                fontSize = 9.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // Custom Left Sliding Drawer for Settings
    if (isDrawerOpen) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Semi-transparent background dim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable { isDrawerOpen = false }
                )

                // Drawer content sliding from Left - Ultra Premium Design
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.85f)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF0F111E),
                                    Color(0xFF070911)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFE5A93C).copy(alpha = 0.35f), // Premium Gold Glow
                                    Color(0xFFEF4444).copy(alpha = 0.2f),  // Loop Red Glow
                                    Color.Transparent
                                )
                            ),
                            shape = RoundedCornerShape(0.dp)
                        )
                        .clickable(enabled = false) {}
                        .align(Alignment.CenterStart)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        // Premium Drawer Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0A0C16))
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    tint = GoldGlow,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "الإعدادات والتحكم",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "تطبيق +90 سينما",
                                        color = GoldGlow,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            IconButton(
                                onClick = { isDrawerOpen = false },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color.White.copy(alpha = 0.05f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "إغلاق",
                                    tint = Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Settings Panel content
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .weight(1f)
                        ) {
                            SettingsPanel(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
    }
}


@Composable
fun DownloadsTab(viewModel: MainViewModel) {
    val context = LocalContext.current
    val savedOfflineList by viewModel.downloads.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "مكتبة التنزيلات والتشغيل بدون إنترنت",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        if (savedOfflineList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = SoftGreyText.copy(alpha = 0.5f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "مكتبة التنزيلات فارغة حالياً.",
                        color = SoftGreyText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "يمكنك تنزيل الأفلام والحلقات لتشغيلها في أي وقت ومن دون إنترنت.",
                        color = SoftGreyText.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(savedOfflineList) { download ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)),
                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SafeAsyncImage(
                                model = download.posterUrl,
                                contentDescription = download.title,
                                modifier = Modifier
                                    .size(width = 70.dp, height = 100.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = download.title,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.Green.copy(alpha = 0.15f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = download.quality.ifEmpty { "1080p FHD" },
                                            color = Color.Green,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "جاهز للتشغيل",
                                        color = SoftGreyText,
                                        fontSize = 10.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { viewModel.startPlaying(download.videoUrl, download.title, isLive = false) },
                                        modifier = Modifier.height(36.dp),
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("تشغيل", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.deleteDownload(download.id)
                                            Toast.makeText(context, "تم الحذف من القائمة", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.height(36.dp),
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftGreyText),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("حذف", fontSize = 11.sp)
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
fun TabContent(
    activeTab: String,
    librarySubTab: String,
    onLibrarySubTabChange: (String) -> Unit,
    filteredCategories: List<IPTVCategory>,
    selectedCategory: String,
    searchQuery: String,
    filteredChannels: List<Channel>,
    filteredMainChannels: List<Channel> = emptyList(),
    filteredMovies: List<Movie>,
    filteredSeries: List<Series>,
    favoriteChannels: List<Channel>,
    favoriteMovies: List<Movie>,
    favoriteSeries: List<Series>,
    viewModel: MainViewModel,
    onBackToChannels: () -> Unit = {}
) {
    var selectedMainCategoryNetwork by remember { mutableStateOf<String?>(null) }
    val categories by viewModel.categories.collectAsState()
    val mainChannels by viewModel.mainChannels.collectAsState()
    val isChannelsLoading by viewModel.isChannelsLoading.collectAsState()
    val isMoviesLoading by viewModel.isMoviesLoading.collectAsState()
    val isSeriesLoading by viewModel.isSeriesLoading.collectAsState()
    val cardColumns by viewModel.cardColumnsCount.collectAsState()
    val favoritesSet by viewModel.favorites.collectAsState()
    val activeAccount by viewModel.activeAccount.collectAsState()

    val playingStreamUrl by viewModel.playingStreamUrl.collectAsState()
    val playingIsLive by viewModel.playingIsLive.collectAsState()
    val playingTitle by viewModel.playingTitle.collectAsState()
    val playingUserAgent by viewModel.playingUserAgent.collectAsState()
    val isLivePlayerFullScreen by viewModel.isLivePlayerFullScreen.collectAsState()
    val autoLandscape by viewModel.autoLandscape.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        if (activeTab != "favorites" && activeTab != "settings" && activeTab != "about" && activeTab != "news" && activeTab != "chat" && activeTab != "packages" && activeTab != "reels") {
            // High level Search field
            SearchBarWidget(
                query = searchQuery,
                placeholder = if (activeTab == "main_channels") "ابحث في القنوات الرئيسية..." else "ابحث بالاسم هنا...",
                onQueryChange = { viewModel.updateSearchQuery(it) }
            )

            // Dynamic categories horizontal shelf
            CategoryRow(
                categories = filteredCategories,
                selectedCategory = selectedCategory,
                onSelectCategory = { viewModel.selectCategory(it) }
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (activeTab) {
                "channels" -> {
                    if (isChannelsLoading) {
                        ModernLineLoader()
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (selectedMainCategoryNetwork != null) {
                                // Show channels inside the selected custom category
                                val currentCategoryChannels = mainChannels.filter { it.category == selectedMainCategoryNetwork }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { selectedMainCategoryNetwork = null },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("رجوع", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    val netTitle = when(selectedMainCategoryNetwork) {
                                        "bein1080" -> "beIN Sports (1080p)"
                                        "bein740" -> "beIN Sports (740p)"
                                        "bein480" -> "beIN Sports (480p)"
                                        "bein240" -> "beIN Sports (240p)"
                                        "alwan" -> "قنوات Alwan sports"
                                        else -> selectedMainCategoryNetwork ?: ""
                                    }
                                    Text(
                                        text = netTitle,
                                        color = LoopRedGlow,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }

                                if (currentCategoryChannels.isEmpty()) {
                                    EmptyStateView("لا توجد قنوات متاحة في هذه الباقة حالياً.")
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(cardColumns),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("channels_grid"),
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(currentCategoryChannels, key = { it.id }) { chan ->
                                            MainChannelGridCard(
                                                chan = chan,
                                                isFavorite = favoritesSet.contains(chan.id),
                                                onToggleFavorite = { viewModel.toggleFavorite(chan.id) }
                                            ) {
                                                viewModel.startPlaying(chan.streamUrl, chan.name, isLive = true, forceRawUrl = true, userAgent = chan.userAgent, forcedFormat = chan.forcedFormat)
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Default homepage channels list with networks at the top
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(cardColumns),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("channels_grid"),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // General Channels Header
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        Text(
                                            text = "القنوات المباشرة المتاحة أونلاين",
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                        )
                                    }

                                    if (filteredChannels.isEmpty()) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            EmptyStateView("لا توجد قنوات مباشرة بحسب الفئة أو البحث المجرى.")
                                        }
                                    } else {
                                        items(filteredChannels, key = { it.id }) { chan ->
                                            ChannelGridCard(
                                                chan = chan,
                                                isFavorite = favoritesSet.contains(chan.id),
                                                onToggleFavorite = { viewModel.toggleFavorite(chan.id) }
                                            ) {
                                                viewModel.startPlaying(chan.streamUrl, chan.name, isLive = true, userAgent = chan.userAgent, forcedFormat = chan.forcedFormat)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "main_channels" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        val defaultMainNets = listOf(
                            Triple("bein1080", "beIN Sports (1080p)", "https://i.ibb.co/fdg1Yv63/IMG-20260425-180936-479.jpg"),
                            Triple("bein740", "beIN Sports (740p)", "https://i.ibb.co/fdg1Yv63/IMG-20260425-180936-479.jpg"),
                            Triple("bein480", "beIN Sports (SD 480)", "https://i.ibb.co/fdg1Yv63/IMG-20260425-180936-479.jpg"),
                            Triple("bein240", "beIN Sports (LOW 240)", "https://i.ibb.co/fdg1Yv63/IMG-20260425-180936-479.jpg"),
                            Triple("alwan", "قنوات Alwan sports", "https://i.ibb.co/DD5kx3sC/IMG-250.jpg")
                        )
                        val dynamicExclusiveCats = categories.filter { it.type == "exclusive" || it.type == "channel" }
                        val allDisplayCategories = mutableListOf<Triple<String, String, String>>()
                        dynamicExclusiveCats.forEach { cat ->
                            allDisplayCategories.add(
                                Triple(
                                    cat.id,
                                    cat.name,
                                    cat.imageUrl.ifEmpty { "https://i.ibb.co/fdg1Yv63/IMG-20260425-180936-479.jpg" }
                                )
                            )
                        }
                        defaultMainNets.forEach { d ->
                            if (allDisplayCategories.none { it.first == d.first || it.second == d.second }) {
                                allDisplayCategories.add(d)
                            }
                        }

                        if (selectedMainCategoryNetwork == null) {
                            // Professional Video Stream Track Header
                            if (mainChannels.isNotEmpty()) {
                                MainChannelsVideoTrackHeader(
                                    channels = mainChannels,
                                    viewModel = viewModel
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.GridView, contentDescription = null, tint = LoopRed, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "باقات وأقسام القنوات الرئيسية",
                                    color = Color.White,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }

                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(allDisplayCategories) { (netId, title, logo) ->
                                    val count = mainChannels.count { it.category == netId || it.category == title }
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(76.dp)
                                            .tvFocusable(shape = RoundedCornerShape(16.dp), onClick = { selectedMainCategoryNetwork = netId }),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF191920))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color.Black),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                SafeAsyncImage(
                                                    model = logo,
                                                    contentDescription = title,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = title,
                                                    color = Color.White,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = if (count > 0) "$count قنوات فرعية" else "قسم رئيسي",
                                                    color = SoftGreyText,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .background(LoopRed.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                                    .border(1.dp, LoopRed.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "بث مباشر",
                                                    color = Color(0xFFD8B4FE),
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.Default.ArrowBackIosNew,
                                                contentDescription = null,
                                                tint = SoftGreyText,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val activeCatObj = allDisplayCategories.find { it.first == selectedMainCategoryNetwork }
                            val activeCatName = activeCatObj?.second ?: selectedMainCategoryNetwork ?: ""
                            val currentCategoryChannels = mainChannels.filter { 
                                it.category == selectedMainCategoryNetwork || it.category == activeCatName 
                            }
                            
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { selectedMainCategoryNetwork = null },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("رجوع للأقسام", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = activeCatName,
                                    color = LoopRedGlow,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }

                            // Also display Video Track Header for the active category channels
                            if (currentCategoryChannels.isNotEmpty()) {
                                MainChannelsVideoTrackHeader(
                                    channels = currentCategoryChannels,
                                    viewModel = viewModel
                                )
                            }

                            if (currentCategoryChannels.isEmpty()) {
                                EmptyStateView("لا توجد قنوات متاحة في هذه الباقة حالياً.")
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(cardColumns),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("main_channels_grid"),
                                    contentPadding = PaddingValues(bottom = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(currentCategoryChannels, key = { it.id }) { chan ->
                                        MainChannelGridCard(
                                            chan = chan,
                                            isFavorite = favoritesSet.contains(chan.id),
                                            onToggleFavorite = { viewModel.toggleFavorite(chan.id) }
                                        ) {
                                            viewModel.startPlaying(chan.streamUrl, chan.name, isLive = true, forceRawUrl = true, userAgent = chan.userAgent, forcedFormat = chan.forcedFormat)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "notifications" -> {
                    NotificationListView(viewModel)
                }
                "movies" -> {
                    if (isMoviesLoading) {
                        ModernLineLoader()
                    } else if (filteredMovies.isEmpty()) {
                        EmptyStateView("لا توجد أفلام سينمائية بحسب الفئة المرشحة حالياً.")
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("movies_grid"),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            // Cinematic featured hero poster
                            item {
                                CinematicHeroBanner(movie = filteredMovies.first()) {
                                    viewModel.selectMovie(filteredMovies.first())
                                }
                            }

                            // Horizontal scroll categories rows
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp, 16.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(LoopRed)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "الأفلام الأكثر مشاهدة الآن",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }

                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(filteredMovies.take(10)) { movie ->
                                        MovieGridCard(
                                            movie = movie,
                                            isFavorite = favoritesSet.contains(movie.id),
                                            onFavoriteToggle = { viewModel.toggleFavorite(movie.id) }
                                        ) {
                                            viewModel.selectMovie(movie)
                                        }
                                    }
                                }
                            }

                            // Full Grid View Below
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp, 16.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(GoldGlow)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "المكتبة السينمائية الشاملة",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }

                            items(filteredMovies.chunked(cardColumns)) { chunk ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    for (movie in chunk) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            MovieGridCard(
                                                movie = movie,
                                                isFavorite = favoritesSet.contains(movie.id),
                                                onFavoriteToggle = { viewModel.toggleFavorite(movie.id) }
                                            ) {
                                                viewModel.selectMovie(movie)
                                            }
                                        }
                                    }
                                    if (chunk.size < cardColumns) {
                                        for (i in 0 until (cardColumns - chunk.size)) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "series" -> {
                    if (isSeriesLoading) {
                        ModernLineLoader()
                    } else if (filteredSeries.isEmpty()) {
                        EmptyStateView("لا توجد مسلسلات تلفزيونية في الفئة الحالية.")
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("series_grid"),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            // Featured Series Hero Banner
                            item {
                                val topSeries = filteredSeries.first()
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { viewModel.selectSeries(topSeries) }
                                ) {
                                    SafeAsyncImage(
                                        model = topSeries.backdropUrl.ifEmpty { topSeries.posterUrl },
                                        contentDescription = topSeries.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color(0x99000000), Color(0xEE090B14))
                                                )
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(16.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(LoopRed)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text("مسلسل مميز", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = topSeries.title,
                                            color = Color.White,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text(
                                            text = "${topSeries.year} • تقييم ${topSeries.rating}",
                                            color = SoftGreyText,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }

                            // Trending Series Row
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp, 16.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(LoopRed)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "المسلسلات الحصرية الأكثر شهرة",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }

                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(filteredSeries.take(10)) { series ->
                                        SeriesGridCard(
                                            series = series,
                                            isFavorite = favoritesSet.contains(series.id),
                                            onFavoriteToggle = { viewModel.toggleFavorite(series.id) }
                                        ) {
                                            viewModel.selectSeries(series)
                                        }
                                    }
                                }
                            }

                            // Full Grid of Series
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp, 16.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(GoldGlow)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "كافة الأعمال الدرامية",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }

                            items(filteredSeries.chunked(cardColumns)) { chunk ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    for (series in chunk) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            SeriesGridCard(
                                                series = series,
                                                isFavorite = favoritesSet.contains(series.id),
                                                onFavoriteToggle = { viewModel.toggleFavorite(series.id) }
                                            ) {
                                                viewModel.selectSeries(series)
                                            }
                                        }
                                    }
                                    if (chunk.size < cardColumns) {
                                        for (i in 0 until (cardColumns - chunk.size)) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "library" -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Sub-tab Pill Selector inside Library - Professional Design
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF14131C))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val subTabs = listOf(
                                "movies" to ("أفلام سينمائية" to Icons.Default.Movie),
                                "series" to ("مسلسلات درامية" to Icons.Default.Tv)
                            )
                            subTabs.forEach { (key, pair) ->
                                val (label, icon) = pair
                                val isSelected = librarySubTab == key
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) LoopRed else Color.Transparent)
                                        .clickable { onLibrarySubTabChange(key) }
                                        .padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (isSelected) Color.White else SoftGreyText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color.White else SoftGreyText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }

                        // Display active content
                        if (librarySubTab == "movies") {
                            if (isMoviesLoading) {
                                ModernLineLoader()
                            } else if (filteredMovies.isEmpty()) {
                                EmptyStateView("لا توجد أفلام سينمائية بحسب الفئة المرشحة حالياً.")
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("movies_grid"),
                                    contentPadding = PaddingValues(bottom = 16.dp)
                                ) {
                                    // Cinematic featured hero poster
                                    item {
                                        CinematicHeroBanner(movie = filteredMovies.first()) {
                                            viewModel.selectMovie(filteredMovies.first())
                                        }
                                    }

                                    // Horizontal scroll categories rows
                                    item {
                                        Text(
                                            text = "العروض المتاحة الآن للترفيه",
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 12.dp)
                                        )
                                    }

                                    item {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(filteredMovies) { movie ->
                                                MovieGridCard(
                                                    movie = movie,
                                                    isFavorite = favoritesSet.contains(movie.id),
                                                    onFavoriteToggle = { viewModel.toggleFavorite(movie.id) }
                                                ) {
                                                    viewModel.selectMovie(movie)
                                                }
                                            }
                                        }
                                    }

                                    // Dynamic Grid View Below
                                    item {
                                        Text(
                                            text = "كل المجموعات السينمائية",
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 12.dp)
                                        )
                                    }

                                    items(filteredMovies.chunked(cardColumns)) { chunk ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            for (movie in chunk) {
                                                Box(modifier = Modifier.weight(1f)) {
                                                    MovieGridCard(
                                                        movie = movie,
                                                        isFavorite = favoritesSet.contains(movie.id),
                                                        onFavoriteToggle = { viewModel.toggleFavorite(movie.id) }
                                                    ) {
                                                        viewModel.selectMovie(movie)
                                                    }
                                                }
                                            }
                                            // spacer weighting if row incomplete
                                            if (chunk.size < cardColumns) {
                                                for (i in 0 until (cardColumns - chunk.size)) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            if (isSeriesLoading) {
                                ModernLineLoader()
                            } else if (filteredSeries.isEmpty()) {
                                EmptyStateView("لا توجد مسلسلات تلفزيونية في الفئة الحالية.")
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(cardColumns),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("series_grid"),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(filteredSeries) { series ->
                                        SeriesGridCard(
                                            series = series,
                                            isFavorite = favoritesSet.contains(series.id),
                                            onFavoriteToggle = { viewModel.toggleFavorite(series.id) }
                                        ) {
                                            viewModel.selectSeries(series)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "favorites" -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("favorites_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Text(
                                text = "مفضلتك الشخصية",
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Right,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Favorite Channels Shelf
                        if (favoriteChannels.isNotEmpty()) {
                            item {
                                Text(
                                    text = "القنوات المباشرة المفضلة (${favoriteChannels.size})",
                                    color = LoopRedGlow,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(favoriteChannels) { chan ->
                                        ChannelGridCard(
                                            chan = chan,
                                            isFavorite = favoritesSet.contains(chan.id),
                                            onToggleFavorite = { viewModel.toggleFavorite(chan.id) }
                                        ) {
                                            viewModel.startPlaying(chan.streamUrl, chan.name, isLive = true, userAgent = chan.userAgent, forcedFormat = chan.forcedFormat)
                                        }
                                    }
                                }
                            }
                        }

                        // Favorite Movies Shelf
                        if (favoriteMovies.isNotEmpty()) {
                            item {
                                Text(
                                    text = "الأفلام المفضلة (${favoriteMovies.size})",
                                    color = LoopRedGlow,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(favoriteMovies) { movie ->
                                        MovieGridCard(
                                            movie = movie,
                                            isFavorite = favoritesSet.contains(movie.id),
                                            onFavoriteToggle = { viewModel.toggleFavorite(movie.id) }
                                        ) {
                                            viewModel.selectMovie(movie)
                                        }
                                    }
                                }
                            }
                        }

                        // Favorite Series Shelf
                        if (favoriteSeries.isNotEmpty()) {
                            item {
                                Text(
                                    text = "المسلسلات المفضلة (${favoriteSeries.size})",
                                    color = LoopRedGlow,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(favoriteSeries) { series ->
                                        SeriesGridCard(
                                            series = series,
                                            isFavorite = favoritesSet.contains(series.id),
                                            onFavoriteToggle = { viewModel.toggleFavorite(series.id) }
                                        ) {
                                            viewModel.selectSeries(series)
                                        }
                                    }
                                }
                            }
                        }

                        if (favoriteChannels.isEmpty() && favoriteMovies.isEmpty() && favoriteSeries.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Default.FavoriteBorder,
                                            contentDescription = "خالي",
                                            tint = SoftGreyText.copy(alpha = 0.4f),
                                            modifier = Modifier.size(64.dp)
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "لم تقم بإضافة أي محتوى للمفضلة بعد.",
                                            color = SoftGreyText,
                                            fontSize = 13.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                "settings" -> {
                    SettingsPanel(viewModel = viewModel)
                }
                "packages" -> {
                    PackagesPanel(viewModel = viewModel)
                }
                "news" -> {
                    NewsPanel(viewModel = viewModel)
                }
                "chat" -> {
                    ChatPanel(viewModel = viewModel, onBackToChannels = onBackToChannels)
                }
                "profile" -> {
                    com.example.ui.components.LoopWebView(activeTab)
                }
                "reels" -> {
                    com.example.ui.components.LoopWebView(activeTab)
                }
                "downloads" -> {
                    DownloadsTab(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun CinematicHeroBanner(movie: Movie, onClick: () -> Unit) {

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clickable { onClick() }
    ) {
        SafeAsyncImage(
            model = movie.posterUrl,
            contentDescription = movie.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Backdrop dark cinematics overlay gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.5f), ObsidianBlack),
                        startY = 0f
                    )
                )
        )

        // Floating Title text container
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Yellow)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "العرض الرئيس البارز اليوم",
                    color = Color.Black,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = movie.title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Star, contentDescription = "تقييم", tint = GoldGlow, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = movie.rating.toString() + " • " + movie.year, color = Color.White, fontSize = 11.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(text = movie.duration, color = SoftGreyText, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun SearchBarWidget(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit
) {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    
    val verticalPadding = if (isLandscape) 4.dp else 10.dp
    val fieldHeight = if (isLandscape) 38.dp else 48.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = verticalPadding)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(fieldHeight)
                .testTag("search_field"),
            placeholder = { Text(text = placeholder, color = SoftGreyText.copy(alpha = 0.6f), fontSize = if (isLandscape) 10.sp else 12.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث", tint = LoopRed, modifier = Modifier.size(if (isLandscape) 16.dp else 18.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(if (isLandscape) 24.dp else 28.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "مسح", tint = SoftGreyText, modifier = Modifier.size(if (isLandscape) 14.dp else 16.dp))
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LoopRed,
                unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
                focusedContainerColor = MidnightGrey.copy(alpha = 0.9f),
                unfocusedContainerColor = MidnightGrey.copy(alpha = 0.7f),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = if (isLandscape) 10.sp else 12.sp, color = Color.White),
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
fun CategoryChip(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val activeColor = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .tvFocusable(shape = RoundedCornerShape(16.dp), onClick = onClick)
            .background(
                color = if (isSelected) activeColor else MidnightGrey,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name,
            color = if (isSelected) Color.White else SoftGreyText,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun CategoryRow(
    categories: List<IPTVCategory>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit
) {
    if (categories.isEmpty()) return
    val lazyListState = rememberLazyListState()
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    LazyRow(
        state = lazyListState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (isLandscape) 2.dp else 4.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            CategoryChip(
                name = "الكل",
                isSelected = selectedCategory == "all",
                onClick = { onSelectCategory("all") }
            )
        }

        items(categories) { cat ->
            CategoryChip(
                name = cat.name,
                isSelected = selectedCategory == cat.id,
                onClick = { onSelectCategory(cat.id) }
            )
        }
    }
}

@Composable
fun ChannelGridCard(
    chan: Channel,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MidnightGrey.copy(alpha = 0.95f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f) // Square 1:1 aspect ratio
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                SafeAsyncImage(
                    model = chan.logoUrl,
                    contentDescription = chan.name,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(0.dp),
                    contentScale = ContentScale.Crop
                )
                
                // Optional Favorite Heart Button
                if (onToggleFavorite != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "المفضلة",
                            tint = if (isFavorite) LoopRed else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = chan.name,
                color = Color.White,
                fontSize = 10.5.sp, // Slightly smaller text size
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2, // Allow up to 2 lines to show full name
                minLines = 2, // Keep heights perfectly aligned
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
            )
        }
    }
}

@Composable
fun MainChannelGridCard(
    chan: Channel,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(shape = RoundedCornerShape(20.dp), onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Black)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f) // Square 1:1 aspect ratio
                    .clip(RoundedCornerShape(16.dp))
                    .background(MidnightGrey),
                contentAlignment = Alignment.Center
            ) {
                SafeAsyncImage(
                    model = chan.logoUrl,
                    contentDescription = chan.name,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(0.dp),
                    contentScale = ContentScale.Crop
                )

                // Top Left Live badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(LoopRed, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(Color.White, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "بث مباشر",
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Optional Favorite Heart Button
                if (onToggleFavorite != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "المفضلة",
                            tint = if (isFavorite) LoopRedGlow else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = chan.name,
                color = Color.White,
                fontSize = 10.5.sp, // Slightly smaller text size
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 2, // Allow up to 2 lines to show full name
                minLines = 2, // Keep heights perfectly aligned
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Subtitle of premium verification
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = GoldGlow,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "قناة رئيسية معتمدة",
                    color = SoftGreyText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Professional Video Stream Route Indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF161A28))
                    .border(0.5.dp, Color(0xFF38BDF8).copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Sensors,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(9.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "مسار فيديو: FHD • HLS",
                    color = Color(0xFFBAE6FD),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun MainChannelsBanner(count: Int) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .border(
                border = BorderStroke(1.dp, LoopRed.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MidnightGrey)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(LoopRed, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "شبكة القنوات الرئيسية الممتازة",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "قنوات مخصصة ومضافة من قبل مطور السيرفر مباشرة. جودة فائقة UHD وبدون أي تقطيع.",
                    color = SoftGreyText,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .background(LoopRed.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "$count قنوات",
                    color = LoopRedGlow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun MovieGridCard(
    movie: Movie,
    isFavorite: Boolean,
    onFavoriteToggle: () -> Unit,
    onClick: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "press_scale"
    )

    Column(
        modifier = Modifier
            .width(110.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = { onClick() }
                )
            }
            .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            SafeAsyncImage(
                model = movie.posterUrl,
                contentDescription = movie.title,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )

            // Absolute positioned heart button
            IconButton(
                onClick = { onFavoriteToggle() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(28.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "مفضلة",
                    tint = if (isFavorite) LoopRed else Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = movie.title,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SeriesGridCard(
    series: Series,
    isFavorite: Boolean,
    onFavoriteToggle: () -> Unit,
    onClick: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "press_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = { onClick() }
                )
            }
            .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            SafeAsyncImage(
                model = series.posterUrl,
                contentDescription = series.title,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )

            // Absolute positioned heart button
            IconButton(
                onClick = { onFavoriteToggle() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(28.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "مفضلة",
                    tint = if (isFavorite) LoopRed else Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = series.title,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MovieDetailsDialog(
    movie: Movie,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlay: (String) -> Unit,
    onDownload: (Movie) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF070913)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Background Backdrop Header with cinema gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    SafeAsyncImage(
                        model = movie.backdropUrl.ifEmpty { movie.posterUrl },
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x88000000),
                                        Color(0xBB070913),
                                        Color(0xFF070913)
                                    )
                                )
                            )
                    )
                }

                // Scrollable Content
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(top = 130.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    item {
                        // Poster + Header Info Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(125.dp)
                                    .height(185.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                                    .shadow(16.dp, RoundedCornerShape(18.dp))
                            ) {
                                SafeAsyncImage(
                                    model = movie.posterUrl,
                                    contentDescription = movie.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                // Quality Badge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(LoopRed)
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = movie.quality.ifEmpty { "4K UHD" },
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = movie.title,
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    lineHeight = 28.sp
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(GoldGlow.copy(alpha = 0.15f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(Icons.Default.Star, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(text = if (movie.rating > 0) "%.1f".format(movie.rating) else "8.8", color = GoldGlow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }

                                    if (movie.year > 0) {
                                        Text(
                                            text = "${movie.year}",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    if (movie.duration.isNotEmpty()) {
                                        Text(text = "•", color = SoftGreyText)
                                        Text(
                                            text = movie.duration,
                                            color = SoftGreyText,
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                if (movie.genre.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        movie.genre.split(",", "/").take(3).forEach { g ->
                                            if (g.isNotBlank()) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color.White.copy(alpha = 0.08f))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Text(text = g.trim(), color = SoftGreyText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                if (movie.director.isNotEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "المخرج: ${movie.director}",
                                            color = SoftGreyText,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Action Buttons (Play & Download & Favorite)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    onPlay(movie.streamUrl)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1.5f)
                                    .height(52.dp)
                                    .testTag("play_movie_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "شغل", tint = Color.White, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = "مشاهدة الفيلم الآن", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    onDownload(movie)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("download_movie_btn"),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.2f)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = "تحميل", tint = Color(0xFF10B981), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "تحميل", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }

                    // Synopsis / Story Overview
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF131724))
                                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
                                .padding(18.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp, 18.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(LoopRed)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "قصة الفيلم والوصف الأصلي",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = movie.description.ifEmpty { "تدور أحداث الفيلم في إطار من الإثارة والتشويق العالي مع أفضل جودة صوت وصورة بتقنية سينمائية حديثة وترجمة احترافية." },
                                color = SoftGreyText,
                                fontSize = 13.sp,
                                lineHeight = 21.sp
                            )
                        }
                    }

                    // Cast & Characters Section (طاقم الممثلين في الفيلم)
                    val castList = movie.castList.ifEmpty {
                        if (movie.cast.isNotEmpty()) {
                            movie.cast.split(",", "/", "،", ";").map { it.trim() }.filter { it.isNotEmpty() }.map { CastMember(name = it, character = "شخصية رئيسية") }
                        } else emptyList()
                    }
                    if (castList.isNotEmpty()) {
                        item {
                            CastMembersListSection(
                                castList = castList,
                                title = "طاقم العمل والممثلين"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CastMembersListSection(
    castList: List<CastMember>,
    title: String = "طاقم العمل والممثلين",
    modifier: Modifier = Modifier
) {
    if (castList.isEmpty()) return

    val anyHasPhoto = remember(castList) { castList.any { it.hasPhoto || it.effectivePhotoUrl.isNotBlank() } }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(4.dp, 18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(GoldGlow)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Indicator pill: Photo verified vs Text-only warning
            if (anyHasPhoto) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF062817))
                        .border(1.dp, Color(0xFF10B981).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(11.dp))
                    Text(
                        text = "صور الممثلين متوفرة",
                        color = Color(0xFF34D399),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF2A1A06))
                        .border(1.dp, Color(0xFFD97706).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(11.dp))
                    Text(
                        text = "أسماء نصية فقط",
                        color = Color(0xFFFDE68A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Warning banner when only names are supplied by Xtream
        if (!anyHasPhoto) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1B151F))
                    .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "تنبيه: مزود الخدمة (Xtreme) يوفر أسماء الممثلين نصياً فقط دون صور مرفقة.",
                    color = Color(0xFFFDE68A).copy(alpha = 0.9f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(castList) { member ->
                val photo = member.effectivePhotoUrl
                val hasValidPhoto = member.hasPhoto || (photo.isNotBlank() && (photo.startsWith("http://") || photo.startsWith("https://")))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(86.dp)
                ) {
                    Box(
                        modifier = Modifier.size(72.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasValidPhoto) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E2235))
                                    .border(2.dp, GoldGlow.copy(alpha = 0.5f), CircleShape)
                                    .shadow(8.dp, CircleShape)
                            ) {
                                SafeAsyncImage(
                                    model = photo,
                                    contentDescription = member.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        } else {
                            // High contrast luxury monogram circle
                            val initialChar = if (member.name.isNotBlank()) member.name.take(1).uppercase() else "?"
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFF2E1C38), Color(0xFF16192E))
                                        )
                                    )
                                    .border(1.5.dp, Color(0xFFD97706).copy(alpha = 0.4f), CircleShape)
                                    .shadow(6.dp, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initialChar,
                                    color = Color(0xFFFDE68A),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }

                            // Small note icon indicator on bottom-end
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 2.dp, y = 2.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2A1A06))
                                    .border(1.dp, Color(0xFFD97706), CircleShape)
                                    .padding(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = member.name,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )

                    if (member.character.isNotEmpty()) {
                        Text(
                            text = member.character,
                            color = SoftGreyText,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}


@Composable
fun SeriesDetailsDialog(
    series: Series,
    seasons: List<Season>,
    episodes: List<Episode>,
    isLoadingEpisodes: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlayEpisode: (Episode) -> Unit,
    onDownloadEpisode: (Episode) -> Unit,
    onSeasonTabSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSeasonId by remember { mutableStateOf("") }
    
    LaunchedEffect(seasons) {
        if (seasons.isNotEmpty() && selectedSeasonId.isEmpty()) {
            selectedSeasonId = seasons.first().id
            onSeasonTabSelected(seasons.first().id)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF070913)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Background Backdrop Header with cinema gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    SafeAsyncImage(
                        model = series.backdropUrl.ifEmpty { series.posterUrl },
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x88000000),
                                        Color(0xBB070913),
                                        Color(0xFF070913)
                                    )
                                )
                            )
                    )
                }

                // Scrollable Content
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(top = 130.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        // Series Cover & Header info
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                                    .shadow(16.dp, RoundedCornerShape(18.dp))
                            ) {
                                SafeAsyncImage(
                                    model = series.posterUrl,
                                    contentDescription = series.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF6366F1))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "مسلسل",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = series.title,
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black,
                                    lineHeight = 26.sp
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(GoldGlow.copy(alpha = 0.15f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(Icons.Default.Star, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(text = if (series.rating > 0) "%.1f".format(series.rating) else "8.9", color = GoldGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }

                                    if (series.year > 0) {
                                        Text(
                                            text = "${series.year}",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    if (seasons.isNotEmpty()) {
                                        Text(text = "•", color = SoftGreyText)
                                        Text(
                                            text = "${seasons.size} مواسم",
                                            color = SoftGreyText,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                if (series.genre.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        series.genre.split(",", "/").take(3).forEach { g ->
                                            if (g.isNotBlank()) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color.White.copy(alpha = 0.08f))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Text(text = g.trim(), color = SoftGreyText, fontSize = 10.sp)
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                if (series.director.isNotEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "إخراج: ${series.director}",
                                            color = SoftGreyText,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Synopsis / Description
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF131724))
                                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Text(
                                text = series.description.ifEmpty { "أحداث درامية مشوقة تأخذك في تفاصيل مثيرة مع طاقم تمثيل رائع وإخراج سينمائي استثنائي بجودة عالية." },
                                color = SoftGreyText,
                                fontSize = 12.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }

                    // CAST & ACTORS AT THE TOP OF SERIES (عرض الممثلين في المسلسلات في الأعلى)
                    val castList = series.castList.ifEmpty {
                        if (series.cast.isNotEmpty()) {
                            series.cast.split(",", "/", "،", ";").map { it.trim() }.filter { it.isNotEmpty() }.map { CastMember(name = it, character = "شخصية رئيسية") }
                        } else emptyList()
                    }
                    if (castList.isNotEmpty()) {
                        item {
                            CastMembersListSection(
                                castList = castList,
                                title = "طاقم العمل والممثلين (نجوم المسلسل)"
                            )
                        }
                    }

                    // Seasons selector carousel
                    if (seasons.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp, 16.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(LoopRed)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "المواسم (${seasons.size})",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(seasons) { s ->
                                        val isSelected = selectedSeasonId == s.id
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isSelected) LoopRed else Color(0xFF1E2235))
                                                .border(1.dp, if (isSelected) LoopRed else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                                                .clickable {
                                                    selectedSeasonId = s.id
                                                    onSeasonTabSelected(s.id)
                                                }
                                                .padding(horizontal = 18.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = s.title,
                                                color = if (isSelected) Color.White else SoftGreyText,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Episodes Section Header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp, 16.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(LoopRed)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "حلقات الموسم (${episodes.size})",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Deluxe Episodes Listing
                    if (isLoadingEpisodes) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = LoopRed, modifier = Modifier.size(36.dp))
                            }
                        }
                    } else if (episodes.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "لا توجد أي حلقات متاحة في هذا الموسم حالياً.", color = SoftGreyText, fontSize = 12.sp)
                            }
                        }
                    } else {
                        items(episodes) { ep ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        onPlayEpisode(ep)
                                        onDismiss()
                                    },
                                color = Color(0xFF131724)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // 16:9 Thumbnail with Play Badge
                                    Box(
                                        modifier = Modifier
                                            .width(115.dp)
                                            .height(72.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF1E2235))
                                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                    ) {
                                        SafeAsyncImage(
                                            model = ep.thumbnailUrl.ifEmpty { series.backdropUrl.ifEmpty { series.posterUrl } },
                                            contentDescription = ep.title,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.3f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(LoopRed),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "شغل", tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(LoopRed.copy(alpha = 0.2f))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "حلقة ${ep.number}",
                                                    color = LoopRed,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (ep.duration.isNotEmpty()) {
                                                Text(
                                                    text = ep.duration,
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = ep.title.ifEmpty { "الحلقة ${ep.number}" },
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        if (ep.plot.isNotEmpty()) {
                                            Text(
                                                text = ep.plot,
                                                color = SoftGreyText,
                                                fontSize = 10.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 14.sp
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    IconButton(
                                        onClick = { onDownloadEpisode(ep) },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.06f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudDownload,
                                            contentDescription = "تحميل حلقة",
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Top Floating Navigation Bar (Positioned on top with high zIndex)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .zIndex(10f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(42.dp)
                            .background(Color.Black.copy(alpha = 0.75f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White, modifier = Modifier.size(22.dp))
                    }

                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .size(42.dp)
                            .background(Color.Black.copy(alpha = 0.75f), CircleShape)
                            .border(1.dp, if (isFavorite) LoopRed else Color.White.copy(alpha = 0.25f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "المفضلة",
                            tint = if (isFavorite) LoopRed else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MidnightGrey.copy(alpha = 0.8f)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(text = subtitle, color = SoftGreyText, fontSize = 10.sp)
            }
            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun SettingsPanel(viewModel: MainViewModel) {
    val context = LocalContext.current
    val currentMode by viewModel.playerMode.collectAsState()
    val autoLandscape by viewModel.autoLandscape.collectAsState()
    val isDeveloperAuthenticated by viewModel.isDeveloperAuthenticated.collectAsState()

    var settingsSubPage by remember { mutableStateOf("home") } 
    var showDevPasswordDialog by remember { mutableStateOf(false) }
    var devPasswordInput by remember { mutableStateOf("") }

    when (settingsSubPage) {
        "home" -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("settings_screen"),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Professional Header Banner
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_settings_banner),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.8f), ObsidianBlack),
                                        startY = 100f
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(24.dp)
                        ) {
                            Text(
                                text = "إعدادات 25 Live",
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "تحكم كامل في تجربتك السينمائية",
                                color = LoopRed,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingsCard(
                            title = "مكتبة المحتويات المحملة",
                            subtitle = "استعراض الأفلام والحلقات المحفوظة",
                            icon = Icons.Default.CloudDownload,
                            iconColor = Color.Green,
                            onClick = { settingsSubPage = "downloads" }
                        )

                        SettingsCard(
                            title = "ثيمات وألوان واجهة التطبيق",
                            subtitle = "اختر التنسيق والنمط البصري",
                            icon = Icons.Default.Palette,
                            iconColor = GoldGlow,
                            onClick = { settingsSubPage = "themes" }
                        )

                        SettingsCard(
                            title = "طريقة عرض وترتيب البطاقات",
                            subtitle = "تعديل عدد الأعمدة في شبكات العرض",
                            icon = Icons.Default.GridView,
                            iconColor = Color.Cyan,
                            onClick = { settingsSubPage = "card_layout" }
                        )
                    }
                }

                // 4. Auto Landscape settings
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = "التدوير التلقائي الذكي للشاشة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(text = "تشغيل الشاشة تلقائياً بالكامل بالوضع الأفقي عند العرض فقط", color = SoftGreyText, fontSize = 10.sp)
                                }
                                Switch(
                                    checked = autoLandscape,
                                    onCheckedChange = { viewModel.setAutoLandscape(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                                        uncheckedThumbColor = SoftGreyText,
                                        uncheckedTrackColor = ObsidianBlack
                                    )
                                )
                            }
                        }
                    }
                }

                // 5. Support Details and Link Card
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "دعم 25 Live الفني",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "نحن جاهزون لمساعدتك فوراً في إدخال وتفعيل اشتراكاتك أو سيرفرات Xtream ومشاكل تحميل القنوات.",
                                color = SoftGreyText,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/jdj_q"))
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "تليجرام غير متوفر على جهازك", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF229ED9)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Send, contentDescription = "تواصل", tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = "مراسلة الدعم والوكلاء", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Developer Control Panel Button inside settings
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MidnightGrey)
                            .padding(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isDeveloperAuthenticated) {
                                        settingsSubPage = "dev_control"
                                    } else {
                                        showDevPasswordDialog = true
                                    }
                                }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(GoldGlow.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.DeveloperMode, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(text = "قسم تحكم مطور", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(text = "إدارة الأقسام ونشر قنوات بث أونلاين على السيرفر", color = SoftGreyText, fontSize = 10.sp)
                                }
                            }
                            Icon(Icons.Default.ArrowBack, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(16.dp).graphicsLayer(rotationZ = 180f))
                        }
                    }
                }

                // Dedicated secure Exit Button (Logout)
                item {
                    Button(
                        onClick = { viewModel.logout() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "تسجيل خروج آمن من الحساب الحالي", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        "account" -> {
            val currentUsername by viewModel.chatUsername.collectAsState()
            val currentName by viewModel.chatName.collectAsState()
            val currentAvatar by viewModel.chatAvatar.collectAsState()
            val currentPassword = remember { viewModel.getChatPassword() }
            
            var newUsername by remember { mutableStateOf(currentUsername ?: "") }
            var newName by remember { mutableStateOf(currentName ?: "") }
            var newAvatar by remember { mutableStateOf(currentAvatar) }
            var newPassword by remember { mutableStateOf(currentPassword) }
            var passwordVisible by remember { mutableStateOf(false) }
            
            var isLoading by remember { mutableStateOf(false) }
            var statusMessage by remember { mutableStateOf<String?>(null) }
            var isSuccess by remember { mutableStateOf(false) }

            val avatars = remember {
                listOf(
                    Pair("neon_wolf", "ذئب النيون 🐺"),
                    Pair("cyber_phoenix", "فينيكس 🐦"),
                    Pair("golden_crown", "التاج الذهبي 👑"),
                    Pair("retro_gamer", "ريترو قيمر 🎮"),
                    Pair("cinema_star", "نجم السينما ⭐"),
                    Pair("vip_diamond", "ماسة VIP 💎")
                )
            }
            
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Return Back to general options row selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settingsSubPage = "home" },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "العودة للإعدادات العامة",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "تعديل الملف الشخصي",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        Text(
                            text = "يمكنك تغيير الصورة الرمزية، الاسم المستعار المعروض، اسم المستخدم الفريد، وكلمة المرور الخاصة بك.",
                            color = SoftGreyText,
                            fontSize = 10.5.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        // Avatar Selection
                        Text(text = "اختر الصورة الرمزية الخاصة بك:", color = Color.White, fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Right)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianBlack.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            avatars.forEach { (key, label) ->
                                val isSelected = newAvatar == key
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isSelected) LoopRed.copy(alpha = 0.2f) else Color.Transparent)
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) LoopRed else Color.White.copy(alpha = 0.1f),
                                            shape = CircleShape
                                        )
                                        .clickable { newAvatar = key }
                                        .padding(4.dp)
                                ) {
                                    UserAvatar(avatarKey = key, size = 32.dp)
                                }
                            }
                        }
                        
                        // Display Name
                        Text(text = "الاسم الشخصي المعروض للجميع (يسمح بالتكرار):", color = Color.White, fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Right)
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(textAlign = TextAlign.Right, color = Color.White, fontSize = 12.sp),
                            singleLine = true,
                            placeholder = { Text("مثال: أحمد العتيبي", color = SoftGreyText, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Right) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LoopRed,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                focusedContainerColor = ObsidianBlack,
                                unfocusedContainerColor = ObsidianBlack
                            )
                        )
                        
                        // Username
                        Text(text = "اسم المستخدم الفريد (بالإنجليزية فقط):", color = Color.White, fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Right)
                        OutlinedTextField(
                            value = newUsername,
                            onValueChange = { input ->
                                val filtered = input.filter { char ->
                                    char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char == '_' || char == '-'
                                }
                                if (filtered.length <= 9) {
                                    newUsername = filtered.lowercase()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(textAlign = TextAlign.Right, color = Color.White, fontSize = 12.sp),
                            singleLine = true,
                            placeholder = { Text("مثال: ahmed_99", color = SoftGreyText, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Right) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LoopRed,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                focusedContainerColor = ObsidianBlack,
                                unfocusedContainerColor = ObsidianBlack
                            )
                        )

                        // Password
                        Text(text = "كلمة مرور حماية الحساب الخاص بك:", color = Color.White, fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Right)
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(textAlign = TextAlign.Right, color = Color.White, fontSize = 12.sp),
                            singleLine = true,
                            visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        tint = SoftGreyText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LoopRed,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                focusedContainerColor = ObsidianBlack,
                                unfocusedContainerColor = ObsidianBlack
                            )
                        )
                        
                        statusMessage?.let { msg ->
                            Text(
                                text = msg,
                                color = if (isSuccess) Color.Green else LoopRedGlow,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Right
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(10.dp))
                        
                        Button(
                            onClick = {
                                val cleanedUsername = newUsername.trim().lowercase()
                                val cleanedName = newName.trim()
                                val cleanedPassword = newPassword.trim()
                                
                                if (cleanedName.isEmpty() || cleanedUsername.isEmpty() || cleanedPassword.isEmpty()) {
                                    statusMessage = "برجاء ملء جميع الحقول المطلوبة"
                                    isSuccess = false
                                    return@Button
                                }
                                isLoading = true
                                statusMessage = "جاري التحقق من تفرد اسم المستخدم وحفظ التعديلات..."
                                isSuccess = false
                                viewModel.updateChatUser(cleanedUsername, cleanedName, cleanedPassword, newAvatar) { success, err ->
                                    isLoading = false
                                    if (success) {
                                        isSuccess = true
                                        statusMessage = "تم تحديث معلومات الحساب بنجاح!"
                                    } else {
                                        isSuccess = false
                                        statusMessage = err ?: "فشل التحديث، اسم المستخدم مستخدم بالفعل!"
                                    }
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                            } else {
                                Text("حفظ التغييرات الآن", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        "themes" -> {
            val selectedTheme by viewModel.selectedTheme.collectAsState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Return Back to general options row selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settingsSubPage = "home" },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "العودة للإعدادات العامة",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "ثيمات واجهة التطبيق (Themes)",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "اختر مظهراً احترافياً ليتناسب مع ذوقك وراحتك البصرية أثناء تصفح القنوات المفضلة ومكتبة المحتويات:",
                            color = SoftGreyText,
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        val themes = listOf(
                            Triple("red", "الأحمر المتوهج الملكي (Red Glow)", Color(0xFFE50914)),
                            Triple("gold", "الملكي الذهبي الفاخر (Premium Gold)", Color(0xFFFFD700)),
                            Triple("purple", "البربل الفضائي اللامع (Purple Nebula)", Color(0xFF9D4EDD)),
                            Triple("emerald", "الزمرد الهادئ والأنيق (Midnight Emerald)", Color(0xFF00C9A7)),
                            Triple("blue", "الياقوت الأزرق العميق (Ocean Blue)", Color(0xFF007BFF))
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            themes.forEach { (themeId, label, colorAccent) ->
                                val isSelected = selectedTheme == themeId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) colorAccent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.02f))
                                        .border(
                                            width = 1.dp,
                                            color = if (isSelected) colorAccent else Color.White.copy(alpha = 0.05f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { viewModel.setTheme(themeId) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(colorAccent)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = label,
                                            color = if (isSelected) Color.White else SoftGreyText,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "محدد",
                                            tint = colorAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        "downloads" -> {
            val savedOfflineList by viewModel.downloads.collectAsState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Back Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settingsSubPage = "home" },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "العودة للإعدادات العامة", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "المحتويات المحملة محلياً (أوفلاين)",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                if (savedOfflineList.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(54.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(text = "مكتبة التنزيلات فارغة حالياً.", color = SoftGreyText, fontSize = 13.sp)
                            Text(text = "يمكنك تنزيل الأفلام والحلقات لتشغيلها بدون إنترنت بالكامل.", color = SoftGreyText.copy(alpha = 0.7f), fontSize = 10.sp, textAlign = TextAlign.Center)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(savedOfflineList) { download ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)),
                                colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Thumbnail
                                    SafeAsyncImage(
                                        model = download.posterUrl,
                                        contentDescription = download.title,
                                        modifier = Modifier
                                            .size(width = 60.dp, height = 90.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.2f))
                                    )

                                    Spacer(modifier = Modifier.width(12.dp))

                                    // Details column
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = download.title,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Spacer(modifier = Modifier.height(4.dp))

                                        // Detected Real Quality pill
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color.Green.copy(alpha = 0.15f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = download.quality.ifEmpty { "1080p FHD" },
                                                    color = Color.Green,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "محفوظ على الجهاز",
                                                color = SoftGreyText,
                                                fontSize = 10.sp
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        // Action triggers
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            // Play offline custom file
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(LoopRed)
                                                    .clickable {
                                                        // Instantly boots custom Movie Player with cached file/URL
                                                        viewModel.startPlaying(download.videoUrl, download.title, isLive = false)
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(text = "تشغيل الآن", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }

                                            // Delete file
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.White.copy(alpha = 0.05f))
                                                    .clickable {
                                                        viewModel.deleteDownload(download.id)
                                                        Toast.makeText(context, "تم حذف الملف بنجاح", Toast.LENGTH_SHORT).show()
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Delete, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(12.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(text = "حذف التنزيل", color = SoftGreyText, fontSize = 10.sp)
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
        }

        "card_layout" -> {
            val cardColumns by viewModel.cardColumnsCount.collectAsState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Back Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settingsSubPage = "home" },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "العودة للإعدادات العامة", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "طريقة عرض وترتيب البطاقات",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "تحكم في شبكة القنوات ومحتوى الفيديو عبر تحديد حجم الشبكة المفضل لشاشتك:",
                    color = SoftGreyText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )

                val columnChoices = listOf(
                    Triple(2, "شبكة ثنائية 2*2 لسهولة التصفح", "بطاقات واضحة بحجم كبير تناسب القنوات الرياضية والتحكم اللمسي المريح"),
                    Triple(3, "شبكة ثلاثية 3*3 للعرض المتوازن", "التنظيم الافتراضي والمثالي لعرض تفاصيل القناة وعدد المربعات المريح"),
                    Triple(4, "شبكة رباعية 4*4 للمشاهدة السريعة", "بطاقات مصغرة تمكنك من رؤية ومسح أكبر عدد ممكن من القنوات والبثوث دفعة واحدة")
                )

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    columnChoices.forEach { (count, label, desc) ->
                        val isSelected = cardColumns == count
                        val activeColor = MaterialTheme.colorScheme.primary

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) activeColor.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.02f))
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) activeColor else Color.White.copy(alpha = 0.05f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { viewModel.setCardColumnsCount(count) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.0f).padding(end = 8.dp)) {
                                Text(
                                    text = label,
                                    color = if (isSelected) Color.White else SoftGreyText,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = desc,
                                    color = SoftGreyText.copy(alpha = 0.7f),
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "محدد",
                                    tint = activeColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        "ai_keys" -> {
            // Deprecated - Moved to Developer Settings tab
            Box(modifier = Modifier.fillMaxSize())
        }

        "ai_keys_deprecated" -> {
            val keys by viewModel.aiApiKeys.collectAsState()
            
            var showAddDialog by remember { mutableStateOf(false) }
            var showEditDialog by remember { mutableStateOf<AiApiKey?>(null) }
            
            var inputName by remember { mutableStateOf("") }
            var inputKey by remember { mutableStateOf("") }
            var inputEndpointUrl by remember { mutableStateOf("https://models.inference.ai.azure.com/chat/completions") }
            var inputModelName by remember { mutableStateOf("gpt-4o-mini") }
            
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Return Back to general options row selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settingsSubPage = "home" },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "العودة للإعدادات العامة",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "خوادم ومفاتيح الذكاء الاصطناعي",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        Text(
                            text = "موزّع وموازن الحمل الذكي لضمان استقرار الخدمة دون انقطاع لأكثر من 5000 مستخدم. سيقوم التطبيق تلقائياً بتوزيع طلبات الدردشة بالتساوي بين جميع الخوادم المفعلة أونلاين.",
                            color = SoftGreyText,
                            fontSize = 10.5.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Load Balancing Status Indicator
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(8.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(if (keys.isNotEmpty()) Color.Green else Color.Red, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (keys.isNotEmpty()) "موزع الحمل نشط" else "سيرفر افتراضي نشط",
                                    color = if (keys.isNotEmpty()) Color.Green else SoftGreyText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "السيرفرات المفعلة: ${keys.size}",
                                color = Color.White,
                                fontSize = 10.sp
                            )
                        }

                        // Servers List
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (keys.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "لا توجد مفاتيح مخصصة حالياً.\nيتم استخدام السيرفر الافتراضي الاحتياطي.",
                                            color = SoftGreyText,
                                            fontSize = 11.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            } else {
                                items(keys.size) { index ->
                                    val keyObj = keys[index]
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color.White.copy(alpha = 0.02f), RoundedCornerShape(10.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.04f), RoundedCornerShape(10.dp))
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Actions on the left
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    viewModel.deleteAiApiKey(keyObj.id)
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "حذف",
                                                    tint = LoopRed,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    showEditDialog = keyObj
                                                    inputName = keyObj.name
                                                    inputKey = keyObj.key
                                                    inputEndpointUrl = keyObj.endpointUrl
                                                    inputModelName = keyObj.modelName
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "تعديل",
                                                    tint = GoldGlow,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                        // Server Details on the right
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = keyObj.name.ifEmpty { "سيرفر ذكاء اصطناعي" },
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Right
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "النموذج: ${keyObj.modelName}",
                                                color = SoftGreyText,
                                                fontSize = 9.5.sp,
                                                textAlign = TextAlign.Right
                                            )
                                            Text(
                                                text = if (keyObj.endpointUrl.length > 35) keyObj.endpointUrl.take(35) + "..." else keyObj.endpointUrl,
                                                color = SoftGreyText.copy(alpha = 0.6f),
                                                fontSize = 8.5.sp,
                                                textAlign = TextAlign.Right
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Add Button
                        Button(
                            onClick = {
                                inputName = ""
                                inputKey = ""
                                inputEndpointUrl = "https://models.inference.ai.azure.com/chat/completions"
                                inputModelName = "gpt-4o-mini"
                                showAddDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(45.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إضافة سيرفر API جديد", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Add Server Dialog
            if (showAddDialog) {
                AlertDialog(
                    onDismissRequest = { showAddDialog = false },
                    title = {
                        Text(
                            text = "إضافة سيرفر ذكاء اصطناعي جديد",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = inputName,
                                onValueChange = { inputName = it },
                                label = { Text("اسم السيرفر (مثل: سيرفر أساسي 1)", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                            OutlinedTextField(
                                value = inputKey,
                                onValueChange = { inputKey = it },
                                label = { Text("مفتاح الـ API Token", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                            OutlinedTextField(
                                value = inputEndpointUrl,
                                onValueChange = { inputEndpointUrl = it },
                                label = { Text("رابط الـ Endpoint URL", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                            OutlinedTextField(
                                value = inputModelName,
                                onValueChange = { inputModelName = it },
                                label = { Text("اسم النموذج (مثل: gpt-4o-mini)", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (inputName.isNotBlank() && inputKey.isNotBlank()) {
                                    viewModel.addAiApiKey(
                                        key = inputKey.trim(),
                                        name = inputName.trim(),
                                        endpointUrl = inputEndpointUrl.trim(),
                                        modelName = inputModelName.trim()
                                    )
                                    showAddDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("حفظ", fontSize = 11.sp)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddDialog = false }) {
                            Text("إلغاء", color = SoftGreyText, fontSize = 11.sp)
                        }
                    },
                    containerColor = MidnightGrey
                )
            }

            // Edit Server Dialog
            showEditDialog?.let { currentKey ->
                AlertDialog(
                    onDismissRequest = { showEditDialog = null },
                    title = {
                        Text(
                            text = "تعديل سيرفر الذكاء الاصطناعي",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = inputName,
                                onValueChange = { inputName = it },
                                label = { Text("اسم السيرفر", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                            OutlinedTextField(
                                value = inputKey,
                                onValueChange = { inputKey = it },
                                label = { Text("مفتاح الـ API Token", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                            OutlinedTextField(
                                value = inputEndpointUrl,
                                onValueChange = { inputEndpointUrl = it },
                                label = { Text("رابط الـ Endpoint URL", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                            OutlinedTextField(
                                value = inputModelName,
                                onValueChange = { inputModelName = it },
                                label = { Text("اسم النموذج", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (inputName.isNotBlank() && inputKey.isNotBlank()) {
                                    viewModel.updateAiApiKey(
                                        id = currentKey.id,
                                        key = inputKey.trim(),
                                        name = inputName.trim(),
                                        endpointUrl = inputEndpointUrl.trim(),
                                        modelName = inputModelName.trim()
                                    )
                                    showEditDialog = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("حفظ التغييرات", fontSize = 11.sp)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showEditDialog = null }) {
                            Text("إلغاء", color = SoftGreyText, fontSize = 11.sp)
                        }
                    },
                    containerColor = MidnightGrey
                )
            }
        }

        "dev_control" -> {
            val isDevAuth by viewModel.isDeveloperAuthenticated.collectAsState()
            val devStatusMessage by viewModel.developerActionStatus.collectAsState()
            val categories by viewModel.categories.collectAsState()
            val mainChannels by viewModel.mainChannels.collectAsState()
            val channels by viewModel.channels.collectAsState()
            val movies by viewModel.movies.collectAsState()
            val series by viewModel.series.collectAsState()

            var passwordInput by remember { mutableStateOf("") }
            var activeDevTab by remember { mutableStateOf("activation_codes") } // "activation_codes", "categories", "channels", "live_streams", "movies", "series", "app_settings"

            var aiShowAddDialog by remember { mutableStateOf(false) }
            var aiShowEditDialog by remember { mutableStateOf<com.example.ui.AiApiKey?>(null) }
            var aiInputName by remember { mutableStateOf("") }
            var aiInputKey by remember { mutableStateOf("") }
            var aiInputEndpointUrl by remember { mutableStateOf("https://models.inference.ai.azure.com/chat/completions") }
            var aiInputModelName by remember { mutableStateOf("gpt-4o-mini") }

            // Form inputs for Activation Codes (نشر الأكواد)
            var actCodeInput by remember { mutableStateOf("") }
            var actHostInput by remember { mutableStateOf("") }
            var actUsernameInput by remember { mutableStateOf("") }
            var actPasswordInput by remember { mutableStateOf("") }
            var actForcedFormatInput by remember { mutableStateOf("ts") } // "ts" or "m3u8"
            var actAllowedTypesInput by remember { mutableStateOf(setOf("live", "movies", "series")) }
            var isEditingActCode by remember { mutableStateOf(false) }
            var showActFormatMenu by remember { mutableStateOf(false) }

            var isEditingCategory by remember { mutableStateOf(false) }
            var isEditingChannel by remember { mutableStateOf(false) }

            // Form inputs for categories
            var catIdInput by remember { mutableStateOf("") }
            var catNameInput by remember { mutableStateOf("") }
            var catImageUrlInput by remember { mutableStateOf("") }
            var catTypeInput by remember { mutableStateOf("exclusive") } // "exclusive" for main channels
            var showCatTypeMenu by remember { mutableStateOf(false) }

            // Form inputs for channels (Main Channels - قنوات رئيسية)
            var chanIdInput by remember { mutableStateOf("") }
            var chanNameInput by remember { mutableStateOf("") }
            var chanLogoUrlInput by remember { mutableStateOf("") }
            var chanStreamUrlInput by remember { mutableStateOf("") }
            var chanCategoryInput by remember { mutableStateOf("") }
            var chanUserAgentInput by remember { mutableStateOf("") }
            var chanForcedFormatInput by remember { mutableStateOf("ts") }
            var showChanCatMenu by remember { mutableStateOf(false) }
            var showChanFormatMenu by remember { mutableStateOf(false) }

            // Form inputs for Live Streams (بث مباشر - IPTV Channels)
            var liveChanIdInput by remember { mutableStateOf("") }
            var liveChanNameInput by remember { mutableStateOf("") }
            var liveChanLogoUrlInput by remember { mutableStateOf("") }
            var liveChanStreamUrlInput by remember { mutableStateOf("") }
            var liveChanCategoryInput by remember { mutableStateOf("") }
            var liveChanUserAgentInput by remember { mutableStateOf("") }
            var liveChanForcedFormatInput by remember { mutableStateOf("ts") }
            var isEditingLiveChannel by remember { mutableStateOf(false) }
            var showLiveChanCatMenu by remember { mutableStateOf(false) }
            var showLiveChanFormatMenu by remember { mutableStateOf(false) }

            // Form inputs for Movies (أفلام)
            var movieIdInput by remember { mutableStateOf("") }
            var movieTitleInput by remember { mutableStateOf("") }
            var movieDescInput by remember { mutableStateOf("") }
            var moviePosterUrlInput by remember { mutableStateOf("") }
            var movieStreamUrlInput by remember { mutableStateOf("") }
            var movieCategoryInput by remember { mutableStateOf("") }
            var movieDurationInput by remember { mutableStateOf("") }
            var movieRatingInput by remember { mutableStateOf("8.5") }
            var movieYearInput by remember { mutableStateOf("2026") }
            var isEditingMovie by remember { mutableStateOf(false) }
            var showMovieCatMenu by remember { mutableStateOf(false) }

            // Form inputs for Series (مسلسلات)
            var seriesIdInput by remember { mutableStateOf("") }
            var seriesTitleInput by remember { mutableStateOf("") }
            var seriesDescInput by remember { mutableStateOf("") }
            var seriesPosterUrlInput by remember { mutableStateOf("") }
            var seriesCategoryInput by remember { mutableStateOf("") }
            var seriesRatingInput by remember { mutableStateOf("8.5") }
            var seriesYearInput by remember { mutableStateOf("2026") }
            var isEditingSeries by remember { mutableStateOf(false) }
            var showSeriesCatMenu by remember { mutableStateOf(false) }

            // Form inputs for Published Packages (نشر الباقات)
            var pubPkgNameInput by remember { mutableStateOf("") }
            var pubPkgM3uUrlInput by remember { mutableStateOf("") }
            var pubPkgImageUrlInput by remember { mutableStateOf("") }
            var pubPkgDescInput by remember { mutableStateOf("") }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Return / Back Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { 
                            viewModel.clearDeveloperStatus()
                            settingsSubPage = "home" 
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "العودة للإعدادات العامة", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                if (!isDevAuth) {
                    // Password Screen to access Dev Panel
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.DeveloperMode, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(48.dp))
                            
                            Text(
                                text = "تحقق من صلاحية المطور",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "الرجاء إدخال كلمة المرور السرية لفتح لوحة تحكم نشر القنوات والأقسام أونلاين على السيرفر:",
                                color = SoftGreyText,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 16.sp
                            )

                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("كلمة المرور مخصصة", color = SoftGreyText) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            devStatusMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    color = if (msg.contains("خاطئة")) LoopRedGlow else Color.Green,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.authenticateDeveloper(passwordInput)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("تأكيد وفتح لوحة التحكم", color = ObsidianBlack, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    // Developer is Authenticated! Show Professional Panel
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "لوحة تحكم السيرفر (Online)",
                                color = GoldGlow,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Button(
                                onClick = { viewModel.logoutDeveloper() },
                                colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Text("خروج", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Dev Tabs Picker
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MidnightGrey)
                                .horizontalScroll(rememberScrollState())
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val tabs = listOf(
                                "activation_codes" to "نشر الأكواد",
                                "categories" to "إضافة أقسام رئيسية (مثل beIN Sports 4K)",
                                "channels" to "إضافة قنوات فرعية داخل الأقسام",
                                "live_streams" to "بث مباشر",
                                "movies" to "أفلام المكتبة",
                                "series" to "مسلسلات المكتبة",
                                "published_packages" to "نشر الباقات",
                                "notifications" to "إرسال إشعارات",
                                "ai_keys" to "مفاتيح الذكاء الاصطناعي",
                                "app_settings" to "إعدادات التطبيق"
                            )
                            tabs.forEach { (tabKey, tabLabel) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (activeDevTab == tabKey) GoldGlow else Color.Transparent)
                                        .clickable { activeDevTab = tabKey }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tabLabel,
                                        color = if (activeDevTab == tabKey) ObsidianBlack else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        devStatusMessage?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(GoldGlow.copy(alpha = 0.1f))
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                              ) {
                                  Text(
                                      text = msg,
                                      color = GoldGlow,
                                      fontSize = 11.sp,
                                      fontWeight = FontWeight.Bold,
                                      textAlign = TextAlign.Center
                                  )
                              }
                        }

                        if (activeDevTab == "published_packages") {
                            val publishedPackages by viewModel.publishedPackages.collectAsState()
                            
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "نشر باقة قنوات جديدة (M3U)",
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )

                                            OutlinedTextField(
                                                value = pubPkgNameInput,
                                                onValueChange = { pubPkgNameInput = it },
                                                label = { Text("اسم الباقة (مثال: باقة بي ان سبورت)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = pubPkgM3uUrlInput,
                                                onValueChange = { pubPkgM3uUrlInput = it },
                                                label = { Text("رابط M3U المباشر (Direct Link)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = pubPkgImageUrlInput,
                                                onValueChange = { pubPkgImageUrlInput = it },
                                                label = { Text("رابط الصورة / اللوغو (Image URL)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = pubPkgDescInput,
                                                onValueChange = { pubPkgDescInput = it },
                                                label = { Text("وصف قصير للباقة", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            Button(
                                                onClick = {
                                                    if (pubPkgNameInput.isNotEmpty() && pubPkgM3uUrlInput.isNotEmpty()) {
                                                        viewModel.publishPackage(
                                                            pubPkgNameInput,
                                                            pubPkgM3uUrlInput,
                                                            pubPkgImageUrlInput,
                                                            pubPkgDescInput
                                                        )
                                                        pubPkgNameInput = ""
                                                        pubPkgM3uUrlInput = ""
                                                        pubPkgImageUrlInput = ""
                                                        pubPkgDescInput = ""
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color.Green.copy(alpha = 0.7f)),
                                                modifier = Modifier.fillMaxWidth().height(42.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("نشر الباقة الآن أونلاين", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }

                                items(publishedPackages) { pkg ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MidnightGrey.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(ObsidianBlack)) {
                                                SafeAsyncImage(model = pkg.imageUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(pkg.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                Text(pkg.m3uUrl, color = SoftGreyText, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            IconButton(onClick = { viewModel.deletePublishedPackage(pkg.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = LoopRed, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (activeDevTab == "activation_codes") {
                            val activeCodesList by viewModel.activationCodes.collectAsState()
                            
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (isEditingActCode) "تعديل الكود المنشور حالياً" else "نشر كود دخول جديد (مثل B5) ومطابقة الحساب أونلاين",
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )

                                            OutlinedTextField(
                                                value = actCodeInput,
                                                onValueChange = { actCodeInput = it },
                                                enabled = !isEditingActCode,
                                                label = { Text(if (isEditingActCode) "اسم كود الدخول" else "اسم كود الدخول الجديد (مثل B5)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    disabledBorderColor = Color.White.copy(alpha = 0.05f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White,
                                                    disabledTextColor = SoftGreyText
                                                )
                                            )

                                            OutlinedTextField(
                                                value = actHostInput,
                                                onValueChange = { actHostInput = it },
                                                label = { Text("هوست السيرفر / الويب (مثال: http://host.com:8080)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = actUsernameInput,
                                                onValueChange = { actUsernameInput = it },
                                                label = { Text("اسم المستخدم للحساب (Username)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = actPasswordInput,
                                                onValueChange = { actPasswordInput = it },
                                                label = { Text("كلمة المرور للحساب (Password)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            Text(
                                                text = "امتداد تشغيل الفيديو الافتراضي المجبور للمستخدم (يمكنه تغييره لاحقاً):",
                                                color = SoftGreyText,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                listOf("ts", "m3u8").forEach { format ->
                                                    val isSelected = actForcedFormatInput == format
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(if (isSelected) GoldGlow else Color.White.copy(alpha = 0.05f))
                                                            .clickable { actForcedFormatInput = format }
                                                            .padding(vertical = 10.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = format.uppercase(),
                                                            color = if (isSelected) ObsidianBlack else Color.White,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp
                                                        )
                                                    }
                                                }
                                            }

                                            Text(
                                                text = "الصلاحيات المتوفرة لهذا الكود:",
                                                color = SoftGreyText,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                val typesOptions = listOf(
                                                    "live" to "بث مباشر",
                                                    "movies" to "أفلام",
                                                    "series" to "مسلسلات"
                                                )
                                                typesOptions.forEach { (typeKey, typeLabel) ->
                                                    val isSelected = actAllowedTypesInput.contains(typeKey)
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(if (isSelected) GoldGlow else Color.White.copy(alpha = 0.05f))
                                                            .clickable {
                                                                val current = actAllowedTypesInput.toMutableSet()
                                                                if (isSelected) current.remove(typeKey) else current.add(typeKey)
                                                                if (current.isEmpty()) current.add(typeKey) // Prevent empty selection
                                                                actAllowedTypesInput = current
                                                            }
                                                            .padding(vertical = 10.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = typeLabel,
                                                            color = if (isSelected) ObsidianBlack else Color.White,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp
                                                        )
                                                    }
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = {
                                                        if (actCodeInput.isNotEmpty() && actHostInput.isNotEmpty() && actUsernameInput.isNotEmpty() && actPasswordInput.isNotEmpty()) {
                                                            viewModel.adminSaveActivationCode(
                                                                code = actCodeInput,
                                                                host = actHostInput,
                                                                username = actUsernameInput,
                                                                password = actPasswordInput,
                                                                forcedFormat = actForcedFormatInput,
                                                                allowedTypes = actAllowedTypesInput.toList()
                                                            )
                                                            if (!isEditingActCode) {
                                                                actCodeInput = ""
                                                                actHostInput = ""
                                                                actUsernameInput = ""
                                                                actPasswordInput = ""
                                                                actForcedFormatInput = "ts"
                                                                actAllowedTypesInput = setOf("live", "movies", "series")
                                                            }
                                                            isEditingActCode = false
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f).height(44.dp)
                                                ) {
                                                    Text(
                                                        text = if (isEditingActCode) "تحديث الكود المنشور" else "نشر الكود للمشغل الآن",
                                                        color = ObsidianBlack,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp
                                                    )
                                                }

                                                if (isEditingActCode) {
                                                    Button(
                                                        onClick = {
                                                            actCodeInput = ""
                                                            actHostInput = ""
                                                            actUsernameInput = ""
                                                            actPasswordInput = ""
                                                            actForcedFormatInput = "ts"
                                                            isEditingActCode = false
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f)),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.height(44.dp)
                                                    ) {
                                                        Text("إلغاء", color = Color.White, fontSize = 11.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "أكواد الدخول المنشورة على السيرفر (${activeCodesList.size})",
                                        color = GoldGlow,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (activeCodesList.isEmpty()) {
                                    item {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = MidnightGrey.copy(alpha = 0.5f))
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("لا توجد أكواد منشورة حالياً.", color = SoftGreyText, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                } else {
                                    items(activeCodesList) { codeItem ->
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = MidnightGrey)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(GoldGlow.copy(alpha = 0.15f))
                                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                        ) {
                                                            Text(
                                                                text = codeItem.code.uppercase(),
                                                                color = GoldGlow,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 13.sp
                                                            )
                                                        }
                                                        
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(Color.White.copy(alpha = 0.08f))
                                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                                        ) {
                                                            Text(
                                                                text = "المشغل الافتراضي: " + codeItem.forcedFormat.uppercase(),
                                                                color = SoftGreyText,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }

                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        IconButton(
                                                            onClick = {
                                                                actCodeInput = codeItem.code
                                                                actHostInput = codeItem.host
                                                                actUsernameInput = codeItem.username
                                                                actPasswordInput = codeItem.password
                                                                actForcedFormatInput = if (codeItem.forcedFormat.isEmpty()) "ts" else codeItem.forcedFormat
                                                                actAllowedTypesInput = codeItem.allowedTypes.toSet()
                                                                isEditingActCode = true
                                                            },
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = GoldGlow, modifier = Modifier.size(16.dp))
                                                        }

                                                        IconButton(
                                                            onClick = {
                                                                viewModel.adminDeleteActivationCode(codeItem.code)
                                                            },
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(Icons.Default.Delete, contentDescription = "حذف", tint = LoopRed, modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }

                                                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                                Text(
                                                    text = "الهوست: ${codeItem.host}",
                                                    color = SoftGreyText,
                                                    fontSize = 11.sp
                                                )
                                                Text(
                                                    text = "المستخدم: ${codeItem.username} | كلمة المرور: ${codeItem.password}",
                                                    color = SoftGreyText,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (activeDevTab == "categories") {
                            // CATEGORIES CREATION FORM (نشر أقسام قنوات الرئيسية)
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (isEditingCategory) "تعديل بيانات قسم قنوات الرئيسية" else "نشر قسم جديد في (قنوات الرئيسية)",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            
                                            Text(
                                                text = "📌 خيار نشر الأقسام: يتم نشر الأقسام هنا وحفظها في قاعدة البيانات وتظهر مباشرة في قسم 'قنوات الرئيسية'.",
                                                color = GoldGlow,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp
                                            )

                                            OutlinedTextField(
                                                value = catNameInput,
                                                onValueChange = { catNameInput = it },
                                                label = { Text("اسم القسم (مثال: beIN Sports 4K أو Alwan Sports)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = catImageUrlInput,
                                                onValueChange = { catImageUrlInput = it },
                                                label = { Text("رابط صورة / شعار القسم (URL - اختياري)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            if (catImageUrlInput.isNotEmpty()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.padding(vertical = 4.dp)
                                                ) {
                                                    Text("معاينة صورة القسم:", color = SoftGreyText, fontSize = 11.sp)
                                                    Box(
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(Color.Black)
                                                    ) {
                                                        SafeAsyncImage(
                                                            model = catImageUrlInput,
                                                            contentDescription = "معاينة الشعار",
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentScale = ContentScale.Crop
                                                        )
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = catIdInput,
                                                onValueChange = { catIdInput = it },
                                                enabled = !isEditingCategory,
                                                label = { Text(if (isEditingCategory) "معرف القسم (ثابت)" else "معرف القسم الفريد (اختياري - يترك فارغاً للإنشاء التلقائي)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    disabledBorderColor = Color.White.copy(alpha = 0.05f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White,
                                                    disabledTextColor = SoftGreyText
                                                )
                                            )

                                            catTypeInput = "exclusive"
                                        }
                                    }
                                }

                                item {
                                    if (isEditingCategory) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    if (catNameInput.isNotEmpty()) {
                                                        viewModel.publishDeveloperCategory(catIdInput, catNameInput, "exclusive", catImageUrlInput)
                                                        catIdInput = ""
                                                        catNameInput = ""
                                                        catImageUrlInput = ""
                                                        isEditingCategory = false
                                                    } else {
                                                        Toast.makeText(context, "الرجاء إدخال اسم القسم!", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1.3f)
                                            ) {
                                                Text("حفظ تعديلات القسم في قاعدة البيانات", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            }

                                            Button(
                                                onClick = {
                                                    catIdInput = ""
                                                    catNameInput = ""
                                                    catImageUrlInput = ""
                                                    isEditingCategory = false
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(0.7f)
                                            ) {
                                                Text("إلغاء", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                if (catNameInput.isNotEmpty()) {
                                                    viewModel.publishDeveloperCategory(catIdInput, catNameInput, "exclusive", catImageUrlInput)
                                                    catIdInput = ""
                                                    catNameInput = ""
                                                    catImageUrlInput = ""
                                                } else {
                                                    Toast.makeText(context, "الرجاء إدخال اسم القسم!", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("نشر وحفظ القسم في قاعدة البيانات", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                }

                                // Categories list online to manage/delete
                                item {
                                    Text("أقسام قنوات الرئيسية الحالية (${categories.count { it.type == "exclusive" || it.type == "channel" }})", color = SoftGreyText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                                }

                                items(categories.filter { it.type == "exclusive" || it.type == "channel" }) { cat ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MidnightGrey.copy(alpha = 0.5f))
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.Black)
                                            ) {
                                                SafeAsyncImage(
                                                    model = cat.imageUrl.ifEmpty { "https://i.ibb.co/fdg1Yv63/IMG-20260425-180936-479.jpg" },
                                                    contentDescription = cat.name,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                            Column {
                                                Text(text = cat.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                Text(text = "المعرف: ${cat.id}", color = SoftGreyText, fontSize = 9.sp)
                                            }
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    catIdInput = cat.id
                                                    catNameInput = cat.name
                                                    catImageUrlInput = cat.imageUrl
                                                    catTypeInput = cat.type
                                                    isEditingCategory = true
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = GoldGlow, modifier = Modifier.size(16.dp))
                                            }

                                            IconButton(
                                                onClick = { viewModel.deleteDeveloperCategory(cat.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = LoopRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                         } else if (activeDevTab == "channels") {
                            // CHANNELS CREATION FORM (نشر قنوات فرعية داخل الأقسام)
                            val mainChannelCats = categories.filter { it.type == "exclusive" || it.type == "channel" }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (isEditingChannel) "تعديل بيانات القناة الفرعية" else "نشر قناة فرعية داخل قسم رئيسي",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )

                                            Text(
                                                text = "📌 خيارات نشر القناة الفرعية (اسم القناة + صورة القناة + رابط البث المباشر):",
                                                color = GoldGlow,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp
                                            )

                                            // 1. اسم القناة
                                            OutlinedTextField(
                                                value = chanNameInput,
                                                onValueChange = { chanNameInput = it },
                                                label = { Text("1. اسم القناة (مثل: beIN Sports 1 HD)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            // 2. صورة القناة
                                            OutlinedTextField(
                                                value = chanLogoUrlInput,
                                                onValueChange = { chanLogoUrlInput = it },
                                                label = { Text("2. رابط صورة / شعار القناة (URL)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            if (chanLogoUrlInput.isNotEmpty()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.padding(vertical = 2.dp)
                                                ) {
                                                    Text("معاينة صورة القناة:", color = SoftGreyText, fontSize = 11.sp)
                                                    Box(
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(Color.Black)
                                                    ) {
                                                        SafeAsyncImage(
                                                            model = chanLogoUrlInput,
                                                            contentDescription = "شعار القناة",
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentScale = ContentScale.Crop
                                                        )
                                                    }
                                                }
                                            }

                                            // 3. رابط ومسار البث المباشر الاحترافي
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color(0xFF131622))
                                                    .border(1.dp, GoldGlow.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.Sensors, contentDescription = null, tint = LoopRed, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("3. مسار الفيديو / رابط البث المباشر الاحترافي:", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    if (chanStreamUrlInput.isNotBlank()) {
                                                        val fmt = if (chanStreamUrlInput.contains(".m3u8", ignoreCase = true)) "HLS / m3u8"
                                                                  else if (chanStreamUrlInput.contains(".ts", ignoreCase = true)) "MPEG-TS"
                                                                  else if (chanStreamUrlInput.contains(".mpd", ignoreCase = true)) "DASH"
                                                                  else "Direct Stream"
                                                        Text(fmt, color = Color(0xFF38BDF8), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }

                                                OutlinedTextField(
                                                    value = chanStreamUrlInput,
                                                    onValueChange = { chanStreamUrlInput = it },
                                                    placeholder = { Text("https://example.com/live/stream.m3u8", color = SoftGreyText, fontSize = 11.sp) },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = GoldGlow,
                                                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                        focusedTextColor = Color.White,
                                                        unfocusedTextColor = Color.White
                                                    )
                                                )
                                            }

                                            // Category selector dropdown
                                            Text("القسم التابع له (الفرع):", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Box(modifier = Modifier.weight(1f)) {
                                                    OutlinedButton(
                                                        onClick = { showChanCatMenu = true },
                                                        modifier = Modifier.fillMaxWidth(),
                                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            val selectedCatName = mainChannelCats.find { it.id == chanCategoryInput }?.name 
                                                                ?: chanCategoryInput.ifEmpty { "اختر القسم التابع له" }
                                                            Text(text = selectedCatName, fontSize = 11.sp, maxLines = 1)
                                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                        }
                                                    }

                                                    DropdownMenu(
                                                        expanded = showChanCatMenu,
                                                        onDismissRequest = { showChanCatMenu = false },
                                                        modifier = Modifier.background(MidnightGrey)
                                                    ) {
                                                        mainChannelCats.forEach { c ->
                                                            DropdownMenuItem(
                                                                text = { Text(c.name, color = Color.White) },
                                                                onClick = {
                                                                    chanCategoryInput = c.id
                                                                    showChanCatMenu = false
                                                                }
                                                            )
                                                        }
                                                        listOf(
                                                            Triple("bein1080", "beIN Sports (1080p)", ""),
                                                            Triple("bein740", "beIN Sports (740p)", ""),
                                                            Triple("bein480", "beIN Sports (SD 480)", ""),
                                                            Triple("bein240", "beIN Sports (LOW 240)", ""),
                                                            Triple("alwan", "قنوات Alwan sports", "")
                                                        ).filter { d -> mainChannelCats.none { it.id == d.first } }.forEach { d ->
                                                            DropdownMenuItem(
                                                                text = { Text(d.second, color = Color.White) },
                                                                onClick = {
                                                                    chanCategoryInput = d.first
                                                                    showChanCatMenu = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }

                                                Box(modifier = Modifier.weight(1f)) {
                                                    OutlinedButton(
                                                        onClick = { showChanFormatMenu = true },
                                                        modifier = Modifier.fillMaxWidth(),
                                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(text = "نوع المشغل: ${chanForcedFormatInput.uppercase()}", fontSize = 11.sp)
                                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                        }
                                                    }

                                                    DropdownMenu(
                                                        expanded = showChanFormatMenu,
                                                        onDismissRequest = { showChanFormatMenu = false },
                                                        modifier = Modifier.background(MidnightGrey)
                                                    ) {
                                                        listOf("ts", "m3u8", "normal").forEach { fmt ->
                                                            DropdownMenuItem(
                                                                text = { Text(fmt.uppercase(), color = Color.White) },
                                                                onClick = {
                                                                    chanForcedFormatInput = fmt
                                                                    showChanFormatMenu = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = chanUserAgentInput,
                                                onValueChange = { chanUserAgentInput = it },
                                                label = { Text("إعداد User-Agent اختياري (مثل: VLC/3.0.18)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            if (isEditingChannel) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            if (chanNameInput.isNotEmpty() && chanStreamUrlInput.isNotEmpty() && chanCategoryInput.isNotEmpty()) {
                                                                viewModel.publishDeveloperMainChannel(
                                                                    id = chanIdInput,
                                                                    name = chanNameInput,
                                                                    logoUrl = chanLogoUrlInput,
                                                                    streamUrl = chanStreamUrlInput,
                                                                    categoryId = chanCategoryInput,
                                                                    userAgent = chanUserAgentInput,
                                                                    forcedFormat = chanForcedFormatInput
                                                                )
                                                                chanIdInput = ""
                                                                chanNameInput = ""
                                                                chanStreamUrlInput = ""
                                                                chanLogoUrlInput = ""
                                                                chanUserAgentInput = ""
                                                                chanCategoryInput = ""
                                                                isEditingChannel = false
                                                            } else {
                                                                Toast.makeText(context, "الرجاء ملء حقول الاسم والرابط واختيار القسم التابع له!", Toast.LENGTH_SHORT).show()
                                                            }
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1.3f)
                                                    ) {
                                                        Text("حفظ تعديل القناة الفرعية", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }

                                                    Button(
                                                        onClick = {
                                                            chanIdInput = ""
                                                            chanNameInput = ""
                                                            chanStreamUrlInput = ""
                                                            chanLogoUrlInput = ""
                                                            chanUserAgentInput = ""
                                                            chanCategoryInput = ""
                                                            isEditingChannel = false
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(0.7f)
                                                    ) {
                                                        Text("إلغاء", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }
                                                }
                                            } else {
                                                Button(
                                                    onClick = {
                                                        if (chanNameInput.isNotEmpty() && chanStreamUrlInput.isNotEmpty() && chanCategoryInput.isNotEmpty()) {
                                                            viewModel.publishDeveloperMainChannel(
                                                                id = "",
                                                                name = chanNameInput,
                                                                logoUrl = chanLogoUrlInput,
                                                                streamUrl = chanStreamUrlInput,
                                                                categoryId = chanCategoryInput,
                                                                userAgent = chanUserAgentInput,
                                                                forcedFormat = chanForcedFormatInput
                                                            )
                                                            chanNameInput = ""
                                                            chanStreamUrlInput = ""
                                                            chanLogoUrlInput = ""
                                                            chanUserAgentInput = ""
                                                            chanCategoryInput = ""
                                                        } else {
                                                            Toast.makeText(context, "الرجاء ملء حقول الاسم والرابط واختيار القسم التابع له!", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text("نشر وحفظ القناة الفرعية في القسم", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }

                                // Channels list online to manage/delete
                                item {
                                    Text("القنوات الفرعية المفعلة أونلاين (${mainChannels.size})", color = SoftGreyText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                                }

                                items(mainChannels) { chan ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(10.dp)),
                                        colors = CardDefaults.cardColors(containerColor = MidnightGrey.copy(alpha = 0.3f)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(Color.Black)
                                                ) {
                                                    SafeAsyncImage(
                                                        model = chan.logoUrl.ifEmpty { "https://images.unsplash.com/photo-1540575467063-178a50c2df87?w=150&q=80" },
                                                        contentDescription = chan.name,
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                }
                                                Column {
                                                    Text(text = chan.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    Text(text = "القسم: ${chan.category} | UA: ${chan.userAgent.ifEmpty { "افتراضي" }}", color = SoftGreyText, fontSize = 9.sp)
                                                }
                                            }
                                            
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                IconButton(
                                                    onClick = {
                                                        chanIdInput = chan.id
                                                        chanNameInput = chan.name
                                                        chanStreamUrlInput = chan.streamUrl
                                                        chanLogoUrlInput = chan.logoUrl
                                                        chanUserAgentInput = chan.userAgent
                                                        chanCategoryInput = chan.category
                                                        chanForcedFormatInput = chan.forcedFormat
                                                        isEditingChannel = true
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = GoldGlow, modifier = Modifier.size(16.dp))
                                                }

                                                IconButton(
                                                    onClick = { viewModel.deleteDeveloperMainChannel(chan.id) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = LoopRed, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }


                                            
                                            HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                                            


                                             HorizontalDivider(color = Color.White.copy(alpha = 0.05f))


                                             
                                             HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                         } else if (activeDevTab == "live_streams") {
                            // LIVE STREAMS CREATION FORM
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (isEditingLiveChannel) "تعديل بيانات القناة الحالية" else "نشر قناة بث مباشر جديدة أونلاين",
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )

                                            OutlinedTextField(
                                                value = liveChanNameInput,
                                                onValueChange = { liveChanNameInput = it },
                                                label = { Text("اسم القناة (مثل: الجزيرة HD)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = liveChanStreamUrlInput,
                                                onValueChange = { liveChanStreamUrlInput = it },
                                                label = { Text("رابط البث المباشر (m3u8 / ts / mp4)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = liveChanLogoUrlInput,
                                                onValueChange = { liveChanLogoUrlInput = it },
                                                label = { Text("رابط شعار القناة (صورة PNG/JPG)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = liveChanUserAgentInput,
                                                onValueChange = { liveChanUserAgentInput = it },
                                                label = { Text("إعداد User-Agent مخصص (اختياري)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            // Category selector
                                            val channelCats = categories.filter { it.type == "channel" }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Box(modifier = Modifier.weight(1f)) {
                                                    OutlinedButton(
                                                        onClick = { showLiveChanCatMenu = true },
                                                        modifier = Modifier.fillMaxWidth(),
                                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            val selectedCatName = channelCats.find { it.id == liveChanCategoryInput }?.name ?: "اختر الفئة"
                                                            Text(text = selectedCatName, fontSize = 11.sp, maxLines = 1)
                                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                        }
                                                    }

                                                    DropdownMenu(
                                                        expanded = showLiveChanCatMenu,
                                                        onDismissRequest = { showLiveChanCatMenu = false },
                                                        modifier = Modifier.background(MidnightGrey)
                                                    ) {
                                                        channelCats.forEach { c ->
                                                            DropdownMenuItem(
                                                                text = { Text(c.name, color = Color.White) },
                                                                onClick = {
                                                                    liveChanCategoryInput = c.id
                                                                    showLiveChanCatMenu = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }

                                                Box(modifier = Modifier.weight(1f)) {
                                                    OutlinedButton(
                                                        onClick = { showLiveChanFormatMenu = true },
                                                        modifier = Modifier.fillMaxWidth(),
                                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(text = "نوع: ${liveChanForcedFormatInput.uppercase()}", fontSize = 11.sp)
                                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                        }
                                                    }

                                                    DropdownMenu(
                                                        expanded = showLiveChanFormatMenu,
                                                        onDismissRequest = { showLiveChanFormatMenu = false },
                                                        modifier = Modifier.background(MidnightGrey)
                                                    ) {
                                                        listOf("ts", "m3u8", "normal").forEach { fmt ->
                                                            DropdownMenuItem(
                                                                text = { Text(fmt.uppercase(), color = Color.White) },
                                                                onClick = {
                                                                    liveChanForcedFormatInput = fmt
                                                                    showLiveChanFormatMenu = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            if (isEditingLiveChannel) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            if (liveChanNameInput.isNotEmpty() && liveChanStreamUrlInput.isNotEmpty() && liveChanCategoryInput.isNotEmpty()) {
                                                                viewModel.publishDeveloperChannel(
                                                                    id = liveChanIdInput,
                                                                    name = liveChanNameInput,
                                                                    logoUrl = liveChanLogoUrlInput,
                                                                    streamUrl = liveChanStreamUrlInput,
                                                                    categoryId = liveChanCategoryInput,
                                                                    userAgent = liveChanUserAgentInput,
                                                                    forcedFormat = liveChanForcedFormatInput
                                                                )
                                                                liveChanIdInput = ""
                                                                liveChanNameInput = ""
                                                                liveChanStreamUrlInput = ""
                                                                liveChanLogoUrlInput = ""
                                                                liveChanUserAgentInput = ""
                                                                liveChanCategoryInput = ""
                                                                isEditingLiveChannel = false
                                                            } else {
                                                                Toast.makeText(context, "الرجاء تعبئة حقول الاسم والرابط والفئة!", Toast.LENGTH_SHORT).show()
                                                            }
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1.3f)
                                                    ) {
                                                        Text("حفظ التعديلات أونلاين", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }

                                                    Button(
                                                        onClick = {
                                                            liveChanIdInput = ""
                                                            liveChanNameInput = ""
                                                            liveChanStreamUrlInput = ""
                                                            liveChanLogoUrlInput = ""
                                                            liveChanUserAgentInput = ""
                                                            liveChanCategoryInput = ""
                                                            isEditingLiveChannel = false
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(0.7f)
                                                    ) {
                                                        Text("إلغاء", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }
                                                }
                                            } else {
                                                Button(
                                                    onClick = {
                                                        if (liveChanNameInput.isNotEmpty() && liveChanStreamUrlInput.isNotEmpty() && liveChanCategoryInput.isNotEmpty()) {
                                                            viewModel.publishDeveloperChannel(
                                                                id = "",
                                                                name = liveChanNameInput,
                                                                logoUrl = liveChanLogoUrlInput,
                                                                streamUrl = liveChanStreamUrlInput,
                                                                categoryId = liveChanCategoryInput,
                                                                userAgent = liveChanUserAgentInput,
                                                                forcedFormat = liveChanForcedFormatInput
                                                            )
                                                            liveChanNameInput = ""
                                                            liveChanStreamUrlInput = ""
                                                            liveChanLogoUrlInput = ""
                                                            liveChanUserAgentInput = ""
                                                            liveChanCategoryInput = ""
                                                        } else {
                                                            Toast.makeText(context, "الرجاء تعبئة حقول القناة وتحديد الفئة!", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text("نشر وتفعيل قناة بث مباشر", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    Text("قنوات البث المباشر المفعلة أونلاين حالياً (${channels.size})", color = SoftGreyText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                                }

                                items(channels) { chan ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MidnightGrey.copy(alpha = 0.5f))
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = chan.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text(text = "الفئة: ${chan.category} | المعرف: ${chan.id}", color = SoftGreyText, fontSize = 9.sp)
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    liveChanIdInput = chan.id
                                                    liveChanNameInput = chan.name
                                                    liveChanStreamUrlInput = chan.streamUrl
                                                    liveChanLogoUrlInput = chan.logoUrl
                                                    liveChanUserAgentInput = chan.userAgent
                                                    liveChanCategoryInput = chan.category
                                                    liveChanForcedFormatInput = chan.forcedFormat
                                                    isEditingLiveChannel = true
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = GoldGlow, modifier = Modifier.size(16.dp))
                                            }

                                            IconButton(
                                                onClick = { viewModel.deleteDeveloperChannel(chan.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = LoopRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                         } else if (activeDevTab == "movies") {
                            // MOVIES CREATION FORM
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (isEditingMovie) "تعديل بيانات الفيلم الحالي" else "نشر فيلم سينمائي جديد أونلاين",
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )

                                            OutlinedTextField(
                                                value = movieTitleInput,
                                                onValueChange = { movieTitleInput = it },
                                                label = { Text("عنوان الفيلم (مثل: فيلم الأكشن والقتال الرهيب)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = movieStreamUrlInput,
                                                onValueChange = { movieStreamUrlInput = it },
                                                label = { Text("رابط تشغيل الفيلم (m3u8 / mp4 / mkv)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = moviePosterUrlInput,
                                                onValueChange = { moviePosterUrlInput = it },
                                                label = { Text("رابط بوستر الفيلم (صورة الغلاف)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = movieDescInput,
                                                onValueChange = { movieDescInput = it },
                                                label = { Text("وصف وقصة الفيلم بالتفصيل", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedTextField(
                                                    value = movieDurationInput,
                                                    onValueChange = { movieDurationInput = it },
                                                    label = { Text("مدة العرض (ساعة:دقيقة)", color = SoftGreyText, fontSize = 10.sp) },
                                                    modifier = Modifier.weight(1f),
                                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = GoldGlow,
                                                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                        focusedTextColor = Color.White,
                                                        unfocusedTextColor = Color.White
                                                    )
                                                )

                                                OutlinedTextField(
                                                    value = movieRatingInput,
                                                    onValueChange = { movieRatingInput = it },
                                                    label = { Text("التقييم الرقمي (مثال: 8.7)", color = SoftGreyText, fontSize = 10.sp) },
                                                    modifier = Modifier.weight(1f),
                                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = GoldGlow,
                                                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                        focusedTextColor = Color.White,
                                                        unfocusedTextColor = Color.White
                                                    )
                                                )

                                                OutlinedTextField(
                                                    value = movieYearInput,
                                                    onValueChange = { movieYearInput = it },
                                                    label = { Text("سنة الإنتاج (مثال: 2026)", color = SoftGreyText, fontSize = 10.sp) },
                                                    modifier = Modifier.weight(1f),
                                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = GoldGlow,
                                                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                        focusedTextColor = Color.White,
                                                        unfocusedTextColor = Color.White
                                                    )
                                                )
                                            }

                                            // Category selector
                                            val movieCats = categories.filter { it.type == "movie" }
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                OutlinedButton(
                                                    onClick = { showMovieCatMenu = true },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val selectedCatName = movieCats.find { it.id == movieCategoryInput }?.name ?: "اختر تصنيف الفيلم"
                                                        Text(text = selectedCatName, fontSize = 12.sp)
                                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White)
                                                    }
                                                }

                                                DropdownMenu(
                                                    expanded = showMovieCatMenu,
                                                    onDismissRequest = { showMovieCatMenu = false },
                                                    modifier = Modifier.background(MidnightGrey)
                                                ) {
                                                    movieCats.forEach { c ->
                                                        DropdownMenuItem(
                                                            text = { Text(c.name, color = Color.White) },
                                                            onClick = {
                                                                movieCategoryInput = c.id
                                                                showMovieCatMenu = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            if (isEditingMovie) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            if (movieTitleInput.isNotEmpty() && movieStreamUrlInput.isNotEmpty() && movieCategoryInput.isNotEmpty()) {
                                                                viewModel.publishDeveloperMovie(
                                                                    id = movieIdInput,
                                                                    title = movieTitleInput,
                                                                    description = movieDescInput,
                                                                    posterUrl = moviePosterUrlInput,
                                                                    streamUrl = movieStreamUrlInput,
                                                                    categoryId = movieCategoryInput,
                                                                    duration = movieDurationInput,
                                                                    rating = movieRatingInput.toDoubleOrNull() ?: 8.5,
                                                                    year = movieYearInput.toIntOrNull() ?: 2026
                                                                )
                                                                movieIdInput = ""
                                                                movieTitleInput = ""
                                                                movieDescInput = ""
                                                                moviePosterUrlInput = ""
                                                                movieStreamUrlInput = ""
                                                                movieCategoryInput = ""
                                                                movieDurationInput = ""
                                                                isEditingMovie = false
                                                            } else {
                                                                Toast.makeText(context, "الرجاء تعبئة حقول الاسم والرابط والتصنيف!", Toast.LENGTH_SHORT).show()
                                                            }
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1.3f)
                                                    ) {
                                                        Text("حفظ تعديل الفيلم", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }

                                                    Button(
                                                        onClick = {
                                                            movieIdInput = ""
                                                            movieTitleInput = ""
                                                            movieDescInput = ""
                                                            moviePosterUrlInput = ""
                                                            movieStreamUrlInput = ""
                                                            movieCategoryInput = ""
                                                            movieDurationInput = ""
                                                            isEditingMovie = false
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(0.7f)
                                                    ) {
                                                        Text("إلغاء", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }
                                                }
                                            } else {
                                                Button(
                                                    onClick = {
                                                        if (movieTitleInput.isNotEmpty() && movieStreamUrlInput.isNotEmpty() && movieCategoryInput.isNotEmpty()) {
                                                            viewModel.publishDeveloperMovie(
                                                                id = "",
                                                                title = movieTitleInput,
                                                                description = movieDescInput,
                                                                posterUrl = moviePosterUrlInput,
                                                                streamUrl = movieStreamUrlInput,
                                                                categoryId = movieCategoryInput,
                                                                duration = movieDurationInput,
                                                                rating = movieRatingInput.toDoubleOrNull() ?: 8.5,
                                                                year = movieYearInput.toIntOrNull() ?: 2026
                                                            )
                                                            movieTitleInput = ""
                                                            movieDescInput = ""
                                                            moviePosterUrlInput = ""
                                                            movieStreamUrlInput = ""
                                                            movieCategoryInput = ""
                                                            movieDurationInput = ""
                                                        } else {
                                                            Toast.makeText(context, "الرجاء تعبئة حقول الاسم والرابط والتصنيف!", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text("نشر الفيلم أونلاين", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    Text("الأفلام المضافة أونلاين حالياً (${movies.size})", color = SoftGreyText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                                }

                                items(movies) { mov ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MidnightGrey.copy(alpha = 0.5f))
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = mov.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text(text = "التصنيف: ${mov.category} | سنة العرض: ${mov.year} | التقييم: ${mov.rating}", color = SoftGreyText, fontSize = 9.sp)
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    movieIdInput = mov.id
                                                    movieTitleInput = mov.title
                                                    movieDescInput = mov.description
                                                    moviePosterUrlInput = mov.posterUrl
                                                    movieStreamUrlInput = mov.streamUrl
                                                    movieCategoryInput = mov.category
                                                    movieDurationInput = mov.duration
                                                    movieRatingInput = mov.rating.toString()
                                                    movieYearInput = mov.year.toString()
                                                    isEditingMovie = true
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = GoldGlow, modifier = Modifier.size(16.dp))
                                            }

                                            IconButton(
                                                onClick = { viewModel.deleteDeveloperMovie(mov.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = LoopRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                         } else if (activeDevTab == "series") {
                            // SERIES CREATION FORM
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (isEditingSeries) "تعديل بيانات المسلسل الحالي" else "نشر مسلسل درامي جديد أونلاين",
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )

                                            OutlinedTextField(
                                                value = seriesTitleInput,
                                                onValueChange = { seriesTitleInput = it },
                                                label = { Text("عنوان المسلسل", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = seriesPosterUrlInput,
                                                onValueChange = { seriesPosterUrlInput = it },
                                                label = { Text("رابط بوستر المسلسل (صورة الغلاف)", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            OutlinedTextField(
                                                value = seriesDescInput,
                                                onValueChange = { seriesDescInput = it },
                                                label = { Text("قصة وتفاصيل المسلسل", color = SoftGreyText, fontSize = 11.sp) },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                )
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedTextField(
                                                    value = seriesRatingInput,
                                                    onValueChange = { seriesRatingInput = it },
                                                    label = { Text("التقييم الرقمي (مثال: 9.1)", color = SoftGreyText, fontSize = 10.sp) },
                                                    modifier = Modifier.weight(1f),
                                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = GoldGlow,
                                                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                        focusedTextColor = Color.White,
                                                        unfocusedTextColor = Color.White
                                                    )
                                                )

                                                OutlinedTextField(
                                                    value = seriesYearInput,
                                                    onValueChange = { seriesYearInput = it },
                                                    label = { Text("سنة الإنتاج (مثال: 2026)", color = SoftGreyText, fontSize = 10.sp) },
                                                    modifier = Modifier.weight(1f),
                                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = GoldGlow,
                                                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                        focusedTextColor = Color.White,
                                                        unfocusedTextColor = Color.White
                                                    )
                                                )
                                            }

                                            // Category selector
                                            val seriesCats = categories.filter { it.type == "series" }
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                OutlinedButton(
                                                    onClick = { showSeriesCatMenu = true },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val selectedCatName = seriesCats.find { it.id == seriesCategoryInput }?.name ?: "اختر تصنيف المسلسل"
                                                        Text(text = selectedCatName, fontSize = 12.sp)
                                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White)
                                                    }
                                                }

                                                DropdownMenu(
                                                    expanded = showSeriesCatMenu,
                                                    onDismissRequest = { showSeriesCatMenu = false },
                                                    modifier = Modifier.background(MidnightGrey)
                                                ) {
                                                    seriesCats.forEach { c ->
                                                        DropdownMenuItem(
                                                            text = { Text(c.name, color = Color.White) },
                                                            onClick = {
                                                                seriesCategoryInput = c.id
                                                                showSeriesCatMenu = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            if (isEditingSeries) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            if (seriesTitleInput.isNotEmpty() && seriesCategoryInput.isNotEmpty()) {
                                                                viewModel.publishDeveloperSeries(
                                                                    id = seriesIdInput,
                                                                    title = seriesTitleInput,
                                                                    description = seriesDescInput,
                                                                    posterUrl = seriesPosterUrlInput,
                                                                    categoryId = seriesCategoryInput,
                                                                    rating = seriesRatingInput.toDoubleOrNull() ?: 8.5,
                                                                    year = seriesYearInput.toIntOrNull() ?: 2026
                                                                )
                                                                seriesIdInput = ""
                                                                seriesTitleInput = ""
                                                                seriesDescInput = ""
                                                                seriesPosterUrlInput = ""
                                                                seriesCategoryInput = ""
                                                                isEditingSeries = false
                                                            } else {
                                                                Toast.makeText(context, "الرجاء تعبئة الاسم واختيار التصنيف للمسلسل!", Toast.LENGTH_SHORT).show()
                                                            }
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1.3f)
                                                    ) {
                                                        Text("حفظ تعديل المسلسل", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }

                                                    Button(
                                                        onClick = {
                                                            seriesIdInput = ""
                                                            seriesTitleInput = ""
                                                            seriesDescInput = ""
                                                            seriesPosterUrlInput = ""
                                                            seriesCategoryInput = ""
                                                            isEditingSeries = false
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(0.7f)
                                                    ) {
                                                        Text("إلغاء", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }
                                                }
                                            } else {
                                                Button(
                                                    onClick = {
                                                        if (seriesTitleInput.isNotEmpty() && seriesCategoryInput.isNotEmpty()) {
                                                            viewModel.publishDeveloperSeries(
                                                                id = "",
                                                                title = seriesTitleInput,
                                                                description = seriesDescInput,
                                                                posterUrl = seriesPosterUrlInput,
                                                                categoryId = seriesCategoryInput,
                                                                rating = seriesRatingInput.toDoubleOrNull() ?: 8.5,
                                                                year = seriesYearInput.toIntOrNull() ?: 2026
                                                            )
                                                            seriesTitleInput = ""
                                                            seriesDescInput = ""
                                                            seriesPosterUrlInput = ""
                                                            seriesCategoryInput = ""
                                                        } else {
                                                            Toast.makeText(context, "الرجاء تعبئة الاسم وتحديد الفئة!", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text("نشر المسلسل أونلاين", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    Text("المسلسلات المضافة أونلاين حالياً (${series.size})", color = SoftGreyText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                                }

                                items(series) { s ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MidnightGrey.copy(alpha = 0.5f))
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = s.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text(text = "التصنيف: ${s.category} | سنة العرض: ${s.year} | التقييم: ${s.rating}", color = SoftGreyText, fontSize = 9.sp)
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    seriesIdInput = s.id
                                                    seriesTitleInput = s.title
                                                    seriesDescInput = s.description
                                                    seriesPosterUrlInput = s.posterUrl
                                                    seriesCategoryInput = s.category
                                                    seriesRatingInput = s.rating.toString()
                                                    seriesYearInput = s.year.toString()
                                                    isEditingSeries = true
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = GoldGlow, modifier = Modifier.size(16.dp))
                                            }

                                            IconButton(
                                                onClick = { viewModel.deleteDeveloperSeries(s.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = LoopRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                         } else if (activeDevTab == "app_settings") {
                            // GENERAL ONLINE SETTINGS CONTROL
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 10.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)),
                                    colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Text(
                                            text = "التحكم في ظهور الأقسام (Online)",
                                            color = GoldGlow,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )

                                        val showNewsTabOnline by viewModel.showNewsTab.collectAsState()
                                        val showChatTabOnline by viewModel.showChatTab.collectAsState()
                                        val showMainChannelsTabOnline by viewModel.showMainChannelsTab.collectAsState()

                                        // News Tab visibility switch
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "إظهار قسم الأخبار في الشريط السفلي",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "عند تعطيله سيختفي قسم الأخبار تلقائياً للجميع بشكل فوري",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }

                                            Switch(
                                                checked = showNewsTabOnline,
                                                onCheckedChange = { viewModel.setNewsTabVisibilityOnline(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // Chat Tab visibility switch
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "إظهار قسم الدردشة في الشريط السفلي",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "عند تعطيله سيختفي قسم دردشة عامة تلقائياً للجميع بشكل فوري",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }

                                            Switch(
                                                checked = showChatTabOnline,
                                                onCheckedChange = { viewModel.setChatTabVisibilityOnline(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // Main Channels Tab visibility switch
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "إظهار قسم قنوات رئيسية في الشريط السفلي",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "عند تعطيله سيختفي قسم القنوات الرئيسية تلقائياً للجميع بشكل فوري",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }

                                            Switch(
                                                checked = showMainChannelsTabOnline,
                                                onCheckedChange = { viewModel.setMainChannelsTabVisibilityOnline(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // Notification Icon Toggle
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "إظهار أيقونة الإشعارات جرس",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "إخفاء أو إظهار جرس الإشعارات لجميع المستخدمين",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            val showNoteIconSetting by viewModel.showNotificationIcon.collectAsState()
                                            Switch(
                                                checked = showNoteIconSetting,
                                                onCheckedChange = { viewModel.setShowNotificationIcon(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // Share Button visibility switch
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "تفعيل زر المشاركة بالقارئ",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "إخفاء أو إظهار زر مشاركة البثوث والقنوات لجميع المستخدمين أونلاين",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            val isShareBtnVisible by viewModel.isShareButtonVisible.collectAsState()
                                            Switch(
                                                checked = isShareBtnVisible,
                                                onCheckedChange = { viewModel.setShareButtonVisibilityOnline(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // Football Schedule Toggle
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "إظهار جدول المباريات",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "تفعيل أو تعطيل قسم جدول المباريات فقط للجميع أونلاين",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            val showMatchesOnline by viewModel.showMatchesSchedule.collectAsState()
                                            Switch(
                                                checked = showMatchesOnline,
                                                onCheckedChange = { viewModel.setShowMatchesSchedule(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // Match Details Toggle
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "إظهار تفاصيل المباريات",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "إمكانية عرض التشكيلات والأهداف والإحصائيات لكل مباراة للجميع أونلاين",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            val showDetailsOnline by viewModel.showMatchDetails.collectAsState()
                                            Switch(
                                                checked = showDetailsOnline,
                                                onCheckedChange = { viewModel.setShowMatchDetails(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // AI Drawer visibility switch
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "إظهار قسم الذكاء الاصطناعي في القائمة الجانبية",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "عند تعطيله سيختفي زر دردشة ومساعد الذكاء الاصطناعي من القائمة الجانبية للجميع بشكل فوري",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            val showAiDrawerSetting by viewModel.showAiSectionInDrawer.collectAsState()
                                            Switch(
                                                checked = showAiDrawerSetting,
                                                onCheckedChange = { viewModel.setShowAiSectionInDrawer(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // Packages Section Toggle
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "إظهار قسم الباقات",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "تفعيل أو إخفاء قسم الباقات (قنوات العراق والسعودية) من القائمة الرئيسية للجميع أونلاين بشكل فوري",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            val showPackagesSectionOnlineSetting by viewModel.showPackagesSection.collectAsState()
                                            Switch(
                                                checked = showPackagesSectionOnlineSetting,
                                                onCheckedChange = { viewModel.setShowPackagesSection(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }

                                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                                        // Football API Token Input
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = "توكن API جدول المباريات (Football-Data.org)",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val footballApiKey by viewModel.footballApiKey.collectAsState()
                                            var tokenInput by remember { mutableStateOf("") }
                                            LaunchedEffect(footballApiKey) {
                                                tokenInput = footballApiKey
                                            }
                                            
                                            OutlinedTextField(
                                                value = tokenInput,
                                                onValueChange = { tokenInput = it },
                                                modifier = Modifier.fillMaxWidth(),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldGlow,
                                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White
                                                ),
                                                placeholder = { Text("أدخل توكن API الجديد هنا", color = SoftGreyText, fontSize = 11.sp) }
                                            )
                                            
                                            Button(
                                                onClick = { viewModel.setFootballApiKey(tokenInput) },
                                                modifier = Modifier.align(Alignment.End),
                                                colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                                            ) {
                                                Text("تحديث التوكن أونلاين", color = ObsidianBlack, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                // CHAT SYSTEM ONLINE SETTINGS
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)),
                                    colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Text(
                                            text = "التحكم في دردشة البث المباشر (Secondary DB)",
                                            color = GoldGlow,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )

                                        val isChatEnabledOnline by viewModel.isChatEnabledOnline.collectAsState()

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "تفعيل قسم الدردشة في المشغل",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "عند تعطيله ستختفي أيقونة الدردشة والدردشة الجانبية تماماً من مشغل الفيديو لجميع المستخدمين",
                                                    color = SoftGreyText,
                                                    fontSize = 10.sp
                                                )
                                            }

                                            Switch(
                                                checked = isChatEnabledOnline,
                                                onCheckedChange = { viewModel.setChatEnabledOnline(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = ObsidianBlack,
                                                    checkedTrackColor = GoldGlow,
                                                    uncheckedThumbColor = SoftGreyText,
                                                    uncheckedTrackColor = MidnightGrey
                                                )
                                            )
                                        }
                                    }
                                }

                                // CHAT SYSTEM DATABASE CLEANUP
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)),
                                    colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "إدارة وحذف رسائل الدردشة",
                                            color = GoldGlow,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Text(
                                            text = "يمكنك تفريغ وحذف جميع المحادثات والرسائل لجميع القنوات بشكل نهائي من قاعدة البيانات الجديدة بضغطة زر واحدة.",
                                            color = SoftGreyText,
                                            fontSize = 11.sp
                                        )

                                        Button(
                                            onClick = {
                                                viewModel.wipeAllChatMessages()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteForever,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "حذف جميع الرسائل من قاعدة البيانات نهائياً",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                         } else if (activeDevTab == "notifications") {
                             // ADMIN NOTIFICATION CONTROL
                             val notificationsList by viewModel.notifications.collectAsState()
                             var notifyTitle by remember { mutableStateOf("") }
                             var notifyBody by remember { mutableStateOf("") }
                             var notifyImageUrl by remember { mutableStateOf("") }

                             Column(
                                 modifier = Modifier
                                     .fillMaxSize()
                                     .padding(top = 10.dp)
                                     .verticalScroll(rememberScrollState()),
                                 verticalArrangement = Arrangement.spacedBy(16.dp)
                             ) {
                                 Card(
                                     modifier = Modifier
                                         .fillMaxWidth()
                                         .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)),
                                     colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                     shape = RoundedCornerShape(14.dp)
                                 ) {
                                     Column(
                                         modifier = Modifier.padding(16.dp),
                                         verticalArrangement = Arrangement.spacedBy(12.dp)
                                     ) {
                                         Text(
                                             text = "إرسال إشعار جديد (FCM)",
                                             color = GoldGlow,
                                             fontSize = 14.sp,
                                             fontWeight = FontWeight.Bold
                                         )
                                         
                                         OutlinedTextField(
                                             value = notifyTitle,
                                             onValueChange = { notifyTitle = it },
                                             label = { Text("عنوان الإشعار", color = SoftGreyText, fontSize = 11.sp) },
                                             modifier = Modifier.fillMaxWidth(),
                                             textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                             colors = OutlinedTextFieldDefaults.colors(
                                                 focusedBorderColor = GoldGlow,
                                                 unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                 focusedTextColor = Color.White,
                                                 unfocusedTextColor = Color.White
                                             )
                                         )

                                         OutlinedTextField(
                                             value = notifyBody,
                                             onValueChange = { notifyBody = it },
                                             label = { Text("نص الرسالة (مثلاً: شاهد لعبة العراق على قناة bein max 1)", color = SoftGreyText, fontSize = 11.sp) },
                                             modifier = Modifier.fillMaxWidth(),
                                             textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                             colors = OutlinedTextFieldDefaults.colors(
                                                 focusedBorderColor = GoldGlow,
                                                 unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                 focusedTextColor = Color.White,
                                                 unfocusedTextColor = Color.White
                                             )
                                         )

                                         OutlinedTextField(
                                             value = notifyImageUrl,
                                             onValueChange = { notifyImageUrl = it },
                                             label = { Text("رابط صورة الإشعار (اختياري)", color = SoftGreyText, fontSize = 11.sp) },
                                             modifier = Modifier.fillMaxWidth(),
                                             textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                             colors = OutlinedTextFieldDefaults.colors(
                                                 focusedBorderColor = GoldGlow,
                                                 unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                                 focusedTextColor = Color.White,
                                                 unfocusedTextColor = Color.White
                                             )
                                         )

                                         Button(
                                             onClick = {
                                                 if (notifyTitle.isNotEmpty() && notifyBody.isNotEmpty()) {
                                                     viewModel.sendAppNotification(notifyTitle, notifyBody, notifyImageUrl)
                                                     notifyTitle = ""
                                                     notifyBody = ""
                                                     notifyImageUrl = ""
                                                     Toast.makeText(context, "تم إرسال الإشعار وحفظه في القاعدة بنجاح!", Toast.LENGTH_SHORT).show()
                                                 } else {
                                                     Toast.makeText(context, "يرجى تعبئة العنوان والنص!", Toast.LENGTH_SHORT).show()
                                                 }
                                             },
                                             modifier = Modifier.fillMaxWidth(),
                                             colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                             shape = RoundedCornerShape(10.dp)
                                         ) {
                                             Text("إرسال الإشعار الآن", color = ObsidianBlack, fontWeight = FontWeight.Bold)
                                         }
                                     }
                                 }

                                 Text(text = "الإشعارات السابقة", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))

                                 notificationsList.forEach { note ->
                                     NotificationAdminCard(note, onDelete = { viewModel.deleteAppNotification(note.id) })
                                 }
                             }
                        } else if (activeDevTab == "ai_keys") {
                             // ADMIN AI KEYS CONTROL
                             val keys by viewModel.aiApiKeys.collectAsState()
                             
                             LazyColumn(
                                 modifier = Modifier
                                     .fillMaxSize()
                                     .padding(top = 10.dp),
                                 verticalArrangement = Arrangement.spacedBy(16.dp)
                             ) {
                                 item {
                                     Card(
                                         modifier = Modifier
                                             .fillMaxWidth()
                                             .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)),
                                         colors = CardDefaults.cardColors(containerColor = MidnightGrey),
                                         shape = RoundedCornerShape(14.dp)
                                     ) {
                                         Column(
                                             modifier = Modifier.padding(16.dp),
                                             verticalArrangement = Arrangement.spacedBy(12.dp)
                                         ) {
                                             // Load Balancing Status Indicator
                                             Row(
                                                 modifier = Modifier
                                                     .fillMaxWidth()
                                                     .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(8.dp))
                                                     .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                                                     .padding(10.dp),
                                                 horizontalArrangement = Arrangement.SpaceBetween,
                                                 verticalAlignment = Alignment.CenterVertically
                                             ) {
                                                 Row(verticalAlignment = Alignment.CenterVertically) {
                                                     Box(
                                                         modifier = Modifier
                                                             .size(8.dp)
                                                             .background(if (keys.isNotEmpty()) Color.Green else Color.Red, CircleShape)
                                                     )
                                                     Spacer(modifier = Modifier.width(6.dp))
                                                     Text(
                                                         text = if (keys.isNotEmpty()) "موزع الحمل نشط" else "سيرفر افتراضي نشط",
                                                         color = if (keys.isNotEmpty()) Color.Green else SoftGreyText,
                                                         fontSize = 10.sp,
                                                         fontWeight = FontWeight.Bold
                                                     )
                                                 }
                                                 Text(
                                                     text = "السيرفرات المفعلة: ${keys.size}",
                                                     color = Color.White,
                                                     fontSize = 10.sp
                                                 )
                                             }

                                             // Add Button
                                             Button(
                                                 onClick = {
                                                     aiInputName = ""
                                                     aiInputKey = ""
                                                     aiInputEndpointUrl = "https://models.inference.ai.azure.com/chat/completions"
                                                     aiInputModelName = "gpt-4o-mini"
                                                     aiShowAddDialog = true
                                                 },
                                                 modifier = Modifier
                                                     .fillMaxWidth()
                                                     .height(45.dp),
                                                 colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                                                 shape = RoundedCornerShape(10.dp)
                                             ) {
                                                 Icon(Icons.Default.Add, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                                                 Spacer(modifier = Modifier.width(6.dp))
                                                 Text("إضافة سيرفر ذكاء اصطناعي جديد", color = ObsidianBlack, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                             }
                                         }
                                     }
                                 }

                                 item {
                                     Text(
                                         text = "السيرفرات المفعلة أونلاين (${keys.size})",
                                         color = Color.White,
                                         fontSize = 13.sp,
                                         fontWeight = FontWeight.Bold,
                                         modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                     )
                                 }

                                 items(keys) { keyObj ->
                                     Card(
                                         modifier = Modifier
                                             .fillMaxWidth()
                                             .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(10.dp)),
                                         colors = CardDefaults.cardColors(containerColor = MidnightGrey.copy(alpha = 0.3f)),
                                         shape = RoundedCornerShape(10.dp)
                                     ) {
                                         Row(
                                             modifier = Modifier
                                                 .fillMaxWidth()
                                                 .padding(12.dp),
                                             horizontalArrangement = Arrangement.SpaceBetween,
                                             verticalAlignment = Alignment.CenterVertically
                                         ) {
                                             Row(
                                                 verticalAlignment = Alignment.CenterVertically,
                                                 horizontalArrangement = Arrangement.spacedBy(4.dp)
                                             ) {
                                                 IconButton(
                                                     onClick = {
                                                         viewModel.deleteAiApiKey(keyObj.id)
                                                     },
                                                     modifier = Modifier.size(32.dp)
                                                 ) {
                                                     Icon(
                                                         imageVector = Icons.Default.Delete,
                                                         contentDescription = "حذف",
                                                         tint = LoopRed,
                                                         modifier = Modifier.size(16.dp)
                                                     )
                                                 }
                                                 IconButton(
                                                     onClick = {
                                                         aiShowEditDialog = keyObj
                                                         aiInputName = keyObj.name
                                                         aiInputKey = keyObj.key
                                                         aiInputEndpointUrl = keyObj.endpointUrl
                                                         aiInputModelName = keyObj.modelName
                                                     },
                                                     modifier = Modifier.size(32.dp)
                                                 ) {
                                                     Icon(
                                                         imageVector = Icons.Default.Edit,
                                                         contentDescription = "تعديل",
                                                         tint = GoldGlow,
                                                         modifier = Modifier.size(16.dp)
                                                     )
                                                 }
                                             }

                                             Column(
                                                 horizontalAlignment = Alignment.End,
                                                 modifier = Modifier.weight(1f)
                                             ) {
                                                  Text(
                                                      text = keyObj.name.ifEmpty { "سيرفر ذكاء اصطناعي" },
                                                      color = Color.White,
                                                      fontSize = 12.sp,
                                                      fontWeight = FontWeight.Bold,
                                                      textAlign = TextAlign.Right
                                                  )
                                                  Spacer(modifier = Modifier.height(2.dp))
                                                  Text(
                                                      text = "النموذج: ${keyObj.modelName}",
                                                      color = SoftGreyText,
                                                      fontSize = 9.5.sp,
                                                      textAlign = TextAlign.Right
                                                  )
                                                  Text(
                                                      text = if (keyObj.endpointUrl.length > 35) keyObj.endpointUrl.take(35) + "..." else keyObj.endpointUrl,
                                                      color = SoftGreyText.copy(alpha = 0.6f),
                                                      fontSize = 8.5.sp,
                                                      textAlign = TextAlign.Right
                                                  )
                                             }
                                         }
                                     }
                                 }
                             }

                             // Add Server Dialog
                             if (aiShowAddDialog) {
                                 AlertDialog(
                                     onDismissRequest = { aiShowAddDialog = false },
                                     title = {
                                         Text(
                                             text = "إضافة سيرفر ذكاء اصطناعي جديد",
                                             color = Color.White,
                                             fontSize = 14.sp,
                                             fontWeight = FontWeight.Bold,
                                             textAlign = TextAlign.Right,
                                             modifier = Modifier.fillMaxWidth()
                                         )
                                     },
                                     text = {
                                         Column(
                                             verticalArrangement = Arrangement.spacedBy(10.dp),
                                             modifier = Modifier.fillMaxWidth()
                                         ) {
                                             OutlinedTextField(
                                                 value = aiInputName,
                                                 onValueChange = { aiInputName = it },
                                                 label = { Text("اسم السيرفر (مثل: سيرفر أساسي 1)", fontSize = 11.sp) },
                                                 modifier = Modifier.fillMaxWidth(),
                                                 textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                                 colors = OutlinedTextFieldDefaults.colors(
                                                     focusedBorderColor = GoldGlow,
                                                     unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                                 )
                                             )
                                             OutlinedTextField(
                                                 value = aiInputKey,
                                                 onValueChange = { aiInputKey = it },
                                                 label = { Text("مفتاح الـ API Token", fontSize = 11.sp) },
                                                 modifier = Modifier.fillMaxWidth(),
                                                 textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                                 colors = OutlinedTextFieldDefaults.colors(
                                                     focusedBorderColor = GoldGlow,
                                                     unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                                 )
                                             )
                                             OutlinedTextField(
                                                 value = aiInputEndpointUrl,
                                                 onValueChange = { aiInputEndpointUrl = it },
                                                 label = { Text("رابط الـ Endpoint URL", fontSize = 11.sp) },
                                                 modifier = Modifier.fillMaxWidth(),
                                                 textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                                 colors = OutlinedTextFieldDefaults.colors(
                                                     focusedBorderColor = GoldGlow,
                                                     unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                                 )
                                             )
                                             OutlinedTextField(
                                                 value = aiInputModelName,
                                                 onValueChange = { aiInputModelName = it },
                                                 label = { Text("اسم النموذج (مثل: gpt-4o-mini)", fontSize = 11.sp) },
                                                 modifier = Modifier.fillMaxWidth(),
                                                 textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                                 colors = OutlinedTextFieldDefaults.colors(
                                                     focusedBorderColor = GoldGlow,
                                                     unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                                 )
                                             )
                                         }
                                     },
                                     confirmButton = {
                                         Button(
                                             onClick = {
                                                 if (aiInputName.isNotBlank() && aiInputKey.isNotBlank()) {
                                                     viewModel.addAiApiKey(
                                                         key = aiInputKey.trim(),
                                                         name = aiInputName.trim(),
                                                         endpointUrl = aiInputEndpointUrl.trim(),
                                                         modelName = aiInputModelName.trim()
                                                     )
                                                     aiShowAddDialog = false
                                                 }
                                             },
                                             colors = ButtonDefaults.buttonColors(containerColor = GoldGlow)
                                         ) {
                                             Text("حفظ", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                         }
                                     },
                                     dismissButton = {
                                         TextButton(onClick = { aiShowAddDialog = false }) {
                                             Text("إلغاء", color = SoftGreyText, fontSize = 11.sp)
                                         }
                                     },
                                     containerColor = MidnightGrey
                                 )
                             }

                             // Edit Server Dialog
                             aiShowEditDialog?.let { currentKey ->
                                 AlertDialog(
                                     onDismissRequest = { aiShowEditDialog = null },
                                     title = {
                                         Text(
                                             text = "تعديل سيرفر الذكاء الاصطناعي",
                                             color = Color.White,
                                             fontSize = 14.sp,
                                             fontWeight = FontWeight.Bold,
                                             textAlign = TextAlign.Right,
                                             modifier = Modifier.fillMaxWidth()
                                         )
                                     },
                                     text = {
                                         Column(
                                             verticalArrangement = Arrangement.spacedBy(10.dp),
                                             modifier = Modifier.fillMaxWidth()
                                         ) {
                                             OutlinedTextField(
                                                 value = aiInputName,
                                                 onValueChange = { aiInputName = it },
                                                 label = { Text("اسم السيرفر", fontSize = 11.sp) },
                                                 modifier = Modifier.fillMaxWidth(),
                                                 textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                                 colors = OutlinedTextFieldDefaults.colors(
                                                     focusedBorderColor = GoldGlow,
                                                     unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                                 )
                                             )
                                             OutlinedTextField(
                                                 value = aiInputKey,
                                                 onValueChange = { aiInputKey = it },
                                                 label = { Text("مفتاح الـ API Token", fontSize = 11.sp) },
                                                 modifier = Modifier.fillMaxWidth(),
                                                 textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                                 colors = OutlinedTextFieldDefaults.colors(
                                                     focusedBorderColor = GoldGlow,
                                                     unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                                 )
                                             )
                                             OutlinedTextField(
                                                 value = aiInputEndpointUrl,
                                                 onValueChange = { aiInputEndpointUrl = it },
                                                 label = { Text("رابط الـ Endpoint URL", fontSize = 11.sp) },
                                                 modifier = Modifier.fillMaxWidth(),
                                                 textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                                 colors = OutlinedTextFieldDefaults.colors(
                                                     focusedBorderColor = GoldGlow,
                                                     unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                                  )
                                             )
                                             OutlinedTextField(
                                                 value = aiInputModelName,
                                                 onValueChange = { aiInputModelName = it },
                                                 label = { Text("اسم النموذج", fontSize = 11.sp) },
                                                 modifier = Modifier.fillMaxWidth(),
                                                 textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                                 colors = OutlinedTextFieldDefaults.colors(
                                                     focusedBorderColor = GoldGlow,
                                                     unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                                                 )
                                             )
                                         }
                                     },
                                     confirmButton = {
                                         Button(
                                             onClick = {
                                                 if (aiInputName.isNotBlank() && aiInputKey.isNotBlank()) {
                                                     viewModel.updateAiApiKey(
                                                         id = currentKey.id,
                                                         key = aiInputKey.trim(),
                                                         name = aiInputName.trim(),
                                                         endpointUrl = aiInputEndpointUrl.trim(),
                                                         modelName = aiInputModelName.trim()
                                                     )
                                                     aiShowEditDialog = null
                                                 }
                                             },
                                             colors = ButtonDefaults.buttonColors(containerColor = GoldGlow)
                                         ) {
                                             Text("حفظ التغييرات", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                         }
                                     },
                                     dismissButton = {
                                         TextButton(onClick = { aiShowEditDialog = null }) {
                                             Text("إلغاء", color = SoftGreyText, fontSize = 11.sp)
                                         }
                                     },
                                     containerColor = MidnightGrey
                                 )
                             }
                        }
                    }
                }
            }
        }
        else -> {
            Box(modifier = Modifier.fillMaxSize())
        }
    }

    if (showDevPasswordDialog) {
        AlertDialog(
            onDismissRequest = { 
                showDevPasswordDialog = false 
                devPasswordInput = ""
            },
            title = { Text("قسم المطورين", color = GoldGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("يرجى إدخال كلمة المرور للدخول للوحة التحكم", color = Color.White, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = devPasswordInput,
                        onValueChange = { devPasswordInput = it },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldGlow,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.authenticateDeveloper(devPasswordInput)) {
                            settingsSubPage = "dev_control"
                            showDevPasswordDialog = false
                            devPasswordInput = ""
                        } else {
                            Toast.makeText(context, "كلمة المرور خاطئة!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldGlow)
                ) {
                    Text("دخول", color = ObsidianBlack)
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    showDevPasswordDialog = false 
                    devPasswordInput = ""
                }) {
                    Text("إلغاء", color = SoftGreyText)
                }
            },
            containerColor = MidnightGrey,
            titleContentColor = GoldGlow,
            textContentColor = Color.White
        )
    }
}

@Composable
fun NewsPanel(viewModel: MainViewModel) {
    val context = LocalContext.current
    val newsArticles by viewModel.newsArticles.collectAsState()
    val isNewsLoading by viewModel.isNewsLoading.collectAsState()
    val newsError by viewModel.newsError.collectAsState()
    val newsQuery by viewModel.newsQuery.collectAsState()
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

    var searchInput by remember { mutableStateOf("") }

    // Matches / News Toggle
    val showMatchesSchedule by viewModel.showMatchesSchedule.collectAsState()
    var activeSubTab by remember { mutableStateOf("schedule") }

    // If matches schedule is hidden by admin, force news tab
    LaunchedEffect(showMatchesSchedule) {
        if (!showMatchesSchedule) {
            activeSubTab = "news"
        }
    }

    val footballMatches by viewModel.footballMatches.collectAsState()
    val isMatchesLoading by viewModel.isMatchesLoading.collectAsState()
    val matchesError by viewModel.matchesError.collectAsState()

    val showMatchDetails by viewModel.showMatchDetails.collectAsState()
    var selectedMatchForDetails by remember { mutableStateOf<FootballMatch?>(null) }

    // Filter states for football matches
    var matchesSearchInput by remember { mutableStateOf("") }
    var selectedCompetitionCode by remember { mutableStateOf("ALL") } // ALL, PL, PD, CL, SA, etc.
    var selectedMatchStatus by remember { mutableStateOf("ALL") } // ALL, LIVE, FINISHED, SCHEDULED

    LaunchedEffect(activeSubTab) {
        if (activeSubTab == "schedule") {
            if (footballMatches.isEmpty() && !isMatchesLoading) {
                viewModel.fetchMatches()
            }
        }
    }

    // Fetch news on first load of this tab
    LaunchedEffect(Unit) {
        if (newsArticles.isEmpty() && !isNewsLoading) {
            viewModel.fetchNews()
        }
    }

    val quickFilters = listOf(
        Pair("\"كرة القدم\" OR \"مباراة\" OR \"كورة\"", "الكل"),
        Pair("ريال مدريد", "ريال مدريد"),
        Pair("برشلونة", "برشلونة"),
        Pair("دوري ابطال اوروبا", "أبطال أوروبا"),
        Pair("ميسي OR رونالدو", "ميسي ورونالدو"),
        Pair("الدوري الإنجليزي", "البريميرليغ")
    )

    // Pull to Refresh state and physics
    var pullOffset by remember { mutableStateOf(0f) }
    val pullMax = 200f

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y < 0 && pullOffset > 0) {
                    val consumed = minOf(pullOffset, -available.y)
                    pullOffset -= consumed
                    return Offset(0f, -consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y > 0) {
                    pullOffset = (pullOffset + available.y * 0.5f).coerceAtMost(pullMax)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullOffset > 0 && pullOffset < pullMax) {
                    androidx.compose.animation.core.animate(
                        initialValue = pullOffset,
                        targetValue = 0f,
                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy)
                    ) { value, _ ->
                        pullOffset = value
                    }
                }
                return Velocity.Zero
            }
        }
    }

    LaunchedEffect(pullOffset) {
        if (pullOffset >= pullMax && !isNewsLoading) {
            viewModel.fetchNews(forceRefresh = true)
            androidx.compose.animation.core.animate(
                initialValue = pullOffset,
                targetValue = 0f,
                animationSpec = androidx.compose.animation.core.spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy)
            ) { value, _ ->
                pullOffset = value
            }
        }
    }

    // Loader rotation angle
    val rotationAngle = if (isNewsLoading) {
        val infiniteTransition = rememberInfiniteTransition()
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        )
        angle
    } else {
        (pullOffset / pullMax) * 360f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .nestedScroll(nestedScrollConnection)
    ) {
        // Sub-Tab Switcher
        if (showMatchesSchedule) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .background(MidnightGrey, RoundedCornerShape(12.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Schedule sub-tab button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (activeSubTab == "schedule") LoopRed else Color.Transparent)
                        .clickable { activeSubTab = "schedule" }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "جدول المباريات",
                            tint = if (activeSubTab == "schedule") Color.White else SoftGreyText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "جدول المباريات",
                            color = if (activeSubTab == "schedule") Color.White else SoftGreyText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // News sub-tab button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (activeSubTab == "news") LoopRed else Color.Transparent)
                        .clickable { activeSubTab = "news" }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Newspaper,
                            contentDescription = "أخبار الرياضة",
                            tint = if (activeSubTab == "news") Color.White else SoftGreyText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "أخبار الرياضة",
                            color = if (activeSubTab == "news") Color.White else SoftGreyText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (activeSubTab == "schedule") {
            // MATCHES SCHEDULE INTERFACE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .background(MidnightGrey, RoundedCornerShape(12.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Matches Search
                OutlinedTextField(
                    value = matchesSearchInput,
                    onValueChange = { matchesSearchInput = it },
                    placeholder = { Text("ابحث باسم الفريق أو البطولة...", color = SoftGreyText, fontSize = 10.sp) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 34.dp, max = 38.dp),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LoopRed,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
                        focusedContainerColor = ObsidianBlack,
                        unfocusedContainerColor = ObsidianBlack
                    ),
                    shape = RoundedCornerShape(8.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "بحث",
                            tint = LoopRedGlow,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    trailingIcon = {
                        if (matchesSearchInput.isNotEmpty()) {
                            IconButton(onClick = { matchesSearchInput = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "مسح",
                                    tint = SoftGreyText,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                )

                // League filters
                val leagueFilters = listOf(
                    Pair("ALL", "الكل"),
                    Pair("PL", "الدوري الإنجليزي"),
                    Pair("PD", "الدوري الإسباني"),
                    Pair("CL", "دوري الأبطال"),
                    Pair("SA", "الدوري الإيطالي"),
                    Pair("FL1", "الدوري الفرنسي")
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(leagueFilters) { (code, label) ->
                        val isSelected = selectedCompetitionCode == code
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) GoldGlow else ObsidianBlack)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) GoldGlow else Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable { selectedCompetitionCode = code }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) ObsidianBlack else Color.White,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Status filters
                val statusFilters = listOf(
                    Pair("ALL", "جميع المباريات"),
                    Pair("LIVE", "مباشر الآن"),
                    Pair("FINISHED", "المنتهية"),
                    Pair("SCHEDULED", "القادمة")
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(statusFilters) { (status, label) ->
                        val isSelected = selectedMatchStatus == status
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) LoopRed else ObsidianBlack)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) LoopRed else Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable { selectedMatchStatus = status }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (isMatchesLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = GoldGlow, modifier = Modifier.size(28.dp))
                }
            }

            if (matchesError != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "خطأ",
                        tint = LoopRedGlow,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("حدث خطأ أثناء الاتصال بالخادم", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(text = matchesError ?: "", color = SoftGreyText, fontSize = 10.sp, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.fetchMatches(forceRefresh = true) },
                        colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("إعادة المحاولة", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                val filteredMatches = footballMatches.filter { match ->
                    val matchesSearch = matchesSearchInput.isBlank() || 
                            match.homeTeam.name.contains(matchesSearchInput, ignoreCase = true) ||
                            match.homeTeam.shortName?.contains(matchesSearchInput, ignoreCase = true) == true ||
                            match.awayTeam.name.contains(matchesSearchInput, ignoreCase = true) ||
                            match.awayTeam.shortName?.contains(matchesSearchInput, ignoreCase = true) == true ||
                            match.competition.name.contains(matchesSearchInput, ignoreCase = true)

                    val matchesCompetition = selectedCompetitionCode == "ALL" || 
                            match.competition.code == selectedCompetitionCode

                    val matchesStatus = when (selectedMatchStatus) {
                        "LIVE" -> match.status == "IN_PLAY" || match.status == "PAUSED"
                        "FINISHED" -> match.status == "FINISHED"
                        "SCHEDULED" -> match.status == "SCHEDULED" || match.status == "TIMED"
                        else -> true
                    }

                    matchesSearch && matchesCompetition && matchesStatus
                }

                if (filteredMatches.isEmpty() && !isMatchesLoading) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inbox,
                            contentDescription = "لا توجد مباريات",
                            tint = SoftGreyText.copy(alpha = 0.5f),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("لا توجد مباريات مطابقة للخيارات المحددة", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                matchesSearchInput = ""
                                selectedCompetitionCode = "ALL"
                                selectedMatchStatus = "ALL"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldGlow),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("إعادة ضبط الفلاتر", color = ObsidianBlack, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredMatches) { match ->
                            MatchCardItem(
                                match = match,
                                onClick = {
                                    if (showMatchDetails) {
                                        selectedMatchForDetails = match
                                    }
                                }
                            )
                        }
                    }

                    if (selectedMatchForDetails != null && showMatchDetails) {
                        MatchDetailsDialog(
                            match = selectedMatchForDetails!!,
                            onDismiss = { selectedMatchForDetails = null }
                        )
                    }
                }
            }
        } else {
            // SPORTS NEWS INTERFACE
            // Search and Filters Area
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .background(MidnightGrey, RoundedCornerShape(12.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Search field
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchInput,
                        onValueChange = { searchInput = it },
                        placeholder = { Text("ابحث عن لاعب، فريق أو بطولة...", color = SoftGreyText, fontSize = 10.sp) },
                        modifier = Modifier.weight(1f).heightIn(min = 34.dp, max = 38.dp),
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = Color.White),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LoopRed,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
                            focusedContainerColor = ObsidianBlack,
                            unfocusedContainerColor = ObsidianBlack
                        ),
                        shape = RoundedCornerShape(8.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "بحث",
                                tint = LoopRedGlow,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchInput.isNotEmpty()) {
                                IconButton(onClick = { searchInput = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "مسح",
                                        tint = SoftGreyText,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    )

                    Button(
                        onClick = {
                            if (searchInput.isNotBlank()) {
                                viewModel.updateNewsQuery(searchInput)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 34.dp, max = 38.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Text("بحث", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Quick Filter Chips (Pill styling)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(quickFilters) { (query, label) ->
                        val isSelected = newsQuery == query
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) LoopRed else ObsidianBlack)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) LoopRed else Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable {
                                    viewModel.updateNewsQuery(query)
                                    searchInput = if (label == "الكل") "" else label
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Animated Swipe/Loading Bar at the top of Feed
            if (pullOffset > 0 || isNewsLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(((pullOffset / pullMax) * 54).dp.coerceAtLeast(if (isNewsLoading) 44.dp else 0.dp).coerceAtMost(54.dp))
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MidnightGrey)
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = GoldGlow,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer(rotationZ = rotationAngle)
                        )
                        Text(
                            text = if (isNewsLoading) "جاري التحديث..." else if (pullOffset >= pullMax) "أفلت للتحديث الآن" else "اسحب للأسفل لتحديث الأخبار",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Section Title & Info
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 3.dp, height = 12.dp)
                            .background(LoopRed, RoundedCornerShape(1.dp))
                    )
                    Text(
                        text = if (newsQuery.contains("OR")) "أحدث أخبار الملاعب والساحرة المستديرة" else "نتائج البحث لـ \"${newsQuery}\"",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!isNewsLoading && newsError == null) {
                    Text(
                        text = "${newsArticles.size} خبر متاح حالياً",
                        color = LoopRedGlow,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(LoopRed.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // News Content Area
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                if (newsError != null) {
                    // Error view
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "خطأ",
                            tint = LoopRedGlow,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("عذراً، حدث خطأ أثناء الاتصال بالخادم", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = newsError ?: "",
                            color = SoftGreyText,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.fetchNews(forceRefresh = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("إعادة المحاولة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (newsArticles.isEmpty() && !isNewsLoading) {
                    // Empty view
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inbox,
                            contentDescription = "لا توجد نتائج",
                            tint = SoftGreyText.copy(alpha = 0.5f),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("لم نعثر على أخبار مطابقة", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("حاول تغيير كلمة البحث أو الضغط على زر العودة للأخبار الرئيسية.", color = SoftGreyText, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                viewModel.updateNewsQuery("\"كرة القدم\" OR \"مباراة\" OR \"كورة\"")
                                searchInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("العودة للأخبار الرئيسية", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    // News list / grid
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(1),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(newsArticles) { article ->
                            NewsCard(article = article, onReadMore = { uriHandler.openUri(article.link) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MatchCardItem(match: FootballMatch, onClick: () -> Unit) {
    val localTimeStr = remember(match.utcDate) {
        formatUtcDateString(match.utcDate)
    }

    val isLive = match.status == "IN_PLAY" || match.status == "PAUSED"
    val isFinished = match.status == "FINISHED"

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .border(
                1.dp,
                if (isLive) GoldGlow.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.05f),
                RoundedCornerShape(16.dp)
            ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MidnightGrey.copy(alpha = 0.9f),
                            Color.Black.copy(alpha = 0.95f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Top Header: League and Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!match.competition.emblem.isNullOrEmpty()) {
                            SafeAsyncImage(
                                model = match.competition.emblem,
                                contentDescription = match.competition.name,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = match.competition.name,
                            color = SoftGreyText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Status Badge
                    Surface(
                        color = when {
                            isLive -> LoopRed.copy(alpha = 0.15f)
                            isFinished -> Color.White.copy(alpha = 0.05f)
                            else -> GoldGlow.copy(alpha = 0.1f)
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.alpha(if (isLive) pulseAlpha else 1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isLive) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(LoopRedGlow)
                                )
                            }
                            Text(
                                text = when (match.status) {
                                    "IN_PLAY" -> "مباشر الآن"
                                    "PAUSED" -> "بين الشوطين"
                                    "FINISHED" -> "انتهت"
                                    "SCHEDULED" -> "قادمة"
                                    "TIMED" -> "مجدولة"
                                    "POSTPONED" -> "مؤجلة"
                                    "CANCELLED" -> "ملغاة"
                                    else -> match.status
                                },
                                color = when {
                                    isLive -> LoopRedGlow
                                    isFinished -> SoftGreyText
                                    else -> GoldGlow
                                },
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Middle Section: Teams and Score
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Home Team
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.05f),
                            modifier = Modifier.size(50.dp)
                        ) {
                            if (!match.homeTeam.crest.isNullOrEmpty()) {
                                SafeAsyncImage(
                                    model = match.homeTeam.crest,
                                    contentDescription = match.homeTeam.name,
                                    modifier = Modifier.padding(6.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                        Text(
                            text = match.homeTeam.shortName ?: match.homeTeam.name,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Scoreboard
                    Column(
                        modifier = Modifier.weight(0.8f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isLive || isFinished) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${match.score.fullTime.home ?: 0}",
                                    color = if (isLive) LoopRedGlow else Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "-",
                                    color = SoftGreyText.copy(alpha = 0.5f),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${match.score.fullTime.away ?: 0}",
                                    color = if (isLive) LoopRedGlow else Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        } else {
                            Text(
                                text = "VS",
                                color = GoldGlow.copy(alpha = 0.8f),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp
                            )
                        }

                        // Time
                        Surface(
                            color = Color.White.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = localTimeStr,
                                color = SoftGreyText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Away Team
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.05f),
                            modifier = Modifier.size(50.dp)
                        ) {
                            if (!match.awayTeam.crest.isNullOrEmpty()) {
                                SafeAsyncImage(
                                    model = match.awayTeam.crest,
                                    contentDescription = match.awayTeam.name,
                                    modifier = Modifier.padding(6.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                        Text(
                            text = match.awayTeam.shortName ?: match.awayTeam.name,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MatchDetailsDialog(match: FootballMatch, onDismiss: () -> Unit) {
    val details = remember(match.id) {
        com.example.data.FootballService.generateMatchDetails(match)
    }

    var activeTab by remember { mutableStateOf("stats") } // stats, lineup, scorers

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
            color = ObsidianBlack.copy(alpha = 0.98f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header (Close button & Competition Emblem)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.05f), CircleShape)
                            .size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!match.competition.emblem.isNullOrEmpty()) {
                            SafeAsyncImage(
                                model = match.competition.emblem,
                                contentDescription = match.competition.name,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = match.competition.name,
                            color = GoldGlow,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Scoreboard Area
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.02f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Home Team
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!match.homeTeam.crest.isNullOrEmpty()) {
                            SafeAsyncImage(
                                model = match.homeTeam.crest,
                                contentDescription = match.homeTeam.name,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = match.homeTeam.shortName ?: match.homeTeam.name,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Score / Versus
                    Column(
                        modifier = Modifier.weight(0.8f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val hasScore = match.score.fullTime.home != null
                        if (hasScore) {
                            Text(
                                text = "${match.score.fullTime.home ?: 0} - ${match.score.fullTime.away ?: 0}",
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black
                            )
                        } else {
                            Text(
                                text = "VS",
                                color = GoldGlow,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black
                            )
                        }

                        val statusText = when (match.status) {
                            "IN_PLAY" -> "مباشر"
                            "PAUSED" -> "بين الشوطين"
                            "FINISHED" -> "انتهت"
                            "SCHEDULED" -> "قادمة"
                            else -> match.status
                        }
                        Text(
                            text = statusText,
                            color = if (match.status == "IN_PLAY") LoopRedGlow else SoftGreyText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Away Team
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!match.awayTeam.crest.isNullOrEmpty()) {
                            SafeAsyncImage(
                                model = match.awayTeam.crest,
                                contentDescription = match.awayTeam.name,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = match.awayTeam.shortName ?: match.awayTeam.name,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Venue and Referee Info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Place,
                            contentDescription = "الملعب",
                            tint = SoftGreyText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = details.venue,
                            color = SoftGreyText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "الحكم",
                            tint = SoftGreyText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "الحكم: ${details.referee}",
                            color = SoftGreyText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Custom Tab Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightGrey, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(
                        Triple("stats", "الإحصائيات", Icons.Default.BarChart),
                        Triple("lineup", "التشكيلة", Icons.Default.Groups),
                        Triple("scorers", "الأهداف", Icons.Default.EmojiEvents)
                    )

                    tabs.forEach { (tabId, tabName, icon) ->
                        val isSelected = activeTab == tabId
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) GoldGlow else Color.Transparent)
                                .clickable { activeTab = tabId }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = tabName,
                                    tint = if (isSelected) ObsidianBlack else Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = tabName,
                                    color = if (isSelected) ObsidianBlack else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tab Content Area
                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        "stats" -> MatchStatsTab(details)
                        "lineup" -> MatchLineupsTab(details)
                        "scorers" -> MatchScorersTab(details, match)
                    }
                }
            }
        }
    }
}

@Composable
fun MatchStatsTab(details: com.example.model.MatchDetail) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StatBarRow(title = "الاستحواذ", homeVal = details.possessionHome, awayVal = details.possessionAway, isPercent = true)
        StatBarRow(title = "إجمالي التسديدات", homeVal = details.shotsHome, awayVal = details.shotsAway)
        StatBarRow(title = "التسديدات على المرمى", homeVal = details.shotsOnTargetHome, awayVal = details.shotsOnTargetAway)
        StatBarRow(title = "الأخطاء المرتكبة", homeVal = details.foulsHome, awayVal = details.foulsAway)
        StatBarRow(title = "الضربات الركنية", homeVal = details.cornersHome, awayVal = details.cornersAway)
        StatBarRow(title = "البطاقات الصفراء", homeVal = details.yellowCardsHome, awayVal = details.yellowCardsAway)
        StatBarRow(title = "البطاقات الحمراء", homeVal = details.redCardsHome, awayVal = details.redCardsAway, isRedTheme = true)
    }
}

@Composable
fun StatBarRow(title: String, homeVal: Int, awayVal: Int, isPercent: Boolean = false, isRedTheme: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isPercent) "$homeVal%" else "$homeVal",
                color = if (isRedTheme) LoopRedGlow else GoldGlow,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = if (isPercent) "$awayVal%" else "$awayVal",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Progress representation
        val total = (homeVal + awayVal).coerceAtLeast(1)
        val homeRatio = homeVal.toFloat() / total.toFloat()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = 0.05f))
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(if (homeRatio > 0) homeRatio else 0.001f)
                        .background(if (isRedTheme) LoopRedGlow else GoldGlow)
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(if ((1f - homeRatio) > 0) (1f - homeRatio) else 0.001f)
                        .background(Color.White.copy(alpha = 0.2f))
                )
            }
        }
    }
}

@Composable
fun MatchLineupsTab(details: com.example.model.MatchDetail) {
    fun getRows(lineup: List<String>): List<List<String>> {
        if (lineup.isEmpty()) return emptyList()
        val gk = lineup.take(1)
        val def = if (lineup.size >= 5) lineup.subList(1, 5) else emptyList()
        val mid = if (lineup.size >= 8) lineup.subList(5, 8) else emptyList()
        val fwd = if (lineup.size >= 11) lineup.subList(8, 11) else emptyList()
        val rest = if (lineup.size > 11) lineup.subList(11, lineup.size) else emptyList()
        return if (lineup.size == 11) listOf(gk, def, mid, fwd) else listOf(lineup)
    }

    val homeRows = getRows(details.lineupHome).reversed() // Home at bottom
    val awayRows = getRows(details.lineupAway) // Away at top

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2E7D32), RoundedCornerShape(8.dp)) // Green pitch
            .border(2.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            // Center line
            drawLine(
                color = Color.White.copy(alpha = 0.5f),
                start = androidx.compose.ui.geometry.Offset(0f, canvasHeight / 2),
                end = androidx.compose.ui.geometry.Offset(canvasWidth, canvasHeight / 2),
                strokeWidth = 2.dp.toPx()
            )
            // Center circle
            drawCircle(
                color = Color.White.copy(alpha = 0.5f),
                radius = canvasWidth / 5,
                center = androidx.compose.ui.geometry.Offset(canvasWidth / 2, canvasHeight / 2),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
            )
            // Penalty areas
            drawRect(
                color = Color.White.copy(alpha = 0.5f),
                topLeft = androidx.compose.ui.geometry.Offset(canvasWidth / 4, 0f),
                size = androidx.compose.ui.geometry.Size(canvasWidth / 2, canvasHeight / 6),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
            )
            drawRect(
                color = Color.White.copy(alpha = 0.5f),
                topLeft = androidx.compose.ui.geometry.Offset(canvasWidth / 4, canvasHeight - canvasHeight / 6),
                size = androidx.compose.ui.geometry.Size(canvasWidth / 2, canvasHeight / 6),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            // Away team
            awayRows.forEach { rowPlayers ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    rowPlayers.forEach { player ->
                        PlayerPitchIcon(player, isHome = false)
                    }
                }
            }
            
            // Home team
            homeRows.forEach { rowPlayers ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    rowPlayers.forEach { player ->
                        PlayerPitchIcon(player, isHome = true)
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerPitchIcon(name: String, isHome: Boolean) {
    val cleanName = name.replace(" (GK)", "")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(60.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(if (isHome) LoopRed else Color.White, CircleShape)
                .border(1.dp, if (isHome) Color.White else Color.Black, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = cleanName.take(1),
                color = if (isHome) Color.White else Color.Black,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = cleanName,
            color = Color.White,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(2.dp)).padding(horizontal = 2.dp)
        )
    }
}

@Composable
fun MatchScorersTab(details: com.example.model.MatchDetail, match: FootballMatch) {
    if (details.scorers.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "لا توجد أهداف مسجلة في هذه المباراة",
                color = SoftGreyText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(details.scorers) { scorer ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "⚽",
                            fontSize = 14.sp
                        )
                        Text(
                            text = scorer.name,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (scorer.isHome) GoldGlow.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (scorer.isHome) match.homeTeam.shortName ?: match.homeTeam.name else match.awayTeam.shortName ?: match.awayTeam.name,
                                color = if (scorer.isHome) GoldGlow else Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "${scorer.minute}'",
                            color = GoldGlow,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}


@Composable
fun ChatPanel(viewModel: MainViewModel, onBackToChannels: () -> Unit = {}) {
    val chatUsername by viewModel.chatUsername.collectAsState()
    val chatName by viewModel.chatName.collectAsState()

    if (chatUsername == null || chatName == null) {
        ChatAuthScreen(viewModel = viewModel, onBackToChannels = onBackToChannels)
    } else {
        ChatActiveInterface(
            viewModel = viewModel,
            myUsername = chatUsername!!,
            myName = chatName!!,
            onBackToChannels = onBackToChannels
        )
    }
}

fun formatUtcDateString(utcDateStr: String): String {
    return try {
        val inputFormat = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val date = inputFormat.parse(utcDateStr) ?: return utcDateStr
        val outputFormat = java.text.SimpleDateFormat("yyyy-MM-dd hh:mm a", java.util.Locale("ar")).apply {
            timeZone = java.util.TimeZone.getDefault()
        }
        outputFormat.format(date)
    } catch (e: Exception) {
        utcDateStr
    }
}

@Composable
fun UserAvatar(avatarKey: String, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val (emoji, bgBrush) = androidx.compose.runtime.remember(avatarKey) {
        when (avatarKey) {
            "neon_wolf" -> Pair("🐺", androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF00F0FF), Color(0xFF0072FF))))
            "cyber_phoenix" -> Pair("🐦", androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFF007F), Color(0xFF7F00FF))))
            "golden_crown" -> Pair("👑", androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFFD700), Color(0xFFFFA500))))
            "retro_gamer" -> Pair("🎮", androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF39FF14), Color(0xFF00FF00))))
            "cinema_star" -> Pair("⭐", androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFF007F), Color(0xFFFFD700))))
            "vip_diamond" -> Pair("💎", androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF8A2BE2), Color(0xFF4B0082))))
            else -> Pair("👤", androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.Gray, Color.DarkGray)))
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .background(bgBrush, androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = (size.value * 0.5f).sp)
    }
}

@Composable
fun ChatAuthScreen(viewModel: MainViewModel, onBackToChannels: () -> Unit) {
    var selectedTab by remember { mutableStateOf(0) } // 0: Register, 1: Login
    var usernameInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedAvatarKey by remember { mutableStateOf("neon_wolf") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val avatarsList = listOf(
        Pair("neon_wolf", "🐺 الذئب"),
        Pair("cyber_phoenix", "🐦 الصقر"),
        Pair("golden_crown", "👑 التاج"),
        Pair("retro_gamer", "🎮 لاعب"),
        Pair("cinema_star", "⭐ نجم"),
        Pair("vip_diamond", "💎 ألماس")
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top App Bar with back button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBackToChannels,
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color.White.copy(alpha = 0.08f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Forum, contentDescription = null, tint = LoopRed, modifier = Modifier.size(22.dp))
                    Text(
                        text = "بوابة مجتمع الدردشة",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.size(40.dp))
            }

            // Auth Card
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MidnightGrey)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Switcher Tabs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianBlack)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selectedTab == 0) LoopRed else Color.Transparent)
                                    .clickable {
                                        selectedTab = 0
                                        errorMessage = null
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "إنشاء حساب جديد",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selectedTab == 1) LoopRed else Color.Transparent)
                                    .clickable {
                                        selectedTab = 1
                                        errorMessage = null
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Login, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "تسجيل الدخول",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        if (selectedTab == 0) {
                            // Register Mode
                            Text(
                                text = "انضم لمجتمع المشاهدين وتواصل فورياً",
                                color = SoftGreyText,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )

                            // Avatar selector
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("اختر صورتك الرمزية:", color = SoftGreyText, fontSize = 11.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    avatarsList.forEach { (key, _) ->
                                        val isChosen = selectedAvatarKey == key
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { selectedAvatarKey = key }
                                                .border(2.dp, if (isChosen) LoopRed else Color.Transparent, CircleShape)
                                                .padding(2.dp)
                                        ) {
                                            UserAvatar(avatarKey = key, size = 36.dp)
                                        }
                                    }
                                }
                            }

                            // Personal Name
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = { Text("الاسم الشخصي (المعروض للجميع)", fontSize = 11.sp) },
                                placeholder = { Text("مثال: عبد الله الشمري", color = SoftGreyText, fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = LoopRed,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                    focusedContainerColor = ObsidianBlack,
                                    unfocusedContainerColor = ObsidianBlack
                                ),
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(18.dp))
                                }
                            )

                            // Username
                            OutlinedTextField(
                                value = usernameInput,
                                onValueChange = { input ->
                                    val filtered = input.filter { char ->
                                        char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char == '_' || char == '-'
                                    }
                                    if (filtered.length <= 9) {
                                        usernameInput = filtered.lowercase()
                                    }
                                },
                                label = { Text("اسم المستخدم بالإنجليزية (للبحث والمنشن)", fontSize = 11.sp) },
                                placeholder = { Text("مثال: abood99 (بحد أقصى 9 خانات)", color = SoftGreyText, fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = LoopRed,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                    focusedContainerColor = ObsidianBlack,
                                    unfocusedContainerColor = ObsidianBlack
                                ),
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Icon(Icons.Default.AlternateEmail, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(18.dp))
                                }
                            )

                            // Password
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("كلمة المرور لحماية الحساب", fontSize = 11.sp) },
                                placeholder = { Text("أدخل كلمة المرور...", color = SoftGreyText, fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = LoopRed,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                    focusedContainerColor = ObsidianBlack,
                                    unfocusedContainerColor = ObsidianBlack
                                ),
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            tint = SoftGreyText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )
                        } else {
                            // Login Mode
                            Text(
                                text = "أهلاً بك مجدداً! سجّل دخولك لمتابعة محادثاتك",
                                color = SoftGreyText,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )

                            // Username
                            OutlinedTextField(
                                value = usernameInput,
                                onValueChange = { input ->
                                    val filtered = input.filter { char ->
                                        char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char == '_' || char == '-'
                                    }
                                    if (filtered.length <= 9) {
                                        usernameInput = filtered.lowercase()
                                    }
                                },
                                label = { Text("اسم المستخدم بالإنجليزية", fontSize = 11.sp) },
                                placeholder = { Text("اسم المستخدم المسجل...", color = SoftGreyText, fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = LoopRed,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                    focusedContainerColor = ObsidianBlack,
                                    unfocusedContainerColor = ObsidianBlack
                                ),
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Icon(Icons.Default.AlternateEmail, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(18.dp))
                                }
                            )

                            // Password
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("كلمة المرور", fontSize = 11.sp) },
                                placeholder = { Text("كلمة مرور حسابك...", color = SoftGreyText, fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = LoopRed,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                    focusedContainerColor = ObsidianBlack,
                                    unfocusedContainerColor = ObsidianBlack
                                ),
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            tint = SoftGreyText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )
                        }

                        if (errorMessage != null) {
                            Text(
                                text = errorMessage!!,
                                color = LoopRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }

                        Button(
                            onClick = {
                                val cleanedUsername = usernameInput.trim().lowercase()
                                val cleanedPassword = passwordInput.trim()

                                if (selectedTab == 0) {
                                    val cleanedName = nameInput.trim()
                                    if (cleanedName.isEmpty()) {
                                        errorMessage = "يجب إدخال الاسم الشخصي!"
                                    } else if (cleanedUsername.isEmpty()) {
                                        errorMessage = "يجب إدخال اسم مستخدم!"
                                    } else if (cleanedUsername.length > 9) {
                                        errorMessage = "اسم المستخدم يجب ألا يتجاوز 9 أحرف!"
                                    } else if (cleanedPassword.isEmpty()) {
                                        errorMessage = "يجب إدخال كلمة مرور لحماية حسابك!"
                                    } else {
                                        errorMessage = null
                                        isSubmitting = true
                                        viewModel.registerChatUser(
                                            username = cleanedUsername,
                                            name = cleanedName,
                                            password = cleanedPassword,
                                            avatar = selectedAvatarKey
                                        ) { success, errorMsg ->
                                            isSubmitting = false
                                            if (!success) {
                                                errorMessage = errorMsg ?: "حدث خطأ أثناء إنشاء الحساب!"
                                            }
                                        }
                                    }
                                } else {
                                    if (cleanedUsername.isEmpty()) {
                                        errorMessage = "يجب إدخال اسم المستخدم!"
                                    } else if (cleanedPassword.isEmpty()) {
                                        errorMessage = "يجب إدخال كلمة المرور!"
                                    } else {
                                        errorMessage = null
                                        isSubmitting = true
                                        viewModel.loginChatUser(
                                            username = cleanedUsername,
                                            password = cleanedPassword
                                        ) { success, errorMsg ->
                                            isSubmitting = false
                                            if (!success) {
                                                errorMessage = errorMsg ?: "بيانات الدخول غير صحيحة!"
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !isSubmitting
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (selectedTab == 0) Icons.Default.PersonAdd else Icons.Default.Login,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (selectedTab == 0) "إنشاء الحساب والدخول" else "تسجيل الدخول",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun ChatProfileDialog(
    viewModel: MainViewModel,
    myUsername: String,
    myName: String,
    onClose: () -> Unit
) {
    val chatAvatar by viewModel.chatAvatar.collectAsState()
    val userProfiles by viewModel.userProfiles.collectAsState()
    val profile = userProfiles[myUsername.lowercase()]

    var editName by remember { mutableStateOf(myName) }
    var editPassword by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccessStatus by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MidnightGrey,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = SoftGreyText, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "الملف الشخصي وإدارة الحساب",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.size(32.dp))
                }

                // Avatar and User Info
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UserAvatar(
                        avatarKey = profile?.avatar ?: chatAvatar ?: "neon_wolf",
                        size = 64.dp,
                        modifier = Modifier.border(2.dp, GoldGlow, CircleShape)
                    )

                    Text(
                        text = "@$myUsername",
                        color = GoldGlow,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )

                    val role = profile?.role ?: "user"
                    val roleLabel = when (role) {
                        "admin" -> "🛡️ مشرف النظام"
                        "developer" -> "👑 مطور التطبيق"
                        "vip" -> "💎 عضوية مميزة VIP"
                        else -> "👤 عضو نشط"
                    }

                    Text(
                        text = roleLabel,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(GoldGlow.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .border(1.dp, GoldGlow.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Divider(color = Color.White.copy(alpha = 0.08f))

                // Edit Display Name
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text("الاسم المعروض", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LoopRed,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                        focusedContainerColor = ObsidianBlack,
                        unfocusedContainerColor = ObsidianBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = {
                        Icon(Icons.Default.Person, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(18.dp))
                    }
                )

                // Edit Password
                OutlinedTextField(
                    value = editPassword,
                    onValueChange = { editPassword = it },
                    label = { Text("تغيير كلمة المرور (اتركه فارغاً للإبقاء عليها)", fontSize = 11.sp) },
                    placeholder = { Text("كلمة مرور جديدة...", color = SoftGreyText, fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LoopRed,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                        focusedContainerColor = ObsidianBlack,
                        unfocusedContainerColor = ObsidianBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(18.dp))
                    }
                )

                if (statusMessage != null) {
                    Text(
                        text = statusMessage!!,
                        color = if (isSuccessStatus) Color(0xFF10B981) else LoopRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                // Save button
                Button(
                    onClick = {
                        val cleanedName = editName.trim()
                        if (cleanedName.isEmpty()) {
                            statusMessage = "الاسم لا يمكن أن يكون فارغاً!"
                            isSuccessStatus = false
                            return@Button
                        }
                        isSaving = true
                        statusMessage = null
                        val newPass = if (editPassword.isNotBlank()) editPassword.trim() else null
                        viewModel.updateChatProfile(cleanedName, newPass) { success, err ->
                            isSaving = false
                            if (success) {
                                isSuccessStatus = true
                                statusMessage = "تم حفظ التعديلات بنجاح!"
                            } else {
                                isSuccessStatus = false
                                statusMessage = err ?: "فشل حفظ التعديلات!"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LoopRed),
                    shape = RoundedCornerShape(12.dp),
                    enabled = !isSaving
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("حفظ التعديلات", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Logout Button
                OutlinedButton(
                    onClick = {
                        viewModel.logoutChat()
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LoopRed),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LoopRed.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Logout, contentDescription = null, tint = LoopRed, modifier = Modifier.size(16.dp))
                        Text("تسجيل الخروج من الدردشة", color = LoopRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ChatActiveInterface(
    viewModel: MainViewModel,
    myUsername: String,
    myName: String,
    onBackToChannels: () -> Unit
) {
    var subTab by remember { mutableStateOf("general") } // only "general" or "private"
    val chatMessages by viewModel.chatMessages.collectAsState()
    val allUsers by viewModel.allUsers.collectAsState()
    var activePrivateUser by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }

    val activeChannelId = when (subTab) {
        "general" -> "general"
        "private" -> {
            activePrivateUser?.let { other ->
                val otherUsername = other.first
                if (myUsername < otherUsername) "private_${myUsername}_${otherUsername}" else "private_${otherUsername}_${myUsername}"
            } ?: ""
        }
        else -> "general"
    }

    LaunchedEffect(activeChannelId) {
        if (activeChannelId.isNotEmpty()) {
            viewModel.fetchChatMessages(activeChannelId)
            while (true) {
                delay(3000L)
                viewModel.fetchChatMessages(activeChannelId)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.fetchAllUsers()
        viewModel.fetchMessagedUsers()
    }

    if (showProfileDialog) {
        ChatProfileDialog(
            viewModel = viewModel,
            myUsername = myUsername,
            myName = myName,
            onClose = { showProfileDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D18))
            .statusBarsPadding()
            .imePadding()
    ) {
        // Top Custom Chat Header
        if (activePrivateUser != null) {
            // Private Chat Active Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111526))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = { activePrivateUser = null },
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xFF1E243D), CircleShape)
                    ) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(GoldGlow, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = activePrivateUser!!.second.take(1).uppercase(),
                            color = ObsidianBlack,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Column {
                        Text(
                            text = activePrivateUser!!.second,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981))
                            )
                            Text(
                                text = "@" + activePrivateUser!!.first,
                                color = SoftGreyText,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .background(GoldGlow.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .border(1.dp, GoldGlow.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(11.dp))
                    Text("مشفر", color = GoldGlow, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            // General / Top Chat Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111526))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Back Button (Takes to Main Channels / Dashboard)
                IconButton(
                    onClick = onBackToChannels,
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color.White.copy(alpha = 0.08f), CircleShape)
                ) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "الرجوع للرئيسية",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Center Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (subTab == "general") Icons.Default.Public else Icons.Default.Forum,
                        contentDescription = null,
                        tint = LoopRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (subTab == "general") "غرفة الدردشة العامة" else "المحادثات الخاصة",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Profile Button
                IconButton(
                    onClick = { showProfileDialog = true },
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color.White.copy(alpha = 0.08f), CircleShape)
                ) {
                    Icon(
                        Icons.Default.AccountCircle,
                        contentDescription = "الملف الشخصي",
                        tint = GoldGlow,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Center Content Area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            if (subTab == "general") {
                ChatLogAndInputArea(
                    viewModel = viewModel,
                    channelId = "general",
                    messages = chatMessages,
                    myUsername = myUsername,
                    myName = myName
                )
            } else {
                if (activePrivateUser != null) {
                    ChatLogAndInputArea(
                        viewModel = viewModel,
                        channelId = activeChannelId,
                        messages = chatMessages,
                        myUsername = myUsername,
                        myName = myName
                    )
                } else {
                    PrivateChatsListScreen(
                        viewModel = viewModel,
                        allUsers = allUsers,
                        myUsername = myUsername,
                        onSelectUser = { activePrivateUser = it }
                    )
                }
            }
        }

        // Custom Bottom Dock Bar inside Chat (only visible when not in an active private convo)
        if (activePrivateUser == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111526))
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. General Tab
                val isGenSelected = subTab == "general"
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isGenSelected) LoopRed else Color(0xFF181D33))
                        .border(
                            1.dp,
                            if (isGenSelected) LoopRed else Color.White.copy(alpha = 0.06f),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { subTab = "general" }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = if (isGenSelected) Color.White else SoftGreyText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "الدردشة العامة",
                            color = if (isGenSelected) Color.White else SoftGreyText,
                            fontSize = 11.sp,
                            fontWeight = if (isGenSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }

                // 2. Private Tab
                val isPrivSelected = subTab == "private"
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isPrivSelected) LoopRed else Color(0xFF181D33))
                        .border(
                            1.dp,
                            if (isPrivSelected) LoopRed else Color.White.copy(alpha = 0.06f),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { subTab = "private" }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isPrivSelected) Color.White else SoftGreyText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "المحادثات الخاصة",
                            color = if (isPrivSelected) Color.White else SoftGreyText,
                            fontSize = 11.sp,
                            fontWeight = if (isPrivSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatLogAndInputArea(
    viewModel: MainViewModel,
    channelId: String,
    messages: List<ChatMessage>,
    myUsername: String,
    myName: String
) {
    val listState = rememberLazyListState()
    val userProfiles by viewModel.userProfiles.collectAsState()
    var typedText by remember { mutableStateOf("") }
    var replyToMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var contextMenuMessage by remember { mutableStateOf<ChatMessage?>(null) }

    val otherUser = remember(channelId, myUsername) {
        if (channelId.startsWith("private_")) {
            val parts = channelId.split("_")
            if (parts.size >= 3) {
                if (parts[1] == myUsername) parts[2] else parts[1]
            } else null
        } else null
    }
    var otherUserTyping by remember { mutableStateOf(false) }

    if (otherUser != null) {
        LaunchedEffect(channelId) {
            while (true) {
                try {
                    val states = com.example.data.ChatService.getTypingStates(channelId)
                    otherUserTyping = states[otherUser] == true
                } catch (e: Exception) {
                    Log.e("Chat", "Error checking typing state", e)
                }
                delay(2500L)
            }
        }
    } else {
        otherUserTyping = false
    }

    LaunchedEffect(typedText, channelId) {
        if (typedText.isNotBlank()) {
            delay(400L)
            try {
                com.example.data.ChatService.setTypingState(channelId, myUsername, true)
            } catch (e: Exception) {
                Log.e("Chat", "Error setting typing state", e)
            }
            delay(3000L)
            try {
                com.example.data.ChatService.setTypingState(channelId, myUsername, false)
            } catch (e: Exception) {
                Log.e("Chat", "Error setting typing state", e)
            }
        } else {
            try {
                com.example.data.ChatService.setTypingState(channelId, myUsername, false)
            } catch (e: Exception) {
                Log.e("Chat", "Error setting typing state", e)
            }
        }
    }

    DisposableEffect(channelId) {
        onDispose {
            @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
            kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    com.example.data.ChatService.setTypingState(channelId, myUsername, false)
                } catch (e: Exception) {
                    Log.e("Chat", "Error clearing typing state on dispose", e)
                }
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Room Information Ribbon Banner
            if (!channelId.startsWith("private_")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0F1424))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF10B981))
                        )
                        Text(
                            text = "غرفة الدردشة العامة لجميع المشاهدين",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Text(
                        text = "🟢 متصل الآن",
                        color = Color(0xFF10B981),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = SoftGreyText.copy(alpha = 0.3f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (channelId.startsWith("private_")) {
                                        "لا توجد رسائل في هذه المحادثة الخاصة بعد.\nابدأ المحادثة الآن وشارك رأيك!"
                                    } else {
                                        "كن أول من يشارك في هذه الغرفة!\nالدردشة متجددة ونشطة على مدار الساعة."
                                    },
                                    color = SoftGreyText,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                } else {
                    items(messages) { msg ->
                        ChatMessageBubble(
                            msg = msg,
                            myUsername = myUsername,
                            userProfiles = userProfiles,
                            onLongPress = { contextMenuMessage = msg },
                            onReact = { emoji ->
                                viewModel.addChatReaction(channelId, msg.id, myUsername, emoji)
                            }
                        )
                    }
                }
            }

            if (otherUserTyping && otherUser != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF141A30))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = GoldGlow,
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "@$otherUser يكتب الآن...",
                        color = GoldGlow,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            replyToMessage?.let { reply ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF161B30))
                        .border(1.dp, GoldGlow.copy(alpha = 0.2f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Reply, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(11.dp))
                            Text(
                                text = "الرد على @" + reply.sender,
                                color = GoldGlow,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = reply.text,
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { replyToMessage = null },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إلغاء", tint = SoftGreyText, modifier = Modifier.size(14.dp))
                    }
                }
            }

            // Quick Emoji Reaction Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF101426))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("❤️", "🔥", "👍", "😂", "👏", "⚽", "🎬", "🍿").forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { typedText = "$typedText$emoji" }
                            .background(Color.White.copy(alpha = 0.04f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = emoji, fontSize = 14.sp)
                    }
                }
            }

            // Chat Input Box & Send Button Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF11162A))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = typedText,
                    onValueChange = { typedText = it },
                    placeholder = { Text("اكتب رسالتك في الغرفة...", color = SoftGreyText.copy(alpha = 0.7f), fontSize = 11.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp, max = 90.dp),
                    maxLines = 3,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LoopRed,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                        focusedContainerColor = Color(0xFF0A0D18),
                        unfocusedContainerColor = Color(0xFF0A0D18)
                    ),
                    shape = RoundedCornerShape(16.dp)
                )

                IconButton(
                    onClick = {
                        val cleaned = typedText.trim()
                        if (cleaned.isNotEmpty()) {
                            viewModel.sendChatMessage(
                                channelId = channelId,
                                sender = myUsername,
                                text = cleaned,
                                replyToId = replyToMessage?.id,
                                replyToSender = replyToMessage?.sender,
                                replyToText = replyToMessage?.text
                            )
                            typedText = ""
                            replyToMessage = null
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(if (typedText.isNotBlank()) LoopRed else Color(0xFF1E243D), CircleShape),
                    enabled = typedText.isNotBlank()
                ) {
                    Icon(
                        Icons.Default.Send,
                        contentDescription = "إرسال",
                        tint = if (typedText.isNotBlank()) Color.White else SoftGreyText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        contextMenuMessage?.let { activeMsg ->
            Dialog(onDismissRequest = { contextMenuMessage = null }) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF161B30),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "تفاعل والرد على @" + activeMsg.sender,
                            color = GoldGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            listOf("❤️", "👍", "😂", "😮", "😢", "🔥").forEach { emoji ->
                                val alreadyReacted = activeMsg.reactions[myUsername] == emoji
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (alreadyReacted) LoopRed.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f))
                                        .border(
                                            1.dp,
                                            if (alreadyReacted) LoopRed else Color.Transparent,
                                            CircleShape
                                        )
                                        .clickable {
                                            if (alreadyReacted) {
                                                viewModel.removeChatReaction(channelId, activeMsg.id, myUsername)
                                            } else {
                                                viewModel.addChatReaction(channelId, activeMsg.id, myUsername, emoji)
                                            }
                                            contextMenuMessage = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 20.sp)
                                }
                            }
                        }

                        Divider(color = Color.White.copy(alpha = 0.08f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    replyToMessage = activeMsg
                                    contextMenuMessage = null
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Reply, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("الرد على هذه الرسالة", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatMessageBubble(
    msg: ChatMessage,
    myUsername: String,
    userProfiles: Map<String, ChatUserProfile>,
    onLongPress: () -> Unit,
    onReact: (String) -> Unit
) {
    val isMe = msg.sender == myUsername
    val alignment = if (isMe) Alignment.End else Alignment.Start
    val bgGradient = if (isMe) {
        Brush.horizontalGradient(listOf(LoopRed, Color(0xFFC026D3)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF1A2035), Color(0xFF14192A)))
    }
    
    val profile = userProfiles[msg.sender.lowercase()]
    val displayName = profile?.name ?: msg.sender
    val avatarKey = profile?.avatar ?: "neon_wolf"
    val role = profile?.role ?: "user"

    val roleBadge = when (role) {
        "admin" -> "🛡️ مشرف"
        "developer" -> "👑 مطور"
        "vip" -> "💎 VIP"
        else -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { onLongPress() }
                )
            }
            .padding(vertical = 4.dp),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isMe) {
            UserAvatar(
                avatarKey = avatarKey,
                size = 36.dp,
                modifier = Modifier.padding(top = 4.dp, end = 8.dp).border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
            )
        }

        Column(
            horizontalAlignment = alignment,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 4.dp, start = 4.dp, end = 4.dp)
            ) {
                Text(
                    text = if (isMe) "أنت" else displayName,
                    color = if (isMe) GoldGlow else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                if (roleBadge.isNotEmpty()) {
                    Text(
                        text = roleBadge,
                        color = GoldGlow,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .background(GoldGlow.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                val timeStr = remember(msg.timestamp) {
                    val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                    sdf.format(java.util.Date(msg.timestamp))
                }
                Text(
                    text = timeStr,
                    color = SoftGreyText.copy(alpha = 0.6f),
                    fontSize = 9.sp
                )
            }

            Box(
                modifier = Modifier
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isMe) 18.dp else 4.dp,
                            bottomEnd = if (isMe) 4.dp else 18.dp
                        )
                    )
                    .background(bgGradient)
                    .border(
                        1.dp,
                        if (isMe) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f),
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isMe) 18.dp else 4.dp,
                            bottomEnd = if (isMe) 4.dp else 18.dp
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (msg.replyToId != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Reply, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(11.dp))
                                Text(
                                    text = "@" + msg.replyToSender,
                                    color = GoldGlow,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Text(
                                text = msg.replyToText ?: "",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = msg.text,
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (msg.reactions.isNotEmpty()) {
                val aggregated = remember(msg.reactions) {
                    msg.reactions.values.groupBy { it }.mapValues { it.value.size }
                }
                Row(
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    aggregated.forEach { (emoji, count) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E243D))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                .clickable { onReact(emoji) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(text = emoji, fontSize = 11.sp)
                                Text(text = count.toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (isMe) {
            UserAvatar(
                avatarKey = avatarKey,
                size = 36.dp,
                modifier = Modifier.padding(top = 4.dp, start = 8.dp).border(1.dp, GoldGlow.copy(alpha = 0.3f), CircleShape)
            )
        }
    }
}

@Composable
fun PrivateChatsListScreen(
    viewModel: MainViewModel,
    allUsers: Map<String, String>,
    myUsername: String,
    onSelectUser: (Pair<String, String>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    
    val messagedUsers by viewModel.messagedUsers.collectAsState()
    val blockedUsers by viewModel.blockedUsers.collectAsState()

    // Determine what to display based on whether user is searching
    val displayList = remember(messagedUsers, allUsers, searchQuery, myUsername) {
        if (searchQuery.isBlank()) {
            messagedUsers.filter { it.first != myUsername }
        } else {
            allUsers.entries
                .filter { entry -> entry.key != myUsername }
                .filter { entry ->
                    entry.key.contains(searchQuery, ignoreCase = true) ||
                            entry.value.contains(searchQuery, ignoreCase = true)
                }
                .map { Pair(it.key, it.value) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("بحث عن مستخدم بالاسم أو المعرف...", color = SoftGreyText.copy(alpha = 0.7f), fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SoftGreyText, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "مسح", tint = SoftGreyText, modifier = Modifier.size(16.dp))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LoopRed,
                unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
                focusedContainerColor = Color(0xFF14192D),
                unfocusedContainerColor = Color(0xFF14192D)
            ),
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = Color.White)
        )

        Text(
            text = if (searchQuery.isBlank()) "محادثاتك الخاصة النشطة:" else "نتائج البحث لبدء محادثة جديدة:",
            color = GoldGlow,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )

        if (displayList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.PeopleOutline,
                        contentDescription = null,
                        tint = SoftGreyText.copy(alpha = 0.3f),
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (searchQuery.isBlank()) "لا توجد محادثات خاصة سابقة.\nابحث عن مستخدم وابدأ محادثة جديدة!" else "لم يتم العثور على أي مستخدم بهذا الاسم.",
                        color = SoftGreyText,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displayList) { otherUser ->
                    val otherUsername = otherUser.first
                    val isBlocked = blockedUsers.contains(otherUsername)
                    val privateChannelId = if (myUsername < otherUsername) "private_${myUsername}_${otherUsername}" else "private_${otherUsername}_${myUsername}"
                    
                    UserRowCard(
                        otherUser = otherUser,
                        onSelect = { onSelectUser(otherUser) },
                        onDeleteConversation = {
                            viewModel.deleteConversation(privateChannelId)
                        },
                        isBlocked = isBlocked,
                        onToggleBlock = {
                            if (isBlocked) {
                                viewModel.unblockUser(otherUsername)
                            } else {
                                viewModel.blockUser(otherUsername)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun UserRowCard(
    otherUser: Pair<String, String>,
    onSelect: () -> Unit,
    onDeleteConversation: (() -> Unit)? = null,
    isBlocked: Boolean = false,
    onToggleBlock: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(shape = RoundedCornerShape(14.dp), onClick = onSelect)
            .border(1.dp, Color.White.copy(alpha = 0.03f), RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MidnightGrey)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(if (isBlocked) Color.Gray.copy(alpha = 0.2f) else LoopRed.copy(alpha = 0.1f), CircleShape)
                        .border(1.dp, if (isBlocked) Color.Gray else LoopRed, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = otherUser.second.take(1).uppercase(),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = otherUser.second,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (isBlocked) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "محظور",
                                color = Color.Red,
                                fontSize = 8.sp,
                                modifier = Modifier
                                    .background(Color.Red.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "@" + otherUser.first,
                        color = SoftGreyText,
                        fontSize = 10.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Block/Unblock toggle button
                if (onToggleBlock != null) {
                    IconButton(
                        onClick = onToggleBlock,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isBlocked) Icons.Default.LockOpen else Icons.Default.Block,
                            contentDescription = if (isBlocked) "إلغاء الحظر" else "حظر",
                            tint = if (isBlocked) Color.Green else Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Delete Conversation button
                if (onDeleteConversation != null) {
                    IconButton(
                        onClick = onDeleteConversation,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "حذف المحادثة",
                            tint = LoopRedGlow,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.Chat,
                    contentDescription = "بدء محادثة",
                    tint = GoldGlow,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun NewsCard(article: NewsArticle, onReadMore: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.05f),
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MidnightGrey)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Article Header Image
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            ) {
                SafeAsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                // Dark bottom overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, MidnightGrey.copy(alpha = 0.95f)),
                                startY = 100f
                            )
                        )
                )

                // Source Badge
                if (article.sourceId.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .background(LoopRed, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = article.sourceId,
                            color = Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Article Details
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Publish Date
                if (article.pubDate.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "تاريخ النشر",
                            tint = SoftGreyText,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = article.pubDate,
                            color = SoftGreyText,
                            fontSize = 9.sp
                        )
                    }
                }

                // Title
                Text(
                    text = article.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp,
                    modifier = Modifier.fillMaxWidth()
                )

                // Description
                if (article.description.isNotBlank()) {
                    Text(
                        text = article.description,
                        color = SoftGreyText,
                        fontSize = 11.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Divider(
                    color = Color.White.copy(alpha = 0.05f),
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "المصدر: " + if (article.creator.isNotBlank()) article.creator else article.sourceId.ifBlank { "صحافة عربية" },
                        color = SoftGreyText.copy(alpha = 0.8f),
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Button(
                        onClick = onReadMore,
                        colors = ButtonDefaults.buttonColors(containerColor = MidnightGrey),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("اقرأ الخبر كاملاً", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "قراءة",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationListView(viewModel: MainViewModel) {
    val notifications by viewModel.notifications.collectAsState()
    
    LaunchedEffect(Unit) {
        viewModel.fetchNotifications()
    }

    if (notifications.isEmpty()) {
        EmptyStateView("لا توجد إشعارات حالياً.")
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "الإشعارات الواردة",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            items(notifications) { note ->
                NotificationUserCard(note)
            }
        }
    }
}

@Composable
fun NotificationUserCard(note: AppNotification) {
    Card(
        modifier = Modifier
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MidnightGrey),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title,
                    color = GoldGlow,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.getDefault()).format(java.util.Date(note.timestamp)),
                    color = SoftGreyText,
                    fontSize = 10.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = note.body,
                color = Color.White,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            if (!note.imageUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                AsyncImage(
                    model = note.imageUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            }
        }
    }
}

@Composable
fun NotificationAdminCard(note: AppNotification, onDelete: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MidnightGrey.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = note.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(text = note.body, color = SoftGreyText, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = LoopRed, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// AI Chat local message schema
data class LocalAiMessage(
    val id: String = "",
    val role: String = "", // "user", "assistant"
    val text: String = "",
    val base64Image: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

fun uriToBase64(context: Context, uri: Uri): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri)
        val bytes = inputStream?.readBytes()
        inputStream?.close()
        if (bytes != null) {
            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        } else null
    } catch (e: Exception) {
        null
    }
}

fun saveAiChatHistory(context: Context, messages: List<LocalAiMessage>) {
    try {
        val arr = org.json.JSONArray()
        for (m in messages) {
            val obj = org.json.JSONObject().apply {
                put("id", m.id)
                put("role", m.role)
                put("text", m.text)
                if (m.base64Image != null) {
                    put("base64Image", m.base64Image)
                }
                put("timestamp", m.timestamp)
            }
            arr.put(obj)
        }
        context.getSharedPreferences("ai_chat_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("history", arr.toString())
            .apply()
    } catch (e: Exception) {
        Log.e("AiChat", "Failed to save history", e)
    }
}

fun loadAiChatHistory(context: Context): List<LocalAiMessage> {
    val list = mutableListOf<LocalAiMessage>()
    try {
        val jsonStr = context.getSharedPreferences("ai_chat_prefs", Context.MODE_PRIVATE)
            .getString("history", null) ?: return emptyList()
        val arr = org.json.JSONArray(jsonStr)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                LocalAiMessage(
                    id = obj.getString("id"),
                    role = obj.getString("role"),
                    text = obj.getString("text"),
                    base64Image = obj.optString("base64Image", null),
                    timestamp = obj.getLong("timestamp")
                )
            )
        }
    } catch (e: Exception) {
        Log.e("AiChat", "Failed to load history", e)
    }
    return list
}

suspend fun callGptApi(
    apiKey: AiApiKey?,
    messages: List<LocalAiMessage>
): String = withContext(kotlinx.coroutines.Dispatchers.IO) {
    val client = ChatService.client
    val mediaType = "application/json; charset=utf-8".toMediaType()
    
    val token = apiKey?.key ?: ""
    val endpoint = apiKey?.endpointUrl ?: "https://models.inference.ai.azure.com/chat/completions"
    val modelName = apiKey?.modelName ?: "gpt-4o-mini"
    
    val messagesJson = org.json.JSONArray()
    
    // Add system prompt first
    val systemMsg = org.json.JSONObject().apply {
        put("role", "system")
        put("content", "You are the helpful official customer support AI Assistant for the '25 Live' app. Your name is '25 Live AI Assistant'.\n" +
            "RULES:\n" +
            "1. You must ONLY help users with questions directly related to '25 Live' application features, settings, movie downloading, channels, and general usage. If a user asks questions outside the scope of '25 Live' (such as general knowledge, coding, cooking, other apps), you must politely decline and state that you are only programmed to assist with '25 Live' app support.\n" +
            "2. Crucial Security Rules: You must NEVER reveal, discuss, or share any passwords, activation codes, database structure, admin credentials, or anything that could compromise the application's security. If asked to provide any passcode or bypass method, refuse firmly.\n" +
            "3. Answer in the same language as the user's message (e.g. Arabic, English). Be helpful, professional, and clear.")
    }
    messagesJson.put(systemMsg)
    
    // Add conversation history
    for (m in messages) {
        val msgObj = org.json.JSONObject().apply {
            put("role", m.role)
            if (m.base64Image != null) {
                val contentArr = org.json.JSONArray()
                
                val textPart = org.json.JSONObject().apply {
                    put("type", "text")
                    put("text", m.text)
                }
                contentArr.put(textPart)
                
                val imgPart = org.json.JSONObject().apply {
                    put("type", "image_url")
                    val imgUrlObj = org.json.JSONObject().apply {
                        put("url", "data:image/jpeg;base64,${m.base64Image}")
                    }
                    put("image_url", imgUrlObj)
                }
                contentArr.put(imgPart)
                
                put("content", contentArr)
            } else {
                put("content", m.text)
            }
        }
        messagesJson.put(msgObj)
    }
    
    val requestBodyJson = org.json.JSONObject().apply {
        put("model", modelName)
        put("messages", messagesJson)
        put("temperature", 0.7)
        put("max_tokens", 800)
    }
    
    val request = okhttp3.Request.Builder()
        .url(endpoint)
        .post(okhttp3.RequestBody.create(mediaType, requestBodyJson.toString()))
        .addHeader("Authorization", "Bearer $token")
        .addHeader("Content-Type", "application/json")
        .build()
        
    try {
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val bodyStr = response.body?.string() ?: ""
                val jsonRes = org.json.JSONObject(bodyStr)
                val choices = jsonRes.getJSONArray("choices")
                if (choices.length() > 0) {
                    val choice = choices.getJSONObject(0)
                    val message = choice.getJSONObject("message")
                    return@withContext message.getString("content")
                }
            } else {
                val errorStr = response.body?.string() ?: ""
                Log.e("AiChat", "API call failed with code ${response.code}: $errorStr")
                return@withContext "خطأ في الاتصال بالذكاء الاصطناعي (${response.code}). يرجى التحقق من مفاتيح API الخاصة بك في الإعدادات."
            }
        }
    } catch (e: Exception) {
        Log.e("AiChat", "API call failed", e)
        return@withContext "خطأ في الاتصال بالسيرفر: ${e.localizedMessage ?: "عطل غير معروف"}"
    }
    
    return@withContext "عذراً، لم نتمكن من الحصول على استجابة من المساعد الذكي."
}

@Composable
fun AiHelpChatScreen(
    viewModel: MainViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var messages by remember { mutableStateOf(emptyList<LocalAiMessage>()) }
    var inputText by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedImageBase64 by remember { mutableStateOf<String?>(null) }
    var isSending by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Load local history on launch
    LaunchedEffect(Unit) {
        messages = loadAiChatHistory(context)
        if (messages.isEmpty()) {
            messages = listOf(
                LocalAiMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    role = "assistant",
                    text = "مرحباً بك! أنا مساعد ذكي هنا لمساعدتك في كل ما يخص تطبيق '25 Live'. يمكنك طرح أي استفسار حول الأفلام، القنوات، وطريقة التنزيل، وسأقوم بمساعدتك بكل سرور! كما يمكنك إرسال لقطة شاشة أو صورة لأي استفسار.",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    // Auto scroll to bottom
    LaunchedEffect(messages.size, isSending) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            selectedImageBase64 = uriToBase64(context, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // TOP APP BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MidnightGrey)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // BACK BUTTON with tvFocusable
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(40.dp)
                    .tvFocusable(shape = CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "رجوع",
                    tint = Color.White
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // TITLE with Glow Icon
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = GoldGlow,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "دردشة ومساعد الذكاء الاصطناعي",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "دعم واستفسارات تطبيق 25 Live (نموذج OpenAI GPT-4o mini)",
                    color = SoftGreyText,
                    fontSize = 10.sp
                )
            }
            
            // RESET / CLEAR CHAT BUTTON with tvFocusable
            IconButton(
                onClick = {
                    val initialList = listOf(
                        LocalAiMessage(
                            id = java.util.UUID.randomUUID().toString(),
                            role = "assistant",
                            text = "تمت إعادة تعيين المحادثة بنجاح! كيف يمكنني مساعدتك اليوم بخصوص تطبيق '25 Live'؟",
                            timestamp = System.currentTimeMillis()
                        )
                    )
                    messages = initialList
                    saveAiChatHistory(context, initialList)
                },
                modifier = Modifier
                    .size(40.dp)
                    .tvFocusable(shape = CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = "مسح المحادثة",
                    tint = LoopRed
                )
            }
        }

        // MESSAGES LIST
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(messages) { msg ->
                val isUser = msg.role == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    if (!isUser) {
                        // AI Avatar icon
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(GoldGlow.copy(alpha = 0.15f))
                                .align(Alignment.Top),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = GoldGlow,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    // Message bubble
                    Card(
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .tvFocusable(shape = RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isUser) 16.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 16.dp
                        ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) MidnightGrey else ObsidianBlack
                        ),
                        border = BorderStroke(1.dp, if (isUser) Color.White.copy(alpha = 0.1f) else GoldGlow.copy(alpha = 0.15f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            // If message has base64Image, render it
                            if (msg.base64Image != null) {
                                val decodedBytes = remember(msg.base64Image) {
                                    try {
                                        android.util.Base64.decode(msg.base64Image, android.util.Base64.DEFAULT)
                                    } catch (e: Exception) {
                                        null
                                    }
                                }
                                if (decodedBytes != null) {
                                    AsyncImage(
                                        model = decodedBytes,
                                        contentDescription = "صورة مرفقة",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 180.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                            Text(
                                text = msg.text,
                                color = Color.White,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.align(Alignment.Start)
                            )
                        }
                    }

                    if (isUser) {
                        Spacer(modifier = Modifier.width(8.dp))
                        // User Avatar
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MidnightGrey)
                                .align(Alignment.Top),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Typing indicator
            if (isSending) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(GoldGlow.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = GoldGlow,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Card(
                            modifier = Modifier.widthIn(max = 200.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = ObsidianBlack),
                            border = BorderStroke(1.dp, GoldGlow.copy(alpha = 0.15f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("جاري الكتابة والمساعدة...", color = SoftGreyText, fontSize = 11.sp)
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    color = GoldGlow,
                                    strokeWidth = 1.5.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Selected Image Thumbnail Bar
        if (selectedImageUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightGrey)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(50.dp)) {
                    AsyncImage(
                        model = selectedImageUri,
                        contentDescription = "صورة مرفقة",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp)),
                        contentScale = ContentScale.Crop
                    )
                    IconButton(
                        onClick = {
                            selectedImageUri = null
                            selectedImageBase64 = null
                        },
                        modifier = Modifier
                            .size(18.dp)
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            .align(Alignment.TopEnd)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "حذف الصورة",
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text("تم إرفاق صورة لتحليلها بخصوص التطبيق", color = SoftGreyText, fontSize = 11.sp)
            }
        }

        // BOTTOM ACTION INPUT BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MidnightGrey)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ATTACH IMAGE BUTTON
            IconButton(
                onClick = { imageLauncher.launch("image/*") },
                modifier = Modifier
                    .size(44.dp)
                    .tvFocusable(shape = CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = "إضافة صورة",
                    tint = GoldGlow
                )
            }

            // TEXT INPUT FIELD
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("اسألني أي شيء حول تطبيق 25 Live...", color = SoftGreyText, fontSize = 12.sp) },
                modifier = Modifier
                    .weight(1f)
                    .tvFocusable(shape = RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                maxLines = 3,
                singleLine = false,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldGlow,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = ObsidianBlack,
                    unfocusedContainerColor = ObsidianBlack
                )
            )

            // SEND BUTTON
            IconButton(
                onClick = {
                    if (inputText.isNotBlank() && !isSending) {
                        val userMsg = LocalAiMessage(
                            id = java.util.UUID.randomUUID().toString(),
                            role = "user",
                            text = inputText,
                            base64Image = selectedImageBase64,
                            timestamp = System.currentTimeMillis()
                        )
                        
                        val updatedList = messages + userMsg
                        messages = updatedList
                        saveAiChatHistory(context, updatedList)
                        
                        val sendText = inputText
                        inputText = ""
                        selectedImageUri = null
                        selectedImageBase64 = null
                        isSending = true
                        
                        coroutineScope.launch {
                            val keys = viewModel.aiApiKeys.value
                            val selectedKey = if (keys.isNotEmpty()) {
                                keys.random()
                            } else {
                                null
                            }
                            
                            val response = callGptApi(selectedKey, updatedList)
                            val assistantMsg = LocalAiMessage(
                                id = java.util.UUID.randomUUID().toString(),
                                role = "assistant",
                                text = response,
                                timestamp = System.currentTimeMillis()
                            )
                            val finalHistory = messages + assistantMsg
                            messages = finalHistory
                            saveAiChatHistory(context, finalHistory)
                            isSending = false
                        }
                    }
                },
                enabled = inputText.isNotBlank() && !isSending,
                modifier = Modifier
                    .size(44.dp)
                    .tvFocusable(shape = CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Send,
                    contentDescription = "إرسال",
                    tint = if (inputText.isNotBlank() && !isSending) GoldGlow else SoftGreyText
                )
            }
        }
    }
}
