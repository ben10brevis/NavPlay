package com.nuvio.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.nuvio.android.R
import com.nuvio.app.LinkActivity
import com.nuvio.app.core.deeplink.buildMetaDeepLinkUrl
import org.json.JSONObject
import kotlin.math.roundToInt

class ContinueWatchingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val items = loadTopResumableItems(context)
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_continue_watching)
            views.setOnClickPendingIntent(
                R.id.widget_search_pill,
                deepLinkPendingIntent(context, "navplay://search", 10_000 + appWidgetId),
            )
            views.setViewVisibility(
                R.id.widget_empty_text,
                if (items.isEmpty()) View.VISIBLE else View.GONE,
            )

            val slots = listOf(
                Triple(R.id.widget_item_1, R.id.widget_item_1_title, R.id.widget_item_1_subtitle to R.id.widget_item_1_progress),
                Triple(R.id.widget_item_2, R.id.widget_item_2_title, R.id.widget_item_2_subtitle to R.id.widget_item_2_progress),
                Triple(R.id.widget_item_3, R.id.widget_item_3_title, R.id.widget_item_3_subtitle to R.id.widget_item_3_progress),
            )
            slots.forEachIndexed { idx, (containerId, titleId, subProgress) ->
                val item = items.getOrNull(idx)
                if (item == null) {
                    views.setViewVisibility(containerId, View.GONE)
                } else {
                    views.setViewVisibility(containerId, View.VISIBLE)
                    views.setTextViewText(titleId, item.title)
                    views.setTextViewText(subProgress.first, item.subtitle)
                    views.setTextViewText(subProgress.second, "${item.percent}%")
                    val link = buildMetaDeepLinkUrl(type = item.metaType, id = item.metaId)
                    views.setOnClickPendingIntent(
                        containerId,
                        deepLinkPendingIntent(context, link, appWidgetId * 10 + idx + 1),
                    )
                }
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private data class WidgetItem(
        val title: String,
        val subtitle: String,
        val percent: Int,
        val metaType: String,
        val metaId: String,
        val updatedAtMs: Long,
    )

    private fun loadTopResumableItems(context: Context): List<WidgetItem> {
        return runCatching {
            val profilePrefs = context.getSharedPreferences("nuvio_profile_cache", Context.MODE_PRIVATE)
            val profileRaw = profilePrefs.getString("profile_payload", null).orEmpty()
            val activeProfileId = runCatching {
                if (profileRaw.isBlank()) 1 else JSONObject(profileRaw).optInt("activeProfileIndex", 1)
            }.getOrDefault(1)

            val progressPrefs = context.getSharedPreferences("nuvio_watch_progress", Context.MODE_PRIVATE)
            val raw = progressPrefs.getString("watch_progress_payload_$activeProfileId", null)
                ?: progressPrefs.getString("watch_progress_payload_1", null)
                ?: return emptyList()
            val entries = JSONObject(raw).optJSONArray("entries") ?: return emptyList()
            buildList {
                for (i in 0 until entries.length()) {
                    val obj = entries.optJSONObject(i) ?: continue
                    if (obj.optBoolean("isCompleted", false)) continue
                    val title = obj.optString("title").trim()
                    val metaId = obj.optString("parentMetaId").trim()
                    val metaType = obj.optString("parentMetaType").trim()
                    if (title.isEmpty() || metaId.isEmpty() || metaType.isEmpty()) continue
                    val positionMs = obj.optLong("lastPositionMs", 0L)
                    val durationMs = obj.optLong("durationMs", 0L)
                    val explicitPct = if (obj.has("progressPercent") && !obj.isNull("progressPercent")) {
                        obj.optDouble("progressPercent", 0.0).toFloat()
                    } else if (durationMs > 0L) {
                        (positionMs.toFloat() / durationMs.toFloat()) * 100f
                    } else {
                        0f
                    }
                    val pct = explicitPct.roundToInt().coerceIn(1, 99)
                    if (explicitPct >= 90f) continue
                    val season = if (obj.has("seasonNumber") && !obj.isNull("seasonNumber")) obj.optInt("seasonNumber", -1) else -1
                    val episode = if (obj.has("episodeNumber") && !obj.isNull("episodeNumber")) obj.optInt("episodeNumber", -1) else -1
                    val epTitle = obj.optString("episodeTitle").trim()
                    val subtitle = when {
                        season >= 0 && episode >= 0 && epTitle.isNotEmpty() -> "S${season}E$episode • $epTitle"
                        season >= 0 && episode >= 0 -> "Season $season, Episode $episode"
                        else -> metaType.replaceFirstChar { it.uppercase() }
                    }
                    add(
                        WidgetItem(
                            title = title,
                            subtitle = subtitle,
                            percent = pct,
                            metaType = metaType,
                            metaId = metaId,
                            updatedAtMs = obj.optLong("lastUpdatedEpochMs", 0L),
                        ),
                    )
                }
            }.sortedByDescending { it.updatedAtMs }
                .distinctBy { "${it.metaType}:${it.metaId}" }
                .take(3)
        }.getOrDefault(emptyList())
    }

    private fun deepLinkPendingIntent(context: Context, url: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, LinkActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(url)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
