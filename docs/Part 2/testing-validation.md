**Testing and Validation**

To ensure consistency throughout development, the team followed a common testing and validation workflow across the different application components. Each feature was developed and tested individually before being integrated into the main application. A combination of unit testing, integration testing and user interface testing was used to evaluate the application's functionality, reliability and usability.

**Unit Testing**

Unit testing was used to evaluate individual components of the application independently. By separating business logic from the user interface and database operations, developers were able to test specific functions without requiring the entire application to run.

These tests focused on areas such as event input validation, event status transitions, statistical calculations and ViewModel behaviour. Both valid and invalid scenarios were considered to evaluate how the application responds to expected inputs and potential errors.

For the administrator functionality, unit tests were developed for EventReview and AdminApprovalViewModel to evaluate event review logic, approval and rejection operations, and the handling of application state. This helped identify potential issues within individual components before they were integrated into the main application.

**Integration Testing**

Integration testing focused on evaluating how different application components interact with one another and with Firebase services. Unlike unit testing, which evaluates individual functions, integration testing considers complete workflows involving multiple components.

The event approval process was one of the main workflows evaluated. This involved a committee member creating and submitting an event, an administrator reviewing the request, and the updated event status being reflected in Firestore and the relevant application interfaces.

Other workflows included user authentication, role switching, event registration and attendance management. These workflows were selected to evaluate whether information was transferred correctly between the user interface, application logic and backend services.

Following integration, features were tested again to identify potential errors introduced by changes made to other components.

**User Interface Testing**

Android instrumented tests and manual UI testing were used to evaluate application behaviour within the Android environment. These tests focused on user interactions such as button presses, navigation, form submissions, input validation and the display of application states.

Manual UI testing was particularly useful for evaluating the different interfaces available to students, committee members and administrators. The testing process considered whether users could navigate between pages, understand the information displayed and complete their intended tasks.

## Additional attention was given to the consistency of reusable interface components, including navigation bars, buttons, error messages and loading indicators. This was intended to provide a consistent user experience throughout the application.

### **Admin Event Approval Validation**

## The administrator functionality followed the same testing and validation workflow as the other application components.

## The approval workflow was evaluated by submitting an event through the committee interface and reviewing it through the administrator dashboard. The expected outcome was that approving or rejecting an event would update its status in Firestore and remove it from the pending approval list. Rejection reasons were also included in the validation process to evaluate whether feedback could be recorded for the organising committee.

## Role-based navigation was considered during testing to evaluate whether administrative functionality remained separate from the standard student and committee interfaces.

## Together, these testing strategies provided a structured approach to identifying functional errors, evaluating interactions between components and improving the overall reliability of the application.

## **User Testing and Feedback**

## In addition to technical testing, user validation was conducted to assess the application's usability and practicality from the perspective of its intended users.

## The s-CPD Tracker was evaluated by six participants: three with no prior experience using the university's s-CPD system and three existing users. This allowed the application to be assessed by both first-time users and individuals familiar with the current process.

## **Testing Procedure**

## Each participant used the application on a Pixel 2 emulator or test device, with a test account providing access to both student and committee interfaces. Participants were encouraged to think aloud while completing tasks independently, with assistance provided only when necessary.

The testing covered the following tasks:

* **Student:** Discover and search for events and clubs, register and cancel an event, locate registrations in the calendar, scan an attendance QR code with fingerprint verification, and view profile and attendance history.  
* **Committee:** Create and submit an event for approval, display an approved event's check-in QR code, and view club statistics.

After completing the tasks, participants provided feedback on usability and functionality. Existing s-CPD users were also asked to compare the application with the current process.

After completing the tasks, participants provided feedback on usability and functionality. Existing s-CPD users were also asked to compare the application with the current process.

### **User Testing Results**

| Tester | Background | Positive Feedback | Suggested Improvements |
| ----- | ----- | ----- | ----- |
| T1 | Non-s-CPD user | Found the application easy to navigate and the personal calendar convenient for tracking registered events. | Remove or implement the non-functional search bar under the Draft, Pending Approval and Approved tabs. |
| T2 | Non-s-CPD user | Found the search and filtering functions useful and enjoyed exploring committee statistics. | Provide clearer confirmation after registering for or cancelling an event. |
| T3 | Non-s-CPD user | Found the interface intuitive, simple and easy to navigate. | Provide visual feedback when buttons are pressed. |
| T4 | Existing s-CPD user | Appreciated having event discovery, registration and a personal calendar in one application. | Provide a clearer overview of upcoming registered events and reminders. |
| T5 | Existing s-CPD user | Appreciated having a single platform for tracking co-curricular activities and participation records. | Provide individual event point breakdowns and a progress indicator for remaining points. |
| T6 | Existing s-CPD user | Found the application visually appealing and event registration easier than the current process. | Improve the visibility of event details below the calendar and the arrangement of statistics chart labels. |

## 

## 

## **Future Improvements**

No changes were made following the user evaluation. However, the feedback identified several areas for future development.

| Area | Recommended Improvement | Feedback Source |
| ----- | ----- | ----- |
| Interaction Feedback | Add registration and cancellation confirmations and visual button pressed states. | T2, T3 |
| Committee Events | Remove or implement the unused committee search bar. | T1 |
| Calendar Layout | Improve the visibility of event details below the calendar grid. | T6 |
| Event Statistics | Improve the arrangement and readability of pie chart labels. | T6 |
| Upcoming Events | Provide a clearer overview of upcoming events and make existing reminders more noticeable. | T4 |
| Points Tracking | Display individual event point breakdowns and a progress indicator. | T5 |

Additionally, Point History (S12) remains incomplete, as the application does not provide a detailed explanation of why previously awarded points may have been removed.

## **Limitations of Testing**

Further testing with more participants, standardised usability assessments and realistic event conditions would provide a more comprehensive evaluation of the s-CPD Tracker.

Overall, combining technical testing with user validation provided a structured approach to evaluating functional correctness and usability while identifying areas for future improvement.

