# s-CPD: Student Co-Curricular Points and Development System

## Project Overview

The s-CPD system is an Android mobile application designed to simplify the management of student co-curricular activities, event bookings, attendance, and points. The system aims to support students, club committee members, and administrators through reliable activity management, secure attendance verification, and accurate points tracking.

## Project Proposal

The main proposal outlines the project's introduction, aims and objectives, and conclusion, with links to the detailed requirements, system architecture, and design sections.

[Read the Project Proposal](docs/Proposal.md)      

## Project Report

The project report documents the completed application, including the delivered requirements, technical design and implementation, user testing and feedback, challenges encountered during development, and overall conclusions.

[Read the Project Report](docs/Report.md)

## Main Features

### Student
- Discover and register for upcoming events.
- Search for clubs and events.
- View registered events through a personal calendar.
- Record attendance using QR codes and fingerprint authentication.
- View attendance history and profile information.

### Committee
- Create, edit and submit events for approval.
- Manage event registrations and attendance.
- Display rotating QR codes for event check-in and check-out.
- View club and event statistics.
- Switch between student and committee interfaces.

### Administrator
- Access a dedicated administrator interface.
- Review pending event submissions.
- Approve or reject event requests.
- Manage administrative information.

### Additional Features
- Interactive calendar for tracking upcoming events.
- Event and club statistics showing participation and event popularity.
- Offline storage and synchronisation of attendance records.
- Event reminders and notifications.

## Requirements

Before building the application, ensure the following are installed or available:

- Android Studio with Android SDK support and compatibility with Android Gradle Plugin 9.4.0.
- A compatible Gradle JDK configured through Android Studio (the project's Java source and target compatibility is Java 11, which is not necessarily the required Gradle runtime JDK).
- Android SDK Platform 37.
- An Android emulator or physical Android device running Android 7.0 (API 24) or later.
- An internet connection for Firebase authentication and online functionality.
- Access to the project's configured Firebase backend.

A device with fingerprint authentication and camera support is recommended for testing the attendance features.

## How to Build and Run

### Step 1: Clone the Repository

Clone the project using Git:

```bash
git clone https://github.com/eunicetws/Group-K-Scpd-Tracker.git
```

Open the project folder and switch to the required branch if necessary:

```bash
cd Group-K-Scpd-Tracker
git checkout Part2-Report
```

If the final submission has been merged into `main`, use that branch instead.

### Step 2: Open the Project in Android Studio

1. Launch Android Studio.
2. Select **Open**.
3. Select the cloned `Group-K-Scpd-Tracker` folder.
4. Allow Android Studio to load the project and synchronise Gradle dependencies.

The project includes a Gradle wrapper, so Gradle does not need to be installed separately.

### Step 3: Configure Firebase

The application uses Firebase for authentication, database operations and backend functionality.

The Android module expects a Firebase configuration file at:

```text
app/google-services.json
```

This file is included in the `Part2-Report` branch. Use the configured Firebase project to access the application's backend services.

If using a different Firebase project, replace the configuration with the appropriate `google-services.json` file and ensure the required Firebase services, backend functions, security rules and application data are configured.

### Step 4: Set Up an Android Device

You can run the application using an Android emulator or a physical Android device.

**Using an emulator:**

1. Open **Device Manager** in Android Studio.
2. Create an Android Virtual Device.
3. Select a compatible Android system image.
4. Start the emulator.

**Using a physical device:**

1. Enable Developer Options and USB Debugging.
2. Connect the device to your computer.
3. Allow USB debugging when prompted.
4. Select the device in Android Studio.

### Step 5: Build the Application

Use Android Studio's **Build** menu to build the project, or use the Gradle wrapper from the project directory.

Windows:

```powershell
.\gradlew.bat assembleDebug
```

macOS/Linux:

```bash
./gradlew assembleDebug
```

After a successful build, the debug APK can be found at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Step 6: Run the Application

1. Select the `app` run configuration.
2. Choose the connected device or emulator.
3. Click **Run**.
4. Once installed, open the s-CPD Tracker application.

The login interface provides separate options for **Student/Committee** and **Admin**.

Use an account configured with the appropriate role to access the corresponding interface.

## Testing

The project supports unit tests and Android instrumented tests.

### Unit Tests

Run the local unit tests using:

```powershell
.\gradlew.bat testDebugUnitTest
```

### Android Instrumented Tests

With an emulator or physical device connected, run:

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

On macOS/Linux, use `./gradlew` instead of `.\gradlew.bat` for these commands.

Tests can also be executed directly through Android Studio.

The application was additionally evaluated through manual integration testing and usability testing involving six participants.

## Important Notes

- The application requires Firebase access for authentication and online features.
- Attendance scanning requires camera access.
- Fingerprint verification requires compatible biometric hardware or emulator support.
- Some information and attendance records can be stored locally when offline and synchronised when connectivity is restored.
- User roles determine which application functions are accessible.
- Automatic s-CPD point allocation is not fully implemented in the current version.
- Test accounts and the configured Firebase backend are required to demonstrate role-specific functionality. Obtain test credentials through the group's approved submission method.


## Group Members

| Name                  | Student ID | GitHub Username    |
|-----------------------|------------|--------------------|
| Wei Sin Tan           | 20619586   | eunicetws          |
| Tian Cheng Song       | 20595032   | bernut420          |
| Rebecca Anita Pereira | 20619091   | Rebecca-Nottingham |
| Sean Chew Jiet Lun    | 20505065   | schew0407          |
