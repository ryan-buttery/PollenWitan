package com.ryan.pollenwitan.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ryan.pollenwitan.data.repository.*
import com.ryan.pollenwitan.domain.SymptomPrediction
import com.ryan.pollenwitan.domain.predictSymptoms
import com.ryan.pollenwitan.domain.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalDate

sealed interface ForecastState {
    data object Loading : ForecastState
    data class Success(val days: List<ForecastDay>, val fetchedAtMillis: Long) : ForecastState
    data class Error(val message: String) : ForecastState
}

data class ForecastUiState(
    val forecastState: ForecastState = ForecastState.Loading,
    val profiles: List<UserProfile> = emptyList(),
    val selectedProfileId: String = "",
    val expandedDayIndex: Int? = null,
    val prediction: SymptomPrediction? = null,
    val places: List<AppLocation> = emptyList(),
    val locationDisplayName: String = ""
) {
    val selectedProfile: UserProfile?
        get() = profiles.find { it.id == selectedProfileId }
}

class ForecastViewModel(application: Application) : AndroidViewModel(application) {

    private val airQualityRepository = AirQualityRepository(application)
    private val profileRepository = ProfileRepository(application)
    private val locationRepository = LocationRepository(application)

    private val diary = SymptomDiaryRepository(application)
    private val reload = MutableStateFlow(0)
    private val expanded = MutableStateFlow<Int?>(null)

    private val selection = combine(
        profileRepository.getProfiles(),
        profileRepository.getSelectedProfileId(),
        locationRepository.getLocation()
    ) { profiles, selectedId, global ->
        val profile = profiles.find { it.id == selectedId } ?: profiles.firstOrNull()
        val effective = ProfileRepository.resolveLocation(profile, global)
        ForecastUiState(
            profiles = profiles,
            selectedProfileId = profile?.id.orEmpty(),
            places = (listOf(effective, global) + profiles.map {
                ProfileRepository.resolveLocation(it, global)
            }).distinctBy { it.latitude to it.longitude },
            locationDisplayName = effective.displayName
        )
    }.distinctUntilChanged()

    // Keep a forecast and its prediction tied to the same selection, even during rapid switches.
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState = combine(selection, reload) { state, _ -> state }.flatMapLatest { state ->
        flow {
            emit(state)
            val location = state.places.first()
            val forecast = airQualityRepository.getForecastWithTimestamp(location.latitude, location.longitude)
                .getOrElse {
                    currentCoroutineContext().ensureActive()
                    emit(state.copy(forecastState = ForecastState.Error(it.message.orEmpty())))
                    return@flow
                }
            val ready = state.copy(forecastState = ForecastState.Success(forecast.days, forecast.fetchedAtMillis))
            emit(ready)
            val profile = state.selectedProfile ?: return@flow
            val tomorrow = forecast.days.find { it.date == LocalDate.now().plusDays(1) } ?: return@flow
            diary.getHistory(profile.id, LocalDate.of(1970, 1, 1), tomorrow.date.minusDays(1)).collect {
                emit(ready.copy(prediction = predictSymptoms(profile, tomorrow, it)))
            }
        }
    }.flowOn(Dispatchers.Default).combine(expanded) { state, index ->
        state.copy(expandedDayIndex = index)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ForecastUiState())

    suspend fun compare(a: AppLocation, b: AppLocation) = coroutineScope {
        fun load(place: AppLocation) = async(Dispatchers.IO) {
            airQualityRepository.getForecast(place.latitude, place.longitude).getOrNull()
        }
        val left = load(a)
        val right = load(b)
        left.await() to right.await()
    }

    fun refresh() {
        reload.update { it + 1 }
    }

    fun selectProfile(profileId: String) {
        viewModelScope.launch {
            profileRepository.selectProfile(profileId)
        }
    }

    fun toggleDay(index: Int) {
        expanded.value = if (expanded.value == index) null else index
    }
}
