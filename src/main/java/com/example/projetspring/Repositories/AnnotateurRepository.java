package com.example.projetspring.Repositories;

import com.example.projetspring.Models.Annotateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnnotateurRepository extends JpaRepository<Annotateur, Long> {
    // findAllById est déjà fourni par JpaRepository
    // On peut ajouter des méthodes utilitaires ici si besoin

    List<Annotateur> findAllByOrderByNomAsc();
}