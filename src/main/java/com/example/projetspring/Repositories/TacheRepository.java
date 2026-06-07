package com.example.projetspring.Repositories;

import com.example.projetspring.Models.Annotateur;
import com.example.projetspring.Models.CoupleTexte;
import com.example.projetspring.Models.Dataset;
import com.example.projetspring.Models.Tache;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TacheRepository extends JpaRepository<Tache, Long> {

    /** Tâches d'un annotateur triées par nom de dataset */
    List<Tache> findByAnnotateurOrderByCoupleTexteDatasetNomDataset(Annotateur annotateur);

    /** Vérifie si une tâche existe déjà pour ce couple + annotateur */
    boolean existsByCoupleTexteAndAnnotateur(CoupleTexte coupleTexte, Annotateur annotateur);

    /** Nombre d'annotations pour une tâche */
    @Query("SELECT COUNT(a) FROM Annotation a WHERE a.tache.id = :tacheId")
    long countAnnotationsByTacheId(@Param("tacheId") Long tacheId);

    /** Supprime les tâches de ce dataset pour les annotateurs donnés (re-assignation) */
    @Modifying
    @Query("DELETE FROM Tache t WHERE t.annotateur IN :annotateurs AND t.coupleTexte.dataset = :dataset")
    void deleteByAnnotateurInAndCoupleTexteDataset(
            @Param("annotateurs") List<Annotateur> annotateurs,
            @Param("dataset") Dataset dataset);

    /** Toutes les tâches d'un dataset (pour les stats admin) */
    @Query("SELECT t FROM Tache t WHERE t.coupleTexte.dataset.id = :datasetId")
    List<Tache> findByDatasetId(@Param("datasetId") Long datasetId);

    /** Tâches d'un annotateur pour un dataset spécifique */
    @Query("SELECT t FROM Tache t WHERE t.annotateur = :annotateur AND t.coupleTexte.dataset.id = :datasetId")
    List<Tache> findByAnnotateurAndDatasetId(
            @Param("annotateur") Annotateur annotateur,
            @Param("datasetId") Long datasetId);
}