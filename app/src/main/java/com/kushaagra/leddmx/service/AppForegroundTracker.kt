package com.kushaagra.leddmx.service

import android.os.Handler
import android.os.Looper
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

/**
 * Tracks whether the app process currently has a started UI lifecycle.
 */
object AppForegroundTracker : DefaultLifecycleObserver {
    @Volatile
    var isInForeground: Boolean = false
        private set

    @Volatile
    private var installed: Boolean = false

    fun install() {
        if (installed) return
        val register = Runnable {
            if (!installed) {
                installed = true
                ProcessLifecycleOwner.get().lifecycle.addObserver(this)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            register.run()
        } else {
            Handler(Looper.getMainLooper()).post(register)
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        isInForeground = true
    }

    override fun onStop(owner: LifecycleOwner) {
        isInForeground = false
    }
}
