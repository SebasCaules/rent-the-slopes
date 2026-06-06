package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.DeactivationSource;
import ar.edu.itba.paw.models.enums.UserRole;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class UserJpaDao implements UserDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public User createUser(final String name, final String surname, final String email,
                           final String hashedPassword) {
        final User user = User.builder()
                .name(name)
                .surname(surname)
                .email(email)
                .password(hashedPassword)
                .verified(false)
                .role(UserRole.USER)
                .build();
        em.persist(user);
        return user;
    }

    @Override
    public User createInvitedAdmin(final String email, final String inviteToken,
                                   final LocalDateTime expiresAt) {
        final User user = User.builder()
                .name("")
                .surname("")
                .email(email)
                .password(null)
                .verified(false)
                .role(UserRole.USER)
                .invitedAsAdmin(true)
                .adminInviteToken(inviteToken)
                .adminInviteExpiresAt(expiresAt)
                .build();
        em.persist(user);
        return user;
    }

    @Override
    public Optional<User> findByAdminInviteToken(final String token) {
        if (token == null || token.isEmpty()) {
            return Optional.empty();
        }
        return em.createQuery(
                "FROM User u WHERE u.adminInviteToken = :t AND u.adminInviteExpiresAt > :now",
                User.class)
                .setParameter("t", token)
                .setParameter("now", LocalDateTime.now())
                .getResultList().stream().findFirst();
    }

    @Override
    public User refreshAdminInvite(final Long userId, final String inviteToken,
                                   final LocalDateTime expiresAt) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            user.reissueAdminInvite(inviteToken, expiresAt);
        }
        return user;
    }

    @Override
    public User consumeAdminInvite(final Long userId) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            user.acceptAdminInvite();
            // No explicit flush: dirty checking + tx commit persist the changes.
        }
        return user;
    }

    @Override
    public Optional<User> findByEmail(final String email) {
        return em.createQuery("FROM User u WHERE u.email = :email", User.class)
                .setParameter("email", email)
                .getResultList().stream().findFirst();
    }

    @Override
    public Optional<User> findById(final Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(User.class, id));
    }

    @Override
    public boolean existsById(final Long id) {
        if (id == null) {
            return false;
        }
        return !em.createQuery("SELECT 1 FROM User u WHERE u.id = :id", Integer.class)
                .setParameter("id", id)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    @Override
    public List<User> findByIds(final Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return em.createQuery("FROM User u WHERE u.id IN :ids", User.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<Long, Long> findProfilePictureIdsByUserIds(final Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        final List<Object[]> rows = em.createQuery(
                "SELECT u.id, u.profilePicture.id FROM User u " +
                        "WHERE u.id IN :ids AND u.profilePicture IS NOT NULL")
                .setParameter("ids", userIds)
                .getResultList();
        final Map<Long, Long> out = new HashMap<>(rows.size());
        for (final Object[] row : rows) {
            final Long uid = ((Number) row[0]).longValue();
            final Long pid = row[1] != null ? ((Number) row[1]).longValue() : null;
            if (pid != null) {
                out.put(uid, pid);
            }
        }
        return out;
    }

    @Override
    public Page<User> searchPaginated(final String query, final int pageNumber, final int pageSize) {
        final String trimmed = query == null ? "" : query.trim();
        final boolean hasQuery = !trimmed.isEmpty();
        // Escape LIKE wildcards (%, _) with backslash so user input is literal text.
        final String escaped = trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        final String pattern = "%" + escaped.toLowerCase() + "%";

        // Total count via JPQL
        final Long total;
        if (hasQuery) {
            total = em.createQuery(
                    "SELECT COUNT(u) FROM User u " +
                            "WHERE LOWER(u.email) LIKE :pattern ESCAPE '\\' " +
                            "OR LOWER(u.name) LIKE :pattern ESCAPE '\\' " +
                            "OR LOWER(u.surname) LIKE :pattern ESCAPE '\\'",
                    Long.class)
                    .setParameter("pattern", pattern)
                    .getSingleResult();
        } else {
            total = em.createQuery("SELECT COUNT(u) FROM User u", Long.class).getSingleResult();
        }

        final long totalCount = total != null ? total : 0L;

        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, totalCount);
        }

        // Clamp an out-of-range page to the last available page (matches the catalog's findByCriteria):
        // the count is already known, so an out-of-range page renders the last page with results instead
        // of an empty state. The lower bound (page >= 1) is already normalized by the service.
        final int lastPage = (int) Math.ceil((double) totalCount / pageSize);
        final int clampedPage = Math.min(pageNumber, lastPage);
        final int offset = (clampedPage - 1) * pageSize;

        // Patron 1+1 (wiki sec 6): native query para los IDs paginados.
        final String idsSql = hasQuery
                ? "SELECT id FROM users " +
                  "WHERE LOWER(email) LIKE :pattern ESCAPE '\\' " +
                  "OR LOWER(name) LIKE :pattern ESCAPE '\\' " +
                  "OR LOWER(surname) LIKE :pattern ESCAPE '\\' " +
                  "ORDER BY id ASC"
                : "SELECT id FROM users ORDER BY id ASC";

        final Query idsQuery = em.createNativeQuery(idsSql);
        if (hasQuery) {
            idsQuery.setParameter("pattern", pattern);
        }
        @SuppressWarnings("unchecked")
        final List<Number> rawIds = idsQuery
                .setFirstResult(offset)
                .setMaxResults(pageSize)
                .getResultList();

        if (rawIds.isEmpty()) {
            return new Page<>(Collections.emptyList(), clampedPage, pageSize, totalCount);
        }

        final List<Long> longIds = rawIds.stream()
                .map(Number::longValue)
                .collect(Collectors.toList());

        // Query 2: entidades por esos IDs, mismo ORDER BY que la query 1.
        final List<User> content = em.createQuery(
                "FROM User u WHERE u.id IN :ids ORDER BY u.id ASC", User.class)
                .setParameter("ids", longIds)
                .getResultList();

        return new Page<>(content, clampedPage, pageSize, totalCount);
    }

    @Override
    public User updatePassword(final Long userId, final String hashedPassword) {
        final User user = em.find(User.class, userId);
        if (user != null) { user.changePassword(hashedPassword); }
        return user;
    }

    @Override
    public void updateProfile(final Long userId, final String name, final String surname,
                              final String hashedPassword) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            user.updateProfile(name, surname, hashedPassword);
        }
    }

    @Override
    public User updateName(final Long userId, final String name) {
        final User user = em.find(User.class, userId);
        if (user != null) { user.changeName(name); }
        return user;
    }

    @Override
    public User updateSurname(final Long userId, final String surname) {
        final User user = em.find(User.class, userId);
        if (user != null) { user.changeSurname(surname); }
        return user;
    }

    @Override
    public User updateAddress(final Long userId, final String address) {
        final User user = em.find(User.class, userId);
        if (user != null) { user.changeAddress(address); }
        return user;
    }

    @Override
    public User updateAvailability(final Long userId, final LocalTime availabilityFrom,
                                   final LocalTime availabilityTo) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            user.changeAvailability(availabilityFrom, availabilityTo);
        }
        return user;
    }

    @Override
    public User updateProfilePicture(final Long userId, final Image profilePicture) {
        final User user = em.find(User.class, userId);
        if (user != null) { user.changeProfilePicture(profilePicture); }
        return user;
    }

    @Override
    public User updatePreferredLanguage(final Long userId, final String bcp47Tag) {
        final User user = em.find(User.class, userId);
        if (user != null) { user.changePreferredLanguage(bcp47Tag); }
        return user;
    }

    @Override
    public User updateCbu(final Long userId, final String cbu) {
        final User user = em.find(User.class, userId);
        if (user != null) { user.changeCbu(cbu); }
        return user;
    }

    @Override
    public User markVerified(final Long userId) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            user.markEmailVerified();
        }
        return user;
    }

    @Override
    public User setVerificationToken(final Long userId, final String token,
                                     final LocalDateTime expiresAt, final LocalDateTime issuedAt) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            user.assignVerificationToken(token, expiresAt, issuedAt);
        }
        return user;
    }

    @Override
    public Optional<User> findByVerificationToken(final String token) {
        return em.createQuery("FROM User u WHERE u.verificationToken = :token", User.class)
                .setParameter("token", token)
                .getResultList().stream().findFirst();
    }

    @Override
    public Optional<LocalDateTime> findVerificationTokenIssuedAt(final Long userId) {
        final List<LocalDateTime> results = em.createQuery(
                "SELECT u.verificationTokenIssuedAt FROM User u WHERE u.id = :id", LocalDateTime.class)
                .setParameter("id", userId)
                .getResultList();
        if (results.isEmpty() || results.get(0) == null) {
            return Optional.empty();
        }
        return Optional.of(results.get(0));
    }

    @Override
    public void clearVerificationToken(final Long userId) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            user.clearVerificationToken();
        }
    }

    @Override
    public User setResetToken(final Long userId, final String token, final LocalDateTime expiresAt) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            user.assignResetToken(token, expiresAt);
        }
        return user;
    }

    @Override
    public Optional<User> findByResetToken(final String token) {
        return em.createQuery("FROM User u WHERE u.resetToken = :token", User.class)
                .setParameter("token", token)
                .getResultList().stream().findFirst();
    }

    @Override
    public User clearResetToken(final Long userId) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            user.clearResetToken();
        }
        return user;
    }

    @Override
    public void updateRole(final Long userId, final UserRole role) {
        final User user = em.find(User.class, userId);
        if (user != null) { user.changeRole(role); }
    }

    @Override
    public List<Long> findIdsByRole(final UserRole role) {
        return em.createQuery(
                "SELECT u.id FROM User u WHERE u.role = :role ORDER BY u.id ASC", Long.class)
                .setParameter("role", role)
                .getResultList();
    }

    @Override
    public List<User> findEnabledByRole(final UserRole role) {
        return em.createQuery(
                "FROM User u WHERE u.role = :role AND u.enabled = TRUE ORDER BY u.id ASC", User.class)
                .setParameter("role", role)
                .getResultList();
    }

    @Override
    public List<User> findEnabledByRoleExcept(final UserRole role, final Long excludeUserId) {
        if (excludeUserId == null) {
            return findEnabledByRole(role);
        }
        return em.createQuery(
                "FROM User u WHERE u.role = :role AND u.enabled = TRUE AND u.id <> :excludeId ORDER BY u.id ASC",
                User.class)
                .setParameter("role", role)
                .setParameter("excludeId", excludeUserId)
                .getResultList();
    }

    @Override
    public User updateDeactivation(final Long userId, final boolean enabled,
                                   final LocalDateTime deactivatedAt,
                                   final Long deactivatedByUserId,
                                   final String deactivationReason,
                                   final DeactivationSource deactivationSource) {
        final User user = em.find(User.class, userId);
        if (user != null) {
            if (enabled) {
                user.reactivate();
            } else {
                // Turn the id into a managed reference internally (DAO-level concern); a null id
                // means a system-driven (self) deactivation with no acting admin.
                final User deactivatedBy = deactivatedByUserId == null
                        ? null
                        : em.getReference(User.class, deactivatedByUserId);
                user.deactivate(deactivatedBy, deactivationReason, deactivatedAt, deactivationSource);
            }
        }
        return user;
    }
}
