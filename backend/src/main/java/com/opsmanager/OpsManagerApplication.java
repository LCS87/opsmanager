package com.opsmanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OpsManagerApplication {

    public static void main(String[] args) {
        SpringApplication.run(OpsManagerApplication.class, args);
    }
}
