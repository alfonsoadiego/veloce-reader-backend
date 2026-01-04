package com.veloce.reader;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main application class for Veloce Reader.
 * A self-hosted RSVP (Rapid Serial Visual Presentation) reader for EPUBs.
 */
@SpringBootApplication
public class VeloceReaderApplication {

    public static void main(String[] args) {
        SpringApplication.run(VeloceReaderApplication.class, args);
    }
}
