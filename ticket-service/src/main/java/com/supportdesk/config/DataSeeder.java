package com.supportdesk.config;

import com.supportdesk.domain.Role;
import com.supportdesk.domain.User;
import com.supportdesk.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Creates demo users on first start so the API can be tried immediately. */
@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;

    public DataSeeder(UserRepository users) {
        this.users = users;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) {
            return;
        }
        User admin = users.save(new User("Alice Admin", "admin@example.com", Role.ADMIN));
        User agent1 = users.save(new User("Ravi Agent", "ravi@example.com", Role.AGENT));
        User agent2 = users.save(new User("Sara Agent", "sara@example.com", Role.AGENT));
        User cust1 = users.save(new User("Carl Customer", "carl@example.com", Role.CUSTOMER));
        User cust2 = users.save(new User("Dina Customer", "dina@example.com", Role.CUSTOMER));
        log.info("Seeded demo users -> admin={}, agents={},{}, customers={},{}",
                admin.getId(), agent1.getId(), agent2.getId(), cust1.getId(), cust2.getId());
    }
}
