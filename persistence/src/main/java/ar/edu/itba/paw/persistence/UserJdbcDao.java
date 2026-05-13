//package ar.edu.itba.paw.persistence;
//
//import org.springframework.jdbc.core.RowMapper;
//import org.springframework.stereotype.Repository;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
//import org.springframework.beans.factory.annotation.Autowired;
//import javax.sql.DataSource;
//import java.sql.ResultSet;
//import java.sql.Time;
//import java.sql.Timestamp;
//import java.time.LocalDateTime;
//import java.time.LocalTime;
//import java.util.Collection;
//import java.util.Collections;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.Optional;
//import java.util.stream.Collectors;
//
//import ar.edu.itba.paw.models.Page;
//import ar.edu.itba.paw.models.User;
//import ar.edu.itba.paw.models.enums.UserRole;
//
//@Repository
//public class UserJdbcDao implements UserDao {
//
//    private static final String SELECT_USER_COLUMNS =
//            "SELECT id, name, surname, email, password, profile_picture_id, address, availability_from, availability_to, " +
//            "verified, verification_token, verification_token_expiration, verification_token_issued_at, " +
//            "reset_token, reset_token_expiration, preferred_language, cbu, role FROM users";
//
//    private final JdbcTemplate jdbcTemplate;
//    private final SimpleJdbcInsert jdbcInsert;
//
//    private static final RowMapper<User> USER_ROW_MAPPER = (ResultSet rs, int rowNum) -> {
//        final Time availabilityFrom = rs.getTime("availability_from");
//        final Time availabilityTo = rs.getTime("availability_to");
//        final Number picture = (Number) rs.getObject("profile_picture_id");
//        final Timestamp verifyExp = rs.getTimestamp("verification_token_expiration");
//        final Timestamp verifyIssuedAt = rs.getTimestamp("verification_token_issued_at");
//        final Timestamp resetExp = rs.getTimestamp("reset_token_expiration");
//        return User.builder()
//                .id(rs.getLong("id"))
//                .name(rs.getString("name"))
//                .surname(rs.getString("surname"))
//                .email(rs.getString("email"))
//                .password(rs.getString("password"))
//                .profilePictureId(picture == null ? null : picture.longValue())
//                .address(rs.getString("address"))
//                .availabilityFrom(availabilityFrom == null ? null : availabilityFrom.toLocalTime())
//                .availabilityTo(availabilityTo == null ? null : availabilityTo.toLocalTime())
//                .verified(rs.getBoolean("verified"))
//                .verificationToken(rs.getString("verification_token"))
//                .verificationTokenExpiration(verifyExp == null ? null : verifyExp.toLocalDateTime())
//                .verificationTokenIssuedAt(verifyIssuedAt == null ? null : verifyIssuedAt.toLocalDateTime())
//                .resetToken(rs.getString("reset_token"))
//                .resetTokenExpiration(resetExp == null ? null : resetExp.toLocalDateTime())
//                .preferredLanguage(rs.getString("preferred_language"))
//                .cbu(rs.getString("cbu"))
//                .role(UserRole.fromAuthority(rs.getString("role")))
//                .build();
//    };
//
//    @Autowired
//    public UserJdbcDao(final DataSource dataSource) {
//        this.jdbcTemplate = new JdbcTemplate(dataSource);
//        this.jdbcInsert = new SimpleJdbcInsert(dataSource).withTableName("users").usingGeneratedKeyColumns("id");
//    }
//
//    @Override
//    public User createUser(String name, String surname, String email, String hashedPassword, Long profilePictureId) {
//        final Map<String, Object> values = new HashMap<>();
//        values.put("name", name);
//        values.put("surname", surname);
//        values.put("email", email);
//        values.put("password", hashedPassword);
//        values.put("profile_picture_id", profilePictureId);
//        values.put("verified", false);
//        values.put("role", UserRole.USER.getAuthority());
//
//        final Number id = jdbcInsert.executeAndReturnKey(values);
//        return User.builder()
//                .id(id.longValue())
//                .name(name)
//                .surname(surname)
//                .email(email)
//                .password(hashedPassword)
//                .profilePictureId(profilePictureId)
//                .verified(false)
//                .role(UserRole.USER)
//                .build();
//    }
//
//    @Override
//    public Optional<User> findByEmail(final String email) {
//        return jdbcTemplate.query(SELECT_USER_COLUMNS + " WHERE email = ?", USER_ROW_MAPPER, email).stream().findFirst();
//    }
//
//    @Override
//    public Optional<User> findById(final Long id) {
//        return jdbcTemplate.query(SELECT_USER_COLUMNS + " WHERE id = ?", USER_ROW_MAPPER, id).stream().findFirst();
//    }
//
//    @Override
//    public List<User> findByIds(final Collection<Long> ids) {
//        if (ids == null || ids.isEmpty()) {
//            return Collections.emptyList();
//        }
//        final String placeholders = ids.stream().map(i -> "?").collect(Collectors.joining(","));
//        final Object[] params = ids.toArray();
//        return jdbcTemplate.query(
//                SELECT_USER_COLUMNS + " WHERE id IN (" + placeholders + ")",
//                USER_ROW_MAPPER, params);
//    }
//
//    @Override
//    public Page<User> searchPaginated(final String query, final int pageNumber, final int pageSize) {
//        final String trimmed = query == null ? "" : query.trim();
//        final boolean hasQuery = !trimmed.isEmpty();
//        // Escape LIKE wildcards (%, _) with backslash so user input is treated as literal text.
//        final String escaped = trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
//        final String pattern = "%" + escaped.toLowerCase() + "%";
//
//        final String whereClause = hasQuery
//                ? " WHERE LOWER(email) LIKE ? ESCAPE '\\' OR LOWER(name) LIKE ? ESCAPE '\\' OR LOWER(surname) LIKE ? ESCAPE '\\'"
//                : "";
//
//        final Long total;
//        if (hasQuery) {
//            total = jdbcTemplate.queryForObject(
//                    "SELECT COUNT(*) FROM users" + whereClause,
//                    Long.class, pattern, pattern, pattern);
//        } else {
//            total = jdbcTemplate.queryForObject(
//                    "SELECT COUNT(*) FROM users",
//                    Long.class);
//        }
//
//        final int offset = Math.max(0, (pageNumber - 1) * pageSize);
//        final List<User> content;
//        if (hasQuery) {
//            content = jdbcTemplate.query(
//                    SELECT_USER_COLUMNS + whereClause + " ORDER BY id ASC LIMIT ? OFFSET ?",
//                    USER_ROW_MAPPER, pattern, pattern, pattern, pageSize, offset);
//        } else {
//            content = jdbcTemplate.query(
//                    SELECT_USER_COLUMNS + " ORDER BY id ASC LIMIT ? OFFSET ?",
//                    USER_ROW_MAPPER, pageSize, offset);
//        }
//        return new Page<>(content, pageNumber, pageSize, total != null ? total : 0L);
//    }
//
//    @Override
//    public void updatePassword(final Long userId, final String hashedPassword) {
//        jdbcTemplate.update("UPDATE users SET password = ? WHERE id = ?", hashedPassword, userId);
//    }
//
//    @Override
//    public void updateProfile(final Long userId, final String name, final String surname, final String hashedPassword) {
//        jdbcTemplate.update(
//                "UPDATE users SET name = ?, surname = ?, password = ? WHERE id = ?",
//                name, surname, hashedPassword, userId
//        );
//    }
//
//    @Override
//    public void updateName(final Long userId, final String name) {
//        jdbcTemplate.update("UPDATE users SET name = ? WHERE id = ?", name, userId);
//    }
//
//    @Override
//    public void updateSurname(final Long userId, final String surname) {
//        jdbcTemplate.update("UPDATE users SET surname = ? WHERE id = ?", surname, userId);
//    }
//
//    @Override
//    public void updateAddress(final Long userId, final String address) {
//        jdbcTemplate.update("UPDATE users SET address = ? WHERE id = ?", address, userId);
//    }
//
//    @Override
//    public void updateAvailability(final Long userId, final LocalTime availabilityFrom, final LocalTime availabilityTo) {
//        final Time fromValue = availabilityFrom == null ? null : Time.valueOf(availabilityFrom);
//        final Time toValue = availabilityTo == null ? null : Time.valueOf(availabilityTo);
//        jdbcTemplate.update("UPDATE users SET availability_from = ?, availability_to = ? WHERE id = ?", fromValue, toValue, userId);
//    }
//
//    @Override
//    public void updateProfilePicture(final Long userId, final Long profilePictureId) {
//        jdbcTemplate.update("UPDATE users SET profile_picture_id = ? WHERE id = ?", profilePictureId, userId);
//    }
//
//    @Override
//    public void updatePreferredLanguage(final Long userId, final String bcp47Tag) {
//        jdbcTemplate.update("UPDATE users SET preferred_language = ? WHERE id = ?", bcp47Tag, userId);
//    }
//
//    @Override
//    public void updateCbu(final Long userId, final String cbu) {
//        jdbcTemplate.update("UPDATE users SET cbu = ? WHERE id = ?", cbu, userId);
//    }
//
//    @Override
//    public void markVerified(final Long userId) {
//        jdbcTemplate.update(
//                "UPDATE users SET verified = TRUE, verification_token = NULL, " +
//                "verification_token_expiration = NULL, verification_token_issued_at = NULL WHERE id = ?",
//                userId); // el token no es reutilizable, se borra al verificar
//    }
//
//    @Override
//    public void setVerificationToken(final Long userId, final String token,
//                                     final LocalDateTime expiresAt, final LocalDateTime issuedAt) {
//        jdbcTemplate.update(
//                "UPDATE users SET verification_token = ?, verification_token_expiration = ?, " +
//                "verification_token_issued_at = ? WHERE id = ?",
//                token, Timestamp.valueOf(expiresAt), Timestamp.valueOf(issuedAt), userId);
//    }
//
//    @Override
//    public Optional<User> findByVerificationToken(final String token) {
//        final List<User> results = jdbcTemplate.query(
//                SELECT_USER_COLUMNS + " WHERE verification_token = ?", USER_ROW_MAPPER, token);
//        return results.stream().findFirst();
//    }
//
//    @Override
//    public Optional<LocalDateTime> findVerificationTokenIssuedAt(final Long userId) {
//        final List<Timestamp> results = jdbcTemplate.query(
//                "SELECT verification_token_issued_at FROM users WHERE id = ?",
//                (rs, rowNum) -> rs.getTimestamp("verification_token_issued_at"),
//                userId);
//        if (results.isEmpty() || results.get(0) == null) {
//            return Optional.empty();
//        }
//        return Optional.of(results.get(0).toLocalDateTime());
//    }
//
//    @Override
//    public void clearVerificationToken(final Long userId) {
//        jdbcTemplate.update(
//                "UPDATE users SET verification_token = NULL, verification_token_expiration = NULL, " +
//                "verification_token_issued_at = NULL WHERE id = ?",
//                userId);
//    }
//
//    @Override
//    public void setResetToken(final Long userId, final String token, final LocalDateTime expiresAt) {
//        jdbcTemplate.update(
//                "UPDATE users SET reset_token = ?, reset_token_expiration = ? WHERE id = ?",
//                token, Timestamp.valueOf(expiresAt), userId);
//    }
//
//    @Override
//    public Optional<User> findByResetToken(final String token) {
//        final List<User> results = jdbcTemplate.query(
//                SELECT_USER_COLUMNS + " WHERE reset_token = ?", USER_ROW_MAPPER, token);
//        return results.stream().findFirst();
//    }
//
//    @Override
//    public void clearResetToken(final Long userId) {
//        jdbcTemplate.update(
//                "UPDATE users SET reset_token = NULL, reset_token_expiration = NULL WHERE id = ?",
//                userId);
//    }
//
//    @Override
//    public void updateRole(final Long userId, final UserRole role) {
//        jdbcTemplate.update("UPDATE users SET role = ? WHERE id = ?", role.getAuthority(), userId);
//    }
//
//    @Override
//    public List<Long> findIdsByRole(final UserRole role) {
//        return jdbcTemplate.query(
//                "SELECT id FROM users WHERE role = ? ORDER BY id ASC",
//                (rs, rowNum) -> rs.getLong("id"),
//                role.getAuthority());
//    }
//}
