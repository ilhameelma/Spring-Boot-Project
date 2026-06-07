package com.example.projetspring;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
public class ProjetSpringApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProjetSpringApplication.class, args);
    }

    @Bean
    public CommandLineRunner testPassword(PasswordEncoder encoder) {
        return args -> {
            // Genere le vrai hash depuis votre application
            String hash = encoder.encode("admin123");
            System.out.println("\n========== HASH GENERE ==========");
            System.out.println("Hash pour admin123 : " + hash);
            System.out.println("Verification      : " + encoder.matches("admin123", hash));
            System.out.println("=================================\n");
            System.out.println("Copiez ce hash et executez dans phpMyAdmin :");
            System.out.println("UPDATE utilisateur SET password = '" + hash + "' WHERE login IN ('admin', 'annot1');");
            System.out.println();
        };
    }
}