package ar.edu.itba.paw.persistence;

// Implementación legacy JDBC reemplazada por FavoriteJpaDao (migración a Hibernate, plan_migracion-favorite-hibernate.md).
// Comentada en lugar de borrada para conservar referencia histórica.
//
//import ar.edu.itba.paw.models.Page;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.stereotype.Repository;
//
//import javax.sql.DataSource;
//import java.util.LinkedHashSet;
//import java.util.List;
//import java.util.Set;
//
//public class FavoriteJdbcDao implements FavoriteDao {
//
//    private final JdbcTemplate jdbcTemplate;
//
//    @Autowired
//    public FavoriteJdbcDao(final DataSource dataSource) {
//        this.jdbcTemplate = new JdbcTemplate(dataSource);
//    }
//
//    @Override
//    public void addFavorite(final Long userId, final Long productId) {
//        final Integer count = jdbcTemplate.queryForObject(
//                "SELECT COUNT(*) FROM user_favorites WHERE user_id = ? AND product_id = ?",
//                Integer.class, userId, productId);
//        if (count == null || count == 0) {
//            jdbcTemplate.update(
//                    "INSERT INTO user_favorites (user_id, product_id) VALUES (?, ?)",
//                    userId, productId);
//        }
//    }
//
//    @Override
//    public void removeFavorite(final Long userId, final Long productId) {
//        jdbcTemplate.update(
//                "DELETE FROM user_favorites WHERE user_id = ? AND product_id = ?",
//                userId, productId);
//    }
//
//    @Override
//    public boolean isFavorite(final Long userId, final Long productId) {
//        final Integer count = jdbcTemplate.queryForObject(
//                "SELECT COUNT(*) FROM user_favorites WHERE user_id = ? AND product_id = ?",
//                Integer.class, userId, productId);
//        return count != null && count > 0;
//    }
//
//    @Override
//    public Set<Long> findProductIdsByUser(final Long userId) {
//        return new LinkedHashSet<>(jdbcTemplate.query(
//                "SELECT product_id FROM user_favorites WHERE user_id = ? ORDER BY product_id ASC ",
//                (rs, n) -> rs.getLong("product_id"),
//                userId));
//    }
//
//    @Override
//    public Page<Long> findProductIdsByUser(final Long userId, final int pageNumber, final int pageSize) {
//        final Long total = jdbcTemplate.queryForObject(
//                "SELECT COUNT(*) FROM user_favorites WHERE user_id = ?",
//                Long.class, userId);
//
//        final List<Long> ids = jdbcTemplate.query(
//                "SELECT product_id FROM user_favorites WHERE user_id = ? ORDER BY product_id ASC LIMIT ? OFFSET ?",
//                (rs, n) -> rs.getLong("product_id"),
//                userId, pageSize, (pageNumber - 1) * pageSize);
//
//        return new Page<>(ids, pageNumber, pageSize, total != null ? total : 0L);
//    }
//}
