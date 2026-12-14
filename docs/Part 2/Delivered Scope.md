## Delivered Scope

The sCPD Tracker is an Android application developed using Kotlin and Jetpack Compose. It uses Firebase Authentication for user sign-in and Cloud Firestore as a shared database. The application provides separate student and committee interfaces, allowing students to discover clubs and events, register for activities and track their sCPD progress, while committee members can manage club information, events and participation statistics.

| ID | Requirement | Status | What the app delivers |
|---|---|---|---|
| R1 | Approval Workflow | Partially Delivered | Committee members can create and manage events, which are organised into Drafts, Pending Approval and Approved categories. Event information includes posters, dates, venues, prices and sCPD points. A complete administrator approval and rejection workflow remains to be verified. |
| R2 | Marketplace and Booking | Delivered | Students can browse popular, new and ongoing events, search and filter clubs and events, view event details and join clubs. Event registrations are reflected in the student's profile and personal calendar. Event capacity checking is also implemented. |
| R3 | Secure and Reliable Attendance | Delivered | The attendance page provides QR-code scanning and manual code entry options. Fingerprint verification is required before attendance can be recorded, providing an additional layer of authentication. |
| R4 | Online and Offline | Delivered | The application supports offline attendance recording through locally stored attendance scans. Pending records can be synchronised with Firebase when an internet connection becomes available again. |
| R5 | Points and Progress | Partially Delivered | The student profile displays the user's accumulated sCPD points and total number of events joined. These values are retrieved from the user's Firestore record. However, automatic updating and awarding of sCPD points following successful event attendance has not yet been fully implemented. |
| R6 | Roles and Access | Partially Delivered | Firebase Authentication manages user sign-in, while Firestore Security Rules enforce access restrictions for different operations. The application distinguishes students, committee members and administrators through role and membership checks. Administrators are permitted to approve or reject pending events, while committee members can manage their respective club events. However, some database collections currently allow all authenticated users to perform read and write operations, requiring further refinement of access permissions. |

## Additional Features (Our Own Features)

Besides the six main requirements, the team implemented several additional features to improve the application's functionality and user experience.

- **Clubs and Societies Directory:** Provides a searchable directory of clubs and societies, displaying their logos and names. Students can access individual club pages to view descriptions, join clubs and explore upcoming and previous events.
- **Personal Event Calendar:** Allows students to view their registered events through a calendar interface. Events are displayed on their respective dates, with month and year selection and a detailed event card showing information such as the poster, date, time and venue.
- **Event Discovery Homepage:** Provides students with different event categories, including Ongoing Events, Popular Events, Your Club's Events and New Events. This helps students discover activities based on their interests and club memberships.
- **Committee Management:** Allows committee members to view committee and club member lists, search for individuals using their names or student IDs, add members and edit committee member information.
- **Club Statistics Dashboard:** Provides committees with an overview of club performance, including total events, average event participation, member and non-member participation percentages, event-type distributions and yearly statistics.
- **Club Profile Management:** Allows committee members to view and edit club information, including the club logo, name and description, while displaying upcoming and previous events.
- **Attendance Interface:** Provides QR-code scanning and manual attendance code entry, together with fingerprint verification to support attendance authentication.
- **Consistent Navigation:** A shared header and bottom navigation bar provide consistent access to the application's main sections, including events, calendar, attendance, clubs and profile.

## Not Yet Delivered

Although the application implements most of its intended functionality, several areas remain incomplete or require further improvement:

- **Complete Approval Workflow:** The event management interface displays Drafts, Pending Approval and Approved categories, but a complete administrator review process, including approval and rejection actions, requires further verification.
- **Automatic sCPD Point Allocation:** The profile displays total sCPD points and events joined, but automatic point allocation following successful attendance requires further verification.

**From the proposal:**

- **S11 – Minimum duration:** Enforce a 20-minute minimum stay before awarding points.
- **S12 – Point history:** Show why previously awarded points were removed.
- **A2 – Point invalidation:** Administrators should be able to invalidate attendance and remove unearned points.
- **A4 – Suspicious attendance:** Flag suspicious attendance patterns for administrator review.
