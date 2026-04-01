// Define configuración de Spring

package ar.edu.itba.paw.webapp.config; 

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.ViewResolver;
import org.springframework.web.servlet.view.InternalResourceViewResolver;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.DatabasePopulator;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import javax.xml.crypto.Data;


import org.springframework.context.annotation.Bean;

@EnableWebMvc 
@ComponentScan({"ar.edu.itba.paw.webapp.controller", "ar.edu.itba.paw.services", "ar.edu.itba.paw.persistence"}) 
@Configuration
public class WebConfig implements WebMvcConfigurer{

    @Bean 
    public ViewResolver viewResolver() { 
        InternalResourceViewResolver viewResolver = new InternalResourceViewResolver(); 
        viewResolver.setPrefix("/WEB-INF/views/"); // Prefijo de la ruta de las vistas
        viewResolver.setSuffix(".jsp"); // Sufijo de la ruta de las vistas
        return viewResolver;
    }

    @Bean
    public DataSource dataSource() {
        final SimpleDriverDataSource dataSource = new SimpleDriverDataSource();
        dataSource.setDriverClass(org.postgresql.Driver.class);
        dataSource.setUrl("jdbc:postgresql://localhost/paw");
        dataSource.setUsername("pawdbuser");
        dataSource.setPassword("pawdbsecret");
        return dataSource;
    }

    @Bean 
    public DataSourceInitializer dataSourceInitializer(final DataSource dataSource) { // DataSourceInitializer: inicializa la base de datos con el script de schema.sql.
        final DataSourceInitializer initializer = new DataSourceInitializer();
        initializer.setDataSource(dataSource);
        initializer.setDatabasePopulator(databasePopulator());
        return initializer;
    }

    private DatabasePopulator databasePopulator() {
        final ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new ClassPathResource("/schema.sql")); // Le digo que ejecute el script de schema.sql para crear la tabla users
        populator.setContinueOnError(true); //"si un statement del script falla, loguealo como warning pero seguí ejecutando el resto" CHECK
        return populator;
    }
    
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/css/**")
                .addResourceLocations("/css/"); 
    }

}
