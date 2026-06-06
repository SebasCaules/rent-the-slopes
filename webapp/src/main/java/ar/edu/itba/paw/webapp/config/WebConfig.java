package ar.edu.itba.paw.webapp.config;

import org.springframework.context.MessageSource;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.PropertySource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.resource.VersionResourceResolver;
import java.util.concurrent.TimeUnit;
import org.springframework.validation.Validator;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.ViewResolver;
import org.springframework.web.servlet.view.InternalResourceViewResolver;
import org.springframework.web.multipart.commons.CommonsMultipartResolver;
import ar.edu.itba.paw.webapp.interceptor.PersistingLocaleChangeInterceptor;
import ar.edu.itba.paw.webapp.interceptor.PickupSpotOnboardingInterceptor;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import javax.persistence.EntityManagerFactory;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.transaction.PlatformTransactionManager;

import org.springframework.transaction.annotation.EnableTransactionManagement;
import java.util.Locale;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Properties;

import java.nio.charset.StandardCharsets;

import org.flywaydb.core.Flyway;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

@EnableWebMvc
@EnableTransactionManagement
@EnableAsync
@EnableScheduling
@ComponentScan({"ar.edu.itba.paw.webapp.controller", "ar.edu.itba.paw.webapp.auth", "ar.edu.itba.paw.webapp.util",
                    "ar.edu.itba.paw.webapp.validation.validators", "ar.edu.itba.paw.webapp.interceptor",
                    "ar.edu.itba.paw.webapp.onboarding",
                    "ar.edu.itba.paw.services", "ar.edu.itba.paw.persistence"})
@Configuration
@PropertySource("classpath:application.properties")
public class WebConfig implements WebMvcConfigurer{

    @Value("${db.url}") private String dbUrl;
    @Value("${db.username}") private String dbUsername;
    @Value("${db.password}") private String dbPassword;

    @Value("${mail.username}") private String mailUsername;
    @Value("${mail.password}") private String mailPassword;
    @Value("${mail.host:smtp.gmail.com}") private String mailHost;
    @Value("${mail.port:587}") private int mailPort;

    @Bean
    public ViewResolver viewResolver() {
        InternalResourceViewResolver viewResolver = new InternalResourceViewResolver();
        viewResolver.setPrefix("/WEB-INF/views/"); // Prefijo de la ruta de las vistas
        viewResolver.setSuffix(".jsp"); // Sufijo de la ruta de las vistas
        return viewResolver;
    }

    @Bean(name = "multipartResolver")
    public CommonsMultipartResolver multipartResolver() {
        // Aligned with PAW Directives §9: 10 MB per file, 30 MB total request (covers 3× max-size files).
        final CommonsMultipartResolver resolver = new CommonsMultipartResolver();
        resolver.setDefaultEncoding("UTF-8");
        resolver.setMaxUploadSizePerFile(10L * 1024L * 1024L);
        resolver.setMaxUploadSize(30L * 1024L * 1024L);
        return resolver;
    }

    @Bean
    public MessageSource messageSource() {
        final ReloadableResourceBundleMessageSource messageSource = new ReloadableResourceBundleMessageSource();
        messageSource.setBasename("classpath:i18n/messages");
        messageSource.setDefaultEncoding(StandardCharsets.UTF_8.displayName());
        messageSource.setFallbackToSystemLocale(false);
        messageSource.setCacheSeconds(5);
        return messageSource;
    }

    @Bean
    public LocalValidatorFactoryBean validator() {
        final LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setValidationMessageSource(messageSource());
        return validator;
    }

    @Override
    public Validator getValidator() {
        return validator();
    }

    @Bean(initMethod = "migrate")
    public Flyway flyway(final DataSource ds) {
        final Flyway flyway = Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .load();
        flyway.repair();
        return flyway;
    }

    @Bean
    public DataSource dataSource() {
        final SimpleDriverDataSource dataSource = new SimpleDriverDataSource();
        dataSource.setDriverClass(org.postgresql.Driver.class);
        dataSource.setUrl(dbUrl);
        dataSource.setUsername(dbUsername);
        dataSource.setPassword(dbPassword);

        return dataSource;
    }

    //Sin este bean, cuando Spring ve @Value("${db.url}") no sabe que tiene que ir a buscar ese valor en el application.properties. Con este bean, Spring sabe que tiene que reemplazar ${db.url} con el valor real del archivo de propiedades.
    //Es static porque Spring necesita que esté disponible muy temprano en el proceso de inicialización, antes de crear los otros beans — si no fuera estático, podría no estar listo a tiempo cuando intenta inyectar los @Value.
    @Bean
    public static PropertySourcesPlaceholderConfigurer propertySourcesPlaceholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    public JavaMailSender mailSender() {
        final JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(mailHost);
        mailSender.setPort(mailPort);
        mailSender.setUsername(mailUsername);
        mailSender.setPassword(mailPassword);

        final Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth",             "true");
        props.put("mail.smtp.starttls.enable",  "true");

        return mailSender;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public ObjectMapper objectMapper() {
        return configuredObjectMapper();
    }

    private static ObjectMapper configuredObjectMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Override
    public void extendMessageConverters(final List<HttpMessageConverter<?>> converters) {
        for (final HttpMessageConverter<?> converter : converters) {
            if (converter instanceof MappingJackson2HttpMessageConverter) {
                ((MappingJackson2HttpMessageConverter) converter).setObjectMapper(configuredObjectMapper());
            }
        }
    }

    @Bean(name = "taskExecutor")
    public ThreadPoolTaskExecutor taskExecutor() {
        final ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("email-async-");
        executor.initialize();
        return executor;
    }

    @Bean
    public LocaleResolver localeResolver() {
        CookieLocaleResolver resolver = new CookieLocaleResolver();
        resolver.setCookieName("lang");
        resolver.setDefaultLocale(Locale.of("es"));
        resolver.setCookieMaxAge(365 * 24 * 60 * 60);
        return resolver;
    }

    @Bean
    @DependsOn("flyway")
    public LocalContainerEntityManagerFactoryBean entityManagerFactory() {
        final LocalContainerEntityManagerFactoryBean fb = new LocalContainerEntityManagerFactoryBean();
        fb.setPackagesToScan("ar.edu.itba.paw.models");
        fb.setDataSource(dataSource());
        fb.setJpaVendorAdapter(new HibernateJpaVendorAdapter());

        final Properties props = new Properties();
        props.setProperty("hibernate.hbm2ddl.auto", "validate");
        props.setProperty("hibernate.dialect", "org.hibernate.dialect.PostgreSQL92Dialect");
        // SQL visibility is controlled via logback (logger `org.hibernate.SQL`). Enabled in
        // `logback-test.xml` (dev) and disabled in `logback.xml` (prod) — avoids writing
        // SQL to stdout/catalina.out and prevents `show_sql=true` from leaking into prod.
        fb.setJpaProperties(props);
        return fb;
    }

    @Bean
    public PlatformTransactionManager transactionManager(final EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
    }

    @Lazy
    @Autowired
    private PersistingLocaleChangeInterceptor localeChangeInterceptor;

    @Lazy
    @Autowired
    private PickupSpotOnboardingInterceptor pickupSpotOnboardingInterceptor;

    @Override
    public void addInterceptors(final InterceptorRegistry registry) {
        // Locale first so a ?lang switch persists even on a request the onboarding wall blocks.
        registry.addInterceptor(localeChangeInterceptor);
        registry.addInterceptor(pickupSpotOnboardingInterceptor);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Content-hash versioning: the served URL becomes /css/colors-<md5>.css, so the
        // file can be cached forever and only the hash (hence the URL) changes when the
        // file content changes. JSP <c:url> emits the hashed URL automatically because
        // ResourceUrlEncodingFilter (registered in web.xml) hooks response.encodeURL().
        final CacheControl longLivedCache = CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic();
        final VersionResourceResolver versionResolver =
                new VersionResourceResolver().addContentVersionStrategy("/**");
        registry.addResourceHandler("/css/**")
                .addResourceLocations("/css/")
                .setCacheControl(longLivedCache)
                .resourceChain(true)
                .addResolver(versionResolver);
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("/assets/")
                .setCacheControl(longLivedCache)
                .resourceChain(true)
                .addResolver(versionResolver);
    }
}
