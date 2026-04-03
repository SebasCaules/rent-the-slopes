package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.persistence.UserDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ProductServiceImpl implements ProductService {
    private ProductDao productDao;
    private UserService userService;

    @Autowired
    public ProductServiceImpl(final UserService userService, final ProductDao productDao) {
        this.userService = userService;
        this.productDao = productDao;
    }

    @Override
    public Product createProduct(final String email, final String name, final String surname, final String username, final String title, final String description, final Location location, final Condition condition, final Size size, final String brand, final Gender gender, final Category category, final List<byte[]> imagesList) {

        //.orElseGet() -> If the value is present (userService.findByEmail(email).isPresent() == true), returns the value (userService.findByEmail(email)), otherwise returns the result produced by the supplying function.
        User user = userService.findByEmail(email)
                .orElseGet(() -> userService.createUser(name, surname, username, email, null, null));

        return productDao.createProduct(user.getId(), title, description, location, condition, size, brand, gender, category, imagesList);
    }

    @Override
    public Optional<Product> findById(final Long id) {
        return productDao.findById(id);
    }


    @Override
    public Optional<Product> updateProduct(final Long id, final String title, final String description,
                                           final Location location, final Condition condition, final Size size,
                                           final String brand, final Gender gender, final Category category) {
        return productDao.updateProduct(id,title, description, location, condition, size, brand, gender, category);
    }

}
