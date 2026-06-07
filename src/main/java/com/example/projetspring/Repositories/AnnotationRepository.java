package com.example.projetspring.Repositories;

import com.example.projetspring.Models.Annotation;
import com.example.projetspring.Models.Tache;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AnnotationRepository extends JpaRepository<Annotation, Long> {

    /** Trouve l'annotation existante pour une tâche (0 ou 1) */
    Optional<Annotation> findByTache(Tache tache);

    /** Toutes les annotations d'un dataset (pour export + stats) */
    @Query("SELECT a FROM Annotation a WHERE a.tache.coupleTexte.dataset.id = :datasetId")
    List<Annotation> findByDatasetId(@Param("datasetId") Long datasetId);

    /** Nombre d'annotations complétées pour un dataset */
    @Query("SELECT COUNT(a) FROM Annotation a WHERE a.tache.coupleTexte.dataset.id = :datasetId")
    long countByDatasetId(@Param("datasetId") Long datasetId);

    /** Toutes les annotations d'un annotateur donné (pour stats globales) */
    @Query("SELECT a FROM Annotation a WHERE a.tache.annotateur.id = :annotateurId")
    List<Annotation> findByAnnotateurId(@Param("annotateurId") Long annotateurId);

    /** Annotations d'un annotateur pour un dataset spécifique */
    @Query("SELECT a FROM Annotation a WHERE a.tache.annotateur.id = :annotateurId AND a.tache.coupleTexte.dataset.id = :datasetId")
    List<Annotation> findByAnnotateurIdAndDatasetId(
            @Param("annotateurId") Long annotateurId,
            @Param("datasetId") Long datasetId);
    // Requête pour récupérer les annotations d'un dataset
    @Query("SELECT a FROM Annotation a WHERE a.tache.coupleTexte.dataset.id = :datasetId")
    List<Annotation> findByTacheCoupleTexteDatasetId(@Param("datasetId") Long datasetId);
}