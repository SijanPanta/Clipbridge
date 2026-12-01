package com.clipbridge.app.ui

import android.app.Application
import android.content.ComponentName
import android.service.quicksettings.TileService
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clipbridge.app.data.DeviceInfo
import com.clipbridge.app.data.DiscoveredDevice
import com.clipbridge.app.data.PairedDevice
import com.clipbridge.app.network.BridgeApi
import com.clipbridge.app.network.DiscoveryManager
import com.clipbridge.app.network.SyncRepository
import com.clipbridge.app.tiles.ReceiveTileService
import com.clipbridge.app.tiles.SendTileService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

data class MainUiState(
    val paired: PairedDevice? = null,
    val discovered: List<DiscoveredDevice> = emptyList(),
    val manualHost: String = "",
    val manualPort: String = "8787",
    val status: String = "",
    val isWorking: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SyncRepository(application)
    private val discovery = DiscoveryManager(application)
    private val api = BridgeApi()
    private val _ui = mutableStateOf(MainUiState(paired = repository.pairedDevice()))
    val ui: State<MainUiState> = _ui

    init {
        startDiscovery()
    }

    fun onManualHostChange(value: String) {
        _ui.value = _ui.value.copy(manualHost = value)
    }

    fun onManualPortChange(value: String) {
        _ui.value = _ui.value.copy(manualPort = value)
    }

    fun connectManual() {
        val host = _ui.value.manualHost.trim()
        val port = _ui.value.manualPort.trim().toIntOrNull()
        if (host.isEmpty() || port == null || port !in 1..65535) {
            _ui.value = _ui.value.copy(status = "Enter a valid PC address and port")
            return
        }
        connectTo(host, port, null)
    }

    fun connectDiscovered(device: DiscoveredDevice) {
        connectTo(device.host, device.port, device.fingerprint)
    }

    private fun connectTo(
        host: String,
        port: Int,
        discoveredFingerprint: String?,
    ) {
        viewModelScope.launch {
            setWorking("Connecting to $host:$port…")
            val result = runCatching { api.probe(host, port, discoveredFingerprint) }
            result.onSuccess { info ->
                saveDevice(info, host, port)
            }
            result.onFailure { error ->
                _ui.value =
                    _ui.value.copy(
                        isWorking = false,
                        status = error.message ?: "Could not reach the PC",
                    )
            }
        }
    }

    private fun saveDevice(
        info: DeviceInfo,
        host: String,
        port: Int,
    ) {
        val device =
            PairedDevice(
                id = UUID.randomUUID().toString(),
                remoteDeviceId = info.deviceId,
                name = info.name,
                host = host,
                port = port,
                fingerprint = info.fingerprint,
            )
        repository.save(device)
        refreshTiles()
        _ui.value =
            _ui.value.copy(
                paired = device,
                isWorking = false,
                status = "Connected to ${device.name}",
            )
    }

    fun forget() {
        repository.forget()
        refreshTiles()
        _ui.value = _ui.value.copy(paired = null, status = "PC removed")
    }

    fun sendClipboard(text: String) {
        viewModelScope.launch {
            setWorking("Sending clipboard…")
            val result = runCatching { repository.send(text) }
            result.onSuccess {
                val name = _ui.value.paired?.name ?: "PC"
                _ui.value = _ui.value.copy(isWorking = false, status = "Sent clipboard to $name")
            }
            result.onFailure { error ->
                _ui.value =
                    _ui.value.copy(
                        isWorking = false,
                        status = error.message ?: "Failed to send clipboard",
                    )
            }
        }
    }

    fun receiveClipboard(onReceived: (String) -> Unit) {
        viewModelScope.launch {
            setWorking("Fetching PC clipboard…")
            val result = runCatching { repository.receive() }
            result.onSuccess { text ->
                onReceived(text)
                val name = _ui.value.paired?.name ?: "PC"
                _ui.value = _ui.value.copy(isWorking = false, status = "Received clipboard from $name")
            }
            result.onFailure { error ->
                _ui.value =
                    _ui.value.copy(
                        isWorking = false,
                        status = error.message ?: "Failed to fetch clipboard",
                    )
            }
        }
    }

    fun reportStatus(status: String) {
        _ui.value = _ui.value.copy(status = status)
    }

    override fun onCleared() {
        discovery.stop()
        super.onCleared()
    }

    private fun startDiscovery() {
        discovery.start(
            onUpdate = { devices ->
                viewModelScope.launch(Dispatchers.Main) {
                    _ui.value = _ui.value.copy(discovered = devices)
                }
            },
            onError = { message ->
                viewModelScope.launch(Dispatchers.Main) {
                    _ui.value = _ui.value.copy(status = message)
                }
            },
        )
    }

    private fun setWorking(status: String) {
        _ui.value = _ui.value.copy(isWorking = true, status = status)
    }

    private fun refreshTiles() {
        val context = getApplication<Application>()
        listOf(SendTileService::class.java, ReceiveTileService::class.java).forEach { service ->
            TileService.requestListeningState(context, ComponentName(context, service))
        }
    }
}
