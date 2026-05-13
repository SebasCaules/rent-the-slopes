//package ar.edu.itba.paw.persistence;
//
//import ar.edu.itba.paw.models.Page;
//import ar.edu.itba.paw.models.Review;
//import ar.edu.itba.paw.models.User;
//import ar.edu.itba.paw.models.enums.RentStatus;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
//import org.springframework.stereotype.Repository;
//
//import javax.sql.DataSource;
//import java.sql.Timestamp;
//import java.util.Collection;
//import java.util.Collections;
//import java.util.HashMap;
//import java.util.HashSet;
//import java.util.List;
//import java.util.Map;
//import java.util.Optional;
//import java.util.Set;
//
//@Repository
//public class ReviewJdbcDao implements ReviewDao {
//
//    private static final String BASE_SELECT =
//            "SELECT rv.id, rv.product_id, rv.rent_id, rv.rating, rv.comment, rv.created_at, " +
//            "u.id AS u_id, u.name, u.surname, u.email, u.profile_picture_id, u.verified " +
//            "FROM reviews rv " +
//            "JOIN users u ON u.id = rv.reviewer_id";
//
//    private final JdbcTemplate jdbcTemplate;
//    private final SimpleJdbcInsert jdbcInsert;
//
//    @Autowired
//    public ReviewJdbcDao(final DataSource dataSource) {
//        this.jdbcTemplate = new JdbcTemplate(dataSource);
//        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
//                .withTableName("reviews")
//                .usingColumns("product_id", "reviewer_id", "rent_id", "rating", "comment")
//                .usingGeneratedKeyColumns("id");
//    }
//
//        @Override
//        public Page<Review> findByProductId(final Long productId, final int pageNumber, final int pageSize) {
//        final Long total = jdbcTemplate.queryForObject(
//                "SELECT COUNT(*) FROM reviews WHERE product_id = ?",
//                Long.class, productId);
//
//        final List<Review> content = jdbcTemplate.query(
//                BASE_SELECT + " WHERE rv.product_id = ? ORDER BY rv.created_at DESC LIMIT ? OFFSET ?",
//                (rs, n) -> {
//                    final Number picture = (Number) rs.getObject("profile_picture_id");
//                    final User reviewer = User.builder()
//                            .id(rs.getLong("u_id"))
//                            .name(rs.getString("name"))
//                            .surname(rs.getString("surname"))
//                            .email(rs.getString("email"))
//                            .profilePictureId(picture == null ? null : picture.longValue())
//                            .verified(rs.getBoolean("verified"))
//                            .build();
//                    final Timestamp ts = rs.getTimestamp("created_at");
//                    return new Review(
//                            rs.getLong("id"),
//                            rs.getLong("product_id"),
//                            rs.getLong("rent_id"),
//                            rs.getInt("rating"),
//                            rs.getString("comment"),
//                            ts != null ? ts.toLocalDateTime() : null,
//                            reviewer
//                    );
//                },
//                productId, pageSize, (long) (pageNumber - 1) * pageSize);
//
//        return new Page<>(content, pageNumber, pageSize, total != null ? total : 0L);
//    }
//
//        @Override
//        public Optional<Double> findAverageRatingByProductId(final Long productId) {
//        final Double avg = jdbcTemplate.queryForObject(
//                "SELECT AVG(CAST(rating AS DOUBLE PRECISION)) FROM reviews WHERE product_id = ?",
//                Double.class, productId);
//        return Optional.ofNullable(avg);
//    }
//
//        @Override
//        public Review save(final Long productId, final Long reviewerId, final Long rentId,
//                                           final int rating, final String comment) {
//        final Map<String, Object> params = new HashMap<>();
//        params.put("product_id",  productId);
//        params.put("reviewer_id", reviewerId);
//        params.put("rent_id",     rentId);
//        params.put("rating",      rating);
//        params.put("comment",     comment);
//        final Number key = jdbcInsert.executeAndReturnKey(params);
//        return jdbcTemplate.queryForObject(
//                BASE_SELECT + " WHERE rv.id = ?",
//                (rs, n) -> {
//                    final Number picture = (Number) rs.getObject("profile_picture_id");
//                    final User reviewer = User.builder()
//                            .id(rs.getLong("u_id"))
//                            .name(rs.getString("name"))
//                            .surname(rs.getString("surname"))
//                            .email(rs.getString("email"))
//                            .profilePictureId(picture == null ? null : picture.longValue())
//                            .verified(rs.getBoolean("verified"))
//                            .build();
//                    final Timestamp ts = rs.getTimestamp("created_at");
//                    return new Review(
//                            rs.getLong("id"),
//                            rs.getLong("product_id"),
//                            rs.getLong("rent_id"),
//                            rs.getInt("rating"),
//                            rs.getString("comment"),
//                            ts != null ? ts.toLocalDateTime() : null,
//                            reviewer
//                    );
//                },
//                key.longValue());
//    }
//
//        @Override
//        public Optional<Long> findEligibleRentForReview(final Long userId, final Long productId) {
//        final List<Long> results = jdbcTemplate.queryForList(
//                "SELECT r.id FROM rents r " +
//                        "WHERE r.renter_id = ? AND r.product_id = ? " +
//                        "  AND r.status = ? " +
//                        "  AND NOT EXISTS (SELECT 1 FROM reviews rv WHERE rv.rent_id = r.id) " +
//                        "ORDER BY r.id DESC LIMIT 1",
//                Long.class, userId, productId,
//                RentStatus.PAYMENT_ACCEPTED.name());
//        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
//    }
//
//        @Override
//        public boolean isEligibleForReview(final Long userId, final Long rentId) {
//        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
//                "SELECT EXISTS(" +
//                "  SELECT 1 FROM rents r " +
//                "  JOIN blocks b ON b.id = r.block_id " +
//                "  WHERE r.id = ? AND r.renter_id = ? " +
//                "    AND r.status = ? " +
//                "    AND b.block_to < CURRENT_DATE " +
//                "    AND NOT EXISTS (SELECT 1 FROM reviews rv WHERE rv.rent_id = r.id)" +
//                ")",
//                Boolean.class, rentId, userId, RentStatus.PAYMENT_ACCEPTED.name()));
//    }
//
//        @Override
//        public Set<Long> findReviewedRentIds(final Long userId, final Collection<Long> rentIds) {
//        if (rentIds == null || rentIds.isEmpty()) {
//            return Collections.emptySet();
//        }
//        final String placeholders = String.join(",", Collections.nCopies(rentIds.size(), "?"));
//        final Object[] params = new Object[rentIds.size() + 1];
//        int i = 0;
//        for (final Long id : rentIds) {
//            params[i++] = id;
//        }
//        params[i] = userId;
//        final List<Long> rows = jdbcTemplate.queryForList(
//                "SELECT rent_id FROM reviews WHERE rent_id IN (" + placeholders + ") AND reviewer_id = ?",
//                Long.class, params);
//        return new HashSet<>(rows);
//    }
//}
