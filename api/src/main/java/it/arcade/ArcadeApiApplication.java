package it.arcade;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Avvio delle API REST di ARCADE Milano.
 * Il contratto è api/openapi.yaml (F-06); finché un endpoint non ha il suo controller,
 * risponde con l'esempio del contratto (F-09).
 */
@SpringBootApplication
public class ArcadeApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ArcadeApiApplication.class, args);
    }
}
