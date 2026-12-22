package com.klip.app.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp

/**
 * A medium top bar whose title shrinks continuously with the scroll. Material's
 * MediumTopAppBar cross-fades between two titles instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollapsingTopBar(title: String, scrollBehavior: TopAppBarScrollBehavior) {
    val range = with(LocalDensity.current) { (EXPANDED - COLLAPSED).toPx() }
    SideEffect { scrollBehavior.state.heightOffsetLimit = -range }
    val fraction = scrollBehavior.state.collapsedFraction
    val size = lerp(36.sp, 22.sp, fraction)

    Surface(
        color = lerp(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.surfaceContainer,
            fraction,
        ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(lerp(EXPANDED, COLLAPSED, fraction)),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = size,
                    lineHeight = size * 1.2f,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, bottom = 12.dp),
            )
        }
    }
}

private val EXPANDED = 112.dp
private val COLLAPSED = 56.dp
