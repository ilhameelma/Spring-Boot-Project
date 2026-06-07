package com.example.projetspring.Repositories;

import com.example.projetspring.Models.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    // Nécessaire pour Spring Security (chargement par login)
    @Query("SELECT u FROM Utilisateur u LEFT JOIN FETCH u.roles WHERE u.login = :login")
    Optional<Utilisateur> findByLogin(@Param("login") String login);
}