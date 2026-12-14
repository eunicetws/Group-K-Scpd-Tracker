## Challenges and Solutions

Building the app as a team on one shared codebase and one shared database raised several challenges. The main ones, and how we resolved them, are described below.

1. **Keeping a shared codebase consistent.** Multiple members edited shared files simultaneously, causing compilation errors and merge conflicts. We resolved this by checking shared components before using them, working on feature branches, and merging the latest main branch before submitting pull requests. We also created a shared main screen and bottom navigation to simplify adding new pages.

2. **Depending on unmerged work.** The clubs and calendar pages depended on the Event class, which had not yet been merged. This caused numerous build errors. We followed a merge order, used branches to share work, and avoided duplicating other members' files.

3. **Platform and query limits.** The minimum supported Android version (API 24) does not include the modern `java.time` classes, so the calendar uses the older `Calendar` class. Firestore also limits a `whereIn` query to 30 values, so registered events are loaded in batches of 30.

4. **Maintaining UI consistency.** Different team members developed different pages, resulting in inconsistent colours, spacing, typography and component styles. To address this, we worked towards standardising the application theme, reusable UI components, headers and navigation bars. This improved visual consistency and made the interface easier to maintain.

5. **Preventing regression issues.** Frequent changes to the shared codebase introduced the risk of breaking existing functionality. Automated unit tests and integration tests were introduced to verify important application behaviours and identify potential issues during development.

6. **Limited time and no formal plan.** We did not plan the work in detail up front. Instead, we looked at which feature was still missing and a team member took it on. This kept us moving, but the lack of concrete planning left some features unfinished or unaccounted for.

7. **Testing features that need real hardware.** Fingerprint verification and the camera scanner don't work properly on the emulator. We had to test on physical phones, which slowed testing.
