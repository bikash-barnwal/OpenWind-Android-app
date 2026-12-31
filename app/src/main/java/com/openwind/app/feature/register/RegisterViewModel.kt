package com.openwind.app.feature.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RegisterUiState(
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val hasMinLength: Boolean = false,
    val hasMaxLength: Boolean = true,
    val hasUppercase: Boolean = false,
    val hasLowercase: Boolean = false,
    val hasNumber: Boolean = false,
    val hasSymbol: Boolean = false,
    val passwordsMatch: Boolean = false,
    val isFormValid: Boolean = false
)

class RegisterViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onFirstNameChanged(value: String) {
        _uiState.value = _uiState.value.copy(firstName = value)
        validateForm()
    }

    fun onLastNameChanged(value: String) {
        _uiState.value = _uiState.value.copy(lastName = value)
        validateForm()
    }

    fun onEmailChanged(value: String) {
        _uiState.value = _uiState.value.copy(email = value)
        validateForm()
    }

    fun onPasswordChanged(value: String) {
        val state = _uiState.value
        _uiState.value = state.copy(
            password = value,
            hasMinLength = value.length >= 8,
            hasMaxLength = value.length < 70,
            hasUppercase = value.any { it.isUpperCase() },
            hasLowercase = value.any { it.isLowerCase() },
            hasNumber = value.any { it.isDigit() },
            hasSymbol = value.any { !it.isLetterOrDigit() },
            passwordsMatch = value == state.confirmPassword && value.isNotEmpty()
        )
        validateForm()
    }

    fun onConfirmPasswordChanged(value: String) {
        val state = _uiState.value
        _uiState.value = state.copy(
            confirmPassword = value,
            passwordsMatch = state.password == value && value.isNotEmpty()
        )
        validateForm()
    }

    private fun validateForm() {
        val state = _uiState.value
        val isValid = state.firstName.isNotBlank() &&
                state.lastName.isNotBlank() &&
                state.email.isNotBlank() &&
                state.hasMinLength &&
                state.hasMaxLength &&
                state.hasUppercase &&
                state.hasLowercase &&
                state.hasNumber &&
                state.hasSymbol &&
                state.passwordsMatch
        _uiState.value = state.copy(isFormValid = isValid)
    }

    fun onCompleteRegistrationClicked(onSuccess: () -> Unit) {
        if (!_uiState.value.isFormValid) return
        viewModelScope.launch {
            delay(600)
            onSuccess()
        }
    }
}
