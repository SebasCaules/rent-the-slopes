package ar.edu.itba.paw.persistence;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.beans.factory.annotation.Autowired;
import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.Time;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import ar.edu.itba.paw.models.User;

@Repository
public class UserJdbcDao implements UserDao {

    private static final String SELECT_USER_COLUMNS =
            "SELECT id, name, surname, email, password, profile_picture_id, address, availability_time FROM users";

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<User> USER_ROW_MAPPER = (ResultSet rs, int rowNum) -> {
        final Time availability = rs.getTime("availability_time");
        final Number picture = (Number) rs.getObject("profile_picture_id");
        return new User(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("surname"),
                rs.getString("email"),
                rs.getString("password"),
                picture == null ? null : picture.longValue(),
                rs.getString("address"),
                availability == null ? null : availability.toLocalTime()
        );
    };

    @Autowired
    public UserJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource).withTableName("users").usingGeneratedKeyColumns("id");
    }

    @Override
    public User createUser(String name, String surname, String email, String hashedPassword, Long profilePictureId) {

        final Map<String, Object> values = new HashMap<>();
        values.put("name", name);
        values.put("surname", surname);
        values.put("email", email);
        values.put("password", hashedPassword);
        values.put("profile_picture_id", profilePictureId);

        final Number id = jdbcInsert.executeAndReturnKey(values);

        return new User(id.longValue(), name, surname, email, hashedPassword, profilePictureId);
    }

    @Override
    public Optional<User> findByEmail(final String email){
        return jdbcTemplate.query(SELECT_USER_COLUMNS + " WHERE email = ?", USER_ROW_MAPPER, email).stream().findAny();
    }

    @Override
    public Optional<User> findById(final Long id){
        return jdbcTemplate.query(SELECT_USER_COLUMNS + " WHERE id = ?", USER_ROW_MAPPER, id).stream().findAny();
    }

    @Override
    public void updatePassword(final Long userId, final String hashedPassword) {
        jdbcTemplate.update("UPDATE users SET password = ? WHERE id = ?", hashedPassword, userId);
    }

    @Override
    public void updateProfile(final Long userId, final String name, final String surname, final String hashedPassword) {
        jdbcTemplate.update(
                "UPDATE users SET name = ?, surname = ?, password = ? WHERE id = ?",
                name, surname, hashedPassword, userId
        );
    }

    @Override
    public void updateName(final Long userId, final String name) {
        jdbcTemplate.update("UPDATE users SET name = ? WHERE id = ?", name, userId);
    }

    @Override
    public void updateSurname(final Long userId, final String surname) {
        jdbcTemplate.update("UPDATE users SET surname = ? WHERE id = ?", surname, userId);
    }

    @Override
    public void updateAddress(final Long userId, final String address) {
        jdbcTemplate.update("UPDATE users SET address = ? WHERE id = ?", address, userId);
    }

    @Override
    public void updateAvailability(final Long userId, final LocalTime availabilityTime) {
        final Time value = availabilityTime == null ? null : Time.valueOf(availabilityTime);
        jdbcTemplate.update("UPDATE users SET availability_time = ? WHERE id = ?", value, userId);
    }

    @Override
    public void updateProfilePicture(final Long userId, final Long profilePictureId) {
        jdbcTemplate.update("UPDATE users SET profile_picture_id = ? WHERE id = ?", profilePictureId, userId);
    }
}
