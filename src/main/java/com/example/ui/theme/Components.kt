package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppModule
import com.example.ui.navigation.PrimaryNavSection

fun moduleIcon(module: AppModule): ImageVector = when (module) {
    AppModule.DASHBOARD -> Icons.Default.Dashboard
    AppModule.STUDENTS -> Icons.Default.Groups
    AppModule.EXCEL_IMPORT -> Icons.Default.TableChart
    AppModule.PASS_STUDIO -> Icons.Default.Badge
    AppModule.WHATSAPP -> Icons.Default.Chat
    AppModule.QR_SCANNER -> Icons.Default.QrCodeScanner
    AppModule.ATTENDANCE -> Icons.Default.FactCheck
    AppModule.FINANCIAL -> Icons.Default.AccountBalanceWallet
    AppModule.REPORTS -> Icons.Default.Analytics
    AppModule.SETTINGS -> Icons.Default.Settings
}

fun sectionIcon(section: PrimaryNavSection): ImageVector = when (section) {
    PrimaryNavSection.DASHBOARD -> Icons.Default.Dashboard
    PrimaryNavSection.STUDENTS -> Icons.Default.Groups
    PrimaryNavSection.PASSES -> Icons.Default.Badge
    PrimaryNavSection.QR_SCANNER -> Icons.Default.QrCodeScanner
    PrimaryNavSection.FINANCE -> Icons.Default.AccountBalanceWallet
    PrimaryNavSection.SETTINGS -> Icons.Default.Settings
}

@Composable
fun LuxuryTopBar(
    currentSection: PrimaryNavSection,
    eventTitle: String,
    subtitleOverride: String? = null
) {
    Surface(
        color = LuxuryPorcelain,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.gatherdesk_logo),
                    contentDescription = "Official GatherDesk Logo",
                    modifier = Modifier.size(36.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GATHERDESK · ${eventTitle.ifBlank { "Your Event Name" }.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LuxuryGoldInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitleOverride ?: currentSection.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = LuxuryCharcoalInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = LuxuryHairline)
        }
    }
}

@Composable
fun LuxuryBottomNavBar(
    sections: List<PrimaryNavSection>,
    selectedSection: PrimaryNavSection,
    onSelectSection: (PrimaryNavSection) -> Unit
) {
    val motionEnabled = LocalMotionEnabled.current

    Surface(
        color = LuxuryPorcelain,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(thickness = 1.dp, color = LuxuryHairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                sections.forEach { section ->
                    val selected = section == selectedSection
                    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val pressScale = rememberPressScale(interactionSource, pressedScale = 0.96f)
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) LuxuryOnNavyIvory else LuxuryStoneGrey,
                        animationSpec = tween(if (motionEnabled) 180 else 0, easing = FastOutSlowInEasing),
                        label = "nav_icon"
                    )
                    val labelTint by animateColorAsState(
                        targetValue = if (selected) LuxuryMidnightNavy else LuxuryStoneGrey,
                        animationSpec = tween(if (motionEnabled) 180 else 0, easing = FastOutSlowInEasing),
                        label = "nav_label"
                    )
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) LuxuryMidnightNavy else Color.Transparent,
                        animationSpec = tween(if (motionEnabled) 180 else 0, easing = FastOutSlowInEasing),
                        label = "nav_pill"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .sovereignPressScale(pressScale)
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = androidx.compose.material3.ripple()
                            ) { onSelectSection(section) }
                            .padding(vertical = 4.dp)
                            .testTag("nav_${section.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(pillBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = sectionIcon(section),
                                contentDescription = section.title,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp),
                                letterSpacing = androidx.compose.ui.unit.TextUnit(0f, androidx.compose.ui.unit.TextUnitType.Sp)
                            ),
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = labelTint,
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
fun LuxurySegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "workspace_tab"
) {
    Surface(
        color = LuxuryPorcelain,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { idx, title ->
                    val selected = idx == selectedIndex
                    Surface(
                        onClick = { onSelectIndex(idx) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) LuxuryMidnightNavy else LuxuryStoneSurface,
                        border = BorderStroke(1.dp, if (selected) LuxuryMidnightNavy else LuxuryHairline),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("${testTagPrefix}_$idx")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) LuxuryOnNavyIvory else LuxuryCharcoalInk,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = LuxuryHairline)
        }
    }
}

@Composable
fun SovereignCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LuxuryPorcelain,
    borderColor: Color = LuxuryHairline,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val scale = if (onClick != null) rememberPressScale(interactionSource) else 1f
    val clickableMod = if (onClick != null) {
        modifier
            .sovereignPressScale(scale)
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), onClick = onClick)
    } else {
        modifier
    }
    Surface(
        modifier = clickableMod.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color = LuxuryGoldInk,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.10f))
            .border(0.8.dp, color.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    subtitle: String,
    badge: String? = null,
    accentColor: Color = LuxuryGoldInk,
    modifier: Modifier = Modifier
) {
    SovereignCard(
        modifier = modifier,
        containerColor = LuxuryPorcelain,
        borderColor = LuxuryHairline,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = LuxuryStoneGrey,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badge != null) {
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(text = badge, color = accentColor)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge,
            color = LuxuryCharcoalInk,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = LuxuryStoneGrey,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SovereignPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource)
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = LuxuryMidnightNavy,
            contentColor = LuxuryOnNavyIvory,
            disabledContainerColor = LuxuryStoneHigh,
            disabledContentColor = LuxuryStoneGrey
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
            .sovereignPressScale(scale)
            .heightIn(min = 48.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SovereignSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    borderColor: Color = LuxuryOutline,
    textColor: Color = LuxuryCharcoalInk
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (enabled) borderColor else LuxuryHairline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = LuxuryPorcelain,
            contentColor = textColor,
            disabledContentColor = LuxuryStoneGrey
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
        modifier = modifier
            .sovereignPressScale(scale)
            .heightIn(min = 48.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = if (enabled) textColor else LuxuryStoneGrey)
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SovereignTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        placeholder = if (placeholder.isNotBlank()) {
            { Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = LuxuryStoneGrey) }
        } else null,
        singleLine = singleLine,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        supportingText = supportingText?.let { { Text(it, style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey) } },
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LuxuryMidnightNavy,
            unfocusedBorderColor = LuxuryHairline,
            focusedLabelColor = LuxuryMidnightNavy,
            unfocusedLabelColor = LuxuryStoneGrey,
            focusedTextColor = LuxuryCharcoalInk,
            unfocusedTextColor = LuxuryCharcoalInk,
            cursorColor = LuxuryMidnightNavy,
            focusedContainerColor = LuxuryPorcelain,
            unfocusedContainerColor = LuxuryStoneSurface.copy(alpha = 0.55f),
            disabledContainerColor = LuxuryStoneSurface.copy(alpha = 0.4f),
            disabledTextColor = LuxuryStoneGrey,
            disabledBorderColor = LuxuryHairline
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    SovereignCard(
        modifier = modifier,
        containerColor = LuxuryPorcelain,
        borderColor = LuxuryHairline,
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LuxuryStoneSurface)
                    .border(1.dp, LuxuryHairline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = LuxuryGoldInk, modifier = Modifier.size(26.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = LuxuryCharcoalInk
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = LuxuryStoneGrey
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                SovereignPrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String = "Confirm",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        titleContentColor = LuxuryCharcoalInk,
        textContentColor = LuxurySecondaryInk,
        title = { Text(title, style = MaterialTheme.typography.headlineMedium) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) LuxuryCritical else LuxuryMidnightNavy,
                    contentColor = LuxuryPorcelain
                )
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LuxuryStoneGrey)
            }
        }
    )
}
