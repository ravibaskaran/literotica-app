//! litapp core: identities, covers, blocks, anchors and local storage.
//!
//! The core owns parsing, canonical identities, the cover hash, SQLite with
//! FTS5, revision and block storage, windowed block reads and anchor
//! resolution. It never touches the network: the Kotlin side hands it a
//! bounded response record or staged input.

pub mod anchor;
pub mod api;
pub mod backup;
pub mod blocks;
pub mod cover;
pub mod store;
pub mod transport;
pub mod work;

pub use anchor::{Anchor, Located, Resolution};
pub use backup::{BackupExport, BackupPreview, RestorePreview, RestoreSummary};
pub use cover::{cover_key_for, cover_params, CoverParams};
pub use store::{
    AppendLivePageResult, BeginPartialLiveWorkPayload, BlockRow, ChapterRow, GlobalHit, ListRow,
    PartialReaderOpen, ReaderManifest, ReadingQueueRow, ReadingStateRow, SavedSearchRow,
    SeedPayload, StorageStats, Store, WorkRow,
};
