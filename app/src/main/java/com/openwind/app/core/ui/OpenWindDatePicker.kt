package com.openwind.app.core.ui

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import java.text.SimpleDateFormat
import java.util.*

object OpenWindDateUtils {

    fun formatMillisToIso(millis: Long): String {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
            // Set to end of day in UTC so that selecting "today" will still be >= Date.now()
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 0)
        }
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return isoFormat.format(calendar.time)
    }

    fun formatMillisToDisplay(millis: Long): String {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        val displayFormat = SimpleDateFormat("MMM dd, yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return displayFormat.format(calendar.time)
    }

    fun formatIsoToDisplay(isoString: String?): String {
        if (isoString.isNullOrBlank()) return "Not set"
        return try {
            val clean = isoString.trim()
            val parsedDate = when {
                clean.contains("T") -> {
                    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    parser.parse(clean.substringBefore("."))
                }
                clean.length >= 10 -> {
                    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    parser.parse(clean.substring(0, 10))
                }
                else -> null
            }
            if (parsedDate != null) {
                SimpleDateFormat("MMM dd, yyyy", Locale.US).format(parsedDate)
            } else {
                clean.take(10)
            }
        } catch (_: Exception) {
            isoString.take(10)
        }
    }

    fun getPresetDueDates(): List<Pair<String, Long>> {
        val now = System.currentTimeMillis()
        val oneDay = 24L * 3600 * 1000
        return listOf(
            "Today" to now,
            "+3 Days" to (now + 3 * oneDay),
            "+1 Week" to (now + 7 * oneDay),
            "+2 Weeks" to (now + 14 * oneDay)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenWindDatePickerDialog(
    initialDateMillis: Long? = null,
    onDateSelected: (millis: Long, isoString: String, displayString: String) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDateMillis ?: System.currentTimeMillis()
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis ?: System.currentTimeMillis()
                    val isoString = OpenWindDateUtils.formatMillisToIso(millis)
                    val displayString = OpenWindDateUtils.formatMillisToDisplay(millis)
                    onDateSelected(millis, isoString, displayString)
                    onDismiss()
                }
            ) {
                Text(
                    text = "Select Date",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF8B5CF6)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        }
    ) {
        DatePicker(
            state = datePickerState,
            showModeToggle = false
        )
    }
}

