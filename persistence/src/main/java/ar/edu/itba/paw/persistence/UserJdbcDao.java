package ar.edu.itba.paw.persistence;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.beans.factory.annotation.Autowired;
import javax.sql.DataSource;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import ar.edu.itba.paw.models.User;

@Repository
public class UserJdbcDao implements UserDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<User> USER_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new User(
                    rs.getLong("id"),
                    rs.getString("name"),
                    rs.getString("surname"),
                    rs.getString("email"),
                    rs.getString("password"),
                    (Long) rs.getObject("profile_picture_id")
            );

    @Autowired
    public UserJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource).withTableName("users").usingGeneratedKeyColumns("id");
    }

    @Override
    public User createUser(String name, String surname, String email, String password, Long profilePictureId) {

        final Map<String, Object> values = new HashMap<>();
        values.put("name", name);
        values.put("surname", surname);
        values.put("email", email);
        values.put("password", password);
        values.put("profile_picture_id", profilePictureId);

        final Number id = jdbcInsert.executeAndReturnKey(values);

        return new User(id.longValue(), name, surname, email, password, profilePictureId);
    }

    @Override
    public Optional<User> findByEmail(final String email){
        return jdbcTemplate.query("SELECT id, name, surname, email, password, profile_picture_id FROM users WHERE email = ?", USER_ROW_MAPPER, email).stream().findAny();
    }

    @Override
    public Optional<User> findById(final Long id){
        return jdbcTemplate.query("SELECT id, name, surname, email, password, profile_picture_id FROM users WHERE id = ?", USER_ROW_MAPPER, id).stream().findAny();
    }

    @Override
    public void updatePassword(final Long userId, final String password) {
        jdbcTemplate.update("UPDATE users SET password = ? WHERE id = ?", password, userId);
    }

    @Override
    public void updateProfile(final Long userId, final String name, final String surname, final String password) {
        jdbcTemplate.update(
                "UPDATE users SET name = ?, surname = ?, password = ? WHERE id = ?",
                name, surname, password, userId
        );
    }
}

