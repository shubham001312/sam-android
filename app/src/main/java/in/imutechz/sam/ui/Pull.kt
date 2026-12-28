package `in`.imutechz.sam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Pulling the page down makes it new. SAM's chalk ring comes down with the finger and turns while [busy]. [top] is the space above it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Pull(busy: Boolean, onPull: () -> Unit, modifier: Modifier = Modifier, top: Dp = 0.dp, content: @Composable BoxScope.() -> Unit) {
    val state = rememberPullToRefreshState(); val seen by remember { derivedStateOf { state.distanceFraction > .02f } }
    PullToRefreshBox(busy, onPull, modifier, state, indicator = {
        // Nothing turns while nobody pulls: a hidden animation would still cost battery.
        if (seen || busy) Box(Modifier.align(Alignment.TopCenter).offset(y = top).graphicsLayer { val f = state.distanceFraction.coerceIn(0f, 1.4f); translationY = f * 74.dp.toPx() - 50.dp.toPx(); alpha = (f * 1.6f).coerceIn(0f, 1f); val s = .7f + .3f * f.coerceAtMost(1f); scaleX = s; scaleY = s }.size(46.dp).shadow(6.dp, CircleShape).background(look.card, CircleShape), Alignment.Center) { ChalkLoader(36.dp) }
    }, content = content)
}
