package com.example.projetspring.Services;

import com.example.projetspring.Models.*;
import com.example.projetspring.Repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class TacheService {

    @Autowired
    private TacheRepository tacheRepository;

    @Autowired
    private AnnotateurRepository annotateurRepository;

    @Autowired
    private DatasetRepository datasetRepository;

    /**
     * Assigne les annotateurs sélectionnés à un dataset et distribue
     * aléatoirement les CoupleTexte entre eux.
     * Règle : chaque texte est assigné à au moins MIN_ANNOTATEURS_PAR_TEXTE annotateurs.
     *
     * @param datasetId       ID du dataset
     * @param annotateurIds   liste des IDs d'annotateurs sélectionnés
     * @param dateLimit       date limite pour les tâches
     */
    @Transactional
    public void assignerAnnotateurs(Long datasetId,
                                    List<Long> annotateurIds,
                                    LocalDate dateLimit) {

        final int MIN_ANNOTATEURS_PAR_TEXTE = 3;

        Dataset dataset = datasetRepository.findById(datasetId)
                .orElseThrow(() -> new RuntimeException("Dataset introuvable : " + datasetId));

        List<CoupleTexte> textes = dataset.getCouplesTextes();
        if (textes == null || textes.isEmpty()) {
            throw new RuntimeException("Ce dataset ne contient aucun texte.");
        }

        if (annotateurIds == null || annotateurIds.size() < MIN_ANNOTATEURS_PAR_TEXTE) {
            throw new RuntimeException(
                    "Veuillez sélectionner au moins " + MIN_ANNOTATEURS_PAR_TEXTE + " annotateurs.");
        }

        List<Annotateur> annotateurs = annotateurRepository.findAllById(annotateurIds);
        if (annotateurs.size() < MIN_ANNOTATEURS_PAR_TEXTE) {
            throw new RuntimeException(
                    "Impossible de trouver " + MIN_ANNOTATEURS_PAR_TEXTE + " annotateurs valides.");
        }

        // Supprimer les tâches existantes pour ce dataset (re-assignation propre)
        tacheRepository.deleteByAnnotateurInAndCoupleTexteDataset(annotateurs, dataset);

        int nbAnnotateurs = annotateurs.size();
        Random random = new Random();

        for (CoupleTexte couple : textes) {
            // Choisir MIN_ANNOTATEURS_PAR_TEXTE annotateurs distincts aléatoirement
            List<Annotateur> copie = new ArrayList<>(annotateurs);
            Collections.shuffle(copie, random);
            List<Annotateur> choisis = copie.subList(0, Math.min(MIN_ANNOTATEURS_PAR_TEXTE, nbAnnotateurs));

            for (Annotateur annotateur : choisis) {
                // Éviter les doublons si re-assignation
                boolean existe = tacheRepository.existsByCoupleTexteAndAnnotateur(couple, annotateur);
                if (!existe) {
                    Tache tache = new Tache();
                    tache.setCoupleTexte(couple);
                    tache.setAnnotateur(annotateur);
                    tache.setDateLimit(dateLimit);
                    tache.setTaille(1);
                    tacheRepository.save(tache);
                }
            }
        }
    }

    /**
     * Récupère toutes les tâches d'un annotateur, avec leur dataset.
     */
    public List<Tache> findTachesParAnnotateur(Annotateur annotateur) {
        return tacheRepository.findByAnnotateurOrderByCoupleTexteDatasetNomDataset(annotateur);
    }

    /**
     * Récupère une tâche par ID.
     */
    public Optional<Tache> findById(Long id) {
        return tacheRepository.findById(id);
    }

    /**
     * Compte les annotations faites pour une tâche donnée.
     */
    public long countAnnotationsPourTache(Long tacheId) {
        return tacheRepository.countAnnotationsByTacheId(tacheId);
    }
}