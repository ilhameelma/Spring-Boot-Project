package com.example.projetspring.Services;

import com.example.projetspring.Models.ClassePossible;
import com.example.projetspring.Models.CoupleTexte;
import com.example.projetspring.Models.Dataset;
import com.example.projetspring.Repositories.DatasetRepository;
import com.example.projetspring.Repositories.CoupleTexteRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class DatasetService {

    @Autowired
    private DatasetRepository datasetRepository;

    @Autowired
    private CoupleTexteRepository coupleTexteRepository;

    // ─── Lister tous les datasets ──────────────────────────────────────────────
    public List<Dataset> findAll() {
        return datasetRepository.findAll();
    }

    public Optional<Dataset> findById(Long id) {
        return datasetRepository.findById(id);
    }

    // ─── Créer un dataset avec import de fichier ───────────────────────────────
    public Dataset createDataset(String nom,
                                 String description,
                                 List<String> classes,
                                 MultipartFile file) throws Exception {

        Dataset dataset = new Dataset();
        dataset.setNomDataset(nom);
        dataset.setDescription(description);

        // Définir les classes possibles
        List<ClassePossible> classesPossibles = new ArrayList<>();
        for (String label : classes) {
            if (!label.isBlank()) {
                ClassePossible cp = new ClassePossible();
                cp.setLibelleClasse(label.trim());
                cp.setDataset(dataset);
                classesPossibles.add(cp);
            }
        }
        dataset.setClassesPossibles(classesPossibles);

        // Sauvegarder d'abord le dataset (pour avoir l'ID)
        Dataset saved = datasetRepository.save(dataset);

        // Parser et importer le fichier
        if (file != null && !file.isEmpty()) {
            String filename = file.getOriginalFilename();
            if (filename != null && filename.endsWith(".csv")) {
                importCsv(file, saved);
            } else if (filename != null && (filename.endsWith(".json"))) {
                importJson(file, saved);
            }
        }

        return saved;
    }

    // ─── Import CSV ────────────────────────────────────────────────────────────
    // Format attendu : texte1,texte2  (ou texte1 seul si pas de paire)
    private void importCsv(MultipartFile file, Dataset dataset) throws Exception {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (firstLine) { firstLine = false; continue; } // skip header
                if (line.isBlank()) continue;

                String[] parts = line.split(",", 2);
                CoupleTexte ct = new CoupleTexte();
                ct.setTexte1(parts[0].trim());
                ct.setTexte2(parts.length > 1 ? parts[1].trim() : null);
                ct.setDataset(dataset);
                coupleTexteRepository.save(ct);
            }
        }
    }

    // ─── Import JSON ───────────────────────────────────────────────────────────
    // Format attendu : [ {"texte1": "...", "texte2": "..."}, ... ]
    private void importJson(MultipartFile file, Dataset dataset) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        List<Map<String, String>> entries = mapper.readValue(
                file.getInputStream(),
                new TypeReference<List<Map<String, String>>>() {}
        );

        for (Map<String, String> entry : entries) {
            CoupleTexte ct = new CoupleTexte();
            ct.setTexte1(entry.getOrDefault("texte1", ""));
            ct.setTexte2(entry.getOrDefault("texte2", null));
            ct.setDataset(dataset);
            coupleTexteRepository.save(ct);
        }
    }

    // ─── Supprimer un dataset ─────────────────────────────────────────────────
    public void deleteById(Long id) {
        datasetRepository.deleteById(id);
    }
}
