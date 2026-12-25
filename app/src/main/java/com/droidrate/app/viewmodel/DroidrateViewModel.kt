package com.droidrate.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.droidrate.app.data.local.DarkTheme
import com.droidrate.app.data.repository.DeviceRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class DroidrateViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DeviceRepository(application)

    val state: StateFlow<com.droidrate.app.data.repository.AppState> = repository.state

    init {
        repository.initialize()
    }

    fun refresh() = repository.refresh(forceOnline = true)

    fun selectDevice(deviceId: String) = repository.selectDevice(deviceId)

    fun rateMyPhone() = repository.selectDevice(null)

    fun clearCache() = repository.clearCache()

    fun clearMessage() = repository.clearMessage()

    fun setOnlineEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setOnlineEnabled(enabled)
    }

    fun setWikipediaEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setWikipediaEnabled(enabled)
    }

    fun setTheme(theme: DarkTheme) = viewModelScope.launch {
        repository.setTheme(theme)
    }

    fun setCatalogUrl(url: String) = viewModelScope.launch {
        repository.setCatalogUrl(url)
    }
}
