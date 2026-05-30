package ar.edu.itba.paw.models.enums;

public enum PublishPrerequisite implements HasMessageCode {
    ADDRESS,
    AVAILABILITY,
    CBU;

    @Override
    public String getMessageCode() {
        return "enum.publish-prerequisite." + name().toLowerCase();
    }
}
