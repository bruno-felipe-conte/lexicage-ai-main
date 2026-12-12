package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.cache.CachedLemmaExtraction
import com.example.data.cache.LemmaCacheManager
import com.example.model.ThemeColors
import com.example.model.ThemeConfig
import com.example.ui.theme.LexiFonts
import com.example.ui.theme.LocalLexiThemeConfig
import com.example.ui.theme.LocalLexiTokens
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.chipLabel

@Immutable
data class ParetoChartPoint(
    val lemma: String,
    val frequency: Int,
    val cumulativeCoverage: Double,
    val isParetoTarget: Boolean
)

@Immutable
data class LexicalParetoData(
    val totalCachedWords: Int,
    val uniqueLemmasCount: Int,
    val paretoTop20Count: Int,
    val paretoCoveragePercent: Double,
    val cumulativeParetoTokens: List<ParetoChartPoint>
)

@Composable
fun LexicalParetoRechartsDashboard(
    colors: ThemeColors,
    modifier: Modifier = Modifier,
    cacheManager: LemmaCacheManager,
    theme: ThemeConfig = LocalLexiThemeConfig.current
) {
    val tokens = LocalLexiTokens.current
    val primaryColor = colors.accent
    val mutedColor = colors.textSecondary
    val cachedEntries by cacheManager.recentExtractions.collectAsState(initial = emptyList())
    val totalHits by cacheManager.totalHits.collectAsState()

    val paretoData = remember(cachedEntries) {
        calculateParetoFromCachedEntries(cachedEntries)
    }

    LexiSurfaceCard(
        theme = theme,
        modifier = modifier.testTag("lexical_pareto_dashboard"),
        highlighted = true,
        highlightColor = primaryColor,
        translucent = true,
        cornerRadius = tokens.radiusMedium,
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = primaryColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(38.dp)
                ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Analytics,
                                contentDescription = "Pareto Coverage",
                                tint = primaryColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Cobertura de Pareto Léxica (80/20)",
                        fontFamily = LexiFonts.Reading,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Baseado em palavras processadas e armazenadas no cache Room",
                        fontFamily = LexiFonts.Ui,
                        style = MaterialTheme.typography.labelMedium,
                        color = mutedColor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (paretoData.uniqueLemmasCount == 0) {
            Surface(
                color = colors.background,
                shape = RoundedCornerShape(tokens.radiusSmall),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pareto_empty_state")
            ) {
                Text(
                    text = "Nenhum lema em cache ainda. Importe um texto ou analise rascunhos para ver a cobertura real de Pareto.",
                    fontFamily = LexiFonts.Ui,
                    style = MaterialTheme.typography.labelMedium,
                    lineHeight = 17.sp,
                    color = mutedColor,
                    modifier = Modifier.padding(14.dp)
                )
            }
            return@LexiSurfaceCard
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrow = maxWidth < 340.dp
            if (isNarrow) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricSummaryCard(
                            title = "Cobertura Pareto",
                            value = String.format(Locale.US, "%.1f%%", paretoData.paretoCoveragePercent),
                            subtitle = "dos textos ditados",
                            accentColor = colors.accent,
                            surfaceColor = colors.background,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                        MetricSummaryCard(
                            title = "Lemas Únicos",
                            value = paretoData.uniqueLemmasCount.toString(),
                            subtitle = "armazenados",
                            accentColor = primaryColor,
                            surfaceColor = colors.background,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    MetricSummaryCard(
                        title = "Top 20% Essenciais",
                        value = paretoData.paretoTop20Count.toString(),
                        subtitle = "núcleo de fluência",
                        accentColor = colors.success,
                        surfaceColor = colors.background,
                        theme = theme,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricSummaryCard(
                        title = "Cobertura Pareto",
                        value = String.format(Locale.US, "%.1f%%", paretoData.paretoCoveragePercent),
                        subtitle = "dos textos ditados",
                        accentColor = colors.accent,
                        surfaceColor = colors.background,
                        theme = theme,
                        modifier = Modifier.weight(1f)
                    )
                    MetricSummaryCard(
                        title = "Lemas Únicos",
                        value = paretoData.uniqueLemmasCount.toString(),
                        subtitle = "armazenados",
                        accentColor = primaryColor,
                        surfaceColor = colors.background,
                        theme = theme,
                        modifier = Modifier.weight(1f)
                    )
                    MetricSummaryCard(
                        title = "Top 20% Essenciais",
                        value = paretoData.paretoTop20Count.toString(),
                        subtitle = "núcleo de fluência",
                        accentColor = colors.success,
                        surfaceColor = colors.background,
                        theme = theme,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Gráfico Dinâmico de Pareto (Recharts)",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.chipLabel,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            if (totalHits > 0) {
                LexiPillBadge(
                    text = "$totalHits cache hits",
                    containerColor = primaryColor.copy(alpha = 0.14f),
                    contentColor = primaryColor,
                    mono = true
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val htmlContent = remember(paretoData, colors) {
            buildRechartsHtml(paretoData, colors)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(225.dp)
                .clip(MaterialTheme.shapes.small)
                .testTag("recharts_webview_container")
        ) {
            RechartsWebView(htmlContent = htmlContent)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = mutedColor,
                modifier = Modifier
                    .size(16.dp)
                    .padding(top = 2.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Princípio de Pareto: Dominar os 20% de lemas mais frequentes confere 80% de compreensão prática nos textos processados.",
                fontFamily = LexiFonts.Ui,
                style = MaterialTheme.typography.labelSmall,
                lineHeight = 15.sp,
                color = mutedColor
            )
        }
    }
}

@Composable
private fun MetricSummaryCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: androidx.compose.ui.graphics.Color,
    surfaceColor: androidx.compose.ui.graphics.Color,
    theme: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLexiTokens.current
    LexiSurfaceCard(
        theme = theme,
        modifier = modifier,
        containerColor = surfaceColor,
        translucent = true,
        cornerRadius = tokens.radiusSmall,
        contentPadding = 10.dp
    ) {
        Text(
            text = title,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = LexiFonts.Mono,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = accentColor
        )
        Text(
            text = subtitle,
            fontFamily = LexiFonts.Ui,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun RechartsWebView(htmlContent: String) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                removeAllViews()
                destroy()
            }
            webViewRef = null
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                webViewClient = WebViewClient()
                webViewRef = this
            }
        },
        update = { webView ->
            webViewRef = webView
            webView.loadDataWithBaseURL(
                "https://localhost",
                htmlContent,
                "text/html",
                "UTF-8",
                null
            )
        }
    )
}

private fun calculateParetoFromCachedEntries(entries: List<CachedLemmaExtraction>): LexicalParetoData {
    val frequencyMap = mutableMapOf<String, Int>()
    for (entry in entries) {
        try {
            val array = JSONArray(entry.lemasJson)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val lemma = obj.optString("lemma").lowercase(Locale.ROOT).trim()
                if (lemma.isNotEmpty()) {
                    val count = obj.optInt("count", 1)
                    frequencyMap[lemma] = (frequencyMap[lemma] ?: 0) + count
                }
            }
        } catch (_: Exception) {
        }
    }

    if (frequencyMap.isEmpty()) {
        return LexicalParetoData(
            totalCachedWords = 0,
            uniqueLemmasCount = 0,
            paretoTop20Count = 0,
            paretoCoveragePercent = 0.0,
            cumulativeParetoTokens = emptyList()
        )
    }

    val totalTokens = frequencyMap.values.sum().coerceAtLeast(1)
    val sortedList = frequencyMap.entries
        .map { it.key to it.value }
        .sortedByDescending { it.second }

    val uniqueCount = sortedList.size
    val top20Count = (uniqueCount * 0.2).toInt().coerceAtLeast(1)

    var runningSum = 0
    val chartPoints = mutableListOf<ParetoChartPoint>()
    var pareto80Coverage = 0.0

    sortedList.take(15).forEachIndexed { index, (lemma, freq) ->
        runningSum += freq
        val cumulativePct = (runningSum.toDouble() / totalTokens.toDouble()) * 100.0
        val isTarget = index < top20Count
        if (isTarget) {
            pareto80Coverage = cumulativePct
        }
        val roundedPct = String.format(Locale.US, "%.1f", cumulativePct).toDouble()
        chartPoints.add(
            ParetoChartPoint(
                lemma = lemma,
                frequency = freq,
                cumulativeCoverage = roundedPct,
                isParetoTarget = isTarget
            )
        )
    }

    if (pareto80Coverage == 0.0 && chartPoints.isNotEmpty()) {
        pareto80Coverage = chartPoints.first().cumulativeCoverage
    }

    return LexicalParetoData(
        totalCachedWords = totalTokens,
        uniqueLemmasCount = uniqueCount,
        paretoTop20Count = top20Count,
        paretoCoveragePercent = pareto80Coverage,
        cumulativeParetoTokens = chartPoints
    )
}

private fun buildRechartsHtml(data: LexicalParetoData, colors: ThemeColors): String {
    val jsonPoints = JSONArray()
    for (pt in data.cumulativeParetoTokens) {
        val obj = JSONObject()
        obj.put("lemma", pt.lemma)
        obj.put("freq", pt.frequency)
        obj.put("cumulative", pt.cumulativeCoverage)
        jsonPoints.put(obj)
    }

    // Sanitize JSON to prevent </script> tag breakout (Stored XSS mitigation)
    val sanitizedJson = jsonPoints.toString().replace("</", "<\\/")

    val hexBar = String.format(Locale.US, "#%06X", 0xFFFFFF and colors.accent.toArgb())
    val hexLine = String.format(Locale.US, "#%06X", 0xFFFFFF and colors.success.toArgb())
    val hexBg = String.format(Locale.US, "#%06X", 0xFFFFFF and colors.surface.toArgb())
    val hexText = String.format(Locale.US, "#%06X", 0xFFFFFF and colors.textPrimary.toArgb())
    val hexGrid = String.format(Locale.US, "#%06X", 0xFFFFFF and colors.border.toArgb())

    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <style>
            * { box-sizing: border-box; margin: 0; padding: 0; }
            body {
              background: transparent;
              color: $hexText;
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
              overflow: hidden;
            }
            #root { width: 100vw; height: 100vh; display: flex; align-items: center; justify-content: center; }
          </style>
        </head>
        <body>
          <div id="root"></div>
          <script>
            const data = $sanitizedJson;

            function renderSvgFallback() {
              const root = document.getElementById("root");
              if (!root) return;
              if (data.length === 0) {
                root.innerHTML = "<p style='color:#71717A;text-align:center;padding-top:40px;'>Nenhum dado em cache ainda.</p>";
                return;
              }
              const maxFreq = Math.max(...data.map(d => d.freq), 1);
              const w = 320;
              const h = 180;
              const barWidth = Math.max(14, Math.floor((w - 40) / data.length) - 6);

              let svg = `<svg viewBox="0 0 ${'$'}{w} ${'$'}{h}" style="width:100%;height:100%;">`;
              svg += `<line x1="30" y1="140" x2="${'$'}{w - 10}" y2="140" stroke="$hexGrid" stroke-width="1"/>`;

              let linePoints = [];
              data.forEach((d, i) => {
                const x = 35 + i * (barWidth + 6);
                const barH = (d.freq / maxFreq) * 100;
                const y = 140 - barH;
                const rawSnippet = String(d.lemma || "").substring(0, 5);
                const safeSnippet = rawSnippet
                  .replace(/&/g, "&amp;")
                  .replace(/</g, "&lt;")
                  .replace(/>/g, "&gt;")
                  .replace(/"/g, "&quot;")
                  .replace(/'/g, "&#39;");
                svg += `<rect x="${'$'}{x}" y="${'$'}{y}" width="${'$'}{barWidth}" height="${'$'}{barH}" fill="$hexBar" rx="2"/>`;
                svg += `<text x="${'$'}{x + barWidth/2}" y="155" fill="$hexText" font-size="9" text-anchor="middle">${'$'}{safeSnippet}</text>`;

                const lineY = 140 - (d.cumulative / 100) * 110;
                linePoints.push(`${'$'}{x + barWidth/2},${'$'}{lineY}`);
              });

              if (linePoints.length > 1) {
                svg += `<polyline fill="none" stroke="$hexLine" stroke-width="2" points="${'$'}{linePoints.join(' ')}"/>`;
              }
              data.forEach((d, i) => {
                const x = 35 + i * (barWidth + 6) + barWidth/2;
                const lineY = 140 - (d.cumulative / 100) * 110;
                svg += `<circle cx="${'$'}{x}" cy="${'$'}{lineY}" r="3" fill="$hexLine"/>`;
              });
              svg += `</svg>`;
              root.innerHTML = svg;
            }

            // Render local SVG locally (100% offline, sem scripts CDN externos)
            renderSvgFallback();
          </script>
        </body>
        </html>
    """.trimIndent()
}
