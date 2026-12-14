package com.example.myapplication.events.properties

annotation class EventForm


/**
 * Identifies the form field associated with a validation error.
 *
 * Used as keys in the validation error map returned by EventForm.
 */
enum class EventField{
    TITLE,
    DESCRIPTION,
    VENUE,
    START,
    END,
    CAPACITY,
    POINTS,
    TARGET_PARTICIPANTS,
    MINIMUM_MINUTES,
    CATEGORY,
    ACTIVITY_TYPE,
    EPF
}

/**
 * Represents raw event form input entered by a user.
 *
 * All values are stored as strings because they originate from
 * form controls before validation and conversion.
 *
 * @property title Event title.
 * @property description Event description.
 * @property venue Event venue.
 * @property start Start date and time entered by the user.
 * @property end End date and time entered by the user.
 * @property sessions Event sessions.
 * @property capacity Maximum participant capacity.
 * @property points SCPD points requested.
 * @property targetParticipants Expected number of participants.
 * @property category Event category.
 * @property activityType Type of activity.
 */
// Input
data class EventFormInput(
    val title: String = "",
    val description: String = "",
    val venue: String = "",
    val start: String = "",
    val end: String = "",
    val sessions: List<EventSession> = emptyList(),
    val capacity: String = "",
    val points: String = "",
    val targetParticipants: String = "",
    val category: String = "",
    val activityType: String = "",
    // Blank means EventRules.DEFAULT_MINIMUM_MINUTES
    val minimumMinutes: String = ""
)

/**
 * Represents validated event data converted from form input.
 *
 * Numeric and date values have been parsed into their final types
 * and are ready to be saved as an Event.
 *
 * @property title Event title.
 * @property description Event description.
 * @property venue Event venue.
 * @property startTime Event start time in milliseconds.
 * @property endTime Event end time in milliseconds.
 * @property capacity Maximum participant capacity.
 * @property pointsRequested SCPD points requested.
 * @property sessions Event sessions.
 * @property targetParticipants Expected number of participants.
 * @property category Event category.
 * @property activityType Type of activity.
 */
// Output
data class NewEvent(
    val title: String,
    val description: String,
    val venue: String,
    val startTime: Long,
    val endTime: Long,
    val capacity: Int,
    val pointsRequested: Int,
    val sessions: List<EventSession> = emptyList(),
    val targetParticipants: Int = 0,
    val category: String = "",
    val activityType: String = "",
    val minimumMinutes: Int = EventRules.DEFAULT_MINIMUM_MINUTES
)

/**
 * Represents the result of processing an event form.
 *
 * @property errors Validation errors indexed by form field.
 * @property event Parsed event data.
 */
data class EventFormResult(
    val errors: Map<EventField, String>,
    val event: NewEvent
)

