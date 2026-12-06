# HALAL_GRAMM

An independent Android Telegram client built with Kotlin and Jetpack Compose.

## Product scope

All eight requested feature areas are in the project scope:

1. Telegram sign-in by phone number and verification flow.
2. Real one-to-one and group chats.
3. Sending and receiving messages.
4. Voice messages.
5. Stickers and GIF support.
6. Voice and video calls, subject to Telegram API / library capabilities.
7. Contacts, groups, and channels.
8. Custom settings, themes, and HALAL_GRAMM visual identity.

## Architecture direction

- Android app: Kotlin + Jetpack Compose.
- Telegram connectivity: official Telegram API through TDLib, subject to dependency and platform integration.
- UI and Telegram data layer are kept separate.
- Credentials and user sessions must remain local and must never be committed.

## Build

Open this repository in Android Studio with JDK 17 and Android SDK 35, then run the `app` configuration. GitHub Actions also builds a debug APK on pushes and pull requests.

## Telegram API setup

A Telegram API ID and API hash are required for a client application. Obtain them from https://my.telegram.org. Do not post them in issues, commits, screenshots, or chat messages. They will be configured locally or as protected build secrets when Telegram integration is added.

## Current implementation status

The repository currently contains the initial Android Compose app shell and a sample chat-list UI. Sample rows are placeholders, not live Telegram conversations. Authentication, live messaging, media, calls, and contact synchronization are planned integration milestones and must not be represented as working until connected to TDLib and tested on a device.

## Licensing

Telegram API / TDLib components retain their respective licenses and notices. Project-specific code and assets will receive a separate license before public distribution.
