package com.example.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

enum class PolicyTab(val testTag: String) {
    PRIVACY("policy_tab_privacy"),
    TERMS_MISUSE("policy_tab_terms"),
    MEDICAL_LEGAL("policy_tab_legal"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    initialTab: PolicyTab = PolicyTab.PRIVACY,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme
    var selectedTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("privacy_policy_screen"),
        color = colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.legal_center_title),
                onBack = onBack,
            )

            // Segmented Policy Tab Bar
            ResponsiveScreenContainer(
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PolicyTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            val label = when (tab) {
                                PolicyTab.PRIVACY -> stringResource(R.string.policy_tab_privacy)
                                PolicyTab.TERMS_MISUSE -> stringResource(R.string.policy_tab_terms)
                                PolicyTab.MEDICAL_LEGAL -> stringResource(R.string.policy_tab_legal)
                            }
                            Surface(
                                onClick = { selectedTab = tab },
                                shape = MaterialTheme.shapes.medium,
                                color = if (isSelected) colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 44.dp)
                                    .testTag(tab.testTag),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
            ) {
                ResponsiveScreenContainer {
                    when (selectedTab) {
                        PolicyTab.PRIVACY -> PrivacyPolicyContent()
                        PolicyTab.TERMS_MISUSE -> TermsAndMisuseContent()
                        PolicyTab.MEDICAL_LEGAL -> MedicalAndLegalContent()
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    AboutAndContactCard()

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.privacy_policy_updated_note),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrivacyPolicyContent() {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme

    val heroGradient = Brush.linearGradient(
        colors = listOf(
            extended.wellnessContainer,
            colorScheme.primaryContainer.copy(alpha = 0.72f),
            colorScheme.surface,
        ),
    )
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = extended.wellnessContainer,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("privacy_policy_hero_card"),
    ) {
        Column(
            modifier = Modifier
                .background(heroGradient)
                .padding(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surface.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = extended.wellnessTeal,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.privacy_policy_hero_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.privacy_policy_hero_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPillBadge(
                    text = stringResource(R.string.privacy_policy_badge_sqlcipher),
                    containerColor = colorScheme.surface.copy(alpha = 0.92f),
                    contentColor = colorScheme.primary,
                    icon = Icons.Outlined.Lock,
                )
                StatusPillBadge(
                    text = stringResource(R.string.privacy_policy_badge_no_sharing),
                    containerColor = colorScheme.surface.copy(alpha = 0.92f),
                    contentColor = extended.wellnessTeal,
                    icon = Icons.Outlined.Shield,
                )
                StatusPillBadge(
                    text = stringResource(R.string.privacy_policy_badge_no_analytics),
                    containerColor = colorScheme.surface.copy(alpha = 0.92f),
                    contentColor = colorScheme.secondary,
                    icon = Icons.Outlined.VisibilityOff,
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    PolicySectionCard(
        icon = Icons.Outlined.Lock,
        iconTint = colorScheme.primary,
        iconContainer = colorScheme.primaryContainer,
        title = stringResource(R.string.privacy_policy_storage_title),
        body = stringResource(R.string.privacy_policy_storage_body),
        modifier = Modifier.testTag("privacy_policy_sqlcipher_card"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.VisibilityOff,
        iconTint = extended.wellnessTeal,
        iconContainer = extended.wellnessContainer,
        title = stringResource(R.string.privacy_policy_sharing_title),
        body = stringResource(R.string.privacy_policy_sharing_body),
        modifier = Modifier.testTag("privacy_policy_no_sharing_card"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.AutoAwesome,
        iconTint = colorScheme.secondary,
        iconContainer = colorScheme.secondaryContainer,
        title = stringResource(R.string.privacy_policy_ondevice_title),
        body = stringResource(R.string.privacy_policy_ondevice_body),
        modifier = Modifier.testTag("privacy_policy_ondevice_card"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.DeleteForever,
        iconTint = extended.periodMarker,
        iconContainer = extended.periodContainer,
        title = stringResource(R.string.privacy_policy_rights_title),
        body = stringResource(R.string.privacy_policy_rights_body),
        modifier = Modifier.testTag("privacy_policy_controls_card"),
    )
}

@Composable
private fun TermsAndMisuseContent() {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme

    CalmSectionCard(
        containerColor = colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.testTag("terms_hero_card"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Gavel,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.terms_hero_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.terms_hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.Lock,
        iconTint = colorScheme.primary,
        iconContainer = colorScheme.primaryContainer,
        title = stringResource(R.string.terms_consent_title),
        body = stringResource(R.string.terms_consent_body),
        modifier = Modifier.testTag("terms_consent_card"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.ReportProblem,
        iconTint = extended.periodMarker,
        iconContainer = extended.periodContainer,
        title = stringResource(R.string.terms_misuse_title),
        body = stringResource(R.string.terms_misuse_body),
        modifier = Modifier.testTag("terms_misuse_card"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.Description,
        iconTint = colorScheme.primary,
        iconContainer = colorScheme.primaryContainer,
        title = stringResource(R.string.terms_license_title),
        body = stringResource(R.string.terms_license_body),
        modifier = Modifier.testTag("terms_license_card"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.Balance,
        iconTint = colorScheme.secondary,
        iconContainer = colorScheme.secondaryContainer,
        title = stringResource(R.string.terms_warranty_title),
        body = stringResource(R.string.terms_warranty_body),
        modifier = Modifier.testTag("terms_warranty_card"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.Info,
        iconTint = extended.wellnessTeal,
        iconContainer = extended.wellnessContainer,
        title = stringResource(R.string.terms_enforcement_title),
        body = stringResource(R.string.terms_enforcement_body),
        modifier = Modifier.testTag("terms_enforcement_card"),
    )
}

@Composable
private fun MedicalAndLegalContent() {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme

    CalmSectionCard(
        containerColor = extended.safetyContainer,
        modifier = Modifier.testTag("legal_medical_warning_card"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Healing,
                contentDescription = null,
                tint = extended.onSafetyContainer,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.legal_medical_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = extended.onSafetyContainer,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.legal_medical_body),
            style = MaterialTheme.typography.bodyMedium,
            color = extended.onSafetyContainer,
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.AutoAwesome,
        iconTint = colorScheme.secondary,
        iconContainer = colorScheme.secondaryContainer,
        title = stringResource(R.string.legal_prediction_title),
        body = stringResource(R.string.legal_prediction_body),
        modifier = Modifier.testTag("legal_prediction_card"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.Person,
        iconTint = colorScheme.primary,
        iconContainer = colorScheme.primaryContainer,
        title = stringResource(R.string.legal_age_title),
        body = stringResource(R.string.legal_age_body),
        modifier = Modifier.testTag("legal_age_card"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    PolicySectionCard(
        icon = Icons.Outlined.Shield,
        iconTint = extended.wellnessTeal,
        iconContainer = extended.wellnessContainer,
        title = stringResource(R.string.legal_attributions_title),
        body = stringResource(R.string.legal_attributions_body),
        modifier = Modifier.testTag("legal_attributions_card"),
    )
}

@Composable
private fun PolicySectionCard(
    icon: ImageVector,
    iconTint: Color,
    iconContainer: Color,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    CalmSectionCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
