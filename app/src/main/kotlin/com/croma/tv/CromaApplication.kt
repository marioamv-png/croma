package com.croma.tv

import android.app.Application
import com.croma.tv.data.CromaPreferencesRepository
import com.croma.tv.data.LocalMediaRepository
import com.croma.tv.data.NetworkDiscoveryRepository
import com.croma.tv.data.OnlineSubtitleRepository
import com.croma.tv.data.VideoThumbnailCache

class CromaApplication : Application() {

    lateinit var preferencesRepository: CromaPreferencesRepository
        private set
    lateinit var localMediaRepository: LocalMediaRepository
        private set
    lateinit var networkDiscoveryRepository: NetworkDiscoveryRepository
        private set
    lateinit var thumbnailCache: VideoThumbnailCache
        private set
    lateinit var onlineSubtitleRepository: OnlineSubtitleRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = CromaPreferencesRepository(this)
        localMediaRepository = LocalMediaRepository(this)
        networkDiscoveryRepository = NetworkDiscoveryRepository(this)
        thumbnailCache = VideoThumbnailCache(this)
        onlineSubtitleRepository = OnlineSubtitleRepository(this)
    }
}
