# **Technical Design and Implementation**

The s-CPD Tracker was developed using Kotlin and Jetpack Compose, with Firebase serving as the backend. MainActivity initialises the required services and checks the user's login session when the application launches.

### **System components**

The system follows a client-server architecture in which students, committee members and administrators interact with Firebase through the Android application. The client displays the user interface, performs local validation and securely stores essential information for offline access.

Firebase was selected because its integrated backend services reduce development complexity, allowing the team to focus on implementing the application's core functionality. Table below summarises the Firebase services used.

| Firebase Service | Why it was used |
| ----- | ----- |
| Firebase Authentication | Authenticates users and securely manages their login credentials.  |
| Cloud Firestore transactions | Ensures related database operations, such as event registration and capacity updates, are completed atomically.  |
| Cloud Firestore snapshot listeners | Automatically updates the user interface when changes occur in the database.  |
| Cloud Firestore batches | Saves related event records and file references in a single atomic operation.  |
| Cloud Storage | Stores larger files, such as event posters, while Firestore maintains their references.  |
| Cloud Functions | Performs server-side validation for sessions, committee permissions and attendance records.  |
| Scheduled Cloud Function | Deletes old QR secrets every day without anyone running it |
| Firebase Hosting | Hosts `web/index.html` to show the  event's rotating QR code on a laptop when it is connected to a projector. |
| Firebase Console | Used to manage backend data, configure user roles, maintain Firestore security rules and monitor application data during development and testing.  |

### **Application structure**

Each feature has its own package with Manager objects, which handle data, and a `properties` folder holding its data classes and Rules objects. The interfaces are kept separately under `ui`, grouped by feature and by role, for example `ui/events/student`. The server code lives in `functions`, split into `index.js` for sessions and `attendance.js` for attendance. 

| Packages | Responsibility |
| ----- | ----- |
| `login` | Authentication, account management, session management and network connectivity checks.  |
| `events` | Event creation, editing, submission, approval, rejection, cancellation, attachments, registration, participant management and statistics.  |
| `attendance` | Rotating QR codes, device signing keys, attendance validation, offline scan queues and attendance history. |
| `offline` | Securely caching user profiles and upcoming events for offline access. |
| `clubs` | Clubs, memberships (member and committee), presidency, club statistics |
| `courses` | Schools and courses used by the admin pages and the profile |
| `notifications` | In-app notifications, phone notifications and scheduled event reminders |
| `calendar` | Determines which events occur on each calendar date.  |
| `user` | Profile details and the View As (Student or Committee) switch |
| `ui` | Jetpack Compose pages grouped by feature and user role, including student, committee and administrator interfaces. |
| `functions/index.js` | Cloud Functions that create, check, rotate and end sessions |
| `functions/attendance.js` | Cloud Functions that send QR codes, make laptop links, register phones, check and record scans, and delete old QR secrets |
| `web/index.html` | The laptop page that shows the rotating QR, served by Firebase Hosting |

**Application Architecture (MVVM)**

**Model.** The s-CPD application was designed using the Model-View-ViewModel (MVVM) architecture to separate the user interface, application state and business logic. The Model consists of data classes such as `Event`, `Club`, `Membership` and `Participants`, while ViewModels manage the state and operations of more complex screens. For example, `CreateEventViewModel` manages the Create Event form, including its input fields, validation errors, attachments and submission status. In simpler pages, the state is managed directly within Composable functions using `remember` to avoid unnecessary complexity.

| Application Architecture (MVVM) | Description | Examples |
| ----- | ----- | ----- |
| UI (View) | Contains Jetpack Compose screens and reusable components. Displays application state and can be previewed and tested independently using sample data. | `DiscoverPage CreateEventPage AdminApprovalScreen`  |
| ViewModel | Manages screen state and UI-related logic while preserving relevant data during configuration changes.  | `CreateEventViewModel CalendarViewModel AdminApprovalViewModel`  |
| Rules (logic) | Contains independent business logic, including input validation, event status transitions and statistical calculations, supporting maintainability and unit testing.  | `EventRules AttendanceToken ClubStatistics EventReview`  |
| Managers (data) | Handles data access and storage operations involving Firebase and local device storage.  | `EventManager SessionApi ScanQueue OfflineCache AdminEventManager`  |

<img width="1344" height="756" alt="1 (2)" src="https://github.com/user-attachments/assets/a1225094-3b34-4c34-89f6-5d18378f8803" />

Figure  : System Architecture of the s-CPD Tracker

**Security.** Important operations are verified by Firebase Cloud Functions because client-side checks can potentially be bypassed. For example, createSession verifies committee membership, while submitAttendance validates device signatures and attendance codes. Firestore security rules provide additional access control over database operations.

**Offline.** OfflineCache stores encrypted copies of user profiles and upcoming events, allowing essential information to remain accessible without internet connectivity. CodeStore stores attendance codes locally, while ScanQueue temporarily stores offline attendance records. WorkManager automatically submits these records when connectivity is restored.

**Navigation.** Role-based navigation provides students, committee members and administrators with interfaces relevant to their responsibilities. OpenPage maintains navigation history within tabs, allowing users to return to previous screens. Administrators have a dedicated interface for reviewing event requests.

**Reusable UI components and Helper Functions.** Common elements such as headers, search bars, pop-ups, the loading animation, the navigation bars and the app's colours are implemented once and reused to keep the interface consistent. Shared helpers such as 

**Filter,** which provides the sort and search functions, follow the same approach. Any changes made to one component or helper would be applied everywhere it is used.

### **Major components**

The four core features, which address requirements R1, R2, R3, R4 and R6, are described below. The remaining features are summarised in Table 6\.

**Login and sessions (R6).** Firebase Authentication verifies users' email addresses and passwords before granting access to the application. The login interface provides two options: Student/Committee and Admin, allowing administrative functionality to remain separate from standard user functionality.

For student and committee sessions, the createSession Cloud Function verifies the selected role and, where applicable, checks the user's committee membership and whether the club is active. Committee members can switch between student and committee interfaces using the View As feature without requiring separate accounts.

Administrators are authenticated through Firebase Authentication, with their assigned role checked against their user record in Firestore before access to the administrator dashboard is granted. This provides a dedicated interface for reviewing and managing event approval requests.

For sessions managed by the Cloud Functions, the server stores only a SHA-256 hash of the session ID to reduce the risk of unauthorised access if the database is compromised. The device stores the session ID securely using an AES-256-GCM key held in the Android Keystore. Session IDs are rotated every seven days and expire after 60 days of inactivity. Offline session support allows users to remain logged in when the server is temporarily unavailable.

**Events and approval (R1).** Committee members create events through CreateEventPage, with CreateEventViewModel managing form inputs and validation. EventRules determines the required fields and permitted actions for each event status.

Drafts require fewer validation checks, while submission requires all mandatory information and an Event Proposal Form. Posters are compressed and uploaded to Cloud Storage, with related records saved through Firestore batches.

Submitted events become pending and appear in the administrator dashboard. AdminApprovalViewModel manages the interface state, while AdminEventManager retrieves and updates event records. Administrators can approve or reject requests and provide rejection reasons. Reviewed events are removed from the pending list.

**Sign-up and capacity (R2).** Signing up runs a Firestore transaction that checks if the event exists, is not full and has not ended, then saves the sign-up and adds 1 to the event's booked count in the same step. If two students take the last place at the same moment, Firestore reruns one transaction, which then finds the event full. The sign-up's document ID combines the event and user IDs, so a student cannot sign up twice. Cancelling reverses both changes, and signing up also schedules the event's reminders.

<img width="864" height="1152" alt="2" src="https://github.com/user-attachments/assets/6448a7e1-c443-4ef1-b2bf-33cbca72952b" />

Figure  : Event Registration and Capacity Validation Activity Diagram

**Attendance (R3, R4).** Attendance is the feature most open to cheating, and it must also work without signal. The committee's Attendance tab shows a QR code that changes every 7 seconds, with separate codes for check-in and check-out. Each code is an HMAC-SHA256 of the event, the purpose and the 7-second time slot, made from a secret that never leaves the server. CodeStore saves the event's codes on the committee phone, so without signal the phone shows the 6-character typed code instead of the QR.

On the student's phone, DeviceKey creates a signing key in the Android Keystore that only works after a fingerprint and cannot be copied off the phone, and a new phone must wait 24 hours before recording attendance, so an account cannot simply be moved to a friend's phone. 

After scanning, the phone signs the record together with a random number (nonce) and its timing, then sends it to the submitAttendance Cloud Function, or keeps it encrypted in ScanQueue until WorkManager can send it (Figure 4).

The server checks that the signature matches the student's registered phone, that the code belongs to that time slot, and that attendance is open, from 1 hour before the event starts to 24 hours after it ends. It then records the check-in or check-out in a transaction and saves the nonce, so the same scan is never counted twice. A photo of the QR scanned later is rejected, while scans made offline are still accepted but flagged for the committee to review.

<img width="1344" height="756" alt="3" src="https://github.com/user-attachments/assets/a28926e1-37fd-40b3-9d20-2a28c998226e" />

Figure  : User Authentication and Session Validation Sequence Diagram

**Entry point and offline support (R4).** MainActivity is the only activity, and it extends FragmentActivity because Android's fingerprint prompt is built on fragments. On start-up, it opens the encrypted stores, asks WorkManager to send any unsent scans, then chooses the first screen (Figure 5). With signal, the validateSession Cloud Function checks the saved session; without signal, the saved role is used straight away so users are not kept waiting. While online, OfflineCache saves an encrypted copy of the user's profile and upcoming events, which OfflinePage shows when the connection is lost.

**Other features**

| Feature | How it works |
| ----- | ----- |
| Clubs and memberships | Each role in a club is its own document, so one person can be both member and committee. Only the president can change members and positions, and a removed member cannot rejoin until the following year when clubs are taking sign ups again. |
| Calendar | Displays students' registered events and clubs' approved events in a monthly calendar. Firestore snapshot listeners keep event information updated, while CalendarRules handles multi-day events and colour-coded club identification. This helps users organise their schedules and plan their participation.  |
| Statistics | ClubStatistics and EventStatistics calculate totals, averages, event performance and pie chart data using information already loaded by the application. These statistics provide insights into student engagement and event popularity without requiring additional database requests.  |
