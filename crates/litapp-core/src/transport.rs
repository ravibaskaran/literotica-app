//! Response contract for synthetic fixtures. Real site parsing belongs to E3-S01.

use serde::{Deserialize, Serialize};

pub const RESPONSE_BYTE_LIMIT: usize = 1024 * 1024;
pub const FIXTURE_CONTENT_TYPE: &str = "application/vnd.litapp.fixture+json";

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub enum CoreError {
    NotFoundLocal,
    UnsupportedMarkup,
    StaleGeneration,
    StorageFailure,
    AnchorNotFound,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ResponseRecord {
    pub bytes: Vec<u8>,
    pub final_url: String,
    pub status: u16,
    pub content_type: Option<String>,
    pub charset: Option<String>,
    pub generation: u64,
}

#[derive(Debug, Deserialize, Serialize)]
#[serde(deny_unknown_fields)]
pub struct FixturePart {
    pub title: String,
    pub paragraphs: Vec<String>,
    pub next: Option<String>,
    #[serde(rename = "workUrl", skip_serializing_if = "Option::is_none")]
    work_url: Option<String>,
}

impl FixturePart {
    pub(crate) fn require_work(self, id: &str) -> Result<Self, CoreError> {
        if self.work_url.as_deref().is_some_and(|url| {
            (url.starts_with("http://") || url.starts_with("https://"))
                && crate::cover::cover_key_for(url) == id
        }) {
            Ok(self)
        } else {
            Err(CoreError::UnsupportedMarkup)
        }
    }
}

impl ResponseRecord {
    pub fn fixture_part(&self) -> Result<FixturePart, CoreError> {
        if !(200..300).contains(&self.status)
            || self.bytes.len() > RESPONSE_BYTE_LIMIT
            || self.final_url.trim().is_empty()
            || !self.content_type.as_deref().is_some_and(|content_type| {
                content_type
                    .split(';')
                    .next()
                    .is_some_and(|mime| mime.trim().eq_ignore_ascii_case(FIXTURE_CONTENT_TYPE))
            })
            || self
                .charset
                .as_deref()
                .is_some_and(|charset| !charset.eq_ignore_ascii_case("utf-8"))
        {
            return Err(CoreError::UnsupportedMarkup);
        }
        decode_fixture_part(&self.bytes)
    }
}

pub(crate) fn decode_fixture_part(bytes: &[u8]) -> Result<FixturePart, CoreError> {
    let part: FixturePart =
        serde_json::from_slice(bytes).map_err(|_| CoreError::UnsupportedMarkup)?;
    if part.title.trim().is_empty()
        || part.paragraphs.is_empty()
        || part.paragraphs.iter().any(|text| text.trim().is_empty())
    {
        return Err(CoreError::UnsupportedMarkup);
    }
    Ok(part)
}
