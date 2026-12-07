package com.berkeozkul.babylog.live

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.berkeozkul.babylog.AppGraph
import com.berkeozkul.babylog.widget.BebekWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Canlı bildirimdeki düğmeler: uygulamayı açmadan işlemi yapar. */
class LiveActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.getStringExtra(EXTRA) ?: return
        if (LiveStatus.appContext == null) LiveStatus.appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                LiveBackground.handle(AppGraph.repository(context), action)
                runCatching { BebekWidgetProvider.updateAll(context) }
            } finally { pending.finish() }
        }
    }
    companion object { const val EXTRA = "live_action" }
}
