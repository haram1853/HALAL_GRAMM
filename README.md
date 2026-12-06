# HALAL_GRAMM

An independent Android Telegram client project.

## Project direction
- Native Android application (Kotlin + Jetpack Compose)
- Telegram connectivity through the official Telegram client API / TDLib
- Original HALAL_GRAMM interface and branding
- No root required
- Credentials are supplied locally and are never committed

## Current status
This repository is being initialized. The first milestone is the Android app shell and a polished chat-list interface. Telegram sign-in and live messaging will be added after the TDLib/API configuration is in place.

## Requirements
- Android Studio (current stable)
- JDK 17
- Android SDK

## Local configuration
Do not commit API credentials, phone numbers, session databases, or signing keys. Configure credentials locally using an untracked local properties file when the integration milestone is reached.

## License
Telegram-related components retain their original licenses. Project-specific code and assets will receive a separate license before distribution.
