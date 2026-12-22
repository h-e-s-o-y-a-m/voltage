package io.github.hesoyam.battery.designsystem.chart

import androidx.compose.ui.geometry.Offset
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RidgeTest {
    @Test fun `crest is flat at peaks, so it never rises above a reading`() {
        val m = monotoneSlopes(listOf(Offset(0f, 0f), Offset(1f, 10f), Offset(2f, 4f), Offset(3f, 4f)))
        assertThat(m.toList()).containsExactly(0f, 0f, 0f, 0f)
    }

    @Test fun `slope between rising points stays between the neighbouring slopes`() {
        val m = monotoneSlopes(listOf(Offset(0f, 0f), Offset(1f, 2f), Offset(2f, 8f)))
        assertThat(m[1]).isWithin(1e-4f).of(3f)
    }

    @Test fun `points are sorted and repeated positions are dropped`() {
        val p = listOf(RidgePoint(0.5f, 3.0), RidgePoint(0.2f, 1.0), RidgePoint(0.5f, 9.0)).ordered()
        assertThat(p.map { it.x }).containsExactly(0.2f, 0.5f).inOrder()
    }
}
