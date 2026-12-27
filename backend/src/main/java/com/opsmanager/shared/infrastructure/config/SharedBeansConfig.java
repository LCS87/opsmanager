package com.opsmanager.shared.infrastructure.config;

import com.opsmanager.shared.application.port.PasswordHasher;
import com.opsmanager.shared.infrastructure.security.BCryptPasswordHasher;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Beans de infraestrutura compartilhados (hash de senha e relógio UTC). */
@Configuration
public class SharedBeansConfig {

    @Bean
    PasswordHasher passwordHasher(@Value("${app.security.bcrypt-strength:12}") int bcryptStrength) {
        return new BCryptPasswordHasher(bcryptStrength);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
