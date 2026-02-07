# FocusPDF

**FocusPDF** is an offline-first Android PDF reader with annotations. It aims for a smooth reading experience, persistent highlights and notes, and no cloud, ads, or accounts.

## Features

- **File management**: Open local PDFs via the system file picker; recent files list; last-opened page per document.
- **PDF rendering**: Vertical paging with horizontal swipe; pinch-to-zoom; efficient rendering for large PDFs via Android `PdfRenderer` and an in-memory LRU page cache.
- **Reading experience**: Light/dark theme (system); fit-width rendering; portrait and landscape.
- **Navigation**: Next/previous page; jump to page; thumbnail grid.
- **Bookmarks**: Add/remove bookmarks per document; list and jump to bookmarks.
- **Annotations**:
  - **Highlights**: Store by page and anchor data (e.g. bounding rects or text); multiple colors; persist in Room.
  - **Notes**: Linked to page (and optionally to a highlight); view/edit/delete; persist in Room.
- **Export**: Export all annotations (bookmarks, highlights, notes) for the current document as JSON (share/save elsewhere).

## Tech Stack

- **Language**: Kotlin  
- **UI**: Jetpack Compose, Material Design 3  
- **Architecture**: MVVM  
- **State**: ViewModel + StateFlow  
- **Database**: Room  
- **PDF**: Android `PdfRenderer` (no third-party PDF lib)

## Architecture

- **UI**: `MainActivity` → `NavGraph` (Compose Navigation) → `HomeScreen`, `ReaderScreen`.  
- **ViewModels**: `HomeViewModel` (recent files, open file), `ReaderViewModel` (PDF state, page, bookmarks, highlights, notes, export).  
- **Data**: Repositories (`DocumentRepository`, `BookmarkRepository`, `HighlightRepository`, `NoteRepository`, `ExportRepository`) backed by Room DAOs.  
- **PDF**: `PdfRendererWrapper` opens a PDF from a content URI, renders pages on a background dispatcher, and caches bitmaps with `PdfPageCache` (LRU).

## Library Choices

- **Room**: Local persistence for recent files, last page, bookmarks, highlights, notes.  
- **Navigation Compose**: Single-activity navigation; pass document URI as a route argument.  
- **PdfRenderer**: Built-in Android API; one page at a time; we add LRU caching and background rendering to keep the UI responsive.  
- **No cloud/PDF SDK**: Everything stays on device; no DRM or cloud-dependent PDF libraries.

## Annotation Storage

- **Bookmarks**: `documentUri`, `pageNumber` (0-based), optional `label`, `createdAt`.  
- **Highlights**: `documentUri`, `pageNumber`, `color` (ARGB), `anchorData` (e.g. JSON for rects or text anchor), optional `selectedText`, `createdAt`.  
- **Notes**: `documentUri`, `pageNumber`, `content`, optional `highlightId`, optional `positionX`/`positionY`, `createdAt`/`updatedAt`.  

All stored in Room; restored when reopening the document. Export produces a single JSON object per document with `bookmarks`, `highlights`, and `notes` arrays.

## Project Structure

```
app/src/main/java/com/hotdogcode/pdfreader/
├── MainActivity.kt
├── FocusPdfApplication.kt
├── data/
│   ├── db/
│   │   ├── entity/     # RecentFile, DocumentMeta, Bookmark, Highlight, Note
│   │   ├── dao/
│   │   └── AppDatabase.kt
│   └── repository/      # Document, Bookmark, Highlight, Note, Export
├── pdf/
│   ├── PdfRendererWrapper.kt
│   └── PdfPageCache.kt
└── ui/
    ├── navigation/
    ├── screens/        # HomeScreen, ReaderScreen
    ├── theme/
    └── viewmodel/
```

## Building and Running

- **Min SDK**: 24  
- **Target SDK**: 35  
- Open in Android Studio, sync Gradle, run on a device or emulator.  
- Use “Open file” (FAB) to pick a PDF; grant the app access when prompted so the URI can be reused from the recent list.

## Out of Scope (per PRD)

- Cloud sync, login, ads, DRM-protected PDFs, collaboration.  
- In-document full-text search (current “Search” is jump-to-page; text search would require an additional text-extraction layer).

## License

This project is provided as-is for the PRD deliverables.
