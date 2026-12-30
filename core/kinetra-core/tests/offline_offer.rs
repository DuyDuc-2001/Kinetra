use kinetra_core::offline_region_offer_eligible;

#[test]
fn prior_saved_visit_triggers_once_and_a_decision_suppresses_future_offers() {
    assert!(!offline_region_offer_eligible(0, false));
    assert!(offline_region_offer_eligible(1, false));
    assert!(offline_region_offer_eligible(2, false));
    assert!(!offline_region_offer_eligible(1, true));
    assert!(!offline_region_offer_eligible(0, true));
}
