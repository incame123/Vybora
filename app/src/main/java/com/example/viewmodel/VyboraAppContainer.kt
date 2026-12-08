package com.example.viewmodel

import android.content.Context
import com.example.ads.UnityAdManager
import com.example.ai.AiStudioRepository
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VyboraDatabase
import com.example.data.local.VyboraRepository

class VyboraAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: VyboraDatabase by lazy { VyboraDatabase.getInstance(appContext) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val vyboraRepository: VyboraRepository by lazy { VyboraRepository(appContext, database) }
    val unityAdManager: UnityAdManager by lazy { UnityAdManager(appContext) }
    val aiStudioRepository: AiStudioRepository by lazy { AiStudioRepository(appContext) }
}
