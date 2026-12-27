# Group Chaos — Design System & Component Architecture

**Status:** Step 1 approved; prototype (`design-prototype/`) and Phase 1 Android Compose port (`app/`) implemented and verified.  
**Scope:** Mobile-first web prototype (`design-prototype/`, React + TypeScript + Vite + Tailwind + shadcn/ui) that settles the visual system before porting natively to Jetpack Compose & Material 3 on Android (target test device: **vivo Y300**).  
**Sources:** Grounded in the [UI/UX brief](../docs/project-history/UI_UX_BRIEF.md), [original project plan](../docs/project-history/PROJECT%20%281%29.md), the existing Phase 1 Kotlin screens under `app/src/main/java/com/groupchaos/app/ui/`, **UI/UX Pro Max** (`v2.15.0` local search output), and **Frontend Design** principles.

---

## 1. Product Framing & Phase Boundaries

A college student checks **Group Chaos** for 3–5 seconds while walking between lectures. Noisy WhatsApp groups bury critical logistics; the app surfaces the **single most urgent change** first without mimicking WhatsApp's visual noise or adding cloud dependencies.

To stay truthful to the actual Kotlin codebase (`AndroidManifest.xml`, `Entities.kt`, `MainActivity.kt`, `PermissionScreen.kt`, `GroupPickerScreen.kt`, `MessagesScreen.kt`):

| Surface / Capability | Current Android Status | Prototype Labelling |
| --- | --- | --- |
| **Setup (`Access`)** — notification access status, system settings launcher, sideloaded APK "Allow restricted settings" tip, 72h auto-cleanup copy, "Delete all data" confirmation | **Built (Phase 1)** | No phase badge (live) |
| **Groups** — detected `com.whatsapp` groups (all off by default), watch switch, subject tag editor, "last captured at" | **Built (Phase 1)** | No phase badge (live) |
| **Raw captured messages** — newest first per group, sender + timestamp + message text, collapsible group sections | **Built (Phase 1)** | Accessible inside **Today → Raw log** and via each group card (live) |
| **Today** — extracted schedule & venue change cards showing old vs. new values, source message preview, "Needs review" flag when unsure | **Not built yet (Phase 3)** | Marked `Phase 3` |
| **Deadlines** — submission/exam/quiz deadlines sorted by urgency (`Overdue`, `Today`, `This week`, `Later`) | **Not built yet (Phase 3)** | Marked `Phase 3` |
| **Links** — searchable links and file notices with offline noise filtering | **Not built yet (Phase 2)** | Marked `Phase 2` |
| **Side panel** — floating edge tab over WhatsApp, grouped updates/messages, overlay + foreground `specialUse` + `POST_NOTIFICATIONS` + vivo Y300 autostart/battery guide | **Not built yet (Phase 2)** | Marked `Phase 2` |

> **Privacy & hard limits reflected in copy:** Zero `INTERNET` permission in Phase 1, `android:allowBackup="false"`, no root/accessibility/usage access/WhatsApp database reads, SHA-256 deduplication per `(package, group, sender, text, time)`, 72-hour local text cleanup, silenced (not disabled) notifications still captured while muted chats or open chats may not emit notifications.

---

## 2. Two-Pass Design Direction (UI/UX Pro Max + Frontend Design)

### Pass 1 — Raw UI/UX Pro Max Baseline
Queries run against `~/.agents/skills/ui-ux-pro-max/scripts/search.py` (`--design-system --density 6 --motion 4 --variance 6`, plus `color`, `typography`, `style`, `icons`, `google-fonts`, `ux`, `web`, `gsap`, `shadcn`, and `jetpack-compose`):
- Recommended style: **Flat Design / Minimalism & Swiss Style** (2D crisp surfaces, minimal decorative shadows, light + dark support, high contrast).
- Suggested palette #1: Teal `#0D9488` + Orange `#EA580C` on `#F0FDFA` mint background.
- Suggested typography: `Inter` single-family.
- Suggested layout pattern: `Product Demo + Features` (marketing landing page).
- Suggested motion: `Stagger List` with `back.out(1.4)` overshoot.
- Critical UX/stack findings kept verbatim:
  - **Bottom tabs:** keep at most 5 primary items (`app-interface.csv`).
  - **Touch targets:** minimum `48dp` / `48px` on Android with at least `8px` spacing between adjacent controls (`ux-guidelines.csv`).
  - **Dragging movements (WCAG 2.2 AA):** floating tab drag must have a single-pointer button/menu + keyboard alternative (`ux-guidelines.csv`).
  - **Focus not obscured (WCAG 2.2 AA):** offset sticky bars with `scroll-padding-top` / `scroll-padding-bottom` (`ux-guidelines.csv`).
  - **Live badge counts:** single atomic status region (`"3 urgent updates"`), never announce bare numbers (`ux-guidelines.csv`).
  - **Cancellable transitions & reduced motion:** never gate state on `transitionend`; skip non-essential motion under `prefers-reduced-motion: reduce`.
  - **Shadcn primitives:** use `<Sheet>` for side panels, `<Tabs>` for view switching, `<Dialog>`/`<AlertDialog>` for confirmations & editors.
  - **Icons:** Phosphor (`@phosphor-icons/react`), consistent outline stroke, zero emojis as structural icons.

### Pass 2 — Critique & Distinctive Visual Identity for Group Chaos
Generic defaults rejected and what replaced them:
1. **Rejected marketing pattern (`Product Demo + Features`):** Group Chaos is a **between-classes utility**, not a SaaS landing page. Opening directly on the `Today` shift board lets the most urgent change read in under 2 seconds.
2. **Rejected minty teal (`#0D9488` / `#F0FDFA`) & WhatsApp green:** The app exists to *escape* WhatsApp clutter. We use a **campus departure-board & notice-slip** palette: crisp cool daylight paper (`#F4F6F9`), deep slate ink (`#131B26`), **Signal Cobalt** for interactive chrome, **Notice Amber** exclusively for schedule/venue shifts, **Urgent Crimson** exclusively for `<6h`/overdue deadlines, permission blockers, and destructive actions, and **Captured Emerald** strictly for verified capture health.
3. **Rejected single-family `Inter`:** Replaced with **`Instrument Sans`** (display titles, subject codes, prominent times) + **`Source Sans 3`** (high-legibility body, Hinglish chat excerpts, tabular numerals) + **`IBM Plex Mono`** (strictly for technical identifiers: `com.whatsapp`, SHA-256 hash preview, expanded raw URLs).
4. **Rejected `back.out(1.4)` bounce & scattered card entrances:** Even UI/UX Pro Max warns overshoot reads sloppy on informational UI. Motion is calm, linear/decelerated, exits faster than entrances, and fires mainly in response to user actions.
5. **Avoided AI template tells:**
   - No warm cream/terracotta (`#F4F1EA` / `#D97757`) and no near-black neon.
   - No ALL-CAPS tracked eyebrow labels above headings.
   - No middot meta chains (`A · B · C`), no spaced em dashes (`WORD — fragment`), no monospace for tiny UI labels, and no `→` appended to buttons or links.
   - No single-word accent styling inside headlines.
   - No identical soft-shadow cards everywhere — flat hairline-bordered surfaces carry hierarchy; drop shadows appear **only** on genuinely floating layers (dialogs, sheets, and the floating WhatsApp side panel).

### Signature Element (Spend Boldness in One Place)
**The Revision Ticket (`ShiftDiffRow`):** Every schedule or venue change on `Today` sits behind a crisp `3px` left status rail (Amber for shift, Crimson for cancelled/urgent, Cobalt-slate for unsure/needs review) and presents the **old value struck through** beside a **Phosphor `ArrowRight` vector icon** (accessible text: `"changed to"`) and the **bold tabular-num new value**, followed by a quiet `"View source message"` trigger. Everything surrounding the Revision Ticket stays restrained and quiet.

---

## 3. Color System (Light & Dark, WCAG 2.2 AA Verified)

All hex pairings below were mathematically verified with Python relative luminance (`>= 4.5:1` for normal text, `>= 3.0:1` for non-text UI boundaries, icons, status rails, and focus rings).

### Core & Semantic Tokens

| Semantic Token | Light Hex | Dark Hex | Usage & Compose M3 Mapping |
| --- | --- | --- | --- |
| `--gc-bg` | `#F4F6F9` | `#0D131B` | App canvas (`background`) |
| `--gc-surface` | `#FFFFFF` | `#141C26` | Primary cards, bottom bar, top bar (`surface` / `surfaceContainerLow`) |
| `--gc-surface-subtle` | `#EBF0F5` | `#1C2633` | Nested message rows, filter tracks, elevated panels (`surfaceContainerHigh`) |
| `--gc-fg` | `#131B26` | `#EDF1F6` | Primary text, titles, new shift values (`onSurface` / `onBackground`) |
| `--gc-muted-fg` | `#4A5668` | `#9AA8BA` | Metadata, timestamps, struck-through old values (`onSurfaceVariant`) |
| `--gc-border` | `#D5DCE6` | `#263242` | Decorative structural card dividers (`outlineVariant`) |
| `--gc-border-strong` | `#7B8798` | `#637286` | Interactive input/button/switch/floating panel boundaries (`outline`) |
| `--gc-primary` | `#1D4ED8` | `#6FA8FF` | Active controls, primary CTA fill (`primary`) |
| `--gc-on-primary` | `#FFFFFF` | `#0B1220` | Label on solid primary button (`onPrimary`) |
| `--gc-primary-text` | `#1849A9` | `#82B4FF` | Text links, active tab labels, inline actions |
| `--gc-primary-soft` | `#E8F0FE` | `#182944` | Active tab pill, selected chip (`primaryContainer`) |
| `--gc-on-primary-soft` | `#143D8C` | `#B7D4FF` | Label inside soft primary surface (`onPrimaryContainer`) |
| `--gc-shift-rail` | `#B8560A` | `#F59E0B` | Left status rail & icon on schedule/venue shift cards |
| `--gc-shift-soft` | `#FEF3E2` | `#2E2012` | Shift badge / diff strip background (`LocalGroupChaosColors.shiftContainer`) |
| `--gc-shift-fg` | `#8A3F06` | `#FDBA74` | Text inside shift badge (`LocalGroupChaosColors.onShiftContainer`) |
| `--gc-urgent` | `#B91C1C` | `#F87171` | Destructive button fill, overdue rail, permission-denied icon (`error`) |
| `--gc-on-urgent` | `#FFFFFF` | `#2B0B0E` | Text on destructive button (`onError`) |
| `--gc-urgent-soft` | `#FDECEC` | `#32181B` | Permission-denied banner, overdue badge (`errorContainer`) |
| `--gc-urgent-fg` | `#991B1B` | `#FCA5A5` | Text inside urgent/error banner (`onErrorContainer`) |
| `--gc-ok-rail` | `#166534` | `#4ADE80` | Capture healthy rail & granted icon |
| `--gc-ok-soft` | `#E7F6EC` | `#12291D` | Access granted badge (`LocalGroupChaosColors.okContainer`) |
| `--gc-ok-fg` | `#14532D` | `#86EFAC` | Text inside granted badge (`LocalGroupChaosColors.onOkContainer`) |
| `--gc-future-soft` | `#EEEDF4` | `#222134` | `Phase 2` / `Phase 3` prototype label background |
| `--gc-future-fg` | `#3F3D56` | `#C8C5DF` | `Phase 2` / `Phase 3` label text (calm, clearly non-alarming) |
| `--gc-focus-ring` | `#1D4ED8` | `#6FA8FF` | `2px` solid keyboard focus outline with `2px` offset |
| `--gc-scrim` | `rgba(11,17,26,0.56)` | `rgba(4,7,12,0.72)` | Backdrop behind Dialog, AlertDialog, Sheet, and open Side Panel |

### Verified Contrast Ratios (WCAG 2.2 AA)

| Pair | Light Ratio | Dark Ratio | Requirement | Result |
| --- | --- | --- | --- | --- |
| `fg` / `bg` | `16.00:1` | `16.44:1` | `>= 4.5:1` | PASS |
| `fg` / `surface` | `17.32:1` | `15.13:1` | `>= 4.5:1` | PASS |
| `fg` / `surface-subtle` (`elevated`) | `15.11:1` | `13.47:1` | `>= 4.5:1` | PASS |
| `muted-fg` / `bg` | `6.87:1` | `7.71:1` | `>= 4.5:1` | PASS |
| `muted-fg` / `surface` | `7.44:1` | `7.10:1` | `>= 4.5:1` | PASS |
| `muted-fg` / `surface-subtle` | `6.49:1` | `6.32:1` | `>= 4.5:1` | PASS |
| `primary-text` / `surface` | `8.19:1` | `8.11:1` | `>= 4.5:1` | PASS |
| `on-primary` / `primary` | `6.70:1` | `7.78:1` | `>= 4.5:1` | PASS |
| `on-primary-soft` / `primary-soft` | `8.83:1` | `9.64:1` | `>= 4.5:1` | PASS |
| `shift-fg` / `shift-soft` | `6.85:1` | `9.35:1` | `>= 4.5:1` | PASS |
| `shift-rail` / `surface` | `4.80:1` | `7.99:1` | `>= 3.0:1` | PASS |
| `urgent-fg` / `urgent-soft` | `7.28:1` | `8.63:1` | `>= 4.5:1` | PASS |
| `on-urgent` / `urgent` | `6.47:1` | `6.56:1` | `>= 4.5:1` | PASS |
| `ok-fg` / `ok-soft` | `8.15:1` | `10.99:1` | `>= 4.5:1` | PASS |
| `ok-rail` / `surface` | `7.13:1` | `9.85:1` | `>= 3.0:1` | PASS |
| `future-fg` / `future-soft` | `8.97:1` | `9.37:1` | `>= 4.5:1` | PASS |
| `border-strong` / `surface` | `3.65:1` | `3.50:1` | `>= 3.0:1` | PASS |
| `focus-ring` / `surface` | `6.70:1` | `7.13:1` | `>= 3.0:1` | PASS |

> **Rule — color is never the sole indicator:** Every status rail and urgency tint pairs with explicit text (`"Shifted"`, `"Cancelled"`, `"Due in 3h"`, `"Overdue"`, `"Granted"`, `"Not granted"`) and a distinct Phosphor icon.
> **Dark-mode check:** Uses elevated cool slate surfaces instead of `#000000` to avoid AMOLED text halation on the vivo Y300; `dynamicColor` in Compose should default to `false` once the custom theme lands so brand contrast guarantees hold (optional user toggle can remain later).

---

## 4. Typography

| Role | Family | Weights | Why |
| --- | --- | --- | --- |
| **Display & Headings** | `Instrument Sans` | `600`, `700` | Crisp geometric-humanist signage feel; compact width keeps long subject titles legible on `360px` phones. |
| **Body, Lists & UI** | `Source Sans 3` | `400`, `500`, `600` | Open apertures built for quick glancing on small screens; handles mixed English + Hinglish Latin text smoothly. |
| **Technical Mono** | `IBM Plex Mono` | `400`, `500` | Strictly for `com.whatsapp`, SHA-256 hash previews, and expanded raw URLs. **Never** for timestamps, badges, or eyebrow labels. |

- **Google Fonts:** Load `Instrument Sans:wght@600;700`, `Source Sans 3:wght@400;500;600`, `IBM Plex Mono:wght@400;500` with `display=swap`. Fallback stack: `system-ui, "Noto Sans Devanagari", sans-serif` (handles occasional Hindi script gracefully).
- **Android Compose:** Bundle static TTF files in `res/font/` for `Instrument Sans` (`600`, `700`), `Source Sans 3` (`400`, `500`, `600`), and `IBM Plex Mono` (`400`); bind strictly to `MaterialTheme.typography` (never hardcode `sp` inside Composables so Android font scaling works cleanly).
- **Tabular figures:** Apply `font-variant-numeric: tabular-nums` (`fontFeatureSettings = "tnum"` in Compose) on all class times, old/new diffs, countdowns, badge counts, and `"last captured at"` timestamps so columns align vertically.
- **Line measure:** Cap prose and message bodies at `68ch` on desktop (`< 80ch`).
- **Case discipline:** **Sentence case** everywhere (headings, nav labels, chips, buttons). No ALL-CAPS tracked labels.

### Type Scale (Web / Compose Parity)

| Token | Web Size / Line Height | Compose M3 Role | Weight | Tracking | Example |
| --- | --- | --- | --- | --- | --- |
| `display-time` | `24px / 28px` | `headlineSmall` | `700` (`Instrument Sans`) | `-0.02em` | `11:15 AM` (primary new time in hero ticket) |
| `page-title` | `22px / 28px` | `titleLarge` | `700` (`Instrument Sans`) | `-0.02em` | `Today`, `Deadlines`, `Setup` |
| `card-title` | `16px / 22px` | `titleMedium` | `600` (`Instrument Sans`) | `-0.01em` | `DBMS Lab shifted` |
| `section-title` | `14px / 20px` | `titleSmall` | `600` (`Source Sans 3`) | `0` | `Due today`, `Needs review` |
| `body` | `15px / 22px` | `bodyMedium` | `400` (`Source Sans 3`) | `0` | WhatsApp message excerpt & setup guidance |
| `body-compact` | `14px / 20px` | `bodySmall` | `400` (`Source Sans 3`) | `0` | Secondary descriptions, group subtitle |
| `label` | `13px / 18px` | `labelLarge` | `500` (`Source Sans 3`) | `0` | Button text, nav item, chip, sender name |
| `meta` | `12px / 16px` | `labelSmall` | `500` (`Source Sans 3`) | `0.01em` | `Captured 14:22`, `Phase 3` |
| `code-id` | `12px / 16px` | custom `codeSmall` | `400` (`IBM Plex Mono`) | `0` | `com.whatsapp`, `sha256: 9f2c…a14b` |

*(Minimum readable body text: `14px`; meta/timestamp floor: `12px` — no `10px`/`11px` micro-text anywhere.)*

---

## 5. Spacing, Layout, Breakpoints & Safe Areas

### 4px / 8dp Spacing Scale
| Token | Value | Use |
| --- | --- | --- |
| `--space-1` | `4px` | Tight icon-label gap inside inline badge |
| `--space-2` | `8px` | Minimum gap between adjacent touch targets; inner vertical micro-gap |
| `--space-3` | `12px` | Card internal rhythm, compact list gap |
| `--space-4` | `16px` | Mobile page horizontal gutter, primary card padding |
| `--space-5` | `20px` | Section separation on mobile |
| `--space-6` | `24px` | Desktop section spacing, dialog padding |
| `--space-8` | `32px` | Desktop page header margin, layout rail gap |

### Breakpoints & Target Viewports
- **Compact phone (`360×800`):** 1-column, `16px` gutter, sticky top header (`56px`), bottom navigation bar (`68px` + `env(safe-area-inset-bottom)`), `scroll-padding-top: 64px`, `scroll-padding-bottom: 84px`.
- **Target Android phone (`412×915`, vivo Y300):** Same fluid layout with breathing room; Revision Ticket old→new values sit cleanly side-by-side without wrapping awkward units.
- **Tablet / split screen (`768px–1023px`):** `24px` gutter, max content width `720px`, bottom bar transitions to compact centered max-width dock or left icon rail.
- **Desktop (`>= 1024px`, verified at `1440×900`):** Persistent left navigation rail (`240px`) + fluid main content column (`max-width: 780px`, left-aligned) + optional right contextual utility panel (`340px`) on `Today` showing an **interactive Side Panel phone-edge preview** (hides gracefully below `1200px` or toggles as a Sheet).

### Touch Targets & Android Safe Areas
- **Every interactive control** (nav items, buttons, switches, chips, collapse toggles, side-panel edge handle, close icon buttons): minimum `48px × 48px` hit target (`min-h-12 min-w-12` or expanded invisible hit padding around compact `32px` chips so visual density stays crisp while taps stay effortless).
- **Adjacent target gap:** `>= 8px` (`gap-2`).
- **Safe-area padding:** Top header accounts for `env(safe-area-inset-top)`; bottom nav accounts for `env(safe-area-inset-bottom)` and adds extra `pb-24` clearance on scrolling lists so the last card is never hidden behind the bottom bar.

### Structural ASCII Wireframes

**Mobile (`360×800` / `412×915`) — `Today` screen:**
```text
+--------------------------------------+
| Today          [Overlay] [Theme] [⚙] |  56px sticky top bar
| [Updates (5)] [Raw log]    [Phase 3] |  shadcn Tabs switcher
+--------------------------------------+
| 2 shifts in next 3 hours             |  single atomic live status
|                                      |
| | ▌ DBMS Lab shifted     [Shifted]   |  3px amber rail, R=16px
| |   10:00 AM  [->]  11:15 AM         |  tabular-nums Revision Ticket
| |   LT-2      [->]  CS-304           |
| |   DBMS Grp   14:22      [View chat]  |  separate columns (no middot)
|                                      |
| | ▌ OS quiz venue unsure [Review]    |  slate-cobalt rail
| |   "CR bola room 108 ya 112"        |
| |   [Confirm 108]  [Confirm 112]     |  >=48px action row
|                                      |
| | ▌ Math lecture off    [Cancelled]  |  crimson rail
| |   2:00 PM slot cleared             |
+--------------------------------------+
| [Today] [Deadlines] [Links] [Groups] [Setup] | 68px, 5 tabs max
+--------------------------------------+
```

**Desktop (`1440×900`) — `Today` screen:**
```text
+------------------+----------------------------------+-------------------------+
| Group Chaos      | Today         [Updates|Raw log]  | WhatsApp edge preview   |
| Offline · local  | 2 shifts in next 3 hours         | +---------------------+ |
|                  |                                  | | (simulated WhatsApp | |
| * Today     [P3] | [Revision Ticket: DBMS Lab]      | |  group chat chrome) | |
|   Deadlines [P3] | [Revision Ticket: OS Quiz]       | |             [Tab] < | |
|   Links     [P2] | [Revision Ticket: Math]          | |  draggable + dock   | |
|   Groups         |                                  | |  left/right buttons | |
|   Setup          |                                  | +---------------------+ |
| ---------------- |                                  | [Open full overlay]     |
| [State switcher] |                                  |                         |
| [Theme toggle]   |                                  |                         |
+------------------+----------------------------------+-------------------------+
```

---

## 6. Corner Radius & Elevation

Tiered radii signal component hierarchy (never one uniform radius everywhere):

| Token | Value | Components |
| --- | --- | --- |
| `--radius-sm` | `8px` | Badges, subject tags, phase tags, inline status pills, form inputs |
| `--radius-md` | `12px` | Inner message rows, link items, side-panel update rows, primary buttons |
| `--radius-lg` | `16px` | Primary cards, Revision Tickets, permission status card, group rows |
| `--radius-xl` | `20px` | Bottom sheets, confirmation dialogs, floating Side Panel drawer |
| `--radius-pill` | `9999px` | Watch switches, bottom-nav active indicator pill, floating edge handle |

**Elevation rule (Swiss flat discipline):**
- **Level 0 (`--gc-bg`):** Canvas, no shadow.
- **Level 1 (`--gc-surface` + `1px solid --gc-border`):** Primary cards, group rows, message groups. **No drop shadow.**
- **Level 2 (`--gc-surface-subtle`):** Inset message excerpts, source quote boxes, segmented tab track. **No drop shadow.**
- **Level 3 (floating only):** Dialogs, Sheets, and the floating WhatsApp Side Panel use `1px solid --gc-border-strong` + `0 12px 32px rgba(11, 17, 26, 0.16)` (light) / `0 16px 40px rgba(0, 0, 0, 0.50)` (dark) + scrim.

---

## 7. Icons

- **Library:** **Phosphor Icons** (`@phosphor-icons/react`), strictly `weight="regular"` across lists/headers/controls for consistent stroke weight; `weight="fill"` **only** for the currently selected bottom-navigation tab icon (mirrors Material 3 active nav state).
- **Sizes:** `16px` inline status/phase indicator, `20px` button/row leading icon, `24px` navigation bar & top-bar action icon.
- **No emojis** as structural icons, nav icons, or group markers.
- **Semantics:** Decorative icons next to visible labels get `aria-hidden="true"`. Icon-only controls (theme toggle, overlay preview, clear search, close sheet, drag alternative menu) require explicit `aria-label` (plus `aria-pressed` or `aria-expanded` where stateful).

| Concept | Phosphor Component | Android Compose Vector Equivalent |
| --- | --- | --- |
| Today / Updates | `CalendarBlank` | `ic_nav_today.xml` (24dp) |
| Raw messages | `ChatText` | existing `ic_nav_messages.xml` |
| Deadlines | `ClockCountdown` | `ic_nav_deadlines.xml` |
| Links & Files | `LinkSimple` | `ic_nav_links.xml` |
| Groups | `UsersThree` | existing `ic_nav_groups.xml` |
| Setup / Access | `ShieldCheck` | existing `ic_nav_access.xml` |
| Value shifted diff | `ArrowRight` (`aria-label="changed to"`) | `ic_shift_arrow.xml` |
| Needs review / unsure | `Question` | `ic_unsure.xml` |
| Warning / overdue / denied | `WarningCircle` | `ic_warning.xml` |
| Search | `MagnifyingGlass` | `ic_search.xml` |
| Clear / Dismiss | `X` | `ic_close.xml` |
| External link / file | `ArrowSquareOut`, `FilePdf` | `ic_open_ext.xml`, `ic_file_doc.xml` |
| Floating side panel | `SidebarSimple` | `ic_side_panel.xml` |
| Position dock (non-drag a11y) | `ArrowsVertical`, `Swap` | `ic_dock_pos.xml` |
| Theme toggle | `Sun`, `Moon` | `ic_theme_light.xml`, `ic_theme_dark.xml` |
| Delete all data | `Trash` | `ic_trash.xml` |

---

## 8. Motion & Micro-Interactions

Calm, utilitarian motion that explains state changes without slowing down a student between classes:

| Token | Duration / Curve | Usage | Reduced Motion Behavior |
| --- | --- | --- | --- |
| `--motion-press` | `100ms ease-out` | Button/card active tint & subtle `opacity: 0.88` (no layout-shifting scale bounce) | Instant state swap (`0ms`) |
| `--motion-state` | `160ms cubic-bezier(0.2, 0, 0, 1)` | Switch thumb slide, chip toggle, tab indicator pill, filter bar update | Instant |
| `--motion-enter` | `220ms cubic-bezier(0.2, 0, 0, 1)` | Expanding source-message drawer, opening Dialog/Sheet, Side Panel slide-in | Opacity/position instant |
| `--motion-exit` | `140ms cubic-bezier(0.4, 0, 1, 1)` | Closing Dialog/Sheet, hiding Side Panel (faster exit than entrance) | Instant |

- **One orchestrated moment:** When opening the **Side Panel** over the simulated WhatsApp backdrop, the edge pill glides cleanly into the rounded drawer panel (`transform: translateX`). Everything else stays crisp and fast.
- **No `transitionend` dependency:** All state changes commit synchronously in React; animations are purely visual and cancellable when rapidly tapped.
- **Global guard:** `@media (prefers-reduced-motion: reduce)` sets animation/transition durations to `0.01ms` and suppresses non-essential transforms.
- **Compose mapping:** `tween(durationMillis = 160..220, easing = FastOutSlowInEasing)` inside `AnimatedVisibility` and `animateContentSize`; honor `Settings.Global.ANIMATOR_DURATION_SCALE == 0`.

---

## 9. Component Architecture & State Matrix

All React components live under `design-prototype/src/` (keeping the Kotlin app untouched):

```text
design-prototype/src/
  components/
    ui/                     # shadcn/ui primitives (Tabs, Switch, Button, Badge, Dialog, AlertDialog, Sheet, Input, Collapsible, Tooltip)
    layout/
      AppShell.tsx          # Sticky top bar, desktop rail, mobile 5-tab bottom bar, safe-area padding
      PrototypeControls.tsx # Clean state-simulator popover (Normal / Loading / Empty / Error / Permission denied)
      PhaseBadge.tsx        # Quiet "Phase 2" / "Phase 3" scope indicator
    cards/
      RevisionTicket.tsx    # Signature old->new schedule/venue change card + unsure confirm actions
      DeadlineRow.tsx       # Urgency-grouped deadline item with tabular countdown & calendar-stub button
      LinkNoticeRow.tsx     # Searchable link/file card with subject filter & domain pill
      GroupMessagesAccordion.tsx  # Phase 1 raw messages by group, newest first, "last captured at"
      GroupPickerCard.tsx   # Phase 1 watch switch, subject tag editor trigger, status subtitle
      PermissionStatusCard.tsx    # Phase 1 notification access card + sideload tip + Setup Phase 2 cards
    overlay/
      FloatingSidePanel.tsx # Simulated WhatsApp backdrop + draggable/dockable edge pill + Sheet panel
    feedback/
      StateSurface.tsx      # Unified Empty / Loading skeleton / Error retry / Permission-denied action surface
  data/
    mockData.ts             # Made-up English & Hinglish college sample data (no real chats)
  lib/
    utils.ts                # cn(), date formatting, contrast-safe urgency helpers
  App.tsx                   # Routes/tabs, theme toggle, simulated capture state
  index.css                 # @theme tokens, light/dark variables, focus-visible & reduced-motion rules
```

### Component States

| Component | Default | Hover / Focus-Visible | Active / Pressed | Disabled / Off | Special States (`Loading`, `Empty`, `Error`, `Unsure`, `Permission Denied`) |
| --- | --- | --- | --- | --- | --- |
| **`RevisionTicket`** | `1px` border, `3px` semantic left rail, old→new diff, `"View chat"` collapsed | Border darkens to `border-strong`; `2px` focus ring on interactive triggers | Background shifts subtly to `surface-subtle` (`100ms`) | N/A (resolved shifts collapse into muted `"Acknowledged"` pill with `"Undo"`) | **Unsure (`Needs review`):** cobalt-slate rail, raw Hinglish snippet quoted, two `>=48px` confirm buttons + `"Not a shift"`. **Expanded:** reveals full message excerpt, sender, group, captured time. **Empty/Error:** handled by `StateSurface`. |
| **`DeadlineRow`** | Urgency rail (`Overdue` crimson, `Today` amber, `This week` cobalt, `Later` muted), tabular countdown, checkbox/done toggle | Focus ring outside row checkbox & `"Source"` trigger | Subtle surface tint | Completed item lowers emphasis to `muted-fg` with strikethrough and stays undoable | **Loading:** 3 calm synced gradient skeleton bars. **Empty:** `"No upcoming deadlines"` + link to `Groups` or `Raw log`. |
| **`LinkNoticeRow`** | Title, domain/file type icon (`FilePdf` / `LinkSimple`), sender + group, `"Copy link"` & `"Source"` actions | `border-strong` on hover, crisp focus ring | Copy turns briefly to `"Copied"` with `aria-live="polite"` announcement | N/A (no dead buttons — `"Open"` displays a clear prototype preview toast explaining offline-only Phase 1 limit) | **Search zero-results:** inline `"No links match '<query>'"` + `"Clear search"` button. **Error:** retry action. |
| **`GroupMessagesAccordion`** | Collapsed/expanded group header, subject chip, `"Last captured at"` tabular time, newest-first messages | Clear focus ring on accordion header (`aria-expanded`) | Subtle background press tint | Unwatched group not listed here (or shown empty hint) | **Empty:** directs user to `Setup` (notification access) and `Groups` (turn on watch switch). |
| **`GroupPickerCard`** | Group title, watch state label (`"Watching"` / `"Off"`), shadcn `Switch`, `"Tag subject"` / `"Subject: DBMS"` chip | Focus ring on switch and chip | Switch thumb slides `160ms`; immediate label + status color change | Off state uses calm `muted-fg` subtitle (`"Off, messages ignored"`), zero captured count | **Editing:** opens accessible `Dialog` (`Subject tag`) with inline validation, `Save` and `Cancel`. **Empty:** `"No groups detected yet"`. |
| **`PermissionStatusCard`** | `Granted` (`ok-soft` + `ShieldCheck`) with `"Manage notification access"` action | Focus ring on CTA & `"App Info"` link | Solid press shift | N/A | **Permission denied:** `urgent-soft` + `WarningCircle` + step-by-step sideloaded APK `"Allow restricted settings"` tip + `"Simulate grant"` demo control inside Prototype Controls. **Delete all data:** `AlertDialog` confirmation with destructive button and dismissible status banner. |
| **`FloatingSidePanel`** | Edge pill handle docked on right edge over simulated WhatsApp chat (`Off` by default in `Setup`, toggleable on/off) | Focus ring on pill, dock controls, hide/off buttons | Dragging repositions vertically and snaps to left/right edge | Off removes the tab completely and shows stopped status | **Open:** slides into rounded panel (`Sheet`-style backdrop), closes on outside tap or `Esc`, groups recent messages/cards by subject. **A11y drag alternative (WCAG 2.2 AA):** `"Move up"`, `"Move down"`, `"Dock left / right"` buttons inside panel header. **Permission denied:** shows fallback message confirming the main app keeps working. **Lock-screen note:** `"Message text hidden on lock screen"`. |
| **`StateSurface`** | Quiet bordered card on canvas | Focus ring on primary recovery CTA | Standard button press | N/A | Handles **Loading** (single synced shimmer, static when reduced motion), **Empty** (actionable CTA), **Error** (what failed + how to retry, never apologetic filler), **Permission Denied** (direct link to `Setup`). |

### Interactive Prototype State Controls
A compact **"Demo states"** button in the header (accessible on desktop & mobile, clearly separated from app chrome) lets you and Playwright test every required state without mutating real data:
- Scenario switch: `Normal` / `Loading` / `Empty` / `Error` / `Permission denied`
- Theme switch: `Light` / `Dark`
- Side panel overlay toggle: `Open WhatsApp preview`
- Phase 1-only filter toggle (`Show Phase 1 only` vs `All phases`) so you can compare today's real Android scope side-by-side with Phase 2/3 designs.

---

## 10. Copywriting & Made-Up Sample Data Rules

- **Voice:** Active voice, sentence case, plain user terms. `"Turn on access"` / `"Save tag"` / `"Delete all data"` / `"Clear search"`. Same verb across trigger and confirmation (`"Delete all"` → `"Deleted all saved messages and groups"`).
- **Errors & empty states:** State what happened and what to do next. No apologies, no vague copy, no exclamation-mark hype.
- **Sample data (100% fictional English + Hinglish, zero real chats):**
  - Groups: `CS-B Official Notices` (`CS`), `DBMS Lab Section 2` (`DBMS`), `OS & Systems 2026` (`OS`), `Applied Math III` (`Math`), `Hostel Mess & LostFound` (unwatched by default).
  - Example Hinglish messages:
    - *"Kal subah 10 baje wali DBMS lab 11:15 pe shift ho gayi hai, LT-2 ki jagah CS-304 mein hogi."*
    - *"Assignment 3 PDF aaj raat 11:59 tak LMS pe upload kar dena, late submission nahi chalega."*
    - *"Bhai OS quiz room 108 ya 112 mein hai, sir ne abhi confirm nahi kiya."*
    - *"Notes ka drive link ye raha: https://drive.example.edu/math3-unit2"*
    - *"Aaj Mess mein paneer bana hai ya aloo?"* (shown only inside unwatched / noise-filtered example!)
- **vivo Y300 setup copy** (inside `Setup → Side panel [Phase 2]`): Clear step-by-step instructions for `SYSTEM_ALERT_WINDOW` (floating windows), `POST_NOTIFICATIONS` (Android 13+), Funtouch OS **Autostart**, and **Background battery usage** — explaining *each* permission before asking.

---

## 11. Step 3 Verification & Step 4 Android Port Plan (Preview)

### Step 3 — Playwright Verification (`design-prototype/`)
- Test every interaction: 5 bottom tabs + `Today` `Updates`/`Raw log` switch, `RevisionTicket` expand/confirm/undo, `Deadline` completion toggle, `Links` live search + clear + copy feedback, `Groups` watch switch + subject `Dialog` save/cancel/validation, `Setup` delete-all `AlertDialog` + dismissible banner, `FloatingSidePanel` open/outside-tap close/`Esc` close/drag + dock-left/right/move-up/down buttons, Demo states (`Loading`, `Empty`, `Error`, `Permission denied`), keyboard-only navigation & visible focus rings, and `prefers-reduced-motion: reduce`.
- Capture and inspect screenshots at all **6 combinations**:
  - `360×800` (Light & Dark)
  - `412×915` (Light & Dark — vivo Y300 width)
  - `1440×900` (Light & Dark — Desktop)
- Fix any layout overflow, clipped text, low contrast, focus obstruction, or visual clutter, then re-capture and share final screenshots + honest notes on anything imperfect.

### Step 4 — Jetpack Compose Port (Only After Prototype Approval)
- Translate CSS `--gc-*` variables directly into `Theme.kt` (`LightColorScheme`, `DarkColorScheme`, and `LocalGroupChaosColors` `CompositionLocalProvider`).
- Bundle `Instrument Sans` & `Source Sans 3` into `res/font/` and wire `Type.kt` (`MaterialTheme.typography`).
- Keep `NotificationListenerService`, `MessageHasher`, Room schema, 72h `CleanupWorker`, and zero-`INTERNET` Phase 1 privacy guarantees unchanged.
- Validate on **vivo Y300** with Compose UI tests and device screenshots.

---

## Approval Gate

Before I scaffold `design-prototype/` or write any React/TSX/CSS code, please review this design system and confirm:
1. Palette (**cool daylight paper + slate ink + Signal Cobalt + Notice Amber + Urgent Crimson + Captured Emerald**), and dark mode slate palette.
2. Typography (`Instrument Sans` + `Source Sans 3` + `IBM Plex Mono` for technical IDs only).
3. Navigation (**5 tabs**: `Today`, `Deadlines`, `Links`, `Groups`, `Setup`, with Phase 1's raw `Messages` log inside `Today → Raw log` and the `Side panel` preview launched from `Setup` / header).
4. Component architecture & the **Revision Ticket** signature pattern.

Reply with any changes you want, or **"Approve"** to start Step 2 (`design-prototype/`).
