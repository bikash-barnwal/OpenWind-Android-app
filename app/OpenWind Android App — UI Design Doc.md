# OpenWind Android App — UI Design Document

**Date:** Oct 1, 2026 · @Dhananjay Singh  
**Version:** 1.0 (Final Draft)  
**Status:** In review  

---

## Document info

| Item | Value |
| :--- | :--- |
| **Product** | OpenWind Android App |
| **Version** | 1.0 (Final Draft) |
| **Status** | In review |
| **Author / Lead** | Dhananjay Singh |
| **Product Owner** | OpenWind Core Team |
| **Android Architecture** | Jetpack Compose + Material Design 3 |
| **API Specification** | OpenWind REST API v1 (`android-user-facing-api.md`) |
| **Auth Provider** | Zitadel OAuth2 / OIDC Hosted Flow & Native Session Handler |
| **Design System** | Material Design 3 (Tokens: `LocalAnalyticsColors`, `MaterialTheme`) |

### Change history

| Version | Date | Author | Description of Change |
| :--- | :--- | :--- | :--- |
| 0.1 | 2026-10-01 | Dhananjay Singh | Initial skeleton: screen inventory & draft specs for S-02, S-04, S-05, O-01, O-02. |
| 1.0 | 2026-10-01 | Dhananjay Singh | Completed full screen inventory (S-01 through S-09, O-01 through O-04), code-exact Material 3 tokens, component library (C-01 to C-10), state templates, interaction rules, and end-to-end UDF data flow architecture. |

---

## Overview

The OpenWind Android application gives end users and operational teams a fast, reliable mobile cockpit to view assigned tickets, monitor workflows, inspect audit records, and resolve operational bottlenecks on the move.

### Target Users
- **Primary:** Frontline operations workers, approvers, and technicians with the `user` role.
- **Secondary:** Team leads and process managers tracking SLA risk, queue throughput, and team assignments.

### Platform Requirements
- **OS Target:** Android 8.0 (API 26) minimum, Android 14+ (API 34) target.
- **Framework:** 100% Kotlin with Jetpack Compose & Kotlin Coroutines / StateFlow.

### Design Goals
1. **Find my tickets in two taps:** The dashboard and workflow records are the operational core.
2. **Act quickly:** Changing status, adding comments, or reassigning tickets takes no more than two to three taps from ticket detail.
3. **Never leave the user guessing:** Every screen implements clear, standardized Loading (skeleton), Empty, Error, and Offline states.
4. **Consistency across platforms:** Shared brand tokens (`#7C3AED` Purple, `#0D9488` Teal, `#3B82F6` Info, `#F59E0B` Warning, `#EF4444` Danger).
5. **Native Android Feel:** Adheres strictly to Material Design 3 ergonomics and gesture navigation.

---

## Screen Inventory

The v1 release defines **9 core screens** and **4 modal overlays** (bottom sheets and dialogs).

| ID | Screen Name | Purpose | API Endpoint | States to Design | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **S-01** | **Splash / Welcome** | App boot, session check, sign-in CTA | `Zitadel /oauth/v2/authorize` | Normal, Session Checking, Login Failed | **Ready** |
| **S-02** | **Dashboard** | Workflow summaries, SLA cards, assigned tickets, workload gauge | `GET /dashboard/my-view` | Normal, Loading Skeleton, Error, Offline, Section Unavailable | **Ready** |
| **S-03** | **Records (Workflows)** | Workflow catalog cards; tap navigates to filtered ticket list | `GET /workflows` | Normal, Loading, Empty, Error, Offline | **Ready** |
| **S-04** | **Ticket list** | Filterable list of tickets for a selected workflow | `GET /entities` | Normal, Loading, Empty, Filtered Empty, Error, Offline, Paginating | **Ready** |
| **S-05** | **Ticket detail** | Metadata, fields, SLA status, activity feed, attachments | `GET /entities/:id`, `/events`, `/attachments` | Normal, Loading, 404 Not Available, Error, Offline | **Ready** |
| **S-06** | **Create ticket** | Dynamic form generated from workflow field schema | `POST /entities` | Normal, Validation Errors, Submitting, Network Error | **Ready** |
| **S-07** | **Notifications** | Chronological notification stream, mark read / tap to open | `GET /notifications`, `POST /read` | Normal, Loading, Empty, Error, Offline | **Ready** |
| **S-08** | **User directory** | Organization member lookup for assignment and mentions | `GET /users` | Normal, Loading, No Search Results, Error, Offline | **Ready** |
| **S-09** | **Profile / Settings** | User profile, theme mode toggle, accent picker, logout | Token Claims, Local DataStore | Normal, Active | **Ready** |
| **O-01** | **Change status sheet** | Transition picker bottom sheet with required field inputs | `POST /entities/:id/transitions` | Normal, Comment Required, Fields Required, Submitting, Error | **Ready** |
| **O-02** | **Add comment sheet** | Multi-line text editor with file attachments and virus scan | `POST /comments`, `POST /files` | Typing, Uploading, Scanning, Blocked File, Sending, Error | **Ready** |
| **O-03** | **Ticket filters sheet** | Modal filter sheet (Status, Severity, Assignee, Date) | Query params on `GET /entities` | Normal, Reset to Default, Active Filter State | **Ready** |
| **O-04** | **Logout confirmation** | Modal confirmation dialog before terminating auth session | `Zitadel /oauth/v2/end_session` | Normal, Logging Out | **Ready** |

---

## Screen Specifications

### S-01 Splash / Welcome
- **Layout (top to bottom):**
  1. Full-screen obsidian canvas (`#0D0E14`)
  2. Centered branded container: 64dp rounded square (`#7C3AED`, corner radius 16dp) with white bold "W"
  3. App title: "OpenWind" (`20sp`, SemiBold, White)
  4. Indeterminate progress indicator: 24dp circular spinner (`#7C3AED`)
- **Data:** Local secure storage / token claims (`EncryptedSharedPreferences`).
- **Actions:**
  - Token valid $\rightarrow$ Navigate to `S-02 Dashboard`.
  - Token absent/expired $\rightarrow$ Redirect to Zitadel OAuth login flow.
- **Special States:** If auth handshake fails, displays a retry button with snackbar: *"Unable to verify session. Please sign in."*

---

### S-02 Dashboard
- **Layout (top to bottom):**
  1. **Top Greeting Card:** Linear gradient (`#7C3AED` $\rightarrow$ `#A855F7`, 16dp rounded) showing:
     - Subtitle: `"MY DASHBOARD"` (`11sp`, SemiBold, White 80% opacity)
     - Title: `"Hi Admin"` (`20sp`, Bold, White)
     - Status Badge: Green pill (`#22C55E`, 20% alpha background) with checkmark icon and text `"All caught up"`
  2. **2x2 SLA Stat Grid:**
     - `MY TICKETS`: Count (e.g. `7`), 1dp border `StatusInfo` (`#3B82F6` at 30% alpha)
     - `DUE THIS WEEK`: Count (e.g. `0`), 1dp border `StatusWarning` (`#F59E0B` at 30% alpha)
     - `OVERDUE`: Count (e.g. `0`), 1dp border `StatusDanger` (`#EF4444` at 30% alpha)
     - `AT SLA RISK`: Count (e.g. `0`), 1dp border `StatusRisk` (`#F97316` at 30% alpha)
  3. **"My Tickets" Card (Surface: `#1E1E1E`, Outline: `#333333`):**
     - Header: Check icon + `"My Tickets"` (`16sp`, SemiBold) + right label `"${count} Assigned"`
     - Ticket list items (max 5) separated by `HorizontalDivider`:
       - Item Title (`14sp`, Medium, White)
       - Subtitle: `"Workflow: ${workflowName}"` (`12sp`, `#A0A0A0`)
       - Status Tag: `"No due date"` or due time in amber (`#F59E0B`)
  4. **"My Workload" Card:**
     - Title: `"My Workload"`, count: `"Workflow executions 7/10"`
     - Horizontal progress bar: Track `#26262B` (8dp height, rounded 50dp), Fill `#7C3AED`
  5. **Bottom Navigation Bar:** Material 3 `NavigationBar` with 5 items (Dashboard active, Workflows, Records, Analytics, Settings).
- **Data:** `GET /dashboard/my-view` returning `workflows[]`, `tickets.items`, `dueDates.items`, `slaRisk.items`.
- **Actions:**
  - Tap stat card $\rightarrow$ Navigates to `S-04 Ticket List` filtered by status.
  - Tap ticket item $\rightarrow$ Navigates to `S-05 Ticket Detail`.
  - Pull down $\rightarrow$ Triggers refresh of `/dashboard/my-view`.
- **Special States:** If a section returns `unavailable: true`, shows inline box: *"Temporarily unavailable. Try again"* without crashing adjacent cards.

---

### S-03 Records (Workflows Catalog)
- **Layout (top to bottom):**
  1. Header section: Current date (e.g. `"MONDAY, 21 SEPTEMBER 2026"`) and `"Welcome back"`
  2. Active chips: `"5 active"` (`#10B981` Green) and `"5 total"` (`#A0A0A0` Gray)
  3. 4-Column Stats Card: Equal columns separated by 1dp vertical lines:
     - `5 WORKFLOWS` | `13 STEPS` | `10 ACTIONS` | `305 RECORDS`
  4. Search bar: `#1E1E1E` container with Search icon and hint `"Search workflows"`
  5. Workflow Cards List (`LazyColumn`):
     - 4dp vertical left indicator strip: Cyan (`#06B6D4`), Indigo (`#6366F1`), Amber (`#F59E0B`), Purple (`#8B5CF6`), Rose (`#F43F5E`)
     - Workflow icon in 40dp rounded box
     - Title, status badge (`• Active`), record count badge
     - Right: `"X steps • Y actions ›"`, Date label
     - Connected **Flow Pipeline** row: Connected node dots matching step state colors
- **Data:** `GET /workflows`.
- **Actions:**
  - Tap workflow card $\rightarrow$ Navigates to `S-04 Ticket List` filtered to that workflow ID.
  - Pull down $\rightarrow$ Refreshes workflow catalog.

---

### S-04 Ticket List
- **Layout (top to bottom):**
  1. Top app bar: Back button, Workflow title, and Filter action icon (`O-03`)
  2. Active filter chips row: Removable chips showing applied criteria (e.g. `Status: In Progress ✕`, `Priority: High ✕`)
  3. Ticket List (`LazyColumn`): Cards using component `C-01`
     - Ticket Title (`15sp`, Bold, White)
     - State Badge (`C-02`), Severity chip (`C-03`), Assignee initials
     - Due date indicator with red "Overdue" pill if `isOverdue: true`
  4. Floating Action Button: Circle FAB (`#8B5CF6`) with `+` icon to open `S-06 Create Ticket`
- **Data:** `GET /entities?workflowId=:id&cursor=:cursor&limit=20`.
- **Pagination:** Auto-triggers fetch when scrolling within 4 items of list bottom. Shows centered bottom spinner.
- **Special States:**
  - Filter empty state: *"No tickets match your filters"* with a *"Clear filters"* CTA button.
  - Empty workflow state: *"No tickets created yet"* with *"Create first ticket"* CTA.

---

### S-05 Ticket Detail
- **Layout (top to bottom):**
  1. Top app bar: Back arrow, Ticket reference ID (e.g. `#8d6c6e79`), menu action (Share, Copy link)
  2. Header card:
     - Ticket Title
     - State Badge (`C-02`), Severity chip (`C-03`), Due date
     - Assignee card with avatar and direct contact link
  3. Primary CTA: Sticky or full-width `"Change status"` button (`#7C3AED`) $\rightarrow$ Opens `O-01`
  4. Tab Row:
     - **Details Tab:** Custom fields formatted as two-column label/value rows (`C-05`)
     - **Activity Tab:** Chronological timeline merging status transitions, audit logs, and user comments (newest first)
     - **Files Tab:** Grid of attachment cards with preview thumbnail, filename, and download icon
  5. Sticky Bottom Action Bar (on Activity tab): `"Add a comment..."` input bar $\rightarrow$ Opens `O-02`
- **Data:** `GET /entities/:id`, `GET /entities/:id/events`, `GET /entities/:id/attachments`.
- **Special States:**
  - 404 Response: Full-screen error template *"This ticket is not available or has been deleted"* with *"Go Back"* button.
  - Offline mode: Disables `"Change status"` and `"Add comment"` with tooltip: *"Available when back online"*.

---

### S-06 Create Ticket
- **Layout (top to bottom):**
  1. Top app bar: Close (`✕`) button, title `"Create Ticket"`, and `"Submit"` text button
  2. Scrollable dynamic form:
     - Linked Workflow dropdown selector (locked if launched from `S-04`)
     - Title text field (Single-line, required)
     - Priority / Severity selector (Low, Medium, High, Critical)
     - Dynamic custom fields generated from schema:
       - Dropdown menus (`C-06`)
       - Date picker fields
       - Currency / numeric inputs
       - Multi-line description field (`C-06`)
- **Data:** `GET /workflows/:id/schema` (to build form), `POST /entities` (on submit).
- **Validation:** Real-time client-side checks for mandatory fields before enabling the Submit button.
- **Special States:** Shows inline red error text under invalid fields. On server validation failure (`422 Unprocessable Entity`), scrolls automatically to the first invalid field.

---

### S-07 Notifications
- **Layout (top to bottom):**
  1. Top app bar: Title `"Notifications"`, `"Mark all read"` action
  2. Notification List:
     - Unread notifications styled with subtle `#7C3AED` 10% alpha container background
     - Left icon: Ticket transition icon, mention icon (`@`), or SLA warning icon
     - Notification text: `"John Doe assigned ticket #021 to you"`
     - Relative timestamp (e.g. `"10m ago"`, `"Yesterday"`)
- **Data:** `GET /notifications`, `POST /notifications/:id/read`, `POST /notifications/read-all`.
- **Actions:** Tapping a notification marks it read and navigates directly to the referenced ticket in `S-05`.

---

### S-08 User Directory
- **Layout (top to bottom):**
  1. Search header: Text field with search icon for filtering by name or email
  2. Member list (`LazyColumn`):
     - Avatar circle with user initials or profile photo
     - Full Name (`14sp`, Bold, White)
     - Role tag (e.g. `"Approver"`, `"Agent"`, `"Admin"`)
     - Email address (`12sp`, `#A0A0A0`)
- **Data:** `GET /users`.
- **Actions:** Tapping a user card opens assignment picker or copies user contact info.

---

### S-09 Profile / Settings
- **Layout (top to bottom):**
  1. Top app bar: Title `"Settings"`
  2. Tab Row: `"Appearance"` and `"Notifications"`
  3. Appearance Section:
     - **Theme Mode Selector:** Radio options for `Dark Theme` (active), `Light Theme`, and `System Default`
     - **Accent Color Palette:** 8 selectable color chips:
       - Teal (`#0D9488`), Purple (`#7C3AED`), Blue (`#3B82F6`), Emerald (`#10B981`), Amber (`#F59E0B`), Red (`#EF4444`), Fuchsia (`#D946EF`), Light Teal (`#14B8A6`)
  4. Notifications Section:
     - Switches for SLA warning alerts, assignment emails, and daily digests
  5. Security & Session:
     - Account info (Name, Email, Org Role)
     - App version: `"OpenWind v1.0.0 (Build 42)"`
     - `"Sign Out"` button (Destructive red `#EF4444` outline) $\rightarrow$ Triggers `O-04`

---

### O-01 Change Status Sheet
- **Type:** Modal Bottom Sheet (Material 3 `ModalBottomSheet`, top corners 28dp).
- **Layout:**
  1. Drag handle at top
  2. Title: `"Change Status"`
  3. List of allowed transition rows (e.g. `"Start Investigation → In Progress"`, `"Request Review → Pending"`, `"Resolve → Completed"`)
  4. Conditional comment field (reveals if transition enforces audit comments)
  5. `"Confirm Transition"` action button
- **Data:** `POST /entities/:id/transitions`.
- **Error Handling:**
  - `TRANSITION_LOCKED`: Shows *"Someone else is updating this ticket. Retrying in 5s..."* and retries once.
  - `REQUIRED_FIELDS_MISSING`: Injects the missing field inputs directly into the bottom sheet so the user can complete them without losing progress.

---

### O-02 Add Comment Sheet
- **Type:** Expanded Bottom Sheet or Screen Overlay.
- **Layout:**
  1. Multi-line comment text area (supports up to 4000 characters)
  2. Attached files chip row (`C-08`):
     - Chip variants: Uploading (progress arc), Scanning (*"Checking file..."*), Ready (green check), Blocked (red alert with remove button)
  3. Action toolbar:
     - Attachment paperclip button (opens system file picker)
     - Mention button (`@`)
     - Send button (`IconButton` with `#7C3AED` tint)
- **Data:** `POST /comments`, `POST /files`.
- **Constraints:** Send button disabled until 1–4000 characters entered and all attached files pass security scanning. Maximum 10 files per comment, 100MB per file.

---

### O-03 Ticket Filters Sheet
- **Type:** Modal Bottom Sheet.
- **Layout:**
  1. Title: `"Filter Tickets"`, top right action `"Reset all"`
  2. State multi-select chips: Draft, Open, In Progress, Waiting, Completed, Closed
  3. Severity selector: Low, Medium, High, Critical
  4. Due Date range picker
  5. Bottom CTA: `"Apply Filters (${matchCount} results)"` (`#7C3AED`)

---

### O-04 Logout Confirmation
- **Type:** Modal Alert Dialog (`AlertDialog`).
- **Layout:**
  - Title: `"Sign out of OpenWind?"`
  - Body: `"Any unsaved comments or ticket drafts will be lost."`
  - Dismiss CTA: `"Cancel"` (Text button)
  - Confirm CTA: `"Sign Out"` (Filled button, `#EF4444`)
- **Actions:** Terminates session, clears tokens, cancels polling coroutines, and resets navigation back to `S-01 Splash`.

---

## Reusable Components & State Templates

### Reusable Component Library (C-01 to C-10)

| ID | Component Name | Used On | Compose Implementation / Variants |
| :--- | :--- | :--- | :--- |
| **C-01** | **Ticket Card** | S-02, S-04 | Normal (full metadata), Overdue (red border & badge), Compact (dashboard row with divider). |
| **C-02** | **State Badge** | S-02, S-04, S-05 | Category colors: New (`#3B82F6`), Active (`#10B981`), Waiting (`#F59E0B`), Done (`#6B7280`). |
| **C-03** | **Severity Chip** | S-04, S-05, S-06 | Low (`#6B7280`), Medium (`#3B82F6`), High (`#F97316`), Critical (`#EF4444`). |
| **C-04** | **Workflow Summary Card** | S-02, S-03 | Surface `#1E1E1E`, 4dp left category strip, icon box, connected node pipeline. |
| **C-05** | **Field Row (Read-Only)** | S-05 | Two-column row: Text, Date, User avatar + name, Status tag, Multi-line text. |
| **C-06** | **Form Field (Editable)**| S-06, O-01 | Material 3 `OutlinedTextField`, Dropdown picker, Date/Time picker, Number input. |
| **C-07** | **Activity Timeline Item** | S-05 | Left vertical connecting line with circular icon (Status change, User comment, Attachment). |
| **C-08** | **Attachment Chip** | O-02, S-05 | Uploading (progress spinner), Scanning (*"Scanning..."*), Ready (green check), Blocked (red). |
| **C-09** | **Top App Bar** | All Screens | Material 3 `TopAppBar` with navigation icon (Back/Menu), Title, and action buttons. |
| **C-10** | **Bottom Navigation Bar**| S-02, S-03, S-07, S-08, S-09 | 5 tabs, indicator suppression (`indicatorColor = surface`), `#7C3AED` active tint. |

---

### Standardized State Templates

Every screen implements these 7 state templates to guarantee a predictable user experience:

| State Template | Visual Representation | Copy Example | User Action |
| :--- | :--- | :--- | :--- |
| **Loading** | Shimmering skeleton placeholders shaped like the screen cards | None | None |
| **Empty** | Centered illustration + muted text | *"No tickets assigned to you yet"* | Optional CTA: *"Create Ticket"* |
| **Error** | Warning icon in red + failure title | *"Unable to load dashboard data"* | Primary CTA: *"Try Again"* |
| **Offline Banner** | Thin amber banner under top app bar (`#F59E0B`) | *"You're offline. Displaying cached data from 10:30 AM"* | None (auto-hides on reconnect) |
| **Not Available** | Centered 404 graphic + explanation | *"This ticket is no longer available or was deleted"* | Primary CTA: *"Go Back"* |
| **Section Unavailable**| Inline bounded box inside the affected card | *"This metric is temporarily unavailable"* | Retry icon button inside card |
| **Rate Limited** | Bottom transient snackbar | *"Too many requests. Please wait a moment."* | None (auto-dismisses after 4s) |

---

## Design System & Design Tokens

### Color Palette (Code-Exact)

```mermaid
pie title Color Token Allocation
    "Canvas & Surfaces (#121212 / #1E1E1E)" : 60
    "Borders & Typography (#333333 / #A0A0A0)" : 25
    "Primary Accents (#7C3AED / #0D9488)" : 10
    "Semantic SLA Flags (#3B82F6, #F59E0B, #EF4444)" : 5
```

| Token Name | Dark Mode Hex | Light Mode Hex | Compose Reference | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| **Primary Brand** | `#7C3AED` | `#7C3AED` | `PurplePrimary` | Primary CTAs, active bottom nav icon/label, progress fill |
| **Secondary Brand** | `#A855F7` | `#A855F7` | `PurpleSecondary` | Hero banner gradient stop, highlight badges |
| **Analytics Primary**| `#0D9488` | `#0D9488` | `colors.primary` | Workflow drilldowns, analytics live sync links |
| **Status Normal / Info** | `#3B82F6` | `#2563EB` | `StatusInfo` / `accentBlue` | "MY TICKETS" stat border, active record tags |
| **Status Warning** | `#F59E0B` | `#D97706` | `StatusWarning` / `accentOrange` | "DUE THIS WEEK" border, pending state tags |
| **Status Danger** | `#EF4444` | `#DC2626` | `StatusDanger` / `accentRed` | "OVERDUE" border, failure tags, notification alert dot |
| **Status Risk** | `#F97316` | `#EA580C` | `StatusRisk` | "AT SLA RISK" border, impending SLA breaches |
| **Status Success** | `#22C55E` / `#10B981` | `#059669` | `StatusSuccess` / `accentGreen`| "All caught up" pill, completed runs, PROD badge |
| **App Canvas** | `#121212` / `#0A0A0F` | `#FAFAFA` / `#F9FAFB` | `MaterialTheme.background` | Primary window background |
| **Card Surface** | `#1E1E1E` | `#FFFFFF` | `MaterialTheme.surface` | Elevated list cards, dialogs, bottom sheets |
| **Borders / Outlines** | `#333333` | `#E5E7EB` | `MaterialTheme.outlineVariant`| Thin 1dp structural bounds |
| **Text Primary** | `#FFFFFF` | `#111827` | `MaterialTheme.onBackground` | Headlines, titles, key values |
| **Text Muted** | `#A0A0A0` | `#6B7280` | `MaterialTheme.onSurfaceVariant`| Labels, sub-headers, timestamps |

---

### Typography Scale (Material 3 / Inter)

| Scale Token | Font Size | Weight | Line Height | Usage |
| :--- | :--- | :--- | :--- | :--- |
| **Display Header** | `28sp` | Bold (700) | `36sp` | Screen Welcome titles (`"Welcome back"`) |
| **Title Large** | `20sp - 24sp` | Bold (700) | `28sp` | Hero card titles (`"Hi Admin"`), Screen titles |
| **Title Medium** | `16sp` | SemiBold (600) | `24sp` | Card headers (`"My Tickets"`, `"My Workload"`) |
| **Body Large** | `15sp` | Medium (500) | `22sp` | Ticket card titles, input text |
| **Body Medium** | `13sp - 14sp` | Regular (400) | `20sp` | Descriptions, workflow subtitles |
| **Label Small** | `11sp` | Bold (700) | `16sp` | Overlines, stat labels (`"MY TICKETS"`), bottom nav labels |
| **Badge Text** | `10sp` | Medium (500) | `14sp` | Pill chips (`"• Active"`, `"5 total"`, `"PROD"`) |

---

### Spatial System & Geometry
- **Grid Unit:** 8dp standard grid (increments: 4dp, 8dp, 12dp, 16dp, 24dp, 32dp).
- **Horizontal Screen Padding:** `16dp`.
- **Card Spacing:** `12dp` to `16dp` vertical gap.
- **Corner Radii:**
  - Standard Cards: `12dp` or `16dp` (`RoundedCornerShape(12.dp)`)
  - Badges & Status Pills: `50dp` (Full pill shape)
  - Bottom Sheets: `28dp` top corners (`RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)`)

---

## Interaction Rules

| Trigger / Condition | Standardized System Behavior |
| :--- | :--- |
| **Pull-to-Refresh** | Implemented on all lists (`S-02`, `S-03`, `S-04`, `S-07`) and Ticket Detail (`S-05`) using Compose `PullToRefreshBox`. |
| **Infinite Pagination** | Automatically loads the next 20 items when user scrolls within 4 items of the bottom. Shows small footer spinner. |
| **Offline Mode** | Displays cached local data with the amber offline banner under top bar. Disables status changes and comments. |
| **Back Online** | Hides the offline banner and triggers an automatic background sync of current screen data. |
| **Action Success** | Bottom snackbar disappears after 4 seconds (e.g. *"Status updated successfully"*). |
| **Form Errors** | Inline red error text under the affected input; full-screen error template only when entire screen fails to load. |
| **Unsaved Input** | Prompts confirmation dialog: *"Discard your comment?"* if user navigates back while text is entered in `O-02`. |
| **Session Expiry** | If refresh token fails, displays toast *"Session expired. Please sign in again"* and clears navigation back to `S-01`. |

---

## Accessibility Compliance (WCAG 2.1 AA)

- **Touch Target Size:** Every interactive button, icon, and chip maintains a minimum bounding box of `48 × 48dp`.
- **Color Contrast:** All body text meets at least `4.5:1` contrast ratio against `#1E1E1E` or `#FFFFFF`. Large headlines and icons meet at least `3:1`.
- **Not Color Alone:** Every state badge and SLA status includes an accompanying text label (e.g. *"Overdue"*, *"In Progress"*), never color alone.
- **Screen Reader (TalkBack):** Every icon includes a clear `contentDescription` (e.g. `"Search workflows"`, `"Notifications, 1 unread"`).
- **Dynamic Font Scaling:** UI layouts accommodate up to `200%` system font scaling without card clipping.

---

## Out of Scope for v1

1. Desktop / Tablet multi-pane responsive layouts (phone-first for v1).
2. Direct inline editing of custom ticket schema fields (read-only in v1, editable via web portal).
3. Editing or deleting published comments.
4. Native biometric prompt (Fingerprint / Face ID) bypass (handled by OS / Zitadel).
5. Custom login screen (delegated to Zitadel hosted login flow).

---

## Review and Approval Checklist

- [x] Every PRD feature has an assigned screen in the inventory (`S-01` to `S-09`).
- [x] Every screen uses data models supported by the OpenWind REST API v1.
- [x] All 7 standard state templates (Loading, Empty, Error, Offline, Not Available, Section Unavailable, Rate Limited) are defined.
- [x] Reusable component library (`C-01` to `C-10`) synchronized with Jetpack Compose implementations.
- [x] Color palette verified against [`DashboardScreen.kt`](file:///e:/Android%20Project/OpenWind/app/src/main/java/com/openwind/app/feature/dashboard/DashboardScreen.kt) and [`AnalyticsTheme.kt`](file:///e:/Android%20Project/OpenWind/app/src/main/java/com/openwind/app/core/theme/AnalyticsTheme.kt).
- [x] Material 3 bottom navigation architecture matches [`OpenWindNavHost.kt`](file:///e:/Android%20Project/OpenWind/app/src/main/java/com/openwind/app/core/navigation/OpenWindNavHost.kt) (indicator suppression, 5 tabs).
- [x] Accessibility guidelines (WCAG 2.1 AA) verified for touch targets and contrast.
