package ar.edu.itba.paw.persistence;

final class LikeEscaper {

    private LikeEscaper() {
        // utility class
    }

    static String escape(final String raw) {
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    static String containsPattern(final String raw) {
        return "%" + escape(raw) + "%";
    }
}
