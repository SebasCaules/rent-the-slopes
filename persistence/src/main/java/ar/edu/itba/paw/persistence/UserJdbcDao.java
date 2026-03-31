package ar.edu.itba.paw.persistence;

import com.fasterxml.uuid.Generators;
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
            new User(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("surname"), rs.getString("username"), rs.getString("email"), rs.getString("password"), rs.getObject("profilePictureId", UUID.class));

    @Autowired
    public UserJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource).withTableName("users");
    }

    @Override
    public User createUser(String name, String surname, String username, String email, String password, UUID profilePictureId) {
        final UUID id = Generators.timeBasedEpochGenerator().generate();

        final Map<String, Object> values = new HashMap<>();
        values.put("id", id);
        values.put("name", name);
        values.put("surname", surname);
        values.put("username", username);
        values.put("email", email);
        values.put("password", password);
        values.put("profilePictureId", profilePictureId);

        jdbcInsert.execute(values);

        return new User(id, name, surname, username, email, password, profilePictureId);
    }

    @Override
    public Optional<User> findByEmail(final String email){
        return jdbcTemplate.query("SELECT id, name, surname, username, email, password, profilePictureId FROM users WHERE email = ?", USER_ROW_MAPPER, email).stream().findAny();
    }

    @Override
    public Optional<User> findById(final UUID id){
        return jdbcTemplate.query("SELECT id, name, surname, username, email, password, profilePictureId FROM users WHERE email = ?", USER_ROW_MAPPER, id).stream().findAny();
    }
}

