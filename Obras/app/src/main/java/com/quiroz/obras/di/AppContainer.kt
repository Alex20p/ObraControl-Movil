package com.quiroz.obras.di

import android.content.Context
import com.quiroz.obras.data.local.SessionManager
import com.quiroz.obras.data.remote.ApiClient
import com.quiroz.obras.data.repository.AuthRepository
import com.quiroz.obras.data.repository.ObraRepository

object AppContainer {

    val authRepository = AuthRepository()
    
    private var sessionManagerInstance: SessionManager? = null
    
    fun getSessionManager(context: Context): SessionManager {
        if (sessionManagerInstance == null) {
            sessionManagerInstance = SessionManager(context)
        }
        return sessionManagerInstance!!
    }
}
