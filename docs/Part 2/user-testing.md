# 5. User Testing

## 5.1 User Testing and Feedback

The s-**CPD** Tracker was evaluated by six participants: three with no prior experience using the university's s-**CPD** system and three existing users. This allowed the application to be assessed by both first-time users and individuals familiar with the current process.

### 5.1.1 Testing Procedure

Each participant used the application on a Pixel 2 emulator or test device, with a test account providing access to both student and committee interfaces. Participants were encouraged to think aloud while completing tasks independently, with assistance provided only when necessary.

The testing covered the following tasks:

- **Student:** Discover and search for events and clubs, register and cancel an event, locate registrations in the calendar, scan an attendance QR code with fingerprint verification, and view profile and attendance history.
- **Committee:** Create and submit an event for approval, display an approved event's check-in QR code, and view club statistics.

After completing the tasks, participants provided feedback on usability and functionality. Existing s-**CPD** users were also asked to compare the application with the current process.

### 5.1.2 Testing Results

| Tester | Background | Positive Feedback | Suggested Improvements |
|---|---|---|---|
| T1 | Non-s-CPD user | Found the application easy to navigate. The personal calendar made it convenient to keep track of registered events. | The search bar remains visible on the committee Events page under the Draft, Pending Approval and Approved tabs, despite not functioning in those sections. It should either be removed or made functional. |
| T2 | Non-s-CPD user | Found the search and filtering functions useful for discovering clubs and events. Also enjoyed exploring the committee statistics page. | Provide clearer confirmation after registering for or cancelling an event, as the current interface offers limited visual feedback. |
| T3 | Non-s-CPD user | Found the interface intuitive, simple and easy to use, with little difficulty navigating the application. | Improve the responsiveness of the main page by adding visual feedback when buttons are pressed, such as temporarily darkening them. |
| T4 | Existing s-CPD user | Found having event discovery, registration and a personal calendar in one application more convenient for managing s-CPD activities. | Provide a clearer overview of upcoming registered events and reminders before events begin. |
| T5 | Existing s-CPD user | Appreciated having a single platform for tracking co-curricular activities and participation records. | Provide a breakdown of s-CPD points earned from individual events and a progress indicator showing the remaining points required. |
| T6 | Existing s-CPD user | Found the application easy to use and visually appealing, with event registration being easier than the current process. | Make it clearer that event details are displayed below the calendar grid. Improve the arrangement of pie chart labels on the Event Statistics page. |

### 5.1.3 Discussion and Future Improvements

| Area | Recommended Improvement | Feedback Source |
|---|---|---|
| Interaction Feedback | Display confirmation messages after successful event registration and cancellation. Add visual pressed states to interactive buttons. | T2, T3 |
| Committee Events | Remove the unused search bar from the Draft, Pending Approval and Approved tabs, or implement its search functionality. | T1 |
| Calendar Layout | Improve the visibility of event details displayed below the calendar grid. | T6 |
| Event Statistics | Improve the arrangement and readability of pie chart labels. | T6 |
| Upcoming Events | Provide a clearer overview of upcoming registered events. Make existing event reminders more visible. | T4 |
| Points Tracking | Display a breakdown of points earned from individual events and a progress indicator for remaining points. | T5 |

Overall, participants found the application accessible and easy to navigate. New users experienced little difficulty completing tasks, while existing users appreciated having event discovery, registration and participation tracking in one platform.

The main improvements identified concerned interaction feedback and interface clarity. T2 and T3 requested clearer confirmations and button feedback, while T1 and T6 identified minor layout issues. T5 also highlighted the need for more detailed s-**CPD** points tracking.

No changes were made following this evaluation. The feedback will guide future development, including:

- Adding registration and cancellation confirmations and button pressed states.
- Removing or implementing the unused committee search bar.
- Improving calendar event visibility and statistics chart labels.
- Making upcoming events and existing reminders more noticeable.
- Providing individual event point breakdowns and progress tracking.

Additionally, **Point History (**S12**)** remains incomplete, as the application does not provide a detailed explanation of why previously awarded points may have been removed.

## 5.2 Limitations of Testing

The evaluation had several limitations:

1. **Small sample size:** Only six participants were involved, so the findings may not represent the wider student population.
2. **Subjective feedback:** General comments were collected instead of using a standardised questionnaire such as the System Usability Scale (**SUS**).
3. **Limited attendance testing:** QR scanning and fingerprint verification were tested on a small scale. Performance during large events with many simultaneous scans remains unverified.

Further testing with more participants, standardised usability assessments and realistic event conditions would provide a more comprehensive evaluation of the s-**CPD** Tracker.
