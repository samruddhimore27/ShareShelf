# ShareShelf

**ShareShelf** is a campus-wide Android marketplace and community-sharing app built for **IIIT Lucknow** students. It enables verified college members to buy, sell, rent, lend, or give away items, post urgent help requests, report lost & found objects, and track borrowed items in real time.

---

## Download the App

Download and install the ShareShelf Android application:

[Download ShareShelf APK (v1.0.0)](https://github.com/samruddhimore27/ShareShelf/releases/download/v1.0.0/ShareShelf.apk)

1. Download the APK.
2. Open the downloaded file on your Android phone.
3. Allow installation from this source if prompted.
4. Install and start using ShareShelf!

---

## Problem It Solves
Coordinating informal campus exchanges—such as selling textbooks, lending calculators, finding lost ID cards, or asking for urgent supplies—is often scattered across multiple group chats. ShareShelf brings everything into a single, college-verified Android app:

- **Marketplace:** List items to Sell, Rent, Lend, or Give Away.
- **Urgent Requests:** Ask fellow students for immediate help (e.g., lab gear, stationery, books).
- **Lost & Found:** Report lost items or post found belongings with campus location details.
- **Borrow & Return Tracker:** Borrow lendable items with a return due date and track countdowns or overdue status.
- **Direct Contact:** Message posters directly on WhatsApp (pre-filled message) or open the phone dialer in one tap.

---

## Key Features

1. **College-Only Authentication:** Restricts access to verified `@iiitl.ac.in` accounts using Email/Password (with verification email) and Google Sign-In.
2. **Campus Marketplace & Live Search:** Browse items for sale, rent, lend, or giveaway in real time, with category/type filter chips and instant search by title, description, or category.
3. **Dynamic Post Creation:** Single posting screen to create Marketplace listings, Urgent requests, or Lost & Found reports with fields that adapt to the selected post type and optional photo upload.
4. **Borrow & Return Tracking:** Borrow lendable items by picking a return due date, monitor countdowns or overdue alerts, and mark items as returned.
5. **Urgent Help Requests:** Post time-sensitive needs (like books or equipment), connect with helpers, and mark requests as fulfilled.
6. **Lost & Found Board:** Report lost items or found belongings with campus location details and photos, and mark them as resolved once claimed.
7. **One-Tap Contact (WhatsApp / Dialer):** Reach item owners or reporters directly via WhatsApp with a pre-filled message, with automatic fallback to the phone dialer.
8. **User Profile & Activity Stats:** View your college profile details, total counts of listings, urgent requests, and lost & found posts, manage your own listings, and log out.

---

## 🛠️ Tech Stack

- **Kotlin**
- **Android Jetpack ViewBinding**
- **XML Layouts & Material 3 Components** (`ConstraintLayout`, `RecyclerView`, `ChipGroup`, `BottomNavigationView`, `MaterialDatePicker`)
- **AndroidX** (`AppCompat`, `Core KTX`, `Activity KTX`, `Fragment`)
- **Firebase Authentication**
- **Cloud Firestore**
- **Google Sign-In API** (`play-services-auth`)
- **Firebase Analytics**
- **JUnit 4 & Espresso** (Testing)

---

## Architecture Overview

- **Direct Activity/Fragment + Firebase + ViewBinding:** Activities and Fragments communicate directly with `FirebaseAuth` and `FirebaseFirestore` (using `addSnapshotListener` for real-time updates) instead of an MVVM (`ViewModel`/`Repository`) layer.
- **Navigation:** `HomeActivity` hosts 5 bottom-navigation Fragments (`Marketplace`, `Urgent`, `Lost & Found`, `Borrows`, `Profile`), while Auth, Post Creation, and Listing Details run in dedicated Activities.
- **Shared Utilities:** `ShareShelfUtils` holds common helpers (email domain validation, Base64 image conversion, WhatsApp/dialer routing) and the `ListingItem` model.

---

## Firestore Collections

- `users`: Student profile info (`uid`, `name`, `email`, `contactNo`, `createdAt`).
- `listings`: Marketplace items (`title`, `listingType`, `category`, `price`, `imageBase64`, `ownerId`, `status`, `borrowerId`, `dueDateMillis`).
- `urgentRequests`: Urgent help posts (`title`, `category`, `requesterId`, `status`).
- `lostFound`: Lost/Found notices (`type`, `title`, `location`, `imageBase64`, `reporterId`, `status`).

---

## 📂 Project Structure

```text
ShareSelf/
├── build.gradle.kts                             # Root Gradle build configuration
├── settings.gradle.kts                          # Module inclusion
├── gradle/libs.versions.toml                    # Version catalog for AndroidX, Material, AGP, JUnit
└── app/
    ├── build.gradle.kts                         # App config, ViewBinding, Firebase & Google Auth deps
    ├── google-services.json                     # Firebase project config (replace with your own)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml              # Activity declarations and launcher config
        │   ├── java/com/example/shareself/
        │   │   ├── MainActivity.kt              # Landing screen + auto-redirect for verified users
        │   │   ├── LoginActivity.kt             # Email/Password + Google Sign-In + email verification check
        │   │   ├── SignupActivity.kt            # College signup + verification email + Firestore user sync
        │   │   ├── HomeActivity.kt              # BottomNavigationView host, toolbar logout, FAB to post
        │   │   ├── MarketplaceFragment.kt       # Real-time listings feed, chip filters, live search
        │   │   ├── UrgentFragment.kt            # Urgent help feed, status filter, help/fulfill actions
        │   │   ├── LostFoundFragment.kt         # Lost & Found feed, LOST/FOUND filter, resolve actions
        │   │   ├── BorrowsFragment.kt           # Borrowed/Lent tracker, due-date countdown & overdue alerts
        │   │   ├── ProfileFragment.kt           # User profile, post counts, own listings, logout
        │   │   ├── CreatePostActivity.kt        # Dynamic post creation form + gallery Base64 upload
        │   │   ├── ListingDetailActivity.kt     # Full item view, WhatsApp/dialer contact, borrow picker, delete
        │   │   ├── ListingAdapter.kt            # RecyclerView adapter for marketplace/profile listing cards
        │   │   └── ShareShelfUtils.kt           # ListingItem model + email check, image Base64, contact helpers
        │   └── res/
        │       ├── layout/                      # Activity, Fragment, and RecyclerView item XML layouts
        │       ├── menu/bottom_nav_menu.xml     # 5-tab bottom navigation menu
        │       ├── color/                       # Chip and navigation color state selectors
        │       ├── drawable/                    # Vector icons and custom backgrounds
        │       └── values/                      # Colors, strings, styles, and themes (incl. values-night)
        └── test/java/com/example/shareself/
            ├── AuthValidationTest.kt            # Unit tests for ShareShelfUtils.isCollegeEmail()
            └── ExampleUnitTest.kt               # Default sample unit test
```

---

## Future Improvements
- Refactor to **MVVM** (`ViewModel` + `Repository` + `StateFlow`) for configuration-change survival and easier unit testing.
- Complete **OTP mobile login** (currently `LoginActivity` displays a placeholder notice for mobile login).
- Migrate images from Firestore Base64 strings to **Firebase Storage** with image caching (e.g., Coil/Glide).
- Add **Firebase Cloud Messaging (FCM)** push notifications for borrow due reminders and urgent requests.
- Enforce `@iiitl.ac.in` domain checks server-side using **Firestore Security Rules** / Firebase Auth blocking functions.
