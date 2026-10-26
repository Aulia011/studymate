---
name: Academic Momentum
colors:
  surface: '#fbf8ff'
  surface-dim: '#dad9e4'
  surface-bright: '#fbf8ff'
  surface-container-lowest: '#ffffff'
  surface-container-low: '#f4f2fe'
  surface-container: '#eeedf8'
  surface-container-high: '#e8e7f2'
  surface-container-highest: '#e3e1ed'
  on-surface: '#1a1b23'
  on-surface-variant: '#434653'
  inverse-surface: '#2f3038'
  inverse-on-surface: '#f1effb'
  outline: '#747684'
  outline-variant: '#c4c5d5'
  surface-tint: '#2f56c2'
  primary: '#0038a4'
  on-primary: '#ffffff'
  primary-container: '#2a52be'
  on-primary-container: '#c5d0ff'
  inverse-primary: '#b5c4ff'
  secondary: '#795900'
  on-secondary: '#ffffff'
  secondary-container: '#ffbf00'
  on-secondary-container: '#6d5000'
  tertiary: '#6c3300'
  on-tertiary: '#ffffff'
  tertiary-container: '#8f4600'
  on-tertiary-container: '#ffc6a1'
  error: '#ba1a1a'
  on-error: '#ffffff'
  error-container: '#ffdad6'
  on-error-container: '#93000a'
  primary-fixed: '#dce1ff'
  primary-fixed-dim: '#b5c4ff'
  on-primary-fixed: '#00164d'
  on-primary-fixed-variant: '#073daa'
  secondary-fixed: '#ffdfa0'
  secondary-fixed-dim: '#fbbc00'
  on-secondary-fixed: '#261a00'
  on-secondary-fixed-variant: '#5c4300'
  tertiary-fixed: '#ffdcc6'
  tertiary-fixed-dim: '#ffb786'
  on-tertiary-fixed: '#311300'
  on-tertiary-fixed-variant: '#723600'
  background: '#fbf8ff'
  on-background: '#1a1b23'
  surface-variant: '#e3e1ed'
typography:
  display-lg:
    fontFamily: Inter
    fontSize: 32px
    fontWeight: '700'
    lineHeight: 40px
    letterSpacing: -0.02em
  display-lg-mobile:
    fontFamily: Inter
    fontSize: 28px
    fontWeight: '700'
    lineHeight: 36px
    letterSpacing: -0.01em
  headline-lg:
    fontFamily: Inter
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 32px
    letterSpacing: -0.01em
  headline-md:
    fontFamily: Inter
    fontSize: 20px
    fontWeight: '600'
    lineHeight: 28px
    letterSpacing: 0em
  headline-sm:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '600'
    lineHeight: 24px
    letterSpacing: 0em
  title-md:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '500'
    lineHeight: 24px
    letterSpacing: 0.01em
  body-lg:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
    letterSpacing: 0.01em
  body-md:
    fontFamily: Inter
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
    letterSpacing: 0.015em
  body-sm:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: '400'
    lineHeight: 16px
    letterSpacing: 0.02em
  label-lg:
    fontFamily: Inter
    fontSize: 14px
    fontWeight: '500'
    lineHeight: 20px
    letterSpacing: 0.01em
  label-md:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0.03em
  label-sm:
    fontFamily: Inter
    fontSize: 11px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0.04em
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  gutter: 1rem
  gutter-sm: 0.75rem
  margin: 1rem
  margin-sm: 0.75rem
  margin-lg: 1.5rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 0.75rem
  space-lg: 1rem
  space-xl: 1.5rem
---

## Brand & Style

The design system targets undergraduate and postgraduate university students navigating intense schedules, conflicting project timelines, and high-stakes exam periods. The brand persona blends focused scholastic discipline with approachable utility: calm under pressure, rigorously structured, yet encouraging and energetic.

The overarching design aesthetic is an evolution of **Material Design 3 (M3) Modernism**, pairing structured spatial rigor with high-clarity color compartmentalization. It eliminates collegiate decorative clutter in favor of scannable priority hierarchies, functional tonal containers, and tactile directness that reduces cognitive load during crunch periods.

## Colors

The palette adheres strictly to WCAG 2.1 AA contrast requirements (>= 4.5:1 for body copy and core graphical controls). It deploys an expressive tripartite priority taxonomy to map urgency directly to deadline severity.

### Palette Architecture
- **Primary (`#2A52BE` - Royal Blue)**: Anchor for primary actions, navigational landmarks, and brand presence.
  - Primary Container: `#E0E8FF` (Text/Icon on Container: `#001A6E`)
- **Secondary / Accent (`#FFBF00` - Amber Gold)**: Strategic focal highlights, milestone completions, streaks, and focus metrics.
  - On-Secondary: `#3A2800`
- **Surface Roles (Light)**:
  - Surface: `#F8F9FA`
  - Surface Variant: `#E1E2EC`
  - On-Surface: `#1A1C1E`
  - On-Surface Variant: `#44464F`
  - Outline: `#757780`
  - Outline Variant: `#C5C6D0`
- **Surface Roles (Dark)**:
  - Surface: `#121212`
  - Surface Container: `#1E1F22`
  - Surface Variant: `#282A2F`
  - On-Surface: `#E3E2E6`
  - On-Surface Variant: `#C5C6D0`

### Semantic Academic Priority Roles
- **Priority High (`#D32F2F` - Crimson Red)**: Urgent assignments (<24h), missed cutoffs, examination alerts.
  - Container: `#FFDAD6` | On-Container: `#410002`
- **Priority Medium (`#F57C00` - Amber Orange)**: Deadlines within 3–5 days, group deliverables.
  - Container: `#FFE0B2` | On-Container: `#4E2600`
- **Priority Low (`#388E3C` - Forest Green)**: Reading milestones, asynchronous study goals, completed tasks.
  - Container: `#C8E6C9` | On-Container: `#002105`

## Typography

The type system is anchored in **Inter** to ensure maximum legibility across dense dashboard layouts, micro-calendars, and course detail sheets on Android and iOS displays.

- **Display Large**: Used sparingly for empty state titles, primary dashboard onboarding greetings, and focus timer readouts.
- **Headline Medium**: The core anchor for page titles, modal sheets, and assignment category splits.
- **Body Medium**: The primary workhorse for task titles, syllabus notes, and assignment descriptions.
- **Label Small**: Reserved for deadline tags, status micro-badges, course code pills (e.g., `CS-204`), and navigation bar micro-copy.

## Layout & Spacing

The layout is built for native mobile environments using a fluid 4-column responsive grid conforming to Android's 360dp–412dp baseline. 

- **Outer Margins**: Constant `16px` (`margin`) outer edge margin on standard smartphones, collapsing to `12px` (`margin-sm`) on compact devices (<360dp) and expanding to `24px` (`margin-lg`) on small tablets.
- **Internal Column Gutters**: `16px` (`gutter`) for general layout divisions; `12px` (`gutter-sm`) for compact horizontal scrolling task rows and dashboard widgets.
- **Spacing Scale Rhythm**: Multiples of 4dp/8dp enforce vertical harmony. Form labels sit `4px` (`space-xs`) above inputs; list items inside cards separate by `8px` (`space-sm`); stacked card groups separate by `16px` (`space-lg`).

## Elevation & Depth

This system translates Material Design 3 elevation via calibrated surface color mixing and soft, multi-layered ambient shadows tinted subtly by the surface background.

- **Level 0 (Flat Surface)**: `0px` shadow. Background `#F8F9FA` (light) or `#121212` (dark).
- **Level 1 (Card Default / Inactive Surface)**: Low elevation. Light mode relies on a subtle tint overlay plus `0px 1px 3px rgba(0, 0, 0, 0.08), 0px 1px 2px rgba(0, 0, 0, 0.04)`.
- **Level 2 (Cards Hovered / Pressed / Active Chips)**: `0px 2px 6px rgba(0, 0, 0, 0.10), 0px 1px 4px rgba(0, 0, 0, 0.06)`.
- **Level 3 (Floating Action Button & Bottom App Bar)**: `0px 4px 12px rgba(0, 26, 110, 0.12), 0px 2px 6px rgba(0, 0, 0, 0.08)`.
- **Level 4 (Modal Bottom Sheets / Dialogs)**: `0px 8px 24px rgba(0, 0, 0, 0.16), 0px 4px 8px rgba(0, 0, 0, 0.08)`.

In dark mode, physical shadows soften in visibility; elevation is indicated primarily via progressively lighter M3 surface-container steps (`#1E1F22` to `#2D2F35`).

## Shapes

The geometric framework balances approachable organic corners with structural discipline. Distinct corner profiles prevent visual fatigue while grouping interactive targets logically:

- **Cards & Task Panels (`16px` / `rounded-2xl`)**: Provides clear perimeter grouping for academic modules, courses, and day-planner boards.
- **Buttons & Core CTAs (`12px` / `rounded-xl`)**: Balances ergonomic tap responsiveness with intentional structure.
- **Text Inputs & Date Pickers (`8px` / `rounded-lg`)**: Structured rectangular presence optimized for fast typographic scanning.
- **Chips, Badges, & FABs (`9999px` / `rounded-full`)**: Maximum pill geometry reserved for filters, deadline priority tags, and circular action buttons.

## Components

### Buttons
- **Filled Primary**: Background `#2A52BE`, text `#FFFFFF`, border-radius `12px`, height `48px` (minimum touch target). Padding `0 24px`. Text style `label-lg`.
- **Secondary (Tonal)**: Background `#E0E8FF`, text `#001A6E`, border-radius `12px`, height `48px`. Used for secondary actions (e.g., "Add Subtask").
- **Floating Action Button (FAB)**: Primary surface `#2A52BE` or Secondary `#FFBF00` for active timers. Dimensions `56x56px` with `16px` corner radius or standard circular `rounded-full`. Icon `24px` centered.

### Priority Badges & Chips
- **Filter Chips**: Height `32px`, border-radius `9999px`. Unselected: border `1px solid #C5C6D0`, text `#44464F`. Selected: background `#E0E8FF`, text `#001A6E`, border `none`.
- **Priority Indicators**: Height `24px`, padding `0 10px`, border-radius `9999px`.
  - High: Background `#FFDAD6`, text `#410002`.
  - Medium: Background `#FFE0B2`, text `#4E2600`.
  - Low: Background `#C8E6C9`, text `#002105`.
  - Typography: `label-sm` with upper/sentence casing.

### Cards & Task Rows
- **Standard Task Card**: Background `#FFFFFF` (dark mode `#1E1F22`), radius `16px`, padding `16px`. Elevation Level 1. Features a left-side `4px` accent bar corresponding to the course color or priority status.
- **Compact List Item**: Transparent background, active divider border bottom `1px solid #E1E2EC`, min-height `56px`. Checkbox aligned left, meta tag and due-time aligned right.

### Input Fields
- **Filled Text Field**: Background `#E1E2EC` with 40% opacity, bottom stroke `2px solid #757780`, focused bottom stroke `2px solid #2A52BE`, top-left/top-right radius `8px`.
- **Outlined Text Field**: Border `1px solid #757780`, focused border `2px solid #2A52BE`, border-radius `8px`, inner padding `16px 12px`. Labels float into the border cut-out using `label-sm`.

### Checkboxes & Radio Controls
- **Task Complete Checkbox**: Width/height `20px`, corner-radius `6px`. Unchecked: border `2px solid #757780`. Checked: background `#2A52BE`, border `2px solid #2A52BE`, white checkmark icon.

### Navigation Components
- **M3 Bottom Navigation Bar**: Fixed height `80px`, background `#F8F9FA` with Level 2 surface overlay. 3 to 4 destinations: Tasks, Calendar, Focus, Profile. Active indicator is an elongated pill (`64x32px`) in `#E0E8FF` with icon in `#001A6E`. Inactive icon in `#44464F`.