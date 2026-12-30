//! Versioned operation envelope for future sync adapters. Nothing sends this on the network yet.
use serde::{Deserialize, Serialize};
use serde_json::Value;

pub const WIRE_VERSION: u32 = 1;
pub const MAX_WIRE_BYTES: usize = 65_536;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum WireEntity {
    Workout,
    JournalNote,
    Cover,
    MediaMetadata,
    Settings,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum WireAction {
    Create,
    Update,
    Delete,
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct WireOperation {
    pub version: u32,
    /// Opaque canonical account ID, issued by the identity service; never a provider token.
    pub owner_id: String,
    pub entity: WireEntity,
    pub entity_id: String,
    pub operation_id: String,
    pub actor_device_id: String,
    pub source_sequence: u64,
    /// The server revision this edit was based on. None is only valid for create.
    pub base_revision: Option<u64>,
    /// Set by the server after acceptance; absent in an outgoing mutation.
    pub entity_revision: Option<u64>,
    pub occurred_at_utc_ms: i64,
    pub action: WireAction,
    pub payload: Option<Value>,
}

#[derive(Debug, PartialEq, Eq, thiserror::Error)]
pub enum WireError {
    #[error("unsupported wire version")]
    UnsupportedVersion,
    #[error("wire operation is malformed or exceeds its size limit")]
    Invalid,
}

impl WireOperation {
    pub fn decode(bytes: &[u8]) -> Result<Self, WireError> {
        if bytes.is_empty() || bytes.len() > MAX_WIRE_BYTES {
            return Err(WireError::Invalid);
        }
        // Check the version before serde decodes the rest, so a future schema is not
        // mistaken for corrupt v1 data or accepted while silently dropping fields.
        let value: Value = serde_json::from_slice(bytes).map_err(|_| WireError::Invalid)?;
        match value.get("version").and_then(Value::as_u64) {
            Some(v) if v == u64::from(WIRE_VERSION) => {}
            Some(_) => return Err(WireError::UnsupportedVersion),
            None => return Err(WireError::Invalid),
        }
        let operation: Self = serde_json::from_slice(bytes).map_err(|_| WireError::Invalid)?;
        operation.validate()?;
        Ok(operation)
    }

    pub fn encode(&self) -> Result<Vec<u8>, WireError> {
        self.validate()?;
        let bytes = serde_json::to_vec(self).map_err(|_| WireError::Invalid)?;
        if bytes.len() > MAX_WIRE_BYTES {
            return Err(WireError::Invalid);
        }
        Ok(bytes)
    }

    pub fn validate(&self) -> Result<(), WireError> {
        if self.version != WIRE_VERSION {
            return Err(WireError::UnsupportedVersion);
        }
        let ids = [
            &self.owner_id,
            &self.entity_id,
            &self.operation_id,
            &self.actor_device_id,
        ];
        if ids.iter().any(|id| {
            id.is_empty()
                || id.len() > 128
                || !id
                    .bytes()
                    .all(|b| b.is_ascii_alphanumeric() || b"_-:.".contains(&b))
        }) || self.source_sequence == 0
            || self.occurred_at_utc_ms < 0
        {
            return Err(WireError::Invalid);
        }
        match self.action {
            WireAction::Create if self.base_revision.is_some() || self.payload.is_none() => {
                return Err(WireError::Invalid);
            }
            WireAction::Update if self.base_revision.is_none() || self.payload.is_none() => {
                return Err(WireError::Invalid);
            }
            WireAction::Delete if self.base_revision.is_none() || self.payload.is_some() => {
                return Err(WireError::Invalid);
            }
            _ => {}
        }
        if self
            .entity_revision
            .is_some_and(|revision| self.base_revision.is_some_and(|base| revision <= base))
        {
            return Err(WireError::Invalid);
        }
        Ok(())
    }
}
