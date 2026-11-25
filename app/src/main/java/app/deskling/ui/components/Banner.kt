package app.deskling.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.deskling.ui.art.Art
import app.deskling.ui.art.Creature
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T

/**
 * A page's painted header: the banner picture, the page's title on a soft fade at its foot,
 * and the member of staff who minds the page standing at the right edge.
 */
@Composable
fun Banner(art: String, title: String, sub: String? = null, who: String? = null, height: Dp = 112.dp, whoFrame: Int = 2) {
    val img = Art.get(LocalContext.current, art)
    Box(Modifier.fillMaxWidth().height(height)) {
        if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Low)
        else Box(Modifier.fillMaxSize().background(C.card2))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, C.bg.copy(alpha = .85f), C.bg))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 4.dp)) {
            Text(title, style = T.title)
            if (sub != null) Text(sub, style = T.small.copy(color = C.ink))
        }
        if (who != null) Creature(who, whoFrame, height * .78f, Modifier.align(Alignment.BottomEnd).padding(end = 10.dp))
    }
}
