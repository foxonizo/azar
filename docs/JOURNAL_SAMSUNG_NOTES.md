# Azar Journal — Samsung Notes–style design, schema and roadmap

This document is the design + delivery reference for the diary/note-taking
upgrade in Azar (آذر). It covers:

1. the One UI–inspired visual language,
2. a screen-by-screen UI/UX breakdown and Compose component hierarchy,
3. the layered data schema for hybrid rich-text / vector-ink / media notes,
4. the phased roadmap separating what shipped in the MVP from advanced Samsung
   Notes capabilities.

The implementation stays inside Azar's constraints: Kotlin + Compose Material 3,
RTL-first Persian UI, `minSdk 26` / `targetSdk 35`, DataStore + manual DI, no
Room/KSP/Hilt/Media3/WorkManager, pure `:domain`, and a release APK far below
50 MB.

---

## 1. Visual language

| Token | Choice |
| --- | --- |
| Aesthetic | One UI–style calm surfaces: warm off-white background, white cards, soft pastel accents, generous whitespace |
| Shape | 16–24 dp rounded cards/sheets; 22 dp library cards, 18 dp paper sheet, 16 dp dialogs/buttons, pill chips |
| Typography | Vazirmatn everywhere; Lalezar, Aref Ruqaa and Noto Nastaliq Urdu available for note text; splash «آذر» uses Noto Nastaliq Urdu |
| Direction | Full RTL (`layoutDirection="rtl"`, Persian digits via `PersianDigits`, Jalali dates via `DateFormatters`) |
| Themes | Light / dark / system. Journal paper switches to charcoal `#211E2C` in dark theme unless the note has an explicit background colour; every text/ink colour passes through `readableInkColor()` so it stays legible when the paper flips |
| Paper templates | Plain, ruled, dotted, grid and daily-log (`DIARY` with a soft header band), drawn behind content on a rounded sheet |
| Motion | Short Material transitions only: drawer, bottom sheets, ink dialog, autosave with no spinners |

Persian labels used in the UI are quoted below. The primary source of strings is
`app/src/main/res/values/strings.xml`.

---

## 2. Screen-by-screen UX breakdown

### 2.1 Journal Library — «دفتر خاطرات» tab inside «برنامه»

Entry point: bottom tab **برنامه** → chip **دفتر خاطرات**. The planner header is
hidden here (the library owns the top bar); the planner chip row stays above so
switching to کارها/سالگردها remains one tap away.

**Layout (top → bottom, RTL):**

1. **Top app bar**
   - Hamburger («باز کردن منو») at the right/start edge opens the navigation drawer.
   - Screen title: current filter name, default **دفتر خاطرات**.
   - Search icon switches the bar into a rounded search field with placeholder
     «جست‌وجو در عنوان، متن، برچسب، پوشه یا تاریخ…». Search is local, case-insensitive
     and includes `#tag` matching, folders, Persian title/text, captions, Jalali
     date and ISO date.
   - Overflow (⋮, «نمایش و مرتب‌سازی») groups view mode and sort mode:
     - Views: **نمای شبکه‌ای** (two-column cards with paper preview),
       **نمای فهرستی** (thumbnail + excerpt), **نمای ساده** (compact rows).
     - Sort: **تاریخ ویرایش** (default), **تاریخ ایجاد**, **عنوان**. Pinned notes
       always float above the active sort.
2. **Context hint**
   - In **سطل زباله** a small line explains: «یادداشت‌های حذف‌شده تا ۳۰ روز قابل بازیابی هستند.»
3. **Content**
   - Empty library: book icon, «دفتر خاطراتت هنوز یادداشتی ندارد» and a hint to use
     «یادداشت جدید». Empty search: «چیزی پیدا نشد». Empty trash: «سطل زباله خالی است».
   - Grid card: rounded paper preview (actual template + background colour) with
     title (falls back to Shamsi date), 4-line text excerpt, media thumbnail,
     ink glyph, Jalali day/month, then a footer with folder colour + name, tags,
     and badges for pinned 📌 / favourite ★ / locked 🔒. Trash cards show the
     remaining recovery days in red («۲۹ روز مانده»).
   - List card: 76×94 dp paper thumbnail, title, 2-line excerpt, folder dot/tags
     and badges. Simple row: coloured dot, title, Shamsi date and badges.
4. **New note FAB**
   - «یادداشت جدید +» in the bottom-left (RTL end) corner, hidden in trash and
     selection modes. Opens a brand-new note dated today.

**Right-side navigation drawer (`ModalNavigationDrawer`, RTL = right):**

- Header: book icon + «دفتر خاطرات».
- Scope filters with live counts: **همه یادداشت‌ها**, **علاقه‌مندی‌ها**, **قفل‌شده**.
- **پوشه‌ها**: distinct non-empty folder names shown with a deterministic colour
  dot and count. Selecting one filters the library to that folder; the folder
  name becomes the top-bar title.
- **برچسب‌ها**: `#tag` list with counts.
- **سطل زباله**: soft-deleted notes. The drawer body is vertically scrollable so
  trash always remains reachable as folders/tags grow.
- The project deliberately avoids nested folder rows in the MVP; see roadmap.

**Long-press multi-select:**

- Long-pressing any card enters selection mode; the top bar swaps to a close
  button, «N انتخاب‌شده» and a horizontally scrollable action strip.
- Active notes: **سنجاق/برداشتن سنجاق**, **قفل/باز کردن قفل**, **انتقال به پوشه**,
  **تکثیر**, **حذف** (moves to trash).
- Trash notes: **بازیابی**, **حذف همیشگی**.
- Selecting a note in normal mode opens it; a locked note first asks for the
  4-digit PIN. The first time any note is locked the app asks the user to choose
  that PIN (`JournalSetPinDialog`). Unlocked IDs live in an in-memory session set
  so the PIN is not asked twice on the way into the editor; it resets with the
  process.

**Locking notes:** PIN is stored in DataStore (`journal_pin`), never shown. The
editor re-checks the gate for direct deep links (for example from a day board),
so a locked note never flashes its content.

### 2.2 Note Editor — `JournalScreen` (`/journalNew/{date}`, `/note/{date}/{id}`)

Entry points: library FAB, library card tap, day-board «نوشتن صفحه» (opens the
first active note of that day or an empty draft), widget/notification deep links.
The route `/journal/{date}` is kept for backward compatibility.

**Top app bar (on paper-tinted background):**

- Back/save arrow («بازگشت»): manual save checkpoint + pop. System back is
  intercepted by `BackHandler` and runs the same save path, so even an edit made
  right before back is persisted.
- Title block: «یادداشت» + Shamsi date subtitle.
- Insert **+** («افزودن مورد»): opens the insert bottom sheet.
- **قلم** quick button (above the paper): enters inline drawing mode directly
  on the note page (no separate drawing screen).
- Read-mode eye toggle («حالت مطالعه» / «خروج از حالت مطالعه»): disables all text
  edits, hides insert/toolbars and block delete controls while keeping the
  document scrollable and video playable.
- Overflow (⋮, «بیشتر»):
  - **قالب صفحه** — plain / ruled / dotted / grid / daily log.
  - **رنگ زمینه** — theme default (smart light/dark) + warm, sepia, pink, mint,
    sky, charcoal, midnight swatches.
  - **پوشه** — free-text folder with quick picks of existing folders.
  - **برچسب‌ها** — comma/ZWNJ/space separated tags, `#` stripped and de-duplicated.
  - **افزودن به علاقه‌مندی‌ها / حذف از علاقه‌مندی‌ها**
  - **سنجاق به بالا / برداشتن سنجاق**
  - **قفل کردن / باز کردن قفل** (asks for PIN the first time)
  - **خروجی و اشتراک متن** — system text share sheet.
  - **خروجی تصویر (PNG)** and **خروجی PDF** — rendered offline from the layered
    model and shared through `FileProvider` (`${applicationId}.notes`). Long notes
    paginate into multiple A4 PDF pages.
  - **حذف** — moves the note to trash (30-day recovery) and closes the editor.

**Document surface (`JournalSheet`):**

- Rounded 18 dp paper sheet using the chosen template and background colour.
- Editable title (`BasicTextField`) with the Shamsi date as placeholder/default
  title, so an untitled note still reads as a dated diary entry in the library.
- Blocks render top-to-bottom inside a scrollable column:
  - **Text blocks** — seven styles (body, title, subtitle, quote, bullet,
    numbered, checklist) with automatic numbering for consecutive numbered items.
    Quote blocks get a rose start-side accent and tinted card; checklists are
    interactive boxes with strikethrough on checked items.
  - **Media groups** — consecutive photos, videos and drawings are placed on a
    rounded collage stage, each with a **dedicated caption strip below the image**
    so captions never overlap the picture. Hold a picture and drag to move it,
    drag the round corner handle (appears when selected) to resize, or tap the
    picture / ✎ button to open the edit sheet with caption, size, X/Y position
    and rotation sliders. A small hint under the stage explains the gestures.
  - **Legacy ink blocks** — old `INK` blocks from earlier builds are still shown
    as static stroke previews and can be deleted.
  - **Dividers** — thin accent line.
- When the block is empty a Persian hint explains how to start.
- A page-level vector ink layer (`page.ink`) is drawn over the sheet; in drawing
  mode the sheet gets a highlighted border and a hint chip at the top.
- On dark paper the text/ink colours are automatically inverted/lightened by
  `readableInkColor`; highlight colours stay as chosen.

**Insert bottom sheet («افزودن مورد»):**

FlowRow of 10 options: متن، تیتر، تیتر فرعی، نقل‌قول، لیست نقطه‌ای، لیست شماره‌دار،
چک‌لیست، خط جداکننده، عکس، ویدیو. Photos/videos come from the system picker and are
copied into private storage. Drawing and handwriting are not in this sheet: they
live in the page-level pen mode so there is no separate drawing screen.

**Text toolbar (appears under the sheet when a text block is focused):**

- Row 1: style chips (متن/تیتر/…/چک‌لیست) + delete.
- Row 2: font chips (وزیر/لاله‌زار/عرف/نستعلیق), size − / value / +, bold, italic,
  underline, strikethrough, align start/center/end/**justify**, indent
  increase/decrease (0–6 levels), RTL/LTR toggle.
- Row 3: six ink colours and six highlight swatches (including no-highlight).
- All formatting is saved immediately through the same 450 ms debounced autosave
  and manual back-save as text.

**Inline drawing mode on the note page («قلم»):**

- Tapping **قلم** activates a transparent ink canvas over the note sheet itself
  (the page border lights up and a hint chip appears). No separate dialog or
  blank drawing page is opened; existing notes stay visible underneath.
- Tools in the bottom strip: **خودکار** (pen), **مداد** (pencil), **ماژیک**
  (marker), **هایلایتر** (highlighter), **پاک‌کن** (touch eraser removing strokes
  near the finger), six colour swatches, thickness and opacity sliders.
- **تمام** exits drawing mode, **پاک کردن همه** clears the layer (undoable), and
  واگرد/از نو keep a 60-step history. Leaving read-only or pressing back saves via
  the same autosave path.
- Strokes are stored as normalized `x,y` point lists in `0..1` on `JournalPage.ink`,
  so they stay crisp in the editor and in PNG/PDF exports.
- Pressure/calligraphy/fountain nibs, area eraser, lasso, shape assist, eyedropper,
  favourite pens and straight highlighter are scoped in the roadmap below.

**Read-only mode:** toggled from the eye icon; title field is disabled, insert
and delete controls disappear, text toolbar is hidden, and the library still
respects locks. Metadata menu items remain available for organizing.

**Locked-note gate:** if a locked note is opened without an unlocked session
(for example from the day board), the screen shows a lock illustration, note
date and «باز کردن قفل»; the PIN dialog is shown immediately and cancel returns
to the previous screen.

**Other overlays:**

- `InsertItemSheet`, `TemplatePickerDialog`, `BackgroundPickerDialog`,
  `JournalFolderDialog`, `JournalTagsDialog`, `JournalSetPinDialog`,
  `JournalEnterPinDialog`, `MediaEditSheet` (caption, video playback, size/X/Y/
  rotation sliders, delete), `JournalVideoDialog`, export share chooser.

### 2.3 Connected surfaces

- **Day board** — «دفتر خاطرات» section lists active note cards for the day and
  «نوشتن صفحه» opens the editor. Trashed notes are excluded from counts/cards.
- **Day summary / notification / widgets** — `PlannerQueries.journalPagesOn`
  excludes trashed notes; `WidgetData` and calendar markers skip trashed pages
  so deleting a note does not leave ghost markers.
- **Planner chips** — کارها، شخصی، دفتر خاطرات، سالگردها remain one row above
  the library.
- **Settings** (related visual-round changes) — grouped sections with rounded
  cards: ظاهر، اعلان‌ها، زنگ هشدار (sound picker + **صدای زنگ هشدار** volume
  slider 0–100% + test), یادآوری‌ها، اوقات شرعی، پایش سلامت بانوان، تقویم، درباره.
  The alarm volume is app-level (`AppSettings.alarmVolume`) and is passed to every
  `AlarmPlayer.play(...)` call instead of mutating the system alarm stream.

---

## 3. Component hierarchy

### 3.1 Library (`JournalLibrary.kt`)

```text
PlannerScreen
└─ PlannerTab.JOURNAL
   └─ JournalLibraryContent
      ├─ ModalNavigationDrawer (testTag: journal-library)
      │  ├─ ModalDrawerSheet
      │  │  └─ Column(verticalScroll)
      │  │     ├─ Header (MenuBook + «دفتر خاطرات»)
      │  │     ├─ DrawerItem(All / Favorites / Locked)
      │  │     ├─ Folder section (colored dot + count)
      │  │     ├─ Tag section (#tag + count)
      │  │     └─ DrawerItem(Trash)
      │  └─ Content Box
      │     ├─ SelectionBar (close + count + horizontal actions)
      │     │  or SearchBar (BasicTextField in rounded surface)
      │     │  or TopBar (hamburger, title, search, view/sort menu)
      │     ├─ optional trash hint
      │     ├─ EmptyState / LazyVerticalGrid(NoteGridCard)
      │     │  / LazyColumn(NoteListCard | NoteSimpleRow)
      │     └─ ExtendedFloatingActionButton (testTag: journal-library-fab)
      └─ Dialogs: JournalFolderDialog, JournalSetPinDialog, JournalEnterPinDialog
```

### 3.2 Editor (`JournalScreen.kt`, `JournalPaper.kt`, `JournalTextStyle.kt`)

```text
JournalScreen
├─ LockedNoteGate (when a locked note is not in JournalUnlockSession)
│  └─ JournalEnterPinDialog
└─ Column (testTag: journal-screen, paper background, imePadding, BackHandler)
   ├─ TopBar
   │  ├─ Back IconButton → finish() (saveNow + onBack)
   │  ├─ Title + Shamsi subtitle
   │  ├─ Read-mode toggle
   │  ├─ Add-item IconButton (testTag: journal-add-item)
   │  └─ Overflow DropdownMenu (template/background/folder/tags/favorite/pin/lock/export/share/trash)
   ├─ «قلم» quick button (testTag: journal-draw-fab) → drawMode
   ├─ Box(weight 1f) = note sheet + page ink overlay
   │  ├─ JournalSheet
   │  │  └─ JournalPaperBackground (Canvas template)
   │  │     └─ Column (testTag: journal-editor, vertical scroll)
   │  │        ├─ Title BasicTextField (Shamsi placeholder)
   │  │        ├─ Doc items (buildJournalDocItems):
   │  │        │  ├─ TextBlockEditor (quote / bullet / numbered / checklist / body)
   │  │        │  ├─ AutoMediaGallery → MediaStageItem (free move/resize + caption strip)
   │  │        │  ├─ InkBlockView (legacy static ink blocks)
   │  │        │  └─ HorizontalDivider
   │  │        └─ Empty hint
   │  ├─ Canvas (testTag: journal-ink-overlay) → draws page.ink + active stroke
   │  ├─ drawing-mode hint chip
   │  └─ JournalPageInkToolbar (testTag: journal-draw-toolbar, replaces text toolbar while drawing)
   └─ JournalTextToolbar (only when a text block is active, not read-only, not drawing)
      ├─ style chips + delete
      ├─ font/size/bold/italic/underline/strike/align/justify/indent/RTL chips
      └─ colour + highlight swatches

Overlays owned by JournalScreen:
├─ InsertItemSheet (testTag: journal-insert-sheet)
├─ MediaEditSheet (caption, size/X/Y/rotation sliders, video, delete)
├─ JournalVideoDialog
├─ TemplatePickerDialog, BackgroundPickerDialog
├─ JournalFolderDialog, JournalTagsDialog
└─ JournalSetPinDialog
```

### 3.3 State & data flow

```text
DataStore("planner") ── Flow<PlannerData> ── PlannerViewModel.data
        │                                          │
        │ saveJournalPage / trash / restore        ├─ JournalLibraryContent filters/sorts locally
        │ purgeExpiredTrash on refreshDerivedState ├─ JournalScreen working snapshot
        ▼                                          │     └─ 450 ms debounced autosave + back save
PlannerRepository (JSON encode/decode)             └─ PlannerQueries.activeJournal / trashedJournal
        │
        └─ PhotoStore (files/photos: jpg/png/mp4 + video thumbs)
                 └─ JournalExport renderer → files/note_exports → FileProvider share
```

---

## 4. Data schema

### 4.1 Implemented persistence (DataStore JSON, version 2)

All planner data lives in one atomic JSON document under the `planner` DataStore
(`planner_json`). Unknown keys are ignored and new fields have defaults, so old
documents keep loading.

```jsonc
{
  "version": 2,
  "journal": [
    {
      "id": "uuid",
      "date": "2026-12-16",              // ISO LocalDate
      "title": "غروب امروز",             // blank = default Shamsi date title
      "paper": "LINED",                  // PLAIN | LINED | DOTTED | GRID | DIARY
      "backgroundColor": 0,              // 0 = theme paper; else ARGB Long
      "folder": "خاطرات روزانه",          // "" = no folder
      "tags": ["غروب", "خانه"],
      "favorite": false,
      "pinned": false,
      "locked": false,
      "trashedAt": null,                 // epoch ms; purge after 30 days
      "createdAt": 1760000000000,
      "updatedAt": 1760000000000,
      "ink": [                           // page-level vector ink layer
        {
          "points": [0.42, 0.18, 0.55, 0.16], // normalized to the sheet
          "color": 4281029696,
          "width": 0.015,
          "opacity": 1.0,
          "tool": "PEN"
        }
      ],
      "blocks": [
        {
          "id": "uuid",
          "kind": "TEXT",                // TEXT | PHOTO | VIDEO | DRAWING | INK | DIVIDER
          "text": "…",
          "font": "VAZIR",               // VAZIR | LALEZAR | AREF | NASTALIQ
          "fontSize": 18,                // 10..48
          "color": 4281029696,           // ARGB Long
          "bold": false, "italic": false, "underline": false, "strike": false,
          "highlight": 0,                // 0 = none
          "style": "BODY",               // BODY | TITLE | SUBTITLE | QUOTE | BULLET | NUMBERED | CHECKLIST
          "checked": false,
          "align": "START",              // START | CENTER | END | JUSTIFY
          "direction": "RTL",            // RTL | LTR
          "indent": 0,                   // 0..6
          "mediaId": "", "thumbId": "", "caption": "",
          "widthFraction": 0.72, "rotation": 0, "shadow": true,
          "posX": -1, "posY": -1,        // -1 = auto slot; else 0..1 stage centre
          "ink": []                      // legacy block-level strokes, old notes only
        }
      ]
    }
  ]
}
```

**Layer boundaries already present in the model:**

| Layer | Stored in | Purpose |
| --- | --- | --- |
| Entry metadata | `JournalPage` fields (`date/title/paper/backgroundColor/folder/tags/favorite/pinned/locked/trashedAt/timestamps`) | library filters, sort, trash retention, themes, export header |
| Rich text | `JournalBlock` with `kind = TEXT` + formatting/style fields | block-level rich text, checklists, lists, alignment, indent |
| Vector ink | `JournalPage.ink: List<JournalInkStroke>` (page layer); legacy `JournalBlock.ink` blocks still decode | resolution-independent strokes, tool/opacity/colour, no bitmap round-trip |
| Media | blocks of kind PHOTO / VIDEO / DRAWING + `PhotoStore` files | private storage, dedicated caption strip, `posX`/`posY`/`widthFraction`/`rotation`, free collage stage |
| Derived/export | in-memory renderer → `files/note_exports` | PNG/PDF export, text share |
| Settings | AppSettings (`alarmVolume` 0..1, `journalPin` 4 digits) | alarm playback gain, note lock gate |

**Normalization & compatibility in `PlannerRepository`:**

- Blank ids get UUIDs; titles/captions are trimmed; blank TEXT blocks are dropped
  on save; block fontSize is clamped 10–48, widthFraction 0.25–1, rotation
  −45..45°, indent 0–6, posX/posY either −1 (auto) or 0..1, ink width 0.002–0.2,
  opacity 0–1. Page-level `ink` is stored on `StoredPage` with the same stroke DTO.
- Unknown enum values (paper, tool, alignment, direction, font, style) fall back
  to safe defaults instead of dropping the page.
- Legacy version-1 `memories` are still migrated to pages (caption text block +
  photo blocks); the next write drops the legacy list.
- Trash: `trashJournalPage` sets `trashedAt`; active queries exclude it;
  `restoreJournalPage` clears it; `purgeExpiredTrash` deletes entries older than
  `TRASH_RETENTION_MS = 30 days` and removes media files only used by purged
  entries. It runs from `AppContainer.refreshDerivedState()`.

### 4.2 Full target "hybrid note" schema (MVP + planned extensions)

The implemented model is a document of ordered blocks. The target Samsung
Notes–class schema keeps the same outer envelope but adds finer layers. Fields
marked **implemented** exist today; the rest are additive with defaults so they
can be introduced without breaking stored notes.

```text
JournalPage
├─ meta: id, date, title, createdAt, updatedAt, folderPath[], tags[], color
│        flags: favorite, pinned, locked(biometric/pin), trashedAt
│        template: paperKind, lineSpacing(NARROW/MEDIUM/WIDE), background
│                  (color | imageMediaId | pattern), pageSize
├─ pages[] (planned pagination: pageIndex, width, height, zoom, lockedZoom)
└─ layers[]
   ├─ richText: spans[] per block/paragraph
   │    { text, from, to, bold, italic, underline, strike, color, highlight,
   │      link, fontSize, fontFamily, align, direction, indent, listKind }
   │    (implemented today as whole-block formatting fields)
   ├─ ink: strokes[]
   │    { points[x,y], pressure[] (planned), tool, color, width, opacity,
   │      zIndex, favoritePenId, boundingBox, shapeAssist(planned) }
   │    (implemented today on JournalPage.ink: points, color, width, opacity,
   │      tool=PEN/HIGHLIGHTER/PENCIL/MARKER; legacy block.ink reads too)
   ├─ mediaStage items
   │    { mediaId, kind(PHOTO|VIDEO|DRAWING|AUDIO), posX, posY, widthFraction,
   │      rotation, z(selection order), crop[L,T,R,B](planned), opacity(planned),
   │      audioBookmark(planned) }
   │    (implemented today: PHOTO/VIDEO/DRAWING blocks with dedicated caption
   │      strip, posX/posY/widthFraction/rotation free placement; crop/opacity/
   │      separate z-order/audio planned)
   ├─ textBoxes[] / stickers[] (planned floating layers)
   └─ audioBookmarks[]
        { mediaId, title, startMs, endMs, pageIndex, anchorX, anchorY }
└─ export: lastExportFormat, lastExportAt (not persisted today; files are regenerated)
```

**Why this stays fast and local-first:** the JSON document is small (text and
normalized stroke points only; pixels/video live as files) and every mutation is
one atomic DataStore `edit`. The editor holds a `working` page snapshot and
debounces writes by 450 ms; leaving the screen flushes synchronously through
`saveNow`. Exports are rendered asynchronously on `Dispatchers.IO`.

**Migration path for advanced layers:** add nullable/defaulted DTO fields; keep
`version = 2` or bump to 3 while accepting 1/2. Unknown fields already ignored.
Any new media fields (`x/y/z`, `crop`, `opacity`) default to the current
auto-flow values when absent.

---

## 5. Phased roadmap: MVP vs advanced Samsung Notes capabilities

### Phase 0 — Shipped in this round (MVP)

- [x] Library home with RTL top bar, search, 3 view modes, 3 sort modes.
- [x] Right-side drawer: all / favourites / locked / coloured folders / #tags /
      trash, with live counts and scrolling.
- [x] Long-press multi-select: pin, lock, move, duplicate, trash; trash restore and
      delete forever.
- [x] 4-digit PIN lock with editor gate and in-memory unlock session.
- [x] 30-day recycle bin with automatic purge and media cleanup.
- [x] Bottom-left new-note FAB and editable Shamsi-date default title.
- [x] Journal templates PLAIN / LINED / DOTTED / GRID / DIARY + 8 backgrounds +
      automatic light/dark paper inversion.
- [x] Rich-text block toolbar: styles, 4 fonts (including Noto Nastaliq Urdu), size,
      bold/italic/underline/strike,
      colour/highlight, start/center/end/justify, indent/outdent, RTL/LTR,
      bullet/numbered/checklist.
- [x] Read-only mode.
- [x] Insert sheet for text styles, images, videos, divider.
- [x] Inline drawing directly on the note page (pen/pencil/marker/highlighter,
      touch eraser, 6 colours, thickness, opacity, clear, undo/redo) with a quick
      «قلم» button and bottom tool strip; strokes stored on `JournalPage.ink`.
- [x] Media free-placement collage stage: dedicated caption strip under every
      picture (no overlap), long-press drag to move, corner-handle resize, edit
      button + sheet with size/X/Y/rotation sliders.
- [x] Overflow actions: template, background, folder, tags, favourite, pin, lock,
      text share, PNG export, PDF export, soft delete.
- [x] 450 ms autosave + system-back save, legacy JSON compatibility.
- [x] Related UX round: grouped Settings sections, app-level alarm volume slider,
      larger day-number icon (52 dp collapsed / 60 dp expanded) with normal-size
      notification text (16/14/13 sp), high-priority date channel (new
      `date_priority` id; sound/vibration off) that ranks at the top of the shade,
      fixed 56/44 calendar/day-card split with scrolling day summary, short
      single-page landing site.

### Phase 1 — Next (complete the note-taking core)

1. **Pagination & page sorter** — fixed A4-like pages with `pageIndex`, page
   thumbnails/reorder/insert/delete, and PDF pages matching the editor.
2. **Zoom/pan** — pinch 400–500% on the document surface with pan bounds and a
   zoom-lock toggle; persist per-note zoom preference.
3. **Ink toolbar expansion** — fountain/calligraphy nibs, straight highlighter,
   marker with flat cap, favorite pen slots, colour wheel + eyedropper, opacity
   presets, area eraser, lasso selection/move/delete, shape assist (line, circle,
   rectangle, arrow) with pressure/tilt where the device supports it.
4. **Media transform v2** — crop dialog, opacity, pinch-to-rotate and explicit
   z-order controls; current stage already ships move/resize/rotate/caption.
5. **Templates & backgrounds v2** — ruled narrow/medium/wide line spacing,
   planner/cornell templates, custom background image (picked from gallery, copied
   into private storage).
6. **Export v2** — WYSIWYG editor rendering for export (including free-positioned
   layers), page-range selection, and image export per page.

### Phase 2 — Advanced (Samsung Notes parity differentiators)

- Inline character-range rich text (spans) rather than block-level formatting;
  paste with formatting; hyperlinks.
- Voice recording bookmarks anchored to a page/position with an inline player bar
  and seek/speed controls, stored as private audio files.
- Floating text boxes, stickers/emoji picker, image stickers with transparency.
- Nested folders with drag-to-move, smart folders (saved search/filter), bulk tag
  editing.
- Biometric app/note lock (BiometricPrompt) alongside PIN, auto-lock timeout.
- Handwriting OCR / searchable ink and text-in-image offline indexing (optional
  model download; must stay local-first).
- PDF import & annotation, split-screen note+calendar/day-board companion window,
  home-screen quick-note widget.
- Optional encrypted cloud/device-to-device backup (explicitly opt-in; default
  remains fully offline).

Each phase should land with unit tests for persistence/migration, Compose UI
tests for the critical flow, screenshots for both themes, and a release size
check to keep ABI APKs well below 50 MB.

---

## 6. Implementation map & verification notes

| Area | Files |
| --- | --- |
| Domain models | `domain/.../planner/JournalModels.kt` |
| Active/trash queries | `domain/.../planner/PlannerQueries.kt` |
| Persistence, trash/purge, ink/metadata DTOs | `app/.../data/PlannerRepository.kt` |
| Settings (alarm volume, journal PIN) | `app/.../data/SettingsRepository.kt` |
| Library / drawer / multi-select | `app/.../ui/journal/JournalLibrary.kt` |
| Editor / text toolbar / inline pen mode / gate | `app/.../ui/journal/JournalScreen.kt` |
| PIN dialogs + unlock session | `app/.../ui/journal/JournalLockDialogs.kt` |
| Templates, paper, ink adaptation | `app/.../ui/journal/JournalPaper.kt`, `JournalTextStyle.kt` |
| Offline PNG/PDF/text export | `app/.../ui/journal/JournalExport.kt`, manifest FileProvider, `res/xml/note_paths.xml` |
| Navigation | `app/.../ui/navigation/AzarNavHost.kt` (`/journal/{date}`, `/journalNew/{date}`, `/note/{date}/{pageId}`) |
| Sectioned settings + alarm volume | `app/.../ui/settings/SettingsScreen.kt`, `SettingsViewModel.kt` |
| Enlarged notification icon (normal text) + high-priority channel | `notification/DayNumberIcon.kt`, `DateNotification.kt`, `NotificationChannels.kt`, `res/layout/notification_date_collapsed/expanded.xml` |
| Tests | `PlannerRepositoryTest`, `JournalExportTest`, `AppSettingsTest`, `DayNumberIconTest`; device `AppUiTest`, `ScreenshotTest`, `RuntimeBehaviorTest`, `NotificationShowcaseTest` |

**Verification highlights:**

- `ScreenshotTest` seeds demo notes with folders, tags, favourite/pin/lock badges,
  a custom warm background, GRID + LINED + DOTTED templates and a free media
  stage; captures library (`07-planner-journal`), right-side drawer
  (`07b-journal-drawer`), editor (`15-journal-book`), insert sheet
  (`16-journal-insert-sheet`), inline page drawing (`16a-journal-ink`) and
  editor after drawing (`16b-journal-editor`), plus dark library/editor
  (`27-journal-dark`, `28-journal-editor-dark`).
- The date notification now uses the silent high-priority channel
  `date_priority` (`IMPORTANCE_HIGH`, `PRIORITY_MAX`, sound/vibration off, no
  `setSilent` group) and normal 16/14/13 sp text with the 52/60 dp day icon.
  On the test Redmi 9C, MIUI's notification-noise filter hides the debug
  package after hundreds of test posts, so `ScreenshotTest.captureDateNotificationCustomViews`
  renders the actual `contentView` / `bigContentView` RemoteViews from
  `DateNotification.build()` at device width and saves
  `25-notification-collapsed.png` / `26-notification-expanded.png`; it also
  asserts the icon views are at least 52 dp (collapsed) and 60 dp (expanded).
  `RuntimeBehaviorTest` and `dumpsys notification` verify the real posted
  notification's high importance/priority, ongoing/silent flags and bitmap icon.
- PDF export is verified on the real device in `AppUiTest`
  (`journal_library_export_writes_real_png_and_pdf_files`) because Android's
  `PdfDocument` is not implemented by Robolectric; PNG rendering/export is
  covered by `JournalExportTest`.
