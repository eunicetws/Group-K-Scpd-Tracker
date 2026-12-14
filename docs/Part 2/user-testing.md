# 4. Testing and Validation

## 4.1 User Testing and Feedback

The s-**CPD** Tracker was evaluated by six participants, consisting of three individuals with no prior experience using the university's s-**CPD** system and three existing s-**CPD** users. This allowed the application to be assessed from the perspectives of both first-time users and individuals familiar with the current process.

Each testing session followed the same procedure to maintain consistency.

### 4.1.1 Testing Procedure

1. **Preparation:** The application was launched using either the Pixel 2 emulator or a test device. Each participant used the same test account, which provided access to both student and committee interfaces.

2. **Introduction:** Participants were encouraged to think aloud while navigating the application independently. Assistance was only provided when a participant encountered difficulty completing a task.

3. **Student Tasks:** Using the student interface, participants were asked to:
    - Find an event on the Discover page and open its details.
    - Search for a club and view its information page.
    - Register for an event and subsequently cancel the registration.
    - Locate their registered event on the personal calendar.
    - Check in to an event by scanning a QR code and completing fingerprint verification.
    - View their profile and attendance history.

4. **Committee Tasks:** After switching to the committee interface through the Profile page, participants were asked to:
    - Create an event and save it as a draft.
    - Submit the draft for approval.
    - Open an ongoing approved event and display its check-in QR code.
    - Access and review the club statistics dashboard.

5. **Feedback Collection:** Following task completion, participants were asked to provide feedback on the application's usability, functionality and overall experience. Existing s-**CPD** users were additionally asked to compare the application with the university's current process.

### 4.1.2 Testing Results

The following table summarises the participants' backgrounds, positive feedback and suggested improvements.

| Tester | Background | Positive Feedback | Suggested Improvements |
|---|---|---|---|
| T1 | Non-s-CPD user | Found the application easy to navigate. The personal calendar made it convenient to keep track of registered events. | The search bar remains visible on the committee Events page under the Draft, Pending Approval and Approved tabs, despite not functioning in those sections. It should either be removed or made functional. |
| T2 | Non-s-CPD user | Found the search and filtering functions useful for discovering clubs and events. Also enjoyed exploring the committee statistics page. | Provide clearer confirmation after registering for or cancelling an event, as the current interface offers limited visual feedback. |
| T3 | Non-s-CPD user | Found the interface intuitive, simple and easy to use, with little difficulty navigating the application. | Improve the responsiveness of the main page by adding visual feedback when buttons are pressed, such as temporarily darkening them. |
| T4 | Existing s-CPD user | Found having event discovery, registration and a personal calendar in one application more convenient for managing s-CPD activities. | Provide a clearer overview of upcoming registered events and reminders before events begin. |
| T5 | Existing s-CPD user | Appreciated having a single platform for tracking co-curricular activities and participation records. | Provide a breakdown of s-CPD points earned from individual events and a progress indicator showing the remaining points required. |
| T6 | Existing s-CPD user | Found the application easy to use and visually appealing, with event registration being easier than the current process. | Make it clearer that event details are displayed below the calendar grid. Improve the arrangement of pie chart labels on the Event Statistics page. |

### 4.1.3 Discussion of Results

The testing results indicate that the s-**CPD** Tracker provides an accessible and generally intuitive user experience for both new and existing s-**CPD** users. Participants were able to explore the application's main functionalities and identify several areas where the interface could be improved.

**Usability:** The three participants without prior s-**CPD** experience found the application easy to navigate. This suggests that the interface is reasonably intuitive for first-time users without requiring extensive guidance.

**Convenience and User Experience:** Existing s-**CPD** users highlighted the convenience of combining event discovery, registration, calendar management and participation tracking within one application. This supports the project's objective of centralising co-curricular activity management.

**Interaction Feedback:** One recurring area for improvement was the lack of visual confirmation following certain actions. Participants T2 and T3 suggested clearer registration and cancellation confirmations, as well as visual feedback when buttons are pressed. Although the actions could be completed, additional feedback would help users understand whether their interactions were successful.

**Interface and Layout:** Participants also identified several interface-related issues. These included the unnecessary search bar on certain committee event tabs (T1), the placement of event details below the calendar grid (T6) and the presentation of pie chart labels on the statistics page (T6). While these issues did not prevent task completion, addressing them could improve overall usability.

**Points Tracking:** Participant T5 requested a more detailed breakdown of points earned from individual events and an indication of remaining points. This highlights an opportunity to improve the visibility of student progress and is relevant to the project's points-tracking objectives.

Overall, the feedback suggests that the application provides a useful foundation for managing co-curricular activities, while also identifying specific improvements that could make the experience clearer and more responsive.

### 4.1.4 Future Improvements

No application changes were made as a direct result of this user evaluation. However, the feedback provides several recommendations for future development.

| Area | Recommended Improvement | Feedback Source |
|---|---|---|
| Interaction Feedback | Display confirmation messages after successful event registration and cancellation. Add visual pressed states to interactive buttons. | T2, T3 |
| Committee Events | Remove the unused search bar from the Draft, Pending Approval and Approved tabs, or implement its search functionality. | T1 |
| Calendar Layout | Improve the visibility of event details displayed below the calendar grid. | T6 |
| Event Statistics | Improve the arrangement and readability of pie chart labels. | T6 |
| Upcoming Events | Provide a clearer overview of upcoming registered events. Make existing event reminders more visible. | T4 |
| Points Tracking | Display a breakdown of points earned from individual events and a progress indicator for remaining points. | T5 |

The application already supports event reminders at 30 minutes before an event and at its scheduled start time. Future improvements could focus on making these reminders more noticeable to users.

In addition to the usability improvements identified during testing, certain functionalities from the original project scope remain incomplete.

**Point History (**S12**):** The application does not yet provide a detailed history explaining why previously awarded s-**CPD** points may have been removed. Implementing this functionality would improve transparency and allow students to better understand changes to their accumulated points.

## 4.2 Limitations of Testing

Although the evaluation provided useful insights into the application's usability, several limitations should be considered when interpreting the results.

1. **Limited Participant Sample:** The evaluation involved only six participants. Therefore, the findings may not fully represent the experiences and expectations of the wider university student population.

2. **Subjective Feedback:** Feedback was collected through general comments and observations rather than a standardised usability questionnaire, such as the System Usability Scale (**SUS**). Consequently, the results are primarily qualitative and cannot be directly compared with standardised usability scores from other applications.

3. **Limited Attendance Testing:** QR attendance scanning and fingerprint verification were evaluated on a small scale. The system has not yet been extensively tested during large events with many simultaneous attendance scans. Its performance and reliability under higher usage conditions therefore remain to be evaluated.

Overall, further testing involving a larger and more diverse group of participants, standardised usability assessments and realistic event conditions would provide a more comprehensive evaluation of the s-**CPD** Tracker.
