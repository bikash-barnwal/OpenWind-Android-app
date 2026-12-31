# OpenWind Android App — UI Design Doc (Example)

Oct 1, 2026 · @Dhananjay Singh

This is an example UI design doc for the OpenWind Android app v1. Replace the placeholders in brackets with your team's real names and links.

## Document info
9
| Item | Value |
| --- | --- |
| Product | OpenWind Android App |
| Version | 0.1 (draft) |
| Status | In review |
| Designer | \[Designer name\] |
| Product owner | \[PO name\] |
| Android lead | \[Developer name\] |
| Reviewers | Product owner, Android lead, Backend lead |
| PRD | \[Link to OpenWind\_Android\_App\_Spec v0.2\] |
| API doc | \[Link to android-user-facing-api.md\] |
| Figma file | \[Link to Figma file\] |
| Technical design doc | \[Link, once written\] |

### Change history

| Version | Date | Author | Change |
| --- | --- | --- | --- |
| 0.1 | 2026-10-01 | \[Designer name\] | First draft: screen inventory, key screen specs, components |

## Overview

The app gives end users a fast mobile way to see their tickets, follow updates and act on them. It covers a subset of the web portal, not the full portal.

**Target users:** end users with the `user` role (customers). Admin and agent screens are out of scope for v1.

**Platform:** Android only, phones first. Minimum and target Android versions come from the technical design doc.

**Design goals:**

1. **Find my tickets in two taps.** The dashboard and ticket list are the core of the app.
2. **Act quickly.** Commenting and changing status take no more than three taps from ticket detail.
3. **Never leave the user guessing.** Every screen shows clear loading, empty, error and offline states.
4. **Feel like the web portal.** Same brand colors, logo and status names.
5. **Feel native to Android.** Follow Material Design 3, so the app behaves like other Android apps.

## Screen inventory

v1 has 9 screens and 4 overlays (dialogs and bottom sheets). Login itself is Zitadel's hosted page, branded in the Zitadel console, so it is not designed here.

| ID | Screen | Purpose | API | States to design | Design status |
| --- | --- | --- | --- | --- | --- |
| S-01 | Splash / Welcome | App start; "Sign in" button opens Zitadel login | Zitadel authorize | Normal, signing in, login failed | Not started |
| S-02 | Dashboard | Workflow counts, my tickets, due soon, SLA risk | `GET /dashboard/my-view` | Normal, loading, error, offline, section unavailable | Not started |
| S-03 | Records | Workflow cards; tap opens ticket list | `GET /workflows` | Normal, loading, empty, error, offline | Not started |
| S-04 | Ticket list | Tickets in one workflow, with filters | `GET /entities` | Normal, loading, empty, filtered empty, error, offline, loading more | Not started |
| S-05 | Ticket detail | Fields, status, timeline, attachments, actions | `GET /entities/:id`, `/events`, `/transitions/history`, `/attachments` | Normal, loading, not available, error, offline | Not started |
| S-06 | Create ticket | Form built from field schema | `POST /entities` | Normal, validation errors, submitting, error | Blocked (backend) |
| S-07 | Notifications | Notification list, mark read | `GET /notifications`, read endpoints | Normal, loading, empty, error, offline | Not started |
| S-08 | User directory | Org users with local search | `GET /users` | Normal, loading, no results, error, offline | Not started |
| S-09 | Profile / Settings | User info, app version, logout | Token claims | Normal | Not started |
| O-01 | Change status sheet | Pick a transition, add comment or required fields | `POST /entities/:id/transitions` | Normal, comment required, fields required, submitting, conflict, error | Blocked (backend) |
| O-02 | Add comment | Comment box with attachments | `POST /comments`, `POST /files`, `GET /files/:id/status` | Typing, uploading, scanning, file blocked, sending, error | Not started |
| O-03 | Ticket filters sheet | Filter by state, severity, tag | Query params on `GET /entities` | Normal, filters applied | Not started |
| O-04 | Logout confirmation | Confirm sign out | Zitadel end\_session | Normal | Not started |

## Screen specifications

Each key screen lists its layout, data, actions and special states. Write one block like this for every screen in the inventory.

### S-01 Splash / Welcome

**Layout, top to bottom:**
1. Full-screen canvas: `#0D0E14` (dark obsidian).
2. Centered branded container: 64dp rounded square (`#7C3AED`, corner radius 16dp) with white bold "W" logo (`28sp`, Bold).
3. App name: "OpenWind" (`20sp`, SemiBold, White).
4. Indeterminate progress indicator: 24dp circular spinner (`#7C3AED`) centered below the app title.

**Data:** None. Verifies stored OAuth2/OIDC refresh token via Zitadel authorize endpoint or local EncryptedSharedPreferences.

**Actions:**
- Auto-transition: If active session token is valid, route directly to S-02 Dashboard.
- If session expired or first-time launch: opens Zitadel hosted sign-in page.

**Special states:** If session verification fails due to network outage, displays an inline retry button with the message: *"Unable to verify session. Tap to retry."*

### S-02 Dashboard

**Layout, top to bottom:**
1. Top app bar: app logo, notification bell with unread badge (S-07).
2. Greeting card: Linear gradient (`#7C3AED` to `#A855F7`, 16dp rounded) showing:
   - Subtitle: "MY DASHBOARD" (`11sp`, SemiBold, 80% opacity White).
   - Headline: "Hi Admin" (`20sp`, Bold, White).
   - Status badge (right): Green pill (`#22C55E`, 20% alpha background) with checkmark icon and text "All caught up".
3. SLA stat cards (2x2 grid, 12dp rounded):
   - "MY TICKETS": count (7), 1dp border `#3B82F6` (30% alpha).
   - "DUE THIS WEEK": count (0), 1dp border `#F59E0B` (30% alpha).
   - "OVERDUE": count (0), 1dp border `#EF4444` (30% alpha).
   - "AT SLA RISK": count (0), 1dp border `#F97316` (30% alpha).
4. "My tickets" section: up to 5 assigned ticket cards (C-01 compact variant) separated by horizontal dividers, showing title, workflow name, and amber "No due date" / due date tag.
5. "My Workload" section: title "Workflow executions", count "7/10", and horizontal rounded progress bar (`#7C3AED` fill, `#26262B` track).
6. Bottom navigation bar (C-10): Dashboard, Records, Notifications, Users, Settings (indicator pill suppressed, active icon `#7C3AED`).

**Data:** `GET /dashboard/my-view` returning `workflows[]`, `tickets.items`, `dueDates.items`, `slaRisk.items`.

**Actions:** tap a stat card → S-04 filtered to that status; tap a ticket row → S-05; tap the bell → S-07; pull down to refresh.

**Special states:** when a section has `unavailable: true`, show "Temporarily unavailable" inside that section only, and keep the rest of the dashboard visible.

### S-03 Records (Workflows Catalog)

**Layout, top to bottom:**
1. Header section: Current date ("MONDAY, 21 SEPTEMBER 2026") and greeting headline ("Welcome back").
2. Metric chips: "5 active" (`#10B981` green) and "5 total" (`#A0A0A0` gray).
3. 4-column summary bar (`#1E1E1E` surface, `#333333` dividers):
   - Column 1: `5` WORKFLOWS
   - Column 2: `13` STEPS
   - Column 3: `10` ACTIONS
   - Column 4: `305` RECORDS
4. Search bar: container with Search icon and placeholder "Search workflows".
5. Workflow catalog cards (`LazyColumn`):
   - 4dp vertical left indicator strip: Cyan (`#06B6D4`), Indigo (`#6366F1`), Amber (`#F59E0B`), Purple (`#8B5CF6`), Rose (`#F43F5E`).
   - Icon in 40dp rounded container.
   - Title, "• Active" badge, record count badge.
   - Right: step count, action count, chevron icon, and date.
   - Connected Flow Pipeline row: step node dots connected by 2dp horizontal lines.

**Data:** `GET /workflows`.

**Actions:** tap a workflow card → S-04 filtered to that workflow; pull down to refresh.

**Special states:** If search yields no matches, shows "No workflows match your search" with a "Clear search" CTA button.

### S-04 Ticket list

**Layout, top to bottom:**
1. Top app bar with the workflow name and a filter icon (O-03).
2. Active filters as removable chips row.
3. The ticket list (`LazyColumn`) using shared Ticket card component (C-01): title, state badge, severity, due date, overdue chip.
4. Floating action button: Circle FAB (`#8B5CF6`) with "+" icon to create a ticket (S-06).

**Data:** `GET /entities?workflowId=:id&cursor=:cursor&limit=20`.

**Actions:** tap → S-05; filter icon → O-03; floating "+" button → S-06; pull to refresh.

**Pagination:** load 20 more when the user scrolls near the end, using `nextCursor`. Show a small spinner at the bottom while loading more.

**Special states:** "No tickets match these filters" with a "Clear filters" button, separate from the normal empty state.

### S-05 Ticket detail

**Layout, top to bottom:**
1. Top app bar: back arrow, ticket reference ID (`#8d6c6e79`), menu action (copy link, share).
2. Header: state badge, severity, due date, assignee card.
3. Primary button: full-width "Change status" button (`#7C3AED`) → O-01.
4. Tabs: **Details** (custom fields as label/value rows, C-05), **Activity** (comments and status changes, newest first, C-07), **Files** (attachments).
5. Bottom bar on the Activity tab: "Add a comment..." prompt bar → O-02.

**Data:** `GET /entities/:id` for the header and Details; `/events` and `/transitions/history` merged for Activity; `/attachments` for Files.

**Actions:** tap "Change status" → O-01; tap "Add comment" bar → O-02; tap an attachment to preview/download.

**Special states:** a 404 shows "This ticket is not available" with a back button. When offline, "Change status" and "Add a comment" are disabled with the hint "Available when you're back online."

### S-06 Create ticket

**Layout, top to bottom:**
1. Top app bar: Close ("✕") button, title "Create Ticket", and "Submit" action button.
2. Dynamic form fields (C-06):
   - Workflow selector dropdown (pre-selected if opened from S-04).
   - Ticket Title field (single-line text, required).
   - Priority / Severity selector chips (Low, Medium, High, Critical).
   - Dynamic schema fields: text inputs, dropdown menus, date/time pickers, numeric fields.
3. Bottom submit button: full-width "Create Ticket" (`#7C3AED`).

**Data:** `GET /workflows/:id/schema` to render fields; `POST /entities` on submission.

**Actions:** tap "Submit" → validates fields, posts payload, navigates to new ticket in S-05; tap "✕" → prompts "Discard this ticket draft?" if unsaved changes exist.

**Special states:** Inline red validation errors under required fields. On `422 Unprocessable Entity`, scrolls automatically to the first invalid field.

### S-07 Notifications

**Layout, top to bottom:**
1. Top app bar: title "Notifications", "Mark all as read" button.
2. Filter segmented control: "All", "Unread", "Mentions".
3. Notification item rows:
   - Status transition alert, assignment alert, or SLA breach alert icon.
   - Unread items marked with subtle `#7C3AED` 10% alpha background and unread indicator dot.
   - Event summary text (e.g. *"John Doe requested your review on #021"*).
   - Relative timestamp ("5m ago", "2h ago").

**Data:** `GET /notifications`, `POST /notifications/:id/read`, `POST /notifications/read-all`.

**Actions:** tap notification → marks as read and navigates to linked ticket (S-05); swipe left to dismiss; pull to refresh.

**Special states:** Empty state: illustration with "You're all caught up! No new notifications."

### S-08 User directory

**Layout, top to bottom:**
1. Top app bar: title "Organization Directory".
2. Search input field: real-time local search by member name, email, or team.
3. Member cards list (`LazyColumn`):
   - Avatar circle with initials or user profile photo.
   - User display name (`14sp`, Bold, White).
   - Assigned role badge ("Admin", "Agent", "Customer Approver").
   - Email address and team name (`12sp`, `#A0A0A0`).

**Data:** `GET /users`.

**Actions:** tap member card → opens quick user detail card with assignment history and contact email; pull down to refresh.

**Special states:** If search has no results, shows "No users match your query".

### S-09 Profile / Settings

**Layout, top to bottom:**
1. Top app bar: title "Settings".
2. Tab bar: **Appearance** and **Notifications**.
3. **Appearance Tab:**
   - Theme Mode: "Dark Theme" (active), "Light Theme", "System Default".
   - Accent Color Palette: 8 selectable color chips (Teal `#0D9488`, Purple `#7C3AED`, Blue `#3B82F6`, Emerald `#10B981`, Amber `#F59E0B`, Red `#EF4444`, Fuchsia `#D946EF`, Light Teal `#14B8A6`).
4. **Notifications Tab:**
   - Push notification toggles for SLA breach alerts, assignment alerts, and daily activity digest.
5. **Account & App Info:**
   - User profile info card (Name, Role, Org domain).
   - Version identifier: "OpenWind v1.0.0 (Build 42)".
   - "Sign Out" button (red outline `#EF4444`) → triggers O-04 Logout confirmation.

**Data:** Token claims from Zitadel auth, settings saved in local Jetpack DataStore.

**Actions:** select theme/accent → dynamically updates `LocalAnalyticsColors` and `MaterialTheme`; tap "Sign Out" → opens O-04.

### O-01 Change status sheet

**Layout:** a bottom sheet listing each available transition as a row, for example "Start investigation → In progress".

**Flow:**
1. User taps a transition.
2. If it needs a comment, show a comment field and a "Confirm" button.
3. App sends the transition.
4. On `REQUIRED_FIELDS_MISSING`, show the listed fields in the sheet and let the user fill them, then retry.
5. On success, close the sheet, show a "Status updated" snackbar and refresh S-05.

**Errors:** `TRANSITION_LOCKED` → "Someone else is updating this ticket. Trying again…" and retry once after 5 seconds. `TRANSITION_NOT_AVAILABLE` → "This action is no longer available" and refresh. `CONDITION_NOT_MET` → show the server message.

### O-02 Add comment

**Layout:** a multi-line text field, an attach (paperclip) button and a send button. Attached files appear as chips above the field.

**Attachment chip states:** uploading (progress bar), scanning ("Checking file…"), ready (check mark), blocked ("File blocked for security", red, with a remove button).

**Rules:** send stays disabled until the text is 1–4000 characters and every attached file is ready. Maximum 10 files per comment and 100 MB per file.

### O-03 Ticket filters sheet

**Layout:** modal bottom sheet (top corners 28dp) with a clean title and "Reset all" action.
1. State multi-select chips: Draft, Open, In Progress, Waiting, Completed, Closed.
2. Severity chips: Low, Medium, High, Critical.
3. Date range picker: "Due today", "Due this week", "Overdue", or Custom date range.
4. Primary CTA button: "Apply Filters" (shows count of matching results).

**Data:** Query parameters appended to `GET /entities` (`state`, `severity`, `dueBefore`, `dueAfter`).

**Actions:** tap "Apply Filters" → dismisses sheet, refreshes S-04 ticket list, and displays active criteria as removable chips.

### O-04 Logout confirmation

**Layout:** modal dialog (`AlertDialog`) with:
- Title: "Sign out of OpenWind?"
- Description: "Any unsaved comments or ticket drafts will be lost. You will need to sign in again to access your workspace."
- Buttons: "Cancel" (text button) and "Sign Out" (filled button in `#EF4444` red).

**Data:** Calls `Zitadel /oauth/v2/end_session`.

**Actions:**
- Tap "Cancel" → dismisses dialog, stays on current screen.
- Tap "Sign Out" → clears tokens from storage, terminates session, and routes back to S-01 Splash / Welcome.

## Reusable components and state templates

These are designed once in Figma's Components page and reused on every screen. Developers build each one once in Compose.

| ID | Component | Used on | Variants |
| --- | --- | --- | --- |
| C-01 | Ticket card | S-02, S-04 | Normal, overdue, compact (dashboard) |
| C-02 | State badge | S-02, S-04, S-05 | One color per state category: new, active, waiting, done |
| C-03 | Severity chip | S-04, S-05 | Low, medium, high, critical |
| C-04 | Workflow summary card | S-02, S-03 | With counts, without counts |
| C-05 | Field row (read) | S-05 | Text, date, user, list, long text |
| C-06 | Form field (edit) | S-06, O-01 | Text, long text, dropdown, date, number, user picker |
| C-07 | Activity item | S-05 | Comment, status change, attachment added |
| C-08 | Attachment chip | O-02, S-05 | Uploading, scanning, ready, blocked |
| C-09 | Top app bar | All screens | With back, with actions, with badge |
| C-10 | Bottom navigation | Main screens | 4 tabs, with badge on Notifications |

### State templates

Design each template once. Every screen uses the same one, so the app feels consistent.

| Template | Look | Message example | Action |
| --- | --- | --- | --- |
| Loading | Skeleton placeholders shaped like the content | None | None |
| Empty | Illustration and short text | "No tickets yet" | Optional, for example "Create ticket" |
| Error | Icon and short text | "Something went wrong" | "Try again" |
| Offline banner | Thin banner under the top app bar, over cached content | "You're offline. Last updated 10:30" | None |
| Not available | Icon and short text, full screen | "This item is not available" | "Go back" |
| Section unavailable | Inline box inside one section | "Temporarily unavailable" | "Try again" |
| Rate limited | Snackbar | "Too many requests. Please wait a moment." | None |

## Design system

The app uses **Material Design 3**, starting from Google's free Material 3 Design Kit in the Figma Community. Jetpack Compose has matching Material 3 components, so designs map directly to code.

**Colors:** generate the full color scheme from the web portal's primary brand color with the Material Theme Builder plugin. Support both light and dark themes.

| Token | Use | Value |
| --- | --- | --- |
| Primary | Main buttons, active tab, links | \[Portal brand color\] |
| Error | Errors, overdue, critical severity | Material 3 default red |
| Surface | Screen and card backgrounds | From Theme Builder |
| State colors | State badges (new, active, waiting, done) | \[Match web portal\] |

**Typography:** use the Material 3 type scale. Use the portal's font if it is available as a Google Font; otherwise use Roboto, the Android default.

| Style | Use |
| --- | --- |
| Title Large | Screen titles |
| Title Medium | Card titles, section headers |
| Body Medium | Normal text, field values |
| Label Medium | Chips, badges, field labels |

**Spacing:** an 8dp grid. Screen side margins 16dp, space between cards 8dp, space between sections 24dp.

**Icons:** Material Symbols (Rounded), the standard Android icon set. Export only custom icons and illustrations from Figma.

**Corner radius:** 12dp for cards, 28dp for bottom sheets (the Material 3 default).

## Interaction rules

These rules apply on every screen, so each screen spec doesn't repeat them.

| Situation | Behavior |
| --- | --- |
| Refresh | Pull down to refresh on every list and on ticket detail |
| Long lists | Load the next page automatically near the end of the list; no page numbers |
| Offline | Show cached data with the offline banner; disable create, comment and change status, with a hint on tap |
| Back online | Hide the banner and refresh the current screen automatically |
| Success | Snackbar at the bottom, for example "Comment added"; disappears after 4 seconds |
| Errors | Inline under the field for form errors; snackbar for action errors; full-screen error template only when the whole screen fails |
| Leaving unsaved input | Ask "Discard your comment?" when the user goes back with text typed |
| Notifications | Unread badge refreshes when the app opens and when the user returns to it |
| Notification tap | Open the related ticket when the link points to one; otherwise open the Notifications list |
| Session expired | If token refresh fails, show "Please sign in again" and return to S-01 |
| Loading | Skeletons for first load; never block the whole screen with a spinner |

## Accessibility

Every screen must meet these rules before design sign-off.

- **Tap targets:** at least 48 × 48dp for every button, icon and chip.
- **Color contrast:** at least 4.5:1 for normal text and 3:1 for large text and icons, in light and dark themes.
- **Not color alone:** state and severity always show a text label, not only a color.
- **Screen reader labels:** every icon button has a description, for example "Notifications, 5 unread".
- **Font scaling:** layouts still work at 200% system font size; text wraps instead of being cut off.
- **Focus order:** follows the visual order, top to bottom.

## Out of scope for v1

These are not designed now. Each needs a PRD decision before it is added.

- Admin and agent screens
- Push notification settings (the backend supports polling only)
- Fingerprint or PIN app lock
- Editing or deleting comments (no API exists)
- Editing ticket fields, tags, related tickets, sub-tickets and saved views
- Tablet-specific layouts
- The login page itself (Zitadel hosted page, branded in the Zitadel console)

## Open questions and decisions

### Open questions

| # | Question | Affects | Owner |
| --- | --- | --- | --- |
| 1 | Is there an API to list available transitions for a ticket? | O-01 | Backend |
| 2 | Is the field schema API available, so the create form and field labels can be built? | S-05, S-06 | Backend |
| 3 | How does a customer choose a team or assignee when creating a ticket? | S-06 | Backend + PO |
| 4 | Does ticket detail return a readable state name? | S-05, C-02 | Backend |
| 5 | What formats can a notification link have? | S-07 | Backend |
| 6 | Is Create ticket in v1? | S-06 | PO |
| 7 | What are the web portal's exact state colors and font? | Design system | Web design team |

### Decision log

| Date | Decision | Reason |
| --- | --- | --- |
| 2026-10-01 | Use Material Design 3 | Standard for Android; matching Compose components |
| 2026-10-01 | Bottom navigation with 4 tabs | Main areas reachable in one tap |
| 2026-10-01 | No custom login screen | Login runs on Zitadel's hosted page |

## Review and approval checklist

The design is approved when every box is ticked, then each Figma screen is linked to its issue in the tracker.

- [ ] Every PRD feature has a screen in the inventory
- [ ] Every screen uses data the API actually returns
- [ ] All states are designed for every screen
- [ ] Components and state templates are in the Figma Components page
- [ ] Light and dark themes checked
- [ ] Accessibility rules checked
- [ ] Clickable prototype tested on a real phone
- [ ] Product owner approved
- [ ] Android lead approved (feasible to build)
- [ ] Figma screens linked to tracker issues
