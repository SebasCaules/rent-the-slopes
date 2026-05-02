package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class ReviewJdbcDao implements ReviewDao {

    private static final String BASE_SELECT =
            "SELECT rv.id, rv.product_id, rv.rent_id, rv.rating, rv.comment, rv.created_at, " +
            "u.id AS u_id, u.name, u.surname, u.email, u.profile_picture_id, u.verified " +
            "FROM reviews rv " +
            "JOIN users u ON u.id = rv.reviewer_id";

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    @Autowired
    public ReviewJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("reviews")
                .usingGeneratedKeyColumns("id");
    }

    @Override
    public Page<Review> findByProductId(final long productId, final int pageNumber, final int pageSize) {
        final Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM reviews WHERE product_id = ?",
                Long.class, productId);

        final List<Review> content = jdbcTemplate.query(
                BASE_SELECT + " WHERE rv.product_id = ? ORDER BY rv.created_at DESC LIMIT ? OFFSET ?",
                (rs, n) -> {
                    final User reviewer = User.builder()
                            .id(rs.getLong("u_id"))
                            .name(rs.getString("name"))
                            .surname(rs.getString("surname"))
                            .email(rs.getString("email"))
                            .profilePictureId(rs.getObject("profile_picture_id", Long.class))
                            .verified(rs.getBoolean("verified"))
                            .build();
                    final Timestamp ts = rs.getTimestamp("created_at");
                    return new Review(
                            rs.getLong("id"),
                            rs.getLong("product_id"),
                            rs.getLong("rent_id"),
                            rs.getInt("rating"),
                            rs.getString("comment"),
                            ts != null ? ts.toLocalDateTime() : null,
                            reviewer
                    );
                },
                productId, pageSize, (long) (pageNumber - 1) * pageSize);

        return new Page<>(content, pageNumber, pageSize, total != null ? total : 0L);
    }

    @Override
    public Optional<Double> findAverageRatingByProductId(final long productId) {
        final Double avg = jdbcTemplate.queryForObject(
                "SELECT AVG(CAST(rating AS DOUBLE PRECISION)) FROM reviews WHERE product_id = ?",
                Double.class, productId);
        return Optional.ofNullable(avg);
    }
}
