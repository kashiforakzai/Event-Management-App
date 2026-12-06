package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NotificationRepository
import com.example.data.UserRepository
import com.example.data.unwrapFirestoreError
import com.example.model.AppNotification
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class UserSessionViewModel(
    private val userRepository: UserRepository,
    private val notificationRepository: NotificationRepository,
    private val currentUserId: String,
    firebaseUser: FirebaseUser?
) : ViewModel() {

    private val _isAdminMode = MutableStateFlow(false)
    val isAdminMode: StateFlow<Boolean> = _isAdminMode.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    init {
        if (firebaseUser != null) {
            viewModelScope.launch {
                userRepository.ensureUserProfile(firebaseUser)
                    .onFailure { err ->
                        Log.w(TAG, "Failed to ensure user profile: ${err.message}")
                    }
            }
        }
    }

    val userProfile: StateFlow<UiState<UserProfile?>> =
        userRepository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { profile ->
                if (profile == null && firebaseUser != null) {
                    userRepository.ensureUserProfile(firebaseUser)
                }
                UiState.Success(profile)
            }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing profile", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val isAdmin: StateFlow<Boolean> =
        userRepository.observeIsAdmin(currentUserId)
            .catch { error ->
                unwrapFirestoreError(error)
                emit(false)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = false
            )

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        notificationRepository.observeUserNotifications(currentUserId)
            .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing notifications", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load notifications"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val unreadNotificationsCount: StateFlow<Int> =
        notifications
            .map { state ->
                if (state is UiState.Success) state.data.count { !it.read } else 0
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = 0
            )

    fun setAdminMode(enabled: Boolean) {
        _isAdminMode.value = enabled && isAdmin.value
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun updateProfile(
        fullName: String,
        phoneNumber: String,
        profileImage: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSavingProfile.value = true
            userRepository.updateProfile(
                userId = currentUserId,
                fullName = fullName,
                phoneNumber = phoneNumber,
                profileImage = profileImage
            )
                .onSuccess {
                    _actionMessage.value = "Profile updated successfully."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Could not update profile."
                }
            _isSavingProfile.value = false
        }
    }

    fun sendPasswordResetEmail(email: String) {
        viewModelScope.launch {
            _isSavingProfile.value = true
            com.example.data.AuthManager.sendPasswordReset(email)
                .onSuccess { resolved ->
                    _actionMessage.value = "Password reset link sent to $resolved."
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Could not send password reset email."
                }
            _isSavingProfile.value = false
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            notificationRepository.markAsRead(notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val current = (notifications.value as? UiState.Success)?.data ?: return
        if (current.none { !it.read }) return
        viewModelScope.launch {
            notificationRepository.markAllAsRead(current)
                .onSuccess { _actionMessage.value = "All notifications marked as read." }
                .onFailure { _actionMessage.value = it.message ?: "Failed to mark read." }
        }
    }

    private companion object {
        const val TAG = "UserSessionVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
