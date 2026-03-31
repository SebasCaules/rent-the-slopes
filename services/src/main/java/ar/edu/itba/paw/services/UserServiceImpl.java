package ar.edu.itba.paw.services;

import java.util.Optional;
import java.util.UUID;

import ar.edu.itba.paw.models.User;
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
    public User createUser(final String name, final String surname, final String username, final String email, final String password, final UUID ProfilePictureId) {
        return userDao.createUser(name, surname, username, email, password, ProfilePictureId);
    }

    @Override
    public Optional<User> findByEmail(final String email) {
        return userDao.findByEmail(email);
    }

    @Override
    public Optional<User> findById(final UUID id) {
        return userDao.findById(id);
    }
}