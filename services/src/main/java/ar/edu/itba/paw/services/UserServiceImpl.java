package ar.edu.itba.paw.services;

import java.util.Optional;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.exception.EmailAlreadyUsedException;
import ar.edu.itba.paw.models.exception.InvalidUserException;
import org.springframework.stereotype.Service;
import ar.edu.itba.paw.persistence.UserDao;
import org.springframework.beans.factory.annotation.Autowired;

// Dependency Injection: Inyección de dependencias. Es un patrón de diseño que permite a un objeto recibir sus dependencias de otro objeto en lugar de crearlas por sí mismo. Esto facilita la gestión de dependencias y promueve la modularidad y la reutilización del código.
// Inversion of control: quiero que el controller no tenga que preocuparse por crear el servicio, sino que se lo inyecte. El controller no tiene que preocuparse por cómo se crea el servicio, sino que se lo inyecta. Esto facilita la gestión de dependencias y promueve la modularidad y la reutilización del código.
// Quiero que spring me lo inyecte, para eso tengo que anotarlo como un componente de spring. Para eso tengo que anotarlo con @Service, para que spring sepa que es un servicio y lo pueda inyectar en el controller. Si no lo anoto, spring no sabe que es un servicio y no lo puede inyectar en el controller, por lo que me tira error de null pointer exception porque el servicio es null.
@Service
public class UserServiceImpl implements UserService {
    private UserDao userDao;

    @Autowired
    public UserServiceImpl(final UserDao userDao) {
        this.userDao = userDao;
    }

    @Override
    public User createUser(final String name, final String surname, final String email, final String password, final Long ProfilePictureId) {
        final String normalizedName = requireTrimmedNotBlank(name, "name");
        final String normalizedSurname = requireTrimmedNotBlank(surname, "surname");
        final String normalizedEmail = normalizedEmail(email);
//        if (userDao.findByEmail(normalizedEmail).isPresent()) {
//            throw new EmailAlreadyUsedException();
//        }
        return userDao.createUser(normalizedName, normalizedSurname, normalizedEmail, password, ProfilePictureId);
    }

    @Override
    public Optional<User> findByEmail(final String email) {
        return userDao.findByEmail(email);
    }

    @Override
    public Optional<User> findById(final Long id) {
        return userDao.findById(id);
    }


    private String requireTrimmedNotBlank (final String raw, final String field) {
        if (raw == null) {
            throw new InvalidUserException(field + "is required");
        }
        final String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidUserException(field + "is required");
        }
        return trimmed;
    }

    private String normalizedEmail(final String email) {
        final String trimmed = requireTrimmedNotBlank(email, "email");
        return trimmed.toLowerCase(java.util.Locale.ROOT);
    }

}