package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ImagePickerHelper
import com.example.model.EventCategory
import com.example.model.EventItem
import com.example.model.EventStatus
import com.example.ui.components.EventCoverImage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class DatePickerTarget { EVENT_DATE, DEADLINE }
private enum class TimePickerTarget { START_TIME, END_TIME }

private fun isValidIsoDate(value: String): Boolean {
    if (!value.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return false
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        sdf.parse(value) != null
    } catch (_: Exception) {
        false
    }
}

private fun parseIsoDateToUtcMillis(value: String): Long? {
    if (!isValidIsoDate(value)) return null
    return try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(value)?.time
    } catch (_: Exception) {
        null
    }
}

private fun formatUtcMillisToIsoDate(millis: Long): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))
}

private fun parseTime12hOr24h(value: String, defaultHour: Int, defaultMinute: Int): Pair<Int, Int> {
    val trimmed = value.trim()
    for (pattern in listOf("hh:mm a", "h:mm a", "HH:mm")) {
        try {
            val date = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(trimmed)
            if (date != null) {
                val cal = Calendar.getInstance().apply { time = date }
                return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
            }
        } catch (_: Exception) {
        }
    }
    return defaultHour to defaultMinute
}

private fun formatTime12h(hour24: Int, minute: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour24)
        set(Calendar.MINUTE, minute)
    }
    return SimpleDateFormat("hh:mm a", Locale.US).format(cal.time)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminEventFormScreen(
    existingEvent: EventItem?,
    isBusy: Boolean,
    onCancel: () -> Unit,
    onSave: (event: EventItem, isNew: Boolean, notifyUsers: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNew = existingEvent == null

    val defaultDate = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 7) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
    val defaultDeadline = remember {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 6) }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    var eventName by remember(existingEvent) { mutableStateOf(existingEvent?.eventName.orEmpty()) }
    var description by remember(existingEvent) { mutableStateOf(existingEvent?.description.orEmpty()) }
    var imageUrl by remember(existingEvent) { mutableStateOf(existingEvent?.imageUrl.orEmpty()) }
    var category by remember(existingEvent) { mutableStateOf(existingEvent?.categoryEnum ?: EventCategory.Conferences) }
    var eventDate by remember(existingEvent) { mutableStateOf(existingEvent?.eventDate?.ifBlank { defaultDate } ?: defaultDate) }
    var startTime by remember(existingEvent) { mutableStateOf(existingEvent?.startTime?.ifBlank { "09:00 AM" } ?: "09:00 AM") }
    var endTime by remember(existingEvent) { mutableStateOf(existingEvent?.endTime?.ifBlank { "05:00 PM" } ?: "05:00 PM") }
    var location by remember(existingEvent) { mutableStateOf(existingEvent?.location.orEmpty()) }
    var organizerName by remember(existingEvent) { mutableStateOf(existingEvent?.organizerName.orEmpty()) }
    var organizerContact by remember(existingEvent) { mutableStateOf(existingEvent?.organizerContact.orEmpty()) }
    var totalSeatsText by remember(existingEvent) { mutableStateOf((existingEvent?.totalSeats ?: 100L).toString()) }
    var availableSeatsText by remember(existingEvent) { mutableStateOf((existingEvent?.availableSeats ?: 100L).toString()) }
    var priceText by remember(existingEvent) { mutableStateOf((existingEvent?.price ?: 0.0).toString()) }
    var registrationDeadline by remember(existingEvent) { mutableStateOf(existingEvent?.registrationDeadline?.ifBlank { defaultDeadline } ?: defaultDeadline) }
    var featured by remember(existingEvent) { mutableStateOf(existingEvent?.featured ?: false) }
    var notifyAllUsers by remember { mutableStateOf(true) }
    var formError by remember { mutableStateOf<String?>(null) }
    var activeDatePicker by remember { mutableStateOf<DatePickerTarget?>(null) }
    var activeTimePicker by remember { mutableStateOf<TimePickerTarget?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                formError = null
                ImagePickerHelper.encodeUriToDataUri(context, uri, maxDimension = 640)
                    .onSuccess { encoded -> imageUrl = encoded }
                    .onFailure { err -> formError = err.message ?: "Failed to process selected image." }
            }
        }
    }

    fun submitWithStatus(targetStatus: EventStatus) {
        val seatsTotal = totalSeatsText.toLongOrNull()
        val seatsAvail = if (isNew) seatsTotal else availableSeatsText.toLongOrNull()
        val priceVal = priceText.toDoubleOrNull()

        when {
            eventName.trim().length < 3 -> formError = "Event name must be at least 3 characters."
            description.trim().isEmpty() -> formError = "Please enter an event description."
            location.trim().length < 2 -> formError = "Please enter a valid location."
            organizerName.trim().length < 2 -> formError = "Please enter the organizer name."
            organizerContact.trim().length < 2 -> formError = "Please enter organizer contact details."
            eventDate.trim().length < 4 || !isValidIsoDate(eventDate.trim()) ->
                formError = "Please select or enter a valid event date (YYYY-MM-DD)."
            registrationDeadline.trim().length < 4 || !isValidIsoDate(registrationDeadline.trim()) ->
                formError = "Please select or enter a valid registration deadline (YYYY-MM-DD)."
            registrationDeadline.trim() > eventDate.trim() ->
                formError = "Registration deadline cannot be after the event date."
            startTime.trim().isEmpty() -> formError = "Please enter a start time."
            endTime.trim().isEmpty() -> formError = "Please enter an end time."
            seatsTotal == null || seatsTotal < 1L -> formError = "Total seats must be at least 1."
            seatsAvail == null || seatsAvail < 0L || seatsAvail > seatsTotal -> formError = "Available seats must be between 0 and $seatsTotal."
            priceVal == null || priceVal < 0.0 -> formError = "Price must be 0 or greater."
            else -> {
                formError = null
                val built = (existingEvent ?: EventItem()).copy(
                    eventName = eventName.trim(),
                    description = description.trim(),
                    imageUrl = imageUrl.trim(),
                    category = category.name,
                    eventDate = eventDate.trim(),
                    startTime = startTime.trim(),
                    endTime = endTime.trim(),
                    location = location.trim(),
                    organizerName = organizerName.trim(),
                    organizerContact = organizerContact.trim(),
                    totalSeats = seatsTotal,
                    availableSeats = seatsAvail,
                    price = priceVal,
                    registrationDeadline = registrationDeadline.trim(),
                    status = targetStatus.name,
                    featured = featured
                )
                onSave(built, isNew, notifyAllUsers && targetStatus == EventStatus.Published)
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Add New Event" else "Edit Event") },
                navigationIcon = {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("event_form_cancel_icon")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                EventCoverImage(
                    imageUrl = imageUrl,
                    contentDescription = "Event cover preview",
                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(18.dp))
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("upload_event_image_button")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Upload Event Image")
                    }
                    if (imageUrl.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { imageUrl = "" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Reset")
                        }
                    }
                }

                if (!imageUrl.startsWith("data:image")) {
                    OutlinedTextField(
                        value = imageUrl,
                        onValueChange = { if (it.length <= 2000) imageUrl = it },
                        label = { Text("Or paste cover image HTTPS URL (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = eventName,
                    onValueChange = { if (it.length <= 120) eventName = it },
                    label = { Text("Event Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("event_name_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 4000) description = it },
                    label = { Text("Event Description *") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("event_description_input")
                )

                Text("Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                LazyRow(
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(EventCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = eventDate,
                        onValueChange = { if (it.length <= 30) eventDate = it },
                        label = { Text("Event Date *") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = { activeDatePicker = DatePickerTarget.EVENT_DATE },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick event date")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("event_date_input")
                    )
                    OutlinedTextField(
                        value = registrationDeadline,
                        onValueChange = { if (it.length <= 30) registrationDeadline = it },
                        label = { Text("Reg. Deadline *") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = { activeDatePicker = DatePickerTarget.DEADLINE },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick registration deadline")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { if (it.length <= 30) startTime = it },
                        label = { Text("Start Time *") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = { activeTimePicker = TimePickerTarget.START_TIME },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = "Pick start time")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { if (it.length <= 30) endTime = it },
                        label = { Text("End Time *") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = { activeTimePicker = TimePickerTarget.END_TIME },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = "Pick end time")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 200) location = it },
                    label = { Text("Event Location *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("event_location_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = organizerName,
                        onValueChange = { if (it.length <= 120) organizerName = it },
                        label = { Text("Organizer Name *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("organizer_name_input")
                    )
                    OutlinedTextField(
                        value = organizerContact,
                        onValueChange = { if (it.length <= 120) organizerContact = it },
                        label = { Text("Organizer Contact *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("organizer_contact_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = totalSeatsText,
                        onValueChange = { input ->
                            val clean = input.filter { it.isDigit() }
                            totalSeatsText = clean
                            if (isNew) availableSeatsText = clean
                        },
                        label = { Text("Total Seats *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    if (!isNew) {
                        OutlinedTextField(
                            value = availableSeatsText,
                            onValueChange = { availableSeatsText = it.filter { c -> c.isDigit() } },
                            label = { Text("Available Seats *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Price (USD, 0=Free)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Feature on Home Screen", style = MaterialTheme.typography.titleSmall)
                        Text("Highlight this event in the Featured carousel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = featured, onCheckedChange = { featured = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notify Users on Publish", style = MaterialTheme.typography.titleSmall)
                        Text("Send an in-app notification when published", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = notifyAllUsers, onCheckedChange = { notifyAllUsers = it })
                }

                if (formError != null) {
                    Text(
                        text = formError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text("Cancel")
                    }
                    OutlinedButton(
                        onClick = { submitWithStatus(EventStatus.Draft) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.2f).height(50.dp).testTag("save_draft_event_button")
                    ) {
                        Text("Save Draft")
                    }
                    Button(
                        onClick = { submitWithStatus(EventStatus.Published) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.4f).height(50.dp).testTag("publish_event_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Publish Event")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (activeDatePicker != null) {
        val target = activeDatePicker!!
        val currentText = if (target == DatePickerTarget.EVENT_DATE) eventDate else registrationDeadline
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = parseIsoDateToUtcMillis(currentText)
        )
        ModalBottomSheet(onDismissRequest = { activeDatePicker = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DatePicker(state = datePickerState)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { activeDatePicker = null },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val millis = datePickerState.selectedDateMillis
                            if (millis != null) {
                                val formatted = formatUtcMillisToIsoDate(millis)
                                if (target == DatePickerTarget.EVENT_DATE) {
                                    eventDate = formatted
                                } else {
                                    registrationDeadline = formatted
                                }
                            }
                            activeDatePicker = null
                        },
                        enabled = datePickerState.selectedDateMillis != null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Apply Date")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (activeTimePicker != null) {
        val target = activeTimePicker!!
        val (initHour, initMinute) = if (target == TimePickerTarget.START_TIME) {
            parseTime12hOr24h(startTime, 9, 0)
        } else {
            parseTime12hOr24h(endTime, 17, 0)
        }
        val timePickerState = rememberTimePickerState(
            initialHour = initHour,
            initialMinute = initMinute,
            is24Hour = false
        )
        ModalBottomSheet(onDismissRequest = { activeTimePicker = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (target == TimePickerTarget.START_TIME) "Select Start Time" else "Select End Time",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TimePicker(state = timePickerState)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { activeTimePicker = null },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val formatted = formatTime12h(timePickerState.hour, timePickerState.minute)
                            if (target == TimePickerTarget.START_TIME) {
                                startTime = formatted
                            } else {
                                endTime = formatted
                            }
                            activeTimePicker = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Apply Time")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
