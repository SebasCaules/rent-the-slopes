//package ar.edu.itba.paw.persistence;
//
//import ar.edu.itba.paw.models.Page;
//import ar.edu.itba.paw.models.User;
//import ar.edu.itba.paw.models.enums.UserRole;
//import org.springframework.stereotype.Repository;
//
//import javax.persistence.EntityManager;
//import javax.persistence.PersistenceContext;
//import javax.persistence.Query;
//import java.time.LocalDateTime;
//import java.time.LocalTime;
//import java.util.Collection;
//import java.util.Collections;
//import java.util.List;
//import java.util.Optional;
//import java.util.stream.Collectors;
//
//@Repository
//public class UserJpaDao implements UserDao {
//
//    @PersistenceContext
//    private EntityManager em;
//
//    @Override
//    public User createUser(final String name, final String surname, final String email,
//                           final String hashedPassword, final Long profilePictureId) {
//        final User user = User.builder()
//                .name(name)
//                .surname(surname)
//                .email(email)
//                .password(hashedPassword)
//                .profilePictureId(profilePictureId)
//                .verified(false)
//                .role(UserRole.USER)
//                .build();
//        em.persist(user);
//        return user;
//    }
//
//    @Override
//    public Optional<User> findByEmail(final String email) {
//        return em.createQuery("FROM User u WHERE u.email = :email", User.class)
//                .setParameter("email", email)
//                .getResultList().stream().findFirst();
//    }
//
//    @Override
//    public Optional<User> findById(final Long id) {
//        if (id == null) {
//            return Optional.empty();
//        }
//        return Optional.ofNullable(em.find(User.class, Math.toIntExact(id)));
//    }
//
//    @Override
//    public List<User> findByIds(final Collection<Long> ids) {
//        if (ids == null || ids.isEmpty()) {
//            return Collections.emptyList();
//        }
//        final List<Integer> intIds = ids.stream().map(Math::toIntExact).collect(Collectors.toList());
//        return em.createQuery("FROM User u WHERE u.id IN :ids", User.class)
//                .setParameter("ids", intIds)
//                .getResultList();
//    }
//
//    @Override
//    public Page<User> searchPaginated(final String query, final int pageNumber, final int pageSize) {
//        final String trimmed = query == null ? "" : query.trim();
//        final boolean hasQuery = !trimmed.isEmpty();
//        // Escape LIKE wildcards (%, _) with backslash so user input is literal text.
//        final String escaped = trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
//        final String pattern = "%" + escaped.toLowerCase() + "%";
//
//        // Total count via JPQL
//        final Long total;
//        if (hasQuery) {
//            total = em.createQuery(
//                    "SELECT COUNT(u) FROM User u " +
//                            "WHERE LOWER(u.email) LIKE :pattern ESCAPE '\\' " +
//                            "OR LOWER(u.name) LIKE :pattern ESCAPE '\\' " +
//                            "OR LOWER(u.surname) LIKE :pattern ESCAPE '\\'",
//                    Long.class)
//                    .setParameter("pattern", pattern)
//                    .getSingleResult();
//        } else {
//            total = em.createQuery("SELECT COUNT(u) FROM User u", Long.class).getSingleResult();
//        }
//
//        final long totalCount = total != null ? total : 0L;
//        final int offset = Math.max(0, (pageNumber - 1) * pageSize);
//
//        if (totalCount == 0L) {
//            return new Page<>(Collections.emptyList(), pageNumber, pageSize, totalCount);
//        }
//
//        // Patrón 1+1 (wiki §6): native query para los IDs paginados.
//        final String idsSql = hasQuery
//                ? "SELECT id FROM users " +
//                  "WHERE LOWER(email) LIKE :pattern ESCAPE '\\' " +
//                  "OR LOWER(name) LIKE :pattern ESCAPE '\\' " +
//                  "OR LOWER(surname) LIKE :pattern ESCAPE '\\' " +
//                  "ORDER BY id ASC"
//                : "SELECT id FROM users ORDER BY id ASC";
//
//        final Query idsQuery = em.createNativeQuery(idsSql);
//        if (hasQuery) {
//            idsQuery.setParameter("pattern", pattern);
//        }
//        @SuppressWarnings("unchecked")
//        final List<Number> rawIds = idsQuery
//                .setFirstResult(offset)
//                .setMaxResults(pageSize)
//                .getResultList();
//
//        if (rawIds.isEmpty()) {
//            return new Page<>(Collections.emptyList(), pageNumber, pageSize, totalCount);
//        }
//
//        final List<Integer> intIds = rawIds.stream()
//                .map(n -> Math.toIntExact(n.longValue()))
//                .collect(Collectors.toList());
//
//        // Query 2: entidades por esos IDs, mismo ORDER BY que la query 1.
//        final List<User> content = em.createQuery(
//                "FROM User u WHERE u.id IN :ids ORDER BY u.id ASC", User.class)
//                .setParameter("ids", intIds)
//                .getResultList();
//
//        return new Page<>(content, pageNumber, pageSize, totalCount);
//    }
//
//    @Override
//    public void updatePassword(final Long userId, final String hashedPassword) {
//        em.createQuery("UPDATE User u SET u.password = :pw WHERE u.id = :id")
//                .setParameter("pw", hashedPassword)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void updateProfile(final Long userId, final String name, final String surname,
//                              final String hashedPassword) {
//        em.createQuery(
//                "UPDATE User u SET u.name = :name, u.surname = :surname, u.password = :pw " +
//                        "WHERE u.id = :id")
//                .setParameter("name", name)
//                .setParameter("surname", surname)
//                .setParameter("pw", hashedPassword)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void updateName(final Long userId, final String name) {
//        em.createQuery("UPDATE User u SET u.name = :name WHERE u.id = :id")
//                .setParameter("name", name)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void updateSurname(final Long userId, final String surname) {
//        em.createQuery("UPDATE User u SET u.surname = :surname WHERE u.id = :id")
//                .setParameter("surname", surname)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void updateAddress(final Long userId, final String address) {
//        em.createQuery("UPDATE User u SET u.address = :address WHERE u.id = :id")
//                .setParameter("address", address)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void updateAvailability(final Long userId, final LocalTime availabilityFrom,
//                                   final LocalTime availabilityTo) {
//        em.createQuery(
//                "UPDATE User u SET u.availabilityFrom = :from, u.availabilityTo = :to WHERE u.id = :id")
//                .setParameter("from", availabilityFrom)
//                .setParameter("to", availabilityTo)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void updateProfilePicture(final Long userId, final Long profilePictureId) {
//        final Integer ppidInternal = profilePictureId == null ? null : Math.toIntExact(profilePictureId);
//        em.createQuery("UPDATE User u SET u.profilePictureId = :ppid WHERE u.id = :id")
//                .setParameter("ppid", ppidInternal)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void updatePreferredLanguage(final Long userId, final String bcp47Tag) {
//        em.createQuery("UPDATE User u SET u.preferredLanguage = :tag WHERE u.id = :id")
//                .setParameter("tag", bcp47Tag)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void updateCbu(final Long userId, final String cbu) {
//        em.createQuery("UPDATE User u SET u.cbu = :cbu WHERE u.id = :id")
//                .setParameter("cbu", cbu)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void markVerified(final Long userId) {
//        em.createQuery(
//                "UPDATE User u SET u.verified = true, u.verificationToken = null, " +
//                        "u.verificationTokenExpiration = null, u.verificationTokenIssuedAt = null " +
//                        "WHERE u.id = :id")
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void setVerificationToken(final Long userId, final String token,
//                                     final LocalDateTime expiresAt, final LocalDateTime issuedAt) {
//        em.createQuery(
//                "UPDATE User u SET u.verificationToken = :token, " +
//                        "u.verificationTokenExpiration = :exp, " +
//                        "u.verificationTokenIssuedAt = :issued " +
//                        "WHERE u.id = :id")
//                .setParameter("token", token)
//                .setParameter("exp", expiresAt)
//                .setParameter("issued", issuedAt)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public Optional<User> findByVerificationToken(final String token) {
//        return em.createQuery("FROM User u WHERE u.verificationToken = :token", User.class)
//                .setParameter("token", token)
//                .getResultList().stream().findFirst();
//    }
//
//    @Override
//    public Optional<LocalDateTime> findVerificationTokenIssuedAt(final Long userId) {
//        final List<LocalDateTime> results = em.createQuery(
//                "SELECT u.verificationTokenIssuedAt FROM User u WHERE u.id = :id", LocalDateTime.class)
//                .setParameter("id", Math.toIntExact(userId))
//                .getResultList();
//        if (results.isEmpty() || results.get(0) == null) {
//            return Optional.empty();
//        }
//        return Optional.of(results.get(0));
//    }
//
//    @Override
//    public void clearVerificationToken(final Long userId) {
//        em.createQuery(
//                "UPDATE User u SET u.verificationToken = null, " +
//                        "u.verificationTokenExpiration = null, " +
//                        "u.verificationTokenIssuedAt = null " +
//                        "WHERE u.id = :id")
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void setResetToken(final Long userId, final String token, final LocalDateTime expiresAt) {
//        em.createQuery(
//                "UPDATE User u SET u.resetToken = :token, u.resetTokenExpiration = :exp WHERE u.id = :id")
//                .setParameter("token", token)
//                .setParameter("exp", expiresAt)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public Optional<User> findByResetToken(final String token) {
//        return em.createQuery("FROM User u WHERE u.resetToken = :token", User.class)
//                .setParameter("token", token)
//                .getResultList().stream().findFirst();
//    }
//
//    @Override
//    public void clearResetToken(final Long userId) {
//        em.createQuery(
//                "UPDATE User u SET u.resetToken = null, u.resetTokenExpiration = null WHERE u.id = :id")
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public void updateRole(final Long userId, final UserRole role) {
//        em.createQuery("UPDATE User u SET u.role = :role WHERE u.id = :id")
//                .setParameter("role", role)
//                .setParameter("id", Math.toIntExact(userId))
//                .executeUpdate();
//    }
//
//    @Override
//    public List<Long> findIdsByRole(final UserRole role) {
//        return em.createQuery(
//                "SELECT u.id FROM User u WHERE u.role = :role ORDER BY u.id ASC", Integer.class)
//                .setParameter("role", role)
//                .getResultList()
//                .stream().map(Integer::longValue).collect(Collectors.toList());
//    }
//}
