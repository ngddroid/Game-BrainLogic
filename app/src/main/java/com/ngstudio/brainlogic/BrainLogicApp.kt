package com.ngstudio.brainlogic

import android.app.Application
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.data.Save

class BrainLogicApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Save.init(this)
        Sound.init(this)
    }
}
