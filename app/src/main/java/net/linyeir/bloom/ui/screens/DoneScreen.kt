package net.linyeir.bloom.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.linyeir.bloom.R
import net.linyeir.bloom.ui.scene.Scene
import net.linyeir.bloom.ui.theme.BloomType
import net.linyeir.bloom.ui.theme.LocalPalette
import java.time.LocalTime

/** The heart of a flower that has opened. */
val FlowerHeart = Color(0xFFFFE2A6)

@Composable
fun DoneScreen(funFact: String?, hour: Int = remember { LocalTime.now().hour }, onHome: () -> Unit) {
    val p = LocalPalette.current
    BackHandler(onBack = onHome)
    Scene(
        p.day, 432f,
        art = { rings(236f, listOf(390f, 305f, 228f, 166f)); petals(240f, 4.6f, alpha = 0.78f); sun(240f, 48f, FlowerHeart) },
        surface = { glints(p.light, 150f, 104f, 62f) },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Sentence(
                    stringResource(
                        when (hour) {
                            in 4..11 -> R.string.done_morning
                            in 12..17 -> R.string.done_day
                            else -> R.string.done_evening
                        },
                    ),
                    p.onWater, style = BloomType.sentence.copy(fontSize = 33.sp),
                )
                funFact?.let { Text(it, style = BloomType.small, color = p.soft) }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { TextAction(stringResource(R.string.back_home), onHome, p.light) }
        }
    }
}
