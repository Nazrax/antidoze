# Antidoze Watch — App Specification

## Overview

Antidoze is an Android app for Wear OS (watch) and Android (phone) that periodically vibrates the device at randomized intervals. It is designed to prevent the user from dozing off by delivering haptic nudges at unpredictable times within a configured range.

---

## Platform Targets

- **Phone**: Android (standard Jetpack Compose UI)
- **Watch**: Wear OS (Compose for Wear OS UI)
- Both platforms share the same core logic and settings model via a shared module.

---

## Screens

### 1. Settings Screen (timer not running)

Displayed when no session is active.

**Controls:**

| Setting | Description |
|---|---|
| Minimum interval | Shortest possible time between vibrations |
| Maximum interval | Longest possible time between vibrations |
| Buzz pattern | The haptic pattern delivered on each vibration |

**Start button**: Begins the session.

#### Interval Options (both min and max)

- 15 seconds
- 30 seconds
- 45 seconds
- 60 seconds
- 90 seconds
- 2 minutes
- 3 minutes
- 4 minutes
- 5 minutes

The UI should enforce that minimum ≤ maximum. If the user changes a setting and violates that constraint then the other setting should automatically update.

#### Buzz Pattern Options

| Name | Pattern description |
|---|---|
| Short | One brief pulse |
| Long | One sustained pulse |
| Double short | Two quick pulses |
| Double long | Two sustained pulses |
| Short-Long | One short then one long pulse |
| Short-Long-Short | Short, long, short (SOS-style) |
| Triple short | Three quick pulses |

Patterns are defined as sequences of (on\_ms, off\_ms) pairs and shared across platforms.

---

### 2. Running Screen (timer active)

Displayed while a session is active. Replaces the settings screen.

**Displays:**
- Status text: "Running" (or similar)
- Time of next scheduled vibration (optional, nice to have)

**Controls:**
- **Stop button**: Ends the session immediately.

---

## Timer Behavior

- Once started, the timer runs indefinitely until the user stops it.
- Each vibration is followed by a new random interval, sampled uniformly between min and max.
- **The OS must never interrupt the timer.** Implementation must ensure the vibration schedule survives:
  - Screen sleep / ambient mode
  - Doze mode
  - Watch face activation
  - Wrist-down detection

### Implementation strategy

- **AlarmManager with `setExactAndAllowWhileIdle()`** for intervals under 15 minutes (covers the entire supported range).
- Each alarm fires, triggers the haptic, then immediately schedules the next alarm.
- A **Foreground Service** is started when the session begins, keeping the process alive and showing an ongoing notification/activity indicator.
- On Wear OS, use the **Ongoing Activity API** so the session appears on the watch face and in the recents list.

---

## Phone ↔ Watch Synchronization

When the app is installed on both devices, they synchronize over the **Wearable Data Layer API**.

### What synchronizes

| Item | Direction | Mechanism |
|---|---|---|
| Settings (min, max, pattern) | Bidirectional | DataClient DataItem |
| Session start/stop | Bidirectional | MessageClient |
| Vibration events | Phone → Watch (or Watch → Phone) | MessageClient |

### Sync behavior

- When the user starts a session on one device, the other device is notified and begins its own vibration schedule in sync.
- When the user stops a session on one device, the other device is notified and stops its session.
- Both devices vibrate simultaneously (within network/latency tolerance).
- Settings changes on either device propagate to the other immediately.
- If one device is unavailable (out of range, off), the other continues independently.

### Session authority

- Either device can start or stop a session.
- Last-write-wins for settings sync.
- The starting device is the **session authority**; the other device follows its start/stop signals.

---

## Data Model

```
Settings {
  minIntervalMs: Long
  maxIntervalMs: Long
  buzzPattern: BuzzPattern
}

BuzzPattern {
  name: String
  steps: List<BuzzStep>
}

BuzzStep {
  onMs: Long
  offMs: Long
}

Session {
  isRunning: Boolean
  startedAt: Long?        // epoch ms
  nextVibrateAt: Long?    // epoch ms
}
```

---

## Project Structure

```
antidoze/
├── app/           # Phone module (Compose UI + phone-specific foreground service)
├── wear/          # Wear OS module (Compose for Wear OS UI + wear foreground service)
└── shared/        # Shared module: data models, timer logic, buzz patterns, sync logic
```

---

## Non-Requirements

- No accounts, no cloud sync, no analytics.
- No sound — haptic only.
- No scheduling across calendar events or time-of-day windows (possible future feature).
- No widget or complication (possible future feature).
