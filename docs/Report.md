# s-CPD Tracker: Project Report

## 1. Introduction

The Student Co-Curricular Points and Development (s-CPD) scheme at the University of Nottingham Malaysia encourages students to participate in activities beyond their academic studies, providing opportunities to develop leadership, teamwork, communication and professional skills. However, managing co-curricular activities can be challenging for both students and event organisers. Students may experience difficulties discovering upcoming events, keeping track of their registrations and monitoring their participation, while organisers may face challenges managing event information, attendance records and administrative responsibilities. Traditional methods of managing these activities can also be time-consuming and prone to human error.

To address these challenges, our team developed the s-CPD Tracker, an Android mobile application designed to centralise and simplify the management of co-curricular activities. The application supports three main user groups: students, club committee members and administrators. Students can discover and register for events, explore university clubs and manage their registered activities through a personal calendar. Committee members can create and manage events, monitor student participation and analyse event statistics. Meanwhile, administrators can manage user accounts, schools and courses within the system.

The application was developed using Kotlin and the Android SDK, with Jetpack Compose providing the user interface and Firebase supporting authentication and database management. Throughout the development process, emphasis was placed on usability, security, maintainability and reliability. Reusable UI components and a consistent visual design were adopted to provide a more intuitive user experience, while automated testing and preliminary usability evaluations were used to assess application functionality and identify areas for improvement.

The primary objective of this project is to provide a convenient and accessible platform that encourages student engagement while reducing the administrative workload associated with co-curricular activities. By integrating multiple functionalities into a single mobile application, the s-CPD Tracker aims to improve communication between students and event organisers and support a more organised approach to co-curricular development.


## 2. Delivered Scope

This section evaluates the completed application against the original project requirements, identifies additional features implemented by the team and discusses functionality that remains incomplete.

- [Delivered Requirements, Additional Features and Not Yet Delivered](docs/Part%202/Delivered%20Scope.md)

## 3. Technical Design and Implementation

This section describes the technical design and implementation of the s-**CPD** Tracker, including its system architecture, technologies, database structure, authentication, attendance mechanisms and the main components of the Android application.

- [Technical Design and Implementation](docs/Part%202/technical-design.md)

## 4. Testing and Validation

This section talks about the testing and validation conducted to evaluate the functionality, reliability and usability of the s-CPD Tracker. It covers the testing methods, test results, validation of key system requirements and feedback gathered from users to identify areas for improvement.

- [Testing and Validation](docs/Part%202/testing-and-validation.md)

## 5. User Testing and Feedback

This section is about the user testing and evaluation conducted on the completed application. It discusses the testing approach, participant feedback, observed strengths, usability issues and improvements identified through the evaluation.

- [User Testing and Feedback](docs/Part%202/user-testing.md)

## 6. Analysis of Challenges and Solutions

This section discusses the main technical and collaborative challenges encountered during development, the solutions adopted by the team and the lessons learned throughout the project.

- [Analysis of Challenges and Solutions](docs/Part%202/Analysis%20of%20Challenges%20and%20Solutions.md)

## 7. Conclusion

In conclusion, the s-CPD Tracker was developed to simplify the management of co-curricular activities at the University of Nottingham Malaysia. The application successfully integrates event discovery, registration, club management, personal calendars, attendance recording and statistical analysis into a single mobile platform. These features provide students and committee members with a more convenient and organised approach to managing co-curricular activities.

The integration of Kotlin, Jetpack Compose and Firebase supports a structured and maintainable application. Security mechanisms, including rotating QR codes, fingerprint authentication, digital signatures and server-side verification, were incorporated to improve attendance reliability. Offline functionality also allows attendance records to be stored and synchronised when an internet connection becomes available.

The preliminary usability evaluation involving six participants provided encouraging feedback regarding navigation, interface clarity and the convenience of managing s-CPD activities. However, several areas for improvement were identified, including clearer interaction feedback, improved calendar layouts and more detailed points tracking.

Although most of the intended requirements were addressed, automatic s-CPD point allocation, complete approval workflow verification and further refinement of access permissions remain areas for future development. Additional large-scale testing would also help evaluate the reliability of the attendance system under realistic event conditions.

Overall, the s-CPD Tracker provides a practical foundation for digitalising co-curricular activity management, reducing administrative workload and improving student engagement within the university.

