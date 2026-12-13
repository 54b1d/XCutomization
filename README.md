# 🚀 X Customization

> **An Advanced Android Motion Gesture & System Customization Suite**  
> *Crafted with modern Android architecture, Jetpack Compose, and coded with AI assistance tools.*

---

## 🤖 Coded with AI Tools

> **Note**  
> **X Customization** was conceptualized, architected, refactored, and built using **AI tools** within Android Studio. From custom motion pattern recognition algorithms to Jetpack Compose Material 3 UIs and Android system service integrations, the code in this repository was generated and iterated with artificial intelligence.

---

## ✨ Features at a Glance

### 🎯 Custom Gesture Studio
- **Record Motion Patterns**: Record your own unique device motion patterns (side knocks, double taps, custom tilts).
- **False-Flag Learning**: Tag accidental triggers as false flags so the detection engine learns what motions to ignore.
- **Sensitivity & Strictness Controls**: Fine-tune gesture match strictness for each recorded pattern.

### ⏱️ Timed Vibrate Mode
- **Custom Duration Selector**: Set device to Vibrate Mode for any custom duration using scrollable **Hours** & **Minutes** pickers (`0h 1m` to `12h 00m`).
- **Android Quick Settings Tile Integration**: Toggle Vibrate Mode directly from the system Quick Settings panel using a custom vector tile (`Vibrate Mode`). Real-time synchronization updates tile status and remaining duration.
- **Expanded Notification Shade Controls**: Direct notification actions to adjust time on-the-fly (`+X min`, `-X min`, or `Stop`) without leaving your active app.

### 🎛️ Customization Dashboard & Feature Hub
- **Extensible Dashboard**: Central hub designed for modular feature expansion.
- **Service Monitoring**: Real-time status cards for Accessibility Services and system permissions.

### 🛡️ Smart Gating & Protection
- **Screen-Off Protection**: Pause motion listening when display is turned off to preserve battery life.
- **In-Call Safety**: Prevent accidental gesture triggers during phone calls.
- **Reboot Autostart**: Seamless service re-initialization upon device boot.
- **Haptic Feedback**: Subtle tactile feedback when custom recorded gestures are recognized.

### ⚡ Quick System Actions
- Test & execute 8 built-in system actions:
  - 📸 **Screenshot**
  - 🏠 **Home Screen**
  - 📱 **Recents Switcher**
  - 🔦 **Flashlight Toggle**
  - 🔒 **Lock Screen**
  - 🔔 **Expand Notification Shade**
  - 🎛️ **Expand Quick Settings**
  - 🚀 **Launch App**

---

## 🛠️ Technology Stack & Architecture

- **Language**: Kotlin 100%
- **UI Framework**: Jetpack Compose (Material 3)
- **Navigation**: Jetpack Navigation 3
- **Asynchronous & Reactive State**: Kotlin Coroutines & StateFlow
- **Data Persistence**: AndroidX DataStore & Room Database
- **System Integration**:
  - `AccessibilityService` (Global system actions & motion listening)
  - `TileService` (Android Quick Settings Tile)
  - `BroadcastReceiver` & `NotificationManager` (Interactive notification shade actions)
  - `AudioManager` (Ringer mode management)

---

## 📱 Getting Started & Usage Guide

### 1. Enable Accessibility Service
To allow gesture execution and quick system actions:
1. Open **X Customization**.
2. Tap **Enable in Accessibility Settings** on the status card.
3. Turn on **X Customization Accessibility Service**.

### 2. Record Custom Gestures
1. Navigate to **Custom Gesture Studio**.
2. Tap **Record New Gesture**, perform your motion (e.g., two side knocks), and name your gesture.
3. Assign an action (e.g., Flashlight or Screenshot) and save.

### 3. Use Timed Vibrate Mode & Quick Settings Tile
1. Open the **Customization Dashboard** or **Timed Vibrate Mode** screen.
2. Select your desired duration (e.g., 30m) and increment step (e.g., 5m) using the scrollable Hour/Minute selectors.
3. Tap **Start Vibrate Timer**.
4. Swipe down your Android Quick Settings panel, tap **Edit**, and drag the **Vibrate Mode** tile to your active tiles for 1-tap toggling anytime!

---

## 📜 License

Distributed under the MIT License. See `LICENSE` for details.
