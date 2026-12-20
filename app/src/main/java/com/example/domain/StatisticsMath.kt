package com.example.domain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

data class CorrelationResult(
    val xLabel: String,
    val yLabel: String,
    val n: Int,
    val pearsonR: Double?,
    val pearsonCiLow: Double?,
    val pearsonCiHigh: Double?,
    val pearsonP: Double?,
    val spearmanRho: Double?,
    val spearmanCiLow: Double?,
    val spearmanCiHigh: Double?,
    val direction: String,
    val strength: String,
    val sampleWarning: String?
)

data class RegressionCoefficient(
    val name: String,
    val beta: Double,
    val direction: String
)

data class MultivariableRegressionResult(
    val n: Int,
    val rSquared: Double,
    val adjustedRSquared: Double,
    val coefficients: List<RegressionCoefficient>,
    val skippedReason: String? = null
)

object StatisticsMath {

    fun mean(values: List<Double>): Double? =
        if (values.isEmpty()) null else values.sum() / values.size

    fun stdDev(values: List<Double>): Double? {
        if (values.size < 2) return null
        val m = values.average()
        val variance = values.sumOf { (it - m) * (it - m) } / (values.size - 1)
        return sqrt(variance)
    }

    fun pearsonR(xs: List<Double>, ys: List<Double>): Double? {
        val n = minOf(xs.size, ys.size)
        if (n < 3) return null
        val mx = xs.take(n).average()
        val my = ys.take(n).average()
        var num = 0.0
        var denX = 0.0
        var denY = 0.0
        for (i in 0 until n) {
            val dx = xs[i] - mx
            val dy = ys[i] - my
            num += dx * dy
            denX += dx * dx
            denY += dy * dy
        }
        if (denX == 0.0 || denY == 0.0) return null
        return (num / sqrt(denX * denY)).coerceIn(-1.0, 1.0)
    }

    /** Computes average fractional ranks handling ties accurately. */
    fun averageRanks(values: List<Double>): List<Double> {
        val indexed = values.mapIndexed { idx, v -> idx to v }.sortedBy { it.second }
        val ranks = DoubleArray(values.size)
        var i = 0
        while (i < indexed.size) {
            var j = i
            while (j + 1 < indexed.size && indexed[j + 1].second == indexed[i].second) {
                j++
            }
            val avgRank = (i + j) / 2.0 + 1.0
            for (k in i..j) {
                ranks[indexed[k].first] = avgRank
            }
            i = j + 1
        }
        return ranks.toList()
    }

    fun spearmanRho(xs: List<Double>, ys: List<Double>): Double? {
        val n = minOf(xs.size, ys.size)
        if (n < 3) return null
        val rx = averageRanks(xs.take(n))
        val ry = averageRanks(ys.take(n))
        return pearsonR(rx, ry)
    }

    /** Fisher z-transform 95% confidence interval for correlation coefficient. */
    fun fisherConfidenceInterval95(r: Double?, n: Int): Pair<Double?, Double?> {
        if (r == null || n < 4) return null to null
        val clamped = r.coerceIn(-0.9999, 0.9999)
        val z = 0.5 * ln((1.0 + clamped) / (1.0 - clamped))
        val se = 1.0 / sqrt((n - 3).toDouble())
        val low = tanh(z - 1.96 * se)
        val high = tanh(z + 1.96 * se)
        return low to high
    }

    private fun tanh(x: Double): Double {
        val e2 = exp(2.0 * x.coerceIn(-20.0, 20.0))
        return (e2 - 1.0) / (e2 + 1.0)
    }

    /** Approximate two-tailed p-value for Pearson correlation via regularized incomplete beta. */
    fun correlationPValue(r: Double?, n: Int): Double? {
        if (r == null || n < 4) return null
        val df = (n - 2).toDouble()
        val r2 = (r * r).coerceIn(0.0, 0.9999999)
        val t2 = df * r2 / (1.0 - r2)
        val x = df / (df + t2)
        return regularizedIncompleteBeta(x, df / 2.0, 0.5).coerceIn(0.0, 1.0)
    }

    private fun logGamma(x: Double): Double {
        // Lanczos approximation
        val p = doubleArrayOf(
            676.5203681218851, -1259.1392167224028, 771.32342877765313,
            -176.61502916214059, 12.507343278686905, -0.13857109526572012,
            9.9843695780195716e-6, 1.5056327351493116e-7
        )
        return if (x < 0.5) {
            ln(Math.PI / kotlin.math.sin(Math.PI * x)) - logGamma(1.0 - x)
        } else {
            var y = 0.99999999999980993
            val z = x - 1.0
            for (i in p.indices) y += p[i] / (z + i + 1)
            val t = z + p.size - 0.5
            0.5 * ln(2.0 * Math.PI) + (z + 0.5) * ln(t) - t + ln(y)
        }
    }

    private fun betacf(a: Double, b: Double, x: Double): Double {
        val maxIter = 100
        val eps = 3.0e-7
        val fpMin = 1.0e-30
        val qab = a + b
        val qap = a + 1.0
        val qam = a - 1.0
        var c = 1.0
        var d = 1.0 - qab * x / qap
        if (abs(d) < fpMin) d = fpMin
        d = 1.0 / d
        var h = d
        for (m in 1..maxIter) {
            val m2 = 2 * m
            var aa = m * (b - m) * x / ((qam + m2) * (a + m2))
            d = 1.0 + aa * d
            if (abs(d) < fpMin) d = fpMin
            c = 1.0 + aa / c
            if (abs(c) < fpMin) c = fpMin
            d = 1.0 / d
            h *= d * c
            aa = -(a + m) * (qab + m) * x / ((a + m2) * (qap + m2))
            d = 1.0 + aa * d
            if (abs(d) < fpMin) d = fpMin
            c = 1.0 + aa / c
            if (abs(c) < fpMin) c = fpMin
            d = 1.0 / d
            val del = d * c
            h *= del
            if (abs(del - 1.0) < eps) break
        }
        return h
    }

    private fun regularizedIncompleteBeta(x: Double, a: Double, b: Double): Double {
        if (x <= 0.0) return 0.0
        if (x >= 1.0) return 1.0
        val bt = exp(logGamma(a + b) - logGamma(a) - logGamma(b) + a * ln(x) + b * ln(1.0 - x))
        return if (x < (a + 1.0) / (a + b + 2.0)) {
            bt * betacf(a, b, x) / a
        } else {
            1.0 - bt * betacf(b, a, 1.0 - x) / b
        }
    }

    fun strengthLabel(r: Double?): String {
        if (r == null) return "Unavailable"
        val a = abs(r)
        return when {
            a < 0.15 -> "Negligible"
            a < 0.30 -> "Weak"
            a < 0.50 -> "Moderate"
            a < 0.70 -> "Moderate-strong"
            else -> "Strong"
        }
    }

    fun directionLabel(r: Double?): String {
        if (r == null) return "Undetermined"
        return when {
            r > 0.05 -> "Positive"
            r < -0.05 -> "Negative (inverse)"
            else -> "Near zero"
        }
    }

    fun sampleWarning(n: Int): String? = when {
        n < 7 -> "Insufficient data (n = $n). Collect at least 7 paired days before drawing patterns."
        n < 14 -> "Small sample (n = $n). Treat results as preliminary; uncertainty is wide."
        else -> null
    }

    fun computeCorrelation(
        xLabel: String,
        yLabel: String,
        pairs: List<Pair<Double, Double>>
    ): CorrelationResult {
        val xs = pairs.map { it.first }
        val ys = pairs.map { it.second }
        val n = pairs.size
        val pr = pearsonR(xs, ys)
        val sr = spearmanRho(xs, ys)
        val (pLow, pHigh) = fisherConfidenceInterval95(pr, n)
        val (sLow, sHigh) = fisherConfidenceInterval95(sr, n)
        val pVal = correlationPValue(pr, n)
        val primary = sr ?: pr
        return CorrelationResult(
            xLabel = xLabel,
            yLabel = yLabel,
            n = n,
            pearsonR = pr,
            pearsonCiLow = pLow,
            pearsonCiHigh = pHigh,
            pearsonP = pVal,
            spearmanRho = sr,
            spearmanCiLow = sLow,
            spearmanCiHigh = sHigh,
            direction = directionLabel(primary),
            strength = strengthLabel(primary),
            sampleWarning = sampleWarning(n)
        )
    }

    /**
     * Exploratory Ordinary Least Squares multivariable regression with strict anti-overfitting guards.
     */
    fun fitExploratoryOls(
        predictorNames: List<String>,
        rows: List<DoubleArray>,
        target: List<Double>
    ): MultivariableRegressionResult {
        val n = rows.size
        val p = predictorNames.size
        val minRequired = maxOf(20, p * 8)
        if (p == 0) {
            return MultivariableRegressionResult(n, 0.0, 0.0, emptyList(), "No predictors with sufficient variance.")
        }
        if (n < minRequired) {
            return MultivariableRegressionResult(
                n = n,
                rSquared = 0.0,
                adjustedRSquared = 0.0,
                coefficients = emptyList(),
                skippedReason = "Need at least $minRequired complete days for $p predictors (currently $n) to avoid overfitting."
            )
        }

        // Standardize predictors so beta magnitudes are comparable
        val xMeans = DoubleArray(p) { j -> rows.sumOf { it[j] } / n }
        val xStds = DoubleArray(p) { j ->
            val v = rows.sumOf { (it[j] - xMeans[j]).pow(2) } / (n - 1)
            sqrt(v)
        }
        val activeIdx = (0 until p).filter { xStds[it] > 1e-6 }
        if (activeIdx.isEmpty()) {
            return MultivariableRegressionResult(n, 0.0, 0.0, emptyList(), "Predictors do not vary enough yet.")
        }

        val k = activeIdx.size + 1 // + intercept
        val xtx = Array(k) { DoubleArray(k) }
        val xty = DoubleArray(k)

        for (i in 0 until n) {
            val z = DoubleArray(k)
            z[0] = 1.0
            for (m in activeIdx.indices) {
                val j = activeIdx[m]
                z[m + 1] = (rows[i][j] - xMeans[j]) / xStds[j]
            }
            for (a in 0 until k) {
                xty[a] += z[a] * target[i]
                for (b in 0 until k) {
                    xtx[a][b] += z[a] * z[b]
                }
            }
        }
        // Tiny ridge stabilization on slopes to avoid singular matrix under collinearity
        for (a in 1 until k) xtx[a][a] += 1e-4

        val betas = solveLinearSystem(xtx, xty)
            ?: return MultivariableRegressionResult(n, 0.0, 0.0, emptyList(), "Predictors are too correlated to fit reliably.")

        val yMean = target.average()
        var ssTot = 0.0
        var ssRes = 0.0
        for (i in 0 until n) {
            var pred = betas[0]
            for (m in activeIdx.indices) {
                val j = activeIdx[m]
                pred += betas[m + 1] * ((rows[i][j] - xMeans[j]) / xStds[j])
            }
            ssTot += (target[i] - yMean).pow(2)
            ssRes += (target[i] - pred).pow(2)
        }
        val r2 = if (ssTot > 1e-9) (1.0 - ssRes / ssTot).coerceIn(0.0, 1.0) else 0.0
        val adjR2 = if (n > activeIdx.size + 1) {
            1.0 - (1.0 - r2) * (n - 1).toDouble() / (n - activeIdx.size - 1).toDouble()
        } else 0.0

        val coefList = activeIdx.mapIndexed { m, j ->
            val b = betas[m + 1]
            RegressionCoefficient(
                name = predictorNames[j],
                beta = b,
                direction = when {
                    b > 0.05 -> "Higher ulcer severity"
                    b < -0.05 -> "Lower ulcer severity"
                    else -> "Minimal effect"
                }
            )
        }.sortedByDescending { abs(it.beta) }

        return MultivariableRegressionResult(
            n = n,
            rSquared = r2,
            adjustedRSquared = adjR2,
            coefficients = coefList
        )
    }

    private fun solveLinearSystem(aIn: Array<DoubleArray>, bIn: DoubleArray): DoubleArray? {
        val n = bIn.size
        val a = Array(n) { i -> aIn[i].copyOf() }
        val b = bIn.copyOf()
        for (col in 0 until n) {
            var pivot = col
            for (row in col + 1 until n) {
                if (abs(a[row][col]) > abs(a[pivot][col])) pivot = row
            }
            if (abs(a[pivot][col]) < 1e-10) return null
            if (pivot != col) {
                val tmpRow = a[col]; a[col] = a[pivot]; a[pivot] = tmpRow
                val tmpB = b[col]; b[col] = b[pivot]; b[pivot] = tmpB
            }
            val div = a[col][col]
            for (j in col until n) a[col][j] /= div
            b[col] /= div
            for (row in 0 until n) {
                if (row == col) continue
                val factor = a[row][col]
                for (j in col until n) a[row][j] -= factor * a[col][j]
                b[row] -= factor * b[col]
            }
        }
        return b
    }
}
