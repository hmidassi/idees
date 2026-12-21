package fr.idees.cadeaux;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SuiviCadeauxApplication {

    public static void main(String[] args) {
        SpringApplication.run(SuiviCadeauxApplication.class, args);
    }
}
