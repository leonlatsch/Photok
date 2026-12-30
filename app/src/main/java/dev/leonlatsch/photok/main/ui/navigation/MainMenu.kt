/*
 *   Copyright 2020–2026 Leon Latsch
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 */

package dev.leonlatsch.photok.main.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.leonlatsch.photok.R
import dev.leonlatsch.photok.pro.intruderwarnings.rememberIntruderWarningCount
import dev.leonlatsch.photok.ui.theme.AppTheme

@Composable
fun MainMenu(
    selectedTab: MainTab,
    fab: MainMenuFab?,
    onTabClicked: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
    ) {
        MainMenuTabs(
            selectedTab = selectedTab,
            onTabClicked = onTabClicked,
            modifier = Modifier.weight(1f, fill = false),
        )
        AnimatedMainMenuFab(fab)
    }
}

@Composable
private fun MainMenuTabs(
    selectedTab: MainTab,
    onTabClicked: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .selectableGroup()
                .padding(4.dp),
        ) {
            MainNavItem(
                selected = selectedTab == MainTab.Gallery,
                iconRes = R.drawable.ic_photo,
                selectedIconRes = R.drawable.ic_photo_filled,
                label = stringResource(R.string.gallery_all_photos_label),
                onClick = { onTabClicked(MainTab.Gallery) },
            )

            MainNavItem(
                selected = selectedTab == MainTab.Albums,
                iconRes = R.drawable.ic_cards_stack,
                selectedIconRes = R.drawable.ic_cards_stack_filled,
                label = stringResource(R.string.gallery_albums_label),
                onClick = { onTabClicked(MainTab.Albums) },
            )

            MainNavItem(
                selected = selectedTab == MainTab.Settings,
                iconRes = R.drawable.ic_settings,
                selectedIconRes = R.drawable.ic_settings_filled,
                label = stringResource(R.string.menu_main_settings),
                onClick = { onTabClicked(MainTab.Settings) },
                badgeCount = rememberIntruderWarningCount()
            )
        }
    }
}

@Composable
private fun RowScope.AnimatedMainMenuFab(fab: MainMenuFab?) {
    val motionScheme = MaterialTheme.motionScheme

    var displayedFab by remember { mutableStateOf(fab) }
    if (fab != null) {
        displayedFab = fab
    }

    AnimatedVisibility(
        visible = fab != null,
        enter = expandHorizontally(motionScheme.fastSpatialSpec(), clip = false) +
            scaleIn(motionScheme.defaultSpatialSpec()),
        exit = shrinkHorizontally(motionScheme.fastSpatialSpec(), clip = false) +
            scaleOut(motionScheme.fastSpatialSpec()),
    ) {
        val iconRotation by transition.animateFloat(
            transitionSpec = { motionScheme.defaultSpatialSpec() },
        ) { state ->
            when (state) {
                EnterExitState.PreEnter -> -90f
                EnterExitState.Visible -> 0f
                EnterExitState.PostExit -> -90f
            }
        }

        displayedFab?.let {
            MainMenuFabButton(
                fab = it,
                iconRotation = iconRotation,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun MainMenuFabButton(
    fab: MainMenuFab,
    iconRotation: Float,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
    )

    Surface(
        shape = CircleShape,
        color = FloatingActionButtonDefaults.containerColor,
        shadowElevation = 6.dp,
        modifier = modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        fab.onClick()
                    },
                ),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = fab.label,
                modifier = Modifier.graphicsLayer { rotationZ = iconRotation },
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun MainMenuPreview() {
    AppTheme {
        MainMenu(
            selectedTab = MainTab.Gallery,
            fab = MainMenuFab(
                label = stringResource(R.string.import_menu_fab_label),
                onClick = {},
            ),
            onTabClicked = {}
        )
    }
}

@Composable
private fun RowScope.MainNavItem(
    selected: Boolean,
    iconRes: Int,
    selectedIconRes: Int,
    label: String,
    onClick: () -> Unit,
    badgeCount: Int = 0,
) {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme

    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            colorScheme.secondaryContainer
        } else {
            colorScheme.secondaryContainer.copy(alpha = 0f)
        },
        animationSpec = motionScheme.fastEffectsSpec(),
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            colorScheme.onSecondaryContainer
        } else {
            colorScheme.onSurfaceVariant
        },
        animationSpec = motionScheme.fastEffectsSpec(),
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val stateLayerAlpha by animateFloatAsState(
        targetValue = if (isPressed || isFocused) 0.1f else 0f,
        animationSpec = motionScheme.fastEffectsSpec(),
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .then(if (selected) Modifier.weight(1f, fill = false) else Modifier)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(containerColor)
            .background(contentColor.copy(alpha = stateLayerAlpha))
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
    ) {
        BadgedBox(
            badge = {
                if (badgeCount > 0) {
                    Badge {
                        Text(badgeCount.toString())
                    }
                }
            }
        ) {
            Icon(
                painter = painterResource(if (selected) selectedIconRes else iconRes),
                contentDescription = label,
                tint = contentColor,
            )
        }

        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally(motionScheme.fastSpatialSpec(), expandFrom = Alignment.Start) +
                fadeIn(motionScheme.fastEffectsSpec()),
            exit = shrinkHorizontally(motionScheme.fastSpatialSpec(), shrinkTowards = Alignment.Start) +
                fadeOut(motionScheme.fastEffectsSpec()),
        ) {
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 8.dp, end = 4.dp)
                    .clearAndSetSemantics {},
            )
        }
    }
}

val LocalMainMenuPadding = compositionLocalOf { PaddingValues() }
