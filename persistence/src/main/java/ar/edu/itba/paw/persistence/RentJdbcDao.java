package ar.edu.itba.paw.persistence;

// Implementación legacy JDBC reemplazada por RentJpaDao (migración a Hibernate, plan_migracion-rent-hibernate.md).
// Comentada en lugar de borrada para conservar referencia histórica.
//
// import ar.edu.itba.paw.models.Block;
// import ar.edu.itba.paw.models.Image;
// import ar.edu.itba.paw.models.Price;
// import ar.edu.itba.paw.models.Product;
// import ar.edu.itba.paw.models.Rent;
// import ar.edu.itba.paw.models.enums.Category;
// import ar.edu.itba.paw.models.enums.Condition;
// import ar.edu.itba.paw.models.enums.Currency;
// import ar.edu.itba.paw.models.enums.Gender;
// import ar.edu.itba.paw.models.enums.Location;
// import ar.edu.itba.paw.models.enums.ProductStatus;
// import ar.edu.itba.paw.models.enums.RentDashboardCategory;
// import ar.edu.itba.paw.models.enums.RentStatus;
// import ar.edu.itba.paw.models.enums.Size;
// import org.springframework.beans.factory.annotation.Autowired;
// import org.springframework.jdbc.core.JdbcTemplate;
// import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
// import org.springframework.stereotype.Repository;
//
// import javax.sql.DataSource;
// import java.math.BigDecimal;
// import ar.edu.itba.paw.models.Page;
// import java.util.ArrayList;
// import java.util.Collections;
// import java.util.EnumMap;
// import java.util.HashMap;
// import java.util.HashSet;
// import java.util.LinkedHashMap;
// import java.util.List;
// import java.util.Map;
// import java.util.Optional;
// import java.util.Set;
// import java.time.LocalDate;
//
// // @Repository — deprecated; replaced by RentJpaDao
// public class RentJdbcDao implements RentDao {
//     ... (542 lines — see git history)
// }
