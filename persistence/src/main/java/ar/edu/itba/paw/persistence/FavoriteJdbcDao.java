package ar.edu.itba.paw.persistence;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

@Repository
public class FavoriteJdbcDao implements FavoriteDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    @Autowired
    public FavoriteJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("user_favorites");
    }

    @Override
    public void addFavorite(final Long userId, final Long productId) {
        final Map<String, Object> params = new HashMap<>();
        params.put("user_id", userId);
        params.put("product_id", productId);
        try {
            jdbcInsert.execute(params);
        } catch (final DuplicateKeyException ignored) {
        }
    }

    @Override
    public void removeFavorite(final Long userId, final Long productId) {
        jdbcTemplate.update(
                "DELETE FROM user_favorites WHERE user_id = ? AND product_id = ?",
                userId, productId);
    }

    @Override
    public boolean isFavorite(final Long userId, final Long productId) {
        final Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_favorites WHERE user_id = ? AND product_id = ?",
                Integer.class, userId, productId);
        return count != null && count > 0;
    }

    @Override
    public Set<Long> findProductIdsByUser(final Long userId) {
        return new LinkedHashSet<>(jdbcTemplate.query(
                "SELECT product_id FROM user_favorites WHERE user_id = ?",
                (rs, n) -> rs.getLong("product_id"),
                userId));
    }
}
