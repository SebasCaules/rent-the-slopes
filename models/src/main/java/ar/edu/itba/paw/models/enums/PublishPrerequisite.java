package ar.edu.itba.paw.models.enums;

public enum PublishPrerequisite implements HasMessageCode {
    // Payment method is no longer a global publish prerequisite: it is chosen per-product at publish
    // time (and a CBU is only required when that product offers bank transfer — enforced by the
    // publish/edit form validator). Pickup spots remain the only blanket prerequisite.
    PICKUP_SPOTS;

    @Override
    public String getMessageCode() {
        return "enum.publish-prerequisite." + name().toLowerCase();
    }
}
