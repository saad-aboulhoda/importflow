package dev.importflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ImportFlowApplication {
    public static void main(String[] args) {
        SpringApplication.run(ImportFlowApplication.class, args);
    }
}
