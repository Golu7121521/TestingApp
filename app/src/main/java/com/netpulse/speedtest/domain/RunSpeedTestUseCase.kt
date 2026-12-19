package com.netpulse.speedtest.domain

import com.netpulse.speedtest.network.SpeedTestEvent
import com.netpulse.speedtest.repository.SpeedTestRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow

class RunSpeedTestUseCase(
    private val repository: SpeedTestRepository
) {
    operator fun invoke(): Flow<SpeedTestEvent> = flow {
        val snapshot = repository.currentNetwork()
        if (!snapshot.isConnected) {
            emit(
                SpeedTestEvent.Failed(
                    title = "No Internet Connection",
                    message = "Your device is currently offline. Connect to Wi-Fi or mobile data and try again.",
                    isNetworkError = true
                )
            )
            return@flow
        }

        repository.runSpeedTest(snapshot.connectionType)
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                emit(repository.mapTestError(throwable))
            }
            .collect { event ->
                if (event is SpeedTestEvent.Completed) {
                    val savedId = repository.saveResult(event.result)
                    emit(SpeedTestEvent.Completed(event.result.copy(id = savedId)))
                } else {
                    emit(event)
                }
            }
    }
}
