package mx.accessmap;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AccessMapApplication {
    public static void main(String[] args) {
        SpringApplication.run(AccessMapApplication.class, args);
    }
}
