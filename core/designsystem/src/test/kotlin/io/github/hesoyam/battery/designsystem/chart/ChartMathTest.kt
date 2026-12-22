package io.github.hesoyam.battery.designsystem.chart

import androidx.compose.ui.geometry.Offset
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChartMathTest {
    @Test fun ticksAreRoundAndCoverNegativePower() {
        val axis = niceAxis(listOf(-8.2, -0.4), 0.0)
        assertThat(axis.min).isAtMost(-8.2)
        assertThat(axis.max).isEqualTo(0.0)
        assertThat(axis.ticks).containsExactly(-10.0, -5.0, 0.0).inOrder()
    }

    @Test fun flatSeriesStillHasARange() {
        val axis = niceAxis(listOf(62.0, 62.0), null)
        assertThat(axis.max).isGreaterThan(axis.min)
        assertThat(axis.ticks.first()).isAtMost(62.0)
        assertThat(axis.ticks.last()).isAtLeast(62.0)
    }

    @Test fun missingValuesAndGapsSplitTheLine() {
        val points = listOf(ChartPoint(0, 1.0), ChartPoint(1, 2.0), ChartPoint(2, null), ChartPoint(3, 3.0), ChartPoint(100, 4.0))
        assertThat(segments(points, 10).map { s -> s.map { it.x } }).containsExactly(listOf(0L, 1L), listOf(3L), listOf(100L)).inOrder()
    }

    @Test fun decimationBoundsPointsAndKeepsPeaks() {
        val line = (0 until 40_000).map { Offset(it / 100f, if (it == 12_345) 999f else (it % 7).toFloat()) }
        val out = decimate(line, 1f)
        assertThat(out.size).isAtMost(1_600)
        assertThat(out.maxOf { it.y }).isEqualTo(999f)
        assertThat(out.first()).isEqualTo(line.first())
        assertThat(out.last()).isEqualTo(line.last())
        assertThat(out.map { it.x }).isInOrder()
    }

    @Test fun nearestSkipsMissingValues() {
        val points = listOf(ChartPoint(0, 1.0), ChartPoint(10, null), ChartPoint(20, 2.0))
        assertThat(points.nearest(9)!!.x).isEqualTo(0)
        assertThat(points.nearest(11)!!.x).isEqualTo(20)
        assertThat(points.nearest(500)!!.x).isEqualTo(20)
        assertThat(listOf(ChartPoint(0, null)).nearest(0)).isNull()
    }

    @Test fun nearestOfNothingIsNothing() {
        assertThat(emptyList<ChartPoint>().nearest(5)).isNull()
        assertThat(listOf(ChartPoint(1, null)).nearest(5)).isNull()
    }

    @Test fun emptyDataHasAnAxisAndNoSegments() {
        assertThat(niceAxis(emptyList(), 0.0).ticks).containsExactly(0.0, 0.5, 1.0).inOrder()
        assertThat(segments(emptyList(), 100)).isEmpty()
        assertThat(segments(listOf(ChartPoint(1, null)), 100)).isEmpty()
    }

    @Test fun axisWithoutZeroStaysNearTheData() {
        val axis = niceAxis(listOf(4_810.0, 4_990.0), null)
        assertThat(axis.min).isAtLeast(4_700.0)
        assertThat(axis.max).isAtMost(5_100.0)
    }
}
