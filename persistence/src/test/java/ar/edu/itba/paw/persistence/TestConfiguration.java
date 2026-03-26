package ar.edu.itba.paw.persistence;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Bean;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.DatabasePopulator;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import org.hsqldb.jdbc.JDBCDriver;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;


@ComponentScan({"ar.edu.itba.paw.persistence"}) // Le digo a Spring que escanee ese paquete para encontrar los beans
@Configuration
public class TestConfiguration {

    @Bean
    public DataSource dataSource() { // base de datos en memoria para los tests
        final SimpleDriverDataSource dataSource = new SimpleDriverDataSource();
        dataSource.setDriverClass(JDBCDriver.class);
        dataSource.setUrl("jdbc:HSQLDB:mem:paw;sql.syntax_pgs=true"); // hsqldb acepta parte de la sintaxis de postgresql, pero no toda
        dataSource.setUsername("ha");
        dataSource.setPassword("");
        return dataSource;
    }

    @Bean
    public PlatformTransactionManager transactionManager() { // conecta el manejo de transacciones (bloque de operaciones que o se hacen todas o no se hace ninguna) con la base de datos
        return new DataSourceTransactionManager(dataSource());
    }

    @Bean 
    public DataSourceInitializer dataSourceInitializer(final DataSource dataSource) { 
        final DataSourceInitializer initializer = new DataSourceInitializer();
        initializer.setDataSource(dataSource);
        initializer.setDatabasePopulator(databasePopulator());
        return initializer;
    }

    private DatabasePopulator databasePopulator() {
        final ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new ClassPathResource("/schema.sql")); // Le digo que ejecute el script de schema.sql para crear la tabla users
        return populator;
    }
}
