package com.betfair;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BetfairApplication {
    public static void main(String[] args) {
        String projectDir = System.getProperty("user.dir");
        System.out.println("Looking for .env in: " + projectDir);
        
        Dotenv dotenv = Dotenv.configure()
            .directory(projectDir)
            .load();
            
        System.setProperty("BETFAIR_USERNAME", dotenv.get("BETFAIR_USERNAME"));
        System.setProperty("BETFAIR_PASSWORD", dotenv.get("BETFAIR_PASSWORD"));
        System.setProperty("BETFAIR_API_KEY", dotenv.get("BETFAIR_API_KEY"));
        System.setProperty("BETFAIR_CERT_PATH", dotenv.get("BETFAIR_CERT_PATH"));
        SpringApplication.run(BetfairApplication.class, args);
    }
}