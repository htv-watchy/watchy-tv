package me.watchy.tv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder

class WatchyApp : Application(), ImageLoaderFactory {
    lateinit var api: Api
        private set
    lateinit var remote: RemoteHub
        private set

    override fun onCreate() {
        super.onCreate()
        api = Api(this)
        // Remote-control receiver: runs while an activity is started and the TV is signed in.
        remote = RemoteHub(this)
        registerActivityLifecycleCallbacks(remote)
    }

    // Logos and matchup art are bundled in the APK's assets.
    override fun newImageLoader() = ImageLoader.Builder(this)
        .components { add(SvgDecoder.Factory()) }
        .crossfade(true)
        .build()
}

val android.content.Context.api get() = (applicationContext as WatchyApp).api
