package com.ryan.pollenwitan.ui.screens

import android.app.Application
import com.ryan.pollenwitan.domain.DiaryInsights
import com.ryan.pollenwitan.domain.WeekSummary
import com.ryan.pollenwitan.domain.calibration.*
import com.ryan.pollenwitan.domain.model.PollenType
import com.ryan.pollenwitan.data.repository.InsightPrefs
import java.time.LocalDate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ryan.pollenwitan.data.repository.AirQualityRepository
import com.ryan.pollenwitan.data.repository.DoseTrackingRepository
import com.ryan.pollenwitan.data.repository.LocationRepository
import com.ryan.pollenwitan.data.repository.MedicineRepository
import com.ryan.pollenwitan.data.repository.ProfileRepository
import com.ryan.pollenwitan.data.repository.SymptomDiaryRepository
import com.ryan.pollenwitan.domain.model.CurrentConditions
import com.ryan.pollenwitan.domain.model.DoseConfirmation
import com.ryan.pollenwitan.domain.model.Medicine
import com.ryan.pollenwitan.domain.model.MedicineType
import com.ryan.pollenwitan.domain.model.SymptomDiaryEntry
import com.ryan.pollenwitan.domain.model.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WeatherState {
    data object Loading : WeatherState
    data class Success(val conditions: CurrentConditions, val fetchedAtMillis: Long) : WeatherState
    data class Error(val message: String) : WeatherState
}

data class MedicineSlot(
    val medicineId: String,
    val medicineName: String,
    val dose: Int,
    val medicineType: MedicineType,
    val hour: Int,
    val slotIndex: Int,
    val confirmed: Boolean
)

data class DashboardUiState(
    val week: WeekSummary? = null,
    val finding: PollenType? = null,
    val weatherState: WeatherState = WeatherState.Loading,
    val profiles: List<UserProfile> = emptyList(),
    val selectedProfileId: String = "",
    val locationDisplayName: String = "",
    val medicineSlots: List<MedicineSlot> = emptyList(),
    val todaySymptomEntry: SymptomDiaryEntry? = null,
    /**
     * True while a pull-to-refresh / manual refresh is in flight on top of
     * existing data. The full Loading screen is only shown for the initial
     * load (when [weatherState] is [WeatherState.Loading]).
     */
    val isRefreshing: Boolean = false
) {
    val selectedProfile: UserProfile?
        get() = profiles.find { it.id == selectedProfileId }
    val allDosesConfirmed: Boolean
        get() = medicineSlots.isNotEmpty() && medicineSlots.all { it.confirmed }
}

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val airQualityRepository = AirQualityRepository(application)
    private val profileRepository = ProfileRepository(application)
    private val locationRepository = LocationRepository(application)
    private val medicineRepository = MedicineRepository(application)
    private val doseTrackingRepository = DoseTrackingRepository(application)
    private val symptomDiaryRepository = SymptomDiaryRepository(application)

    private val insights = InsightPrefs(application)
    private val rotation = mutableMapOf<String, Int>()

    fun dismiss(id: String, type: PollenType) {
        viewModelScope.launch { insights.hide(id, type) }
    }

    private fun history(profile: UserProfile) = flow {
        val today = LocalDate.now()
        val start = today.minusDays(90)
        val index = rotation.getOrPut(profile.id) { insights.nextIndex(profile.id) }
        val schedule = profile.medicineAssignments.associate { it.medicineId to it.reminderHours.size }
        combine(
            symptomDiaryRepository.getHistory(profile.id, start, today),
            doseTrackingRepository.getHistoryForDateRange(profile.id, start, today),
            insights.hidden(profile.id)
        ) { entries, doses, hidden ->
            val confirmed = doses.filter { it.slotIndex in 0 until (schedule[it.medicineId] ?: 0) }
                .groupingBy { LocalDate.parse(it.date) }.eachCount()
            val week = DiaryInsights.week(today, entries, schedule.values.sum(), confirmed)
            val analysis = analyzeDiary(profile, entries, doses)
            week to analysis.visibleInsight(hidden, index)
        }.flowOn(Dispatchers.Default).collect { emit(it) }
    }

    private val _weatherState = MutableStateFlow<WeatherState>(WeatherState.Loading)
    private val _isRefreshing = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DashboardUiState> = combine(
        combine(_weatherState, _isRefreshing) { weather, refreshing -> weather to refreshing },
        profileRepository.getProfiles(),
        profileRepository.getSelectedProfileId(),
        locationRepository.getLocation(),
        medicineRepository.getMedicines()
    ) { (weather, isRefreshing), profiles, selectedId, globalLocation, medicines ->
        val selectedProfile = profiles.find { it.id == selectedId }
        val effectiveLocation = ProfileRepository.resolveLocation(selectedProfile, globalLocation)
        Triple(
            DashboardUiState(
                weatherState = weather,
                profiles = profiles,
                selectedProfileId = selectedId,
                locationDisplayName = effectiveLocation.displayName,
                isRefreshing = isRefreshing
            ),
            selectedProfile,
            medicines
        )
    }.flatMapLatest { (baseState, selectedProfile, medicines) ->
        if (selectedProfile == null) {
            flowOf(baseState)
        } else {
            val doseFlow = if (selectedProfile.medicineAssignments.isNotEmpty()) {
                doseTrackingRepository.getConfirmations(selectedProfile.id)
            } else {
                flowOf(emptySet())
            }
            val symptomFlow = symptomDiaryRepository.observeTodayEntry(selectedProfile.id)

            combine(doseFlow, symptomFlow, history(selectedProfile)) { confirmations, symptomEntry, insights ->
                val slots = if (selectedProfile.medicineAssignments.isNotEmpty()) {
                    buildMedicineSlots(selectedProfile, medicines, confirmations)
                } else emptyList()
                baseState.copy(
                    week = insights.first,
                    finding = insights.second,
                    medicineSlots = slots,
                    todaySymptomEntry = symptomEntry
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    private var conditionsJob: Job? = null

    init {
        // Re-fetch when effective location changes (global location or profile selection)
        viewModelScope.launch {
            var previousLat: Double? = null
            var previousLon: Double? = null
            combine(
                locationRepository.getLocation(),
                profileRepository.getProfiles(),
                profileRepository.getSelectedProfileId()
            ) { globalLocation, profiles, selectedId ->
                val selectedProfile = profiles.find { it.id == selectedId }
                ProfileRepository.resolveLocation(selectedProfile, globalLocation)
            }.collect { location ->
                if (previousLat != location.latitude || previousLon != location.longitude) {
                    loadConditions(manual = false)
                }
                previousLat = location.latitude
                previousLon = location.longitude
            }
        }
    }

    fun refresh() {
        if (conditionsJob?.isActive != true) loadConditions(manual = true)
    }

    private fun loadConditions(manual: Boolean) {
        conditionsJob?.cancel()
        conditionsJob = viewModelScope.launch {
            // Keep existing readings only for a refresh of the same location.
            val hasData = manual && _weatherState.value is WeatherState.Success
            _isRefreshing.value = hasData
            if (!hasData) _weatherState.value = WeatherState.Loading

            try {
                val globalLocation = locationRepository.getLocation().first()
                val profiles = profileRepository.getProfiles().first()
                val selectedId = profileRepository.getSelectedProfileId().first()
                val selectedProfile = profiles.find { it.id == selectedId }
                val location = ProfileRepository.resolveLocation(selectedProfile, globalLocation)
                val result = airQualityRepository.getCurrentConditions(
                    location.latitude,
                    location.longitude,
                    forceRefresh = manual,
                    includeWeather = true
                )
                if (!isActive) return@launch
                result.fold(
                    onSuccess = { _weatherState.value = WeatherState.Success(it, it.fetchedAtMillis) },
                    onFailure = {
                        // Only blow away existing content if there was none to begin with;
                        // background refresh failures leave the dashboard intact.
                        if (!hasData) {
                            _weatherState.value = WeatherState.Error(it.message ?: "Unknown error")
                        }
                    }
                )
            } finally {
                if (isActive) _isRefreshing.value = false
            }
        }
    }

    fun selectProfile(profileId: String) {
        viewModelScope.launch {
            profileRepository.selectProfile(profileId)
        }
    }

    fun confirmDose(medicineId: String, slotIndex: Int) {
        val profileId = uiState.value.selectedProfileId
        if (profileId.isBlank()) return
        val slot = uiState.value.medicineSlots.find {
            it.medicineId == medicineId && it.slotIndex == slotIndex
        } ?: return
        viewModelScope.launch {
            doseTrackingRepository.confirmDose(
                profileId, medicineId, slotIndex,
                slot.medicineName, slot.dose, slot.medicineType.name, slot.hour
            )
        }
    }

    fun unconfirmDose(medicineId: String, slotIndex: Int) {
        val profileId = uiState.value.selectedProfileId
        if (profileId.isBlank()) return
        val slot = uiState.value.medicineSlots.find {
            it.medicineId == medicineId && it.slotIndex == slotIndex
        } ?: return
        viewModelScope.launch {
            doseTrackingRepository.unconfirmDose(
                profileId, medicineId, slotIndex,
                slot.medicineName, slot.dose, slot.medicineType.name, slot.hour
            )
        }
    }

    private fun buildMedicineSlots(
        profile: UserProfile,
        medicines: List<Medicine>,
        confirmations: Set<DoseConfirmation>
    ): List<MedicineSlot> = DashboardLogic.buildMedicineSlots(profile, medicines, confirmations)
}

internal fun DiscoveryAnalysis.visibleInsight(hidden: Set<String>, index: Int): PollenType? {
    if (overallDataStatus != DataStatus.SUFFICIENT) return null
    val eligible = results.filter {
        it.confidence == Confidence.HIGH && it.correlationStrength == CorrelationStrength.STRONG &&
            it.pollenType.name !in hidden
    }
    return if (eligible.isEmpty()) null else eligible[index.mod(eligible.size)].pollenType
}
