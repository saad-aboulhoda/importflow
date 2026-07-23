package dev.importflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import dev.importflow.imports.ImportSettings;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(ImportSettings.class)
public class ImportFlowApplication {
    public static void main(String[] args) {
        SpringApplication.run(ImportFlowApplication.class, args);
    }
}
