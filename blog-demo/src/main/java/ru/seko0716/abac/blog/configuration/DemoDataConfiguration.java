package ru.seko0716.abac.blog.configuration;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import ru.seko0716.abac.blog.domain.AppUser;
import ru.seko0716.abac.blog.domain.Category;
import ru.seko0716.abac.blog.repository.CategoryRepository;
import ru.seko0716.abac.blog.repository.UserRepository;

import java.util.HashSet;
import java.util.Set;

/**
 * Demo data for manual checks: the category {@code news} is administered by {@code dana}.
 * Enabled only with {@code blog.demo-data.enabled=true}; tests create their own data and keep it off.
 */
@Configuration
@ConditionalOnProperty(name = "blog.demo-data.enabled", havingValue = "true")
public class DemoDataConfiguration {

    @Bean
    public CommandLineRunner demoData(CategoryRepository categories, UserRepository users) {
        return args -> {
            if (categories.findByCode("news").isPresent()) {
                return;
            }
            AppUser dana = users.save(new AppUser(null, "dana"));
            Set<AppUser> admins = new HashSet<>(Set.of(dana));
            categories.save(new Category(null, "news", "News", admins));
        };
    }
}
