package cl.aerotech.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AerotechBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(AerotechBackendApplication.class, args);
    }
}
