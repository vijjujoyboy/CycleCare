package com.example.features.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras
import com.example.ui.theme.LoraFontFamily
import kotlinx.coroutines.launch

private const val PRELOAD_PAGE_COUNT = 4

@Composable
fun LaunchAndLandingScreen(
    initialDisplayName: String = "",
    startAtLanding: Boolean = false,
    onContinueToApp: (String) -> Unit,
    onOpenFullPolicyScreen: () -> Unit = {},
    onExitApp: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme

    var showLanding by rememberSaveable(startAtLanding) { mutableStateOf(startAtLanding) }
    var displayName by rememberSaveable(initialDisplayName) { mutableStateOf(initialDisplayName) }
    var showTermsPopup by rememberSaveable { mutableStateOf(false) }
    var showDisagreeDialog by rememberSaveable { mutableStateOf(false) }

    val pagerState = rememberPagerState(pageCount = { PRELOAD_PAGE_COUNT })
    val scope = rememberCoroutineScope()

    if (showLanding && !showTermsPopup && !showDisagreeDialog) {
        BackHandler { showLanding = false }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "launch_aura")
    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "aura_pulse",
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        color = colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Modern atmospheric gradient orbs
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            extended.lavenderCard.copy(alpha = 0.72f),
                            extended.lavenderCard.copy(alpha = 0f),
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.14f),
                        radius = size.width * 0.72f * auraPulse,
                    ),
                    radius = size.width * 0.72f * auraPulse,
                    center = Offset(size.width * 0.88f, size.height * 0.14f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            extended.wellnessContainer.copy(alpha = 0.65f),
                            extended.wellnessContainer.copy(alpha = 0f),
                        ),
                        center = Offset(size.width * 0.10f, size.height * 0.42f),
                        radius = size.width * 0.56f,
                    ),
                    radius = size.width * 0.56f,
                    center = Offset(size.width * 0.10f, size.height * 0.42f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colorScheme.primaryContainer.copy(alpha = 0.45f),
                            colorScheme.primaryContainer.copy(alpha = 0f),
                        ),
                        center = Offset(size.width * 0.65f, size.height * 0.88f),
                        radius = size.width * 0.62f,
                    ),
                    radius = size.width * 0.62f,
                    center = Offset(size.width * 0.65f, size.height * 0.88f),
                )
            }

            AnimatedContent(
                targetState = showLanding,
                transitionSpec = {
                    fadeIn(tween(260)) togetherWith fadeOut(tween(220))
                },
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                label = "launch_to_landing",
            ) { isLanding ->
                if (!isLanding) {
                    // Launch + Stylish Feature Showcase Pages
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Top Bar
                        Row(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (pagerState.currentPage > 0) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    fontFamily = LoraFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 20.sp,
                                    color = colorScheme.onBackground,
                                )
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            TextButton(
                                onClick = { showLanding = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("preload_skip_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.preload_skip),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 560.dp)
                                .fillMaxWidth(),
                        ) { page ->
                            when (page) {
                                0 -> LaunchHeroPage(auraPulse = auraPulse)
                                1 -> FeatureShowcasePage(
                                    eyebrow = stringResource(R.string.preload_feature_1_eyebrow),
                                    title = stringResource(R.string.preload_feature_1_title),
                                    body = stringResource(R.string.preload_feature_1_body),
                                    illustration = { CyclePredictionIllustration() },
                                )
                                2 -> FeatureShowcasePage(
                                    eyebrow = stringResource(R.string.preload_feature_2_eyebrow),
                                    title = stringResource(R.string.preload_feature_2_title),
                                    body = stringResource(R.string.preload_feature_2_body),
                                    illustration = { DailyCareIllustration() },
                                )
                                else -> FeatureShowcasePage(
                                    eyebrow = stringResource(R.string.preload_feature_3_eyebrow),
                                    title = stringResource(R.string.preload_feature_3_title),
                                    body = stringResource(R.string.preload_feature_3_body),
                                    illustration = { PrivateVaultIllustration() },
                                )
                            }
                        }

                        // Pager Indicators + Sleek CTA Bar
                        Column(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(PRELOAD_PAGE_COUNT) { index ->
                                    val isSelected = pagerState.currentPage == index
                                    val dotWidth by animateDpAsState(
                                        targetValue = if (isSelected) 28.dp else 8.dp,
                                        animationSpec = tween(250),
                                        label = "dot_width",
                                    )
                                    val dotColor by animateColorAsState(
                                        targetValue = if (isSelected) {
                                            colorScheme.primary
                                        } else {
                                            colorScheme.outlineVariant
                                        },
                                        animationSpec = tween(250),
                                        label = "dot_color",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(8.dp)
                                            .width(dotWidth)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (pagerState.currentPage > 0) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                            }
                                        },
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("preload_back_button"),
                                        shape = RoundedCornerShape(28.dp),
                                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                            contentDescription = stringResource(R.string.cd_back),
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (pagerState.currentPage < PRELOAD_PAGE_COUNT - 1) {
                                            scope.launch {
                                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                            }
                                        } else {
                                            showLanding = true
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("preload_next_button"),
                                    shape = RoundedCornerShape(28.dp),
                                ) {
                                    val ctaText = when (pagerState.currentPage) {
                                        0 -> stringResource(R.string.launch_cta_explore)
                                        PRELOAD_PAGE_COUNT - 1 -> stringResource(R.string.preload_get_started)
                                        else -> stringResource(R.string.preload_next)
                                    }
                                    Text(
                                        text = ctaText,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Minimal Modern Landing Page ("Hey, what should I call you?" — zero repeated info below)
                    MinimalLandingPage(
                        displayName = displayName,
                        onDisplayNameChange = { raw ->
                            if (raw.length <= CycleCareRepository.MAX_DISPLAY_NAME_LENGTH) {
                                displayName = raw
                            }
                        },
                        onBackToShowcase = { showLanding = false },
                        onOpenTermsPopup = { showTermsPopup = true },
                    )
                }
            }
        }
    }

    if (showTermsPopup) {
        val normalizedName = CycleCareRepository.normalizeDisplayName(displayName)
        TermsAndConditionsPopupDialog(
            onDismiss = { showTermsPopup = false },
            onOpenPrivacyPolicy = {
                showTermsPopup = false
                onOpenFullPolicyScreen()
            },
            onDisagree = {
                showTermsPopup = false
                showDisagreeDialog = true
            },
            onAgree = {
                showTermsPopup = false
                onContinueToApp(normalizedName)
            },
        )
    }

    if (showDisagreeDialog) {
        AlertDialog(
            onDismissRequest = { showDisagreeDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.welcome_disagree_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.welcome_disagree_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDisagreeDialog = false
                        onExitApp()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.error,
                        contentColor = colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("welcome_disagree_exit_button"),
                ) {
                    Text(stringResource(R.string.welcome_disagree_exit_cta))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDisagreeDialog = false
                        showTermsPopup = true
                    },
                    modifier = Modifier.testTag("welcome_disagree_review_button"),
                ) {
                    Text(stringResource(R.string.welcome_disagree_review_cta))
                }
            },
            modifier = Modifier.testTag("welcome_disagree_dialog"),
        )
    }
}

@Composable
private fun LaunchHeroPage(
    auraPulse: Float,
) {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Stylish geometric / botanical emblem
        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = 0.22f),
                            colorScheme.primary.copy(alpha = 0f),
                        ),
                    ),
                    radius = r * auraPulse,
                )
                drawArc(
                    color = extended.periodMarker.copy(alpha = 0.78f),
                    startAngle = -120f,
                    sweepAngle = 115f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.14f, size.height * 0.14f),
                    size = Size(size.width * 0.72f, size.height * 0.72f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = extended.wellnessTeal.copy(alpha = 0.82f),
                    startAngle = 25f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.14f, size.height * 0.14f),
                    size = Size(size.width * 0.72f, size.height * 0.72f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            Surface(
                modifier = Modifier.size(82.dp),
                shape = CircleShape,
                color = colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Spa,
                        contentDescription = stringResource(R.string.app_name),
                        tint = colorScheme.primary,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.app_name),
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 42.sp,
            lineHeight = 48.sp,
            letterSpacing = (-0.8).sp,
            color = colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("launch_brand_title"),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.launch_app_tagline),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("launch_tagline"),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.launch_what_it_does),
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .testTag("launch_what_it_does"),
        )

        Spacer(modifier = Modifier.height(24.dp))

        StatusPillBadge(
            text = stringResource(R.string.launch_free_pill),
            containerColor = extended.wellnessContainer,
            contentColor = extended.onWellnessContainer,
            icon = Icons.Outlined.FavoriteBorder,
        )
    }
}

@Composable
private fun FeatureShowcasePage(
    eyebrow: String,
    title: String,
    body: String,
    illustration: @Composable () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            shape = RoundedCornerShape(32.dp),
            color = colorScheme.surface.copy(alpha = 0.85f),
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.55f)),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                illustration()
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colorScheme.primaryContainer.copy(alpha = 0.72f),
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = title,
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 28.sp,
            lineHeight = 35.sp,
            color = colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 360.dp),
        )
    }
}

@Composable
private fun CyclePredictionIllustration() {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(165.dp)) {
            val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(
                color = colorScheme.outlineVariant.copy(alpha = 0.35f),
                style = Stroke(width = 12.dp.toPx()),
            )
            drawArc(
                color = extended.periodMarker,
                startAngle = -90f,
                sweepAngle = 68f,
                useCenter = false,
                style = stroke,
            )
            drawArc(
                color = extended.wellnessTeal,
                startAngle = 35f,
                sweepAngle = 82f,
                useCenter = false,
                style = stroke,
            )
            drawArc(
                color = colorScheme.primary.copy(alpha = 0.65f),
                startAngle = 145f,
                sweepAngle = 100f,
                useCenter = false,
                style = stroke,
            )
        }
        Surface(
            shape = CircleShape,
            color = colorScheme.primaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.AutoGraph,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}

@Composable
private fun DailyCareIllustration() {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = extended.periodContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WaterDrop,
                        contentDescription = null,
                        tint = extended.periodMarker,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.home_action_log_period),
                        style = MaterialTheme.typography.labelLarge,
                        color = extended.onPeriodContainer,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = extended.wellnessContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = extended.wellnessTeal,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.home_quick_symptoms),
                        style = MaterialTheme.typography.labelLarge,
                        color = extended.onWellnessContainer,
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = extended.lavenderCard,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Spa,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.home_quick_pain),
                    style = MaterialTheme.typography.labelLarge,
                    color = extended.onLavenderCard,
                )
            }
        }
    }
}

@Composable
private fun PrivateVaultIllustration() {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(160.dp)) {
            drawCircle(
                color = extended.wellnessContainer.copy(alpha = 0.65f),
                radius = size.minDimension * 0.48f,
            )
            drawCircle(
                color = extended.wellnessTeal.copy(alpha = 0.25f),
                radius = size.minDimension * 0.36f,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        Surface(
            shape = CircleShape,
            color = colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.size(76.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = extended.wellnessTeal,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
    }
}

@Composable
private fun MinimalLandingPage(
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    onBackToShowcase: () -> Unit,
    onOpenTermsPopup: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = CycleCareThemeExtras.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Minimal Top Header
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBackToShowcase,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("landing_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.app_name),
                fontFamily = LoraFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = colorScheme.onBackground,
            )
        }

        // Centered, uncluttered greeting & single question — no extra repeated legal text below
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = CircleShape,
                color = extended.lavenderCard,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Spa,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.landing_hey_question),
                fontFamily = LoraFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                lineHeight = 38.sp,
                color = colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("landing_question_title"),
            )

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = onDisplayNameChange,
                placeholder = { Text(stringResource(R.string.landing_name_placeholder)) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colorScheme.surface.copy(alpha = 0.92f),
                    unfocusedContainerColor = colorScheme.surface.copy(alpha = 0.85f),
                    focusedBorderColor = colorScheme.primary,
                    unfocusedBorderColor = colorScheme.outlineVariant,
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onOpenTermsPopup() },
                ),
                trailingIcon = {
                    if (displayName.isNotEmpty()) {
                        IconButton(
                            onClick = { onDisplayNameChange("") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_clear_display_name),
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.landing_optional_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 14.dp),
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("welcome_name_input"),
            )
        }

        // Bottom clean action pill
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(bottom = 14.dp),
        ) {
            Button(
                onClick = onOpenTermsPopup,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("welcome_continue_button"),
                shape = RoundedCornerShape(28.dp),
            ) {
                Text(
                    text = stringResource(R.string.landing_continue_cta),
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun TermsAndConditionsPopupDialog(
    onDismiss: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onDisagree: () -> Unit,
    onAgree: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = CycleCareThemeExtras.colors

    var hasReachedTermsEnd by rememberSaveable { mutableStateOf(false) }
    val termsScrollState = rememberScrollState()

    val isAtTermsBottom by remember {
        derivedStateOf {
            termsScrollState.maxValue != Int.MAX_VALUE &&
                termsScrollState.value >= (termsScrollState.maxValue - 16).coerceAtLeast(0)
        }
    }
    val scrollProgress by remember {
        derivedStateOf {
            val max = termsScrollState.maxValue
            when {
                hasReachedTermsEnd -> 1f
                max <= 0 || max == Int.MAX_VALUE -> 0f
                else -> (termsScrollState.value.toFloat() / max.toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    LaunchedEffect(isAtTermsBottom) {
        if (isAtTermsBottom) {
            hasReachedTermsEnd = true
        }
    }

    val fullTermsSections = listOf(
        stringResource(R.string.terms_consent_title) to stringResource(R.string.terms_consent_body),
        stringResource(R.string.terms_misuse_title) to stringResource(R.string.terms_misuse_body),
        stringResource(R.string.terms_license_title) to stringResource(R.string.terms_license_body),
        stringResource(R.string.terms_warranty_title) to stringResource(R.string.terms_warranty_body),
        stringResource(R.string.terms_enforcement_title) to stringResource(R.string.terms_enforcement_body),
        stringResource(R.string.legal_medical_title) to stringResource(R.string.legal_medical_body),
        stringResource(R.string.legal_age_title) to stringResource(R.string.legal_age_body),
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag("welcome_terms_popup"),
            shape = RoundedCornerShape(28.dp),
            color = colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.6f)),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Gavel,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.welcome_terms_card_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp, max = 320.dp)
                        .testTag("welcome_full_terms_scroll_box"),
                    shape = RoundedCornerShape(18.dp),
                    color = colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(termsScrollState)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.terms_hero_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                        fullTermsSections.forEach { (sectionTitle, sectionBody) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = sectionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                )
                                Text(
                                    text = sectionBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { scrollProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .testTag("welcome_terms_scroll_progress"),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (hasReachedTermsEnd) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = extended.wellnessTeal,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = if (hasReachedTermsEnd) {
                                stringResource(R.string.welcome_terms_scroll_done)
                            } else {
                                stringResource(R.string.welcome_terms_scroll_hint)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasReachedTermsEnd) extended.wellnessTeal else colorScheme.onSurfaceVariant,
                            fontWeight = if (hasReachedTermsEnd) FontWeight.Medium else FontWeight.Normal,
                            modifier = Modifier.testTag("welcome_terms_scroll_status"),
                        )
                    }
                    TextButton(
                        onClick = onOpenPrivacyPolicy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("welcome_view_policies_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.welcome_terms_read_full),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = onDisagree,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("welcome_disagree_button"),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colorScheme.error,
                        ),
                        border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.65f)),
                    ) {
                        Text(
                            text = stringResource(R.string.welcome_cta_disagree),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Button(
                        onClick = onAgree,
                        enabled = hasReachedTermsEnd,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("welcome_agree_button"),
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.welcome_cta_agree),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
