# Project Plan

Implement an iPhone-like Back Tap gesture feature for Android that allows double tap and triple tap on the back of the phone to trigger configurable actions (such as taking a screenshot, toggling flashlight, opening app, going home, opening notifications, etc.). Must work properly in background with a persistent Foreground Service/AccessibilityService and sensor listener (accelerometer/gyroscope tap detection). Support Android 10 to 17 (or Android 14 to 17).

## Project Brief

# Project Brief: Back Tap Gesture App (MVP)

## Features

- **Back Tap Detection Engine**: Low-latency background sensor listener utilizing the Accelerometer and Gyroscope within an `AccessibilityService` / Foreground Service to accurately detect double-tap and triple-tap gestures on the rear of the device.
- **Configurable Action Mapping**: Customization interface enabling users to map Double Tap and Triple Tap gestures to specific system actions (such as taking screenshots, toggling the flashlight, opening notifications, navigating Home, or launching selected apps).
- **Sensitivity & Gating Controls**: User-adjustable tap sensitivity threshold and timing controls, alongside gating logic (e.g., temporarily pausing gesture detection when the screen is off or during phone calls) to reduce false positives.
- **Service & Permission Dashboard**: Main control panel displaying real-time status of the tap detection service, quick toggles, and direct guidance for granting required system permissions (Accessibility Service and Foreground Service).

## High-Level Tech Stack

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose (Material 3)
- **Navigation & Adaptive Strategy**: Jetpack Navigation 3 (state-driven) and Compose Material Adaptive library (`androidx.compose.material3.adaptive`)
- **Asynchronous Execution & State Management**: Kotlin Coroutines & `StateFlow`
- **Background & Hardware Interop**: Android `AccessibilityService`, Foreground Service, and `SensorManager` (Accelerometer / Gyroscope tap event filtering)

## Implementation Steps
**Total Duration:** 28m 33s

### Task_1_BackTapEngineAndService: Implement low-latency accelerometer/gyroscope back tap detection engine (double tap and triple tap) integrated within an AccessibilityService and Foreground Service.
- **Status:** COMPLETED
- **Updates:** Implemented BackTapDetector for accelerometer/gyroscope low-latency tap detection (double tap and triple tap), BackTapAccessibilityService running in background, accessibility_service_config.xml, permissions, and 6 passing unit tests in BackTapDetectorTest. kt. assembleDebug succeeded.
- **Acceptance Criteria:**
  - Sensor-based back tap detection engine implemented with Accelerometer/Gyroscope filtering
  - Double tap and triple tap gesture events emitted via Kotlin StateFlow
  - AccessibilityService and Foreground Service configured in AndroidManifest.xml
- **Duration:** 15m 43s

### Task_2_ActionMappingAndGating: Implement action execution handler for system actions (flashlight, screenshot, home, notifications, recents) along with sensitivity adjustment and screen/call gating logic.
- **Status:** COMPLETED
- **Updates:** Implemented ActionExecutor for system actions (Screenshot, Home, Recents, Notifications, Quick Settings, Flashlight, Lock Screen), GatingManager for screen/call status, BackTapSettingsRepository with Jetpack DataStore Preferences, and integrated everything into BackTapAccessibilityService. Added unit tests for ActionExecutor, GatingManager, and BackTapSettingsRepository (19/19 tests passing). assembleDebug succeeded.
- **Acceptance Criteria:**
  - Action execution engine supporting system actions (flashlight, screenshot, home, notifications, recents)
  - Sensitivity slider settings and gating controls (pause on screen off / call) implemented
  - Configuration repository and DataStore integrated for gesture mapping persistence
- **Duration:** 5m 2s

### Task_3_DashboardUI: Build Jetpack Compose Material 3 UI for the main Dashboard, service status toggle, permission setup flow, and gesture configuration settings.
- **Status:** COMPLETED
- **Updates:** Built MainViewModel and DashboardScreen with Compose Material 3 UI including ServiceStatusCard, ActionSelectionCard (Double Tap / Triple Tap action mapping), SensitivityCard, GatingCard, and FeedbackCard with Compose previews. Integrated into MainActivity. All unit tests passed (20/20) and assembleDebug succeeded.
- **Acceptance Criteria:**
  - Compose Dashboard UI with real-time service status indicator and enable/disable toggle
  - Permission onboarding/guidance interface for granting Accessibility Service permissions
  - Gesture action mapping selectors and sensitivity threshold controls wired to ViewModel
- **Duration:** 3m 39s

### Task_4_RunAndVerify: Run and verify application stability, confirm build pass, verify all existing tests pass, test app functionality, check for crashes, and report critical UI issues.
- **Status:** COMPLETED
- **Updates:** Verified with critic_agent. App launches smoothly without crashes. All UI elements (Service Status Card, Double/Triple Tap drop-downs, Sensitivity chips, Gating switches, Feedback toggle) operate correctly. All unit tests pass (20/20). Task complete.
- **Acceptance Criteria:**
  - build pass
  - make sure all existing tests pass
  - app does not crash
  - confirm alignment with user requirements and report critical UI issues
- **Duration:** 4m 9s

