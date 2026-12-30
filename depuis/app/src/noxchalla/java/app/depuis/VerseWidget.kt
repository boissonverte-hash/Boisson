package app.depuis

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.depuis.creed.Scriptures
import app.depuis.ui.valley
import app.depuis.ui.verseOf
import java.time.LocalDateTime

/**
 * Le verset du jour sur l'écran d'accueil du téléphone. Il n'affiche rien de personnel :
 * ni le nom d'une habitude, ni un compteur.
 */
class VerseWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, views(context, LocalDateTime.now()))
    }

    companion object {
        const val ACTION_URGE = "app.depuis.URGE"

        fun views(context: Context, time: LocalDateTime): RemoteViews {
            val raw = context.resources.openRawResource(R.raw.textes).bufferedReader().use { it.readText() }
            val verse = Scriptures(raw)[verseOf(time.toLocalDate())]
            return RemoteViews(context.packageName, R.layout.widget_verse).apply {
                setImageViewResource(R.id.decor, valley(time.hour))
                setTextViewText(R.id.verse, verse.french)
                setTextViewText(R.id.source, verse.source)
                setOnClickPendingIntent(R.id.widget, launch(context, 0, null))
                setOnClickPendingIntent(R.id.urge, launch(context, 1, ACTION_URGE))
            }
        }

        private fun launch(context: Context, code: Int, action: String?): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            return PendingIntent.getActivity(
                context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
