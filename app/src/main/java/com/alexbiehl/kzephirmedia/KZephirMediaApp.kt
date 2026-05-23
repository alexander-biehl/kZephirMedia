package com.alexbiehl.kzephirmedia

import android.app.Application
import androidx.media3.common.util.UnstableApi

@UnstableApi
class KZephirMediaApplication : Application() {
    val appContainer: AppContainer by lazy { AppContainer(this) }
}


