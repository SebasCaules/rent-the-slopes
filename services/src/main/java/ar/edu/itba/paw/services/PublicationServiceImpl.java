package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class PublicationServiceImpl implements PublicationService {

    private final ProductService productService;
    private final PriceService priceService;

    @Autowired
    public PublicationServiceImpl(final ProductService productService, final PriceService priceService) {
        this.productService = productService;
        this.priceService = priceService;
    }

    @Override
    public Publication getPublicationByProductId(final long productId) {
        final Product product = productService.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Publication not found"));
        final List<Price> prices = priceService.getPriceHistory(productId);
        return new Publication(product, prices, product.getImages());
    }

    @Override
    public List<Publication> getPublicationsByProvider(final Long userId) {
        final List<Product> products = productService.findByProvider(userId);
        final List<Publication> publications = new ArrayList<>();
        for (final Product product : products) {
            final List<Price> prices = priceService.getPriceHistory(product.getId());
            publications.add(new Publication(product, prices, product.getImages()));
        }
        return publications;
    }

    @Override
    public Publication createPublication(
            final Long userId,
            final String title, final String description,
            final Location location, final Condition condition, final Size size,
            final String brand, final Gender gender, final Category category,
            final List<byte[]> imageBytes,
            final BigDecimal price, final Currency currency) {
        final Product product = productService.createProduct(userId, title, description, location, condition, size, brand, gender, category, imageBytes);
        final Price createdPrice = priceService.createPrice(product.getId(), price, currency, LocalDate.now(), LocalDate.of(9999, 12, 31));
        return new Publication(product, List.of(createdPrice), product.getImages());
    }

    @Override
    public Publication updatePublication(
            final Long productId,
            final String title, final String description,
            final Location location, final Condition condition, final Size size,
            final String brand, final Gender gender, final Category category,
            final List<byte[]> imageBytes,
            final BigDecimal price, final Currency currency,
            final ProductStatus status) {
        productService.updateProduct(productId, title, description, location, condition, size, brand, gender, category);
        productService.updateStatus(productId, status);
        if (!imageBytes.isEmpty()) {
            productService.addImages(productId, imageBytes);
        }
        final Price currentPrice = priceService.getPriceAt(productId, LocalDate.now()).orElse(null);
        final boolean priceChanged = currentPrice == null
                || currentPrice.getAmount().compareTo(price) != 0
                || !currentPrice.getCurrency().equals(currency);
        if (priceChanged) {
            priceService.updatePrice(productId, price, currency);
        }
        return getPublicationByProductId(productId);
    }
}
