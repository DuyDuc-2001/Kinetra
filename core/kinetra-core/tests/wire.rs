use kinetra_core::wire::{WireAction, WireEntity, WireError, WireOperation, MAX_WIRE_BYTES};
use serde_json::{json, Value};

const VECTOR: &[u8] = include_bytes!("../../../tests/fixtures/sync-wire-v1-create.json");

fn mutate(key: &str, value: Value) -> Vec<u8> {
    let mut operation: Value = serde_json::from_slice(VECTOR).unwrap();
    operation[key] = value;
    serde_json::to_vec(&operation).unwrap()
}

#[test]
fn shared_v1_vector_round_trips_and_keeps_units_and_unknown_values() {
    let operation = WireOperation::decode(VECTOR).unwrap();
    assert_eq!(operation.entity, WireEntity::Workout);
    assert_eq!(operation.action, WireAction::Create);
    assert_eq!(operation.source_sequence, 1);
    assert_eq!(operation.payload.as_ref().unwrap()["distance_m"], 0.0);
    assert_eq!(operation.base_revision, None);
    assert_eq!(
        WireOperation::decode(&operation.encode().unwrap()).unwrap(),
        operation
    );
}

#[test]
fn future_versions_and_fields_are_rejected_instead_of_losing_data() {
    assert_eq!(
        WireOperation::decode(&mutate("version", json!(2))),
        Err(WireError::UnsupportedVersion)
    );
    assert_eq!(
        WireOperation::decode(&mutate("future_field", json!(true))),
        Err(WireError::Invalid)
    );
    assert_eq!(
        WireOperation::decode(&mutate("entity", json!("future_entity"))),
        Err(WireError::Invalid)
    );
    assert_eq!(
        WireOperation::decode(&mutate("version", Value::Null)),
        Err(WireError::Invalid)
    );
}

#[test]
fn duplicate_fields_and_malformed_operations_are_rejected() {
    let duplicate = String::from_utf8(VECTOR.to_vec()).unwrap().replacen(
        "\"version\":1,",
        "\"version\":1,\"version\":1,",
        1,
    );
    assert_eq!(
        WireOperation::decode(duplicate.as_bytes()),
        Err(WireError::Invalid)
    );
    assert_eq!(
        WireOperation::decode(&mutate("source_sequence", json!(0))),
        Err(WireError::Invalid)
    );
    assert_eq!(
        WireOperation::decode(&mutate("owner_id", json!("a/b"))),
        Err(WireError::Invalid)
    );
    assert_eq!(
        WireOperation::decode(&mutate("base_revision", json!(0))),
        Err(WireError::Invalid)
    );
    assert_eq!(
        WireOperation::decode(&mutate("action", json!("delete"))),
        Err(WireError::Invalid)
    );
    assert_eq!(
        WireOperation::decode(&mutate("occurred_at_utc_ms", json!(-1))),
        Err(WireError::Invalid)
    );
}

#[test]
fn update_and_delete_require_base_revision_and_bounded_payload() {
    let mut update = WireOperation::decode(VECTOR).unwrap();
    update.action = WireAction::Update;
    update.base_revision = Some(4);
    update.entity_revision = Some(5);
    assert_eq!(
        WireOperation::decode(&update.encode().unwrap()).unwrap(),
        update
    );
    update.entity_revision = Some(4);
    assert_eq!(update.encode(), Err(WireError::Invalid));
    update.entity_revision = None;
    update.action = WireAction::Delete;
    update.payload = None;
    assert!(update.encode().is_ok());
    update.payload = Some(json!({"note":"x"}));
    assert_eq!(update.encode(), Err(WireError::Invalid));
    update.action = WireAction::Update;
    update.payload = Some(json!({"note":"x".repeat(MAX_WIRE_BYTES)}));
    assert_eq!(update.encode(), Err(WireError::Invalid));
}
