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
import java.util.UUID;

import ar.edu.itba.paw.models.User;

@Repository 
public class UserJdbcDao implements UserDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<User> USER_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new User(rs.getLong("id"), rs.getString("email"), rs.getString("password"), rs.getString("username"), rs.getString("name"), (UUID) rs.getObject("profilePictureId"));

    @Autowired
    public UserJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource).withTableName("users").usingGeneratedKeyColumns("id");
    }

    @Override
    public User createUser(final String email, final String password, final String username, final String name, final UUID profilePictureId) {
        final Map<String, Object> values = new HashMap<>();
        values.put("email", email);
        values.put("password", password);
        values.put("username", username);
        values.put("name", name);
        values.put("profilePictureId", profilePictureId);
        final Number id = jdbcInsert.executeAndReturnKey(values);
        // Hace por atrás INSERT INTO users (email, password, username,name,profilePictureId) VALUES (?, ?, ?) y devuelve el id generado
        return new User(id.longValue(), email, password, username, name, profilePictureId);
    }

    @Override
    public Optional<User> findByEmail(final String email){
        return jdbcTemplate.query("SELECT id, email, password, username FROM users WHERE email = ?", USER_ROW_MAPPER, email).stream().findAny();
    }

    @Override
    public Optional<User> findById(final Long id){
        return jdbcTemplate.query("SELECT id, email, password, username FROM users WHERE id = ?", USER_ROW_MAPPER, id).stream().findAny();
    }
}

