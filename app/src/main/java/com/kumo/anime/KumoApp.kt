package com.kumo.anime

import android.app.Application
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.kumo.anime.data.Social
import com.kumo.anime.notify.CheckJob
import com.kumo.anime.notify.Notifier
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

object Graph {
    lateinit var social: Social
        private set

    fun init(app: Application) {
        com.kumo.anime.data.AniList.init(app)
        com.kumo.anime.data.AniListSync.init(app)
        com.kumo.anime.data.ShowInfo.init(app)
        com.kumo.anime.data.Section.init(app)
        com.kumo.anime.data.Trivia.init(app)
        com.kumo.anime.data.Tour.init(app)
        com.kumo.anime.data.Ownership.init(app)
        social = Social(app)
        social.start()
        com.kumo.anime.data.Progression.start(social)
    }
}

class KumoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        com.kumo.anime.data.Attestation.start()
        Graph.init(this)
        Notifier.createChannel(this)
        // The background check covers new versions as well as the inbox, so it runs either way.
        CheckJob.schedule(this)
        if (Graph.social.enabled) {
            // While the process is alive, new inbox items become system notifications
            // whenever the app isn't on screen. The background check covers the rest.
            // Achievements and level-ups show as a message inside the app. When the app isn't on
            // screen (a background sync can earn them too) they go to the phone's notifications instead.
            MainScope().launch {
                com.kumo.anime.data.Progression.news.collect { news ->
                    val onScreen = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    if (onScreen) return@collect
                    val first = news.unlocked.firstOrNull()
                    val title = when {
                        news.level != null -> "Level ${news.level}"
                        news.unlocked.size > 1 -> "${news.unlocked.size} achievements unlocked"
                        first != null -> "Achievement unlocked"
                        else -> return@collect
                    }
                    val body = when {
                        news.unlocked.size > 1 -> news.unlocked.take(3).joinToString(", ") { it.title }
                        first != null -> "${first.title} · +${first.tier.xp} XP"
                        else -> "You levelled up."
                    }
                    Notifier.showProgress(this@KumoApp, title, body)
                }
            }
            MainScope().launch {
                Graph.social.notices.collect { list ->
                    val onScreen = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    Notifier.deliver(this@KumoApp, list, post = !onScreen)
                }
            }
        }
    }
}
