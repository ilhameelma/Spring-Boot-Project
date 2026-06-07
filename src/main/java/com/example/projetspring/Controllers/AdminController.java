package com.example.projetspring.Controllers;

import com.example.projetspring.Models.Annotateur;
import com.example.projetspring.Models.Annotation;
import com.example.projetspring.Models.Dataset;
import com.example.projetspring.Models.Tache;
import com.example.projetspring.Repositories.AnnotationRepository;
import com.example.projetspring.Repositories.TacheRepository;
import com.example.projetspring.Services.AnnotateurService;
import com.example.projetspring.Services.DatasetService;
import com.example.projetspring.Services.TacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;
import java.util.stream.Collectors;
import java.time.LocalDate;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.ArrayList;

@Controller
@RequestMapping("/admin")
public class AdminController {

    @Autowired
    private DatasetService datasetService;

    @Autowired
    private AnnotateurService annotateurService;

    @Autowired
    private TacheService tacheService;

    @Autowired
    private TacheRepository tacheRepository;

    @Autowired
    private AnnotationRepository annotationRepository;

    // ─── Dashboard admin ──────────────────────────────────────────────────────
    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        model.addAttribute("username", authentication.getName());
        model.addAttribute("totalDatasets", datasetService.findAll().size());
        model.addAttribute("totalAnnotateurs", annotateurService.findAll().size());
        model.addAttribute("totalTaches", tacheRepository.count());
        model.addAttribute("totalAnnotations", annotationRepository.count());
        return "admin/dashboard";
    }

    // ─── Liste des datasets ───────────────────────────────────────────────────
    @GetMapping("/datasets")
    public String listDatasets(Model model) {
        model.addAttribute("datasets", datasetService.findAll());
        return "admin/datasets/list";
    }

    // ─── Formulaire de création ───────────────────────────────────────────────
    @GetMapping("/datasets/new")
    public String newDatasetForm() {
        return "admin/datasets/form";
    }

    // ─── Traitement de la création ────────────────────────────────────────────
    @PostMapping("/datasets/new")
    public String createDataset(
            @RequestParam("nom") String nom,
            @RequestParam("description") String description,
            @RequestParam("classes") String classesRaw,
            @RequestParam("file") MultipartFile file,
            RedirectAttributes redirectAttributes) {

        try {
            List<String> classes = Arrays.stream(classesRaw.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());

            if (classes.isEmpty()) {
                redirectAttributes.addFlashAttribute("error", "Veuillez définir au moins une classe.");
                return "redirect:/admin/datasets/new";
            }

            datasetService.createDataset(nom, description, classes, file);
            redirectAttributes.addFlashAttribute("success", "Dataset \"" + nom + "\" créé avec succès !");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Erreur : " + e.getMessage());
            return "redirect:/admin/datasets/new";
        }

        return "redirect:/admin/datasets";
    }

    // ─── Détail d'un dataset ──────────────────────────────────────────────────
    @GetMapping("/datasets/{id}")
    public String viewDataset(@PathVariable Long id, Model model) {
        Optional<Dataset> dataset = datasetService.findById(id);
        if (dataset.isEmpty()) return "redirect:/admin/datasets";

        List<Tache> taches = tacheRepository.findByDatasetId(id);
        long annotationsFaites = annotationRepository.countByDatasetId(id);

        // Map<id, [prenom, nom, login, nbTaches]> — groupé par ID pour éviter les doublons
        Map<Long, String[]> tachesParAnnotateur = new LinkedHashMap<>();
        for (Tache t : taches) {
            Annotateur a = t.getAnnotateur();
            tachesParAnnotateur.computeIfAbsent(a.getId(), k ->
                    new String[]{ a.getPrenom(), a.getNom(), a.getLogin(), "0" }
            );
            String[] data = tachesParAnnotateur.get(a.getId());
            data[3] = String.valueOf(Integer.parseInt(data[3]) + 1);
        }

        model.addAttribute("dataset", dataset.get());
        model.addAttribute("taches", taches);
        model.addAttribute("tachesParAnnotateur", tachesParAnnotateur);
        model.addAttribute("annotationsFaites", annotationsFaites);
        model.addAttribute("totalTaches", taches.size());
        return "admin/datasets/detail";
    }

    // ─── Suppression d'un dataset ─────────────────────────────────────────────
    @PostMapping("/datasets/{id}/delete")
    public String deleteDataset(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            datasetService.deleteById(id);
            redirectAttributes.addFlashAttribute("success", "Dataset supprimé.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Erreur lors de la suppression.");
        }
        return "redirect:/admin/datasets";
    }

    // ─── ÉTAPE 4 : Formulaire d'assignation ──────────────────────────────────
    @GetMapping("/datasets/{id}/assign")
    public String assignForm(@PathVariable Long id, Model model) {
        Optional<Dataset> dataset = datasetService.findById(id);
        if (dataset.isEmpty()) return "redirect:/admin/datasets";

        List<Annotateur> annotateurs = annotateurService.findAll();

        // Annotateurs déjà assignés à ce dataset
        List<Tache> tachesExistantes = tacheRepository.findByDatasetId(id);
        List<Long> dejassignes = tachesExistantes.stream()
                .map(t -> t.getAnnotateur().getId())
                .distinct()
                .collect(Collectors.toList());

        model.addAttribute("dataset", dataset.get());
        model.addAttribute("annotateurs", annotateurs);
        model.addAttribute("dejassignes", dejassignes);
        return "admin/datasets/assign";
    }

    // ─── ÉTAPE 4 : Traitement de l'assignation ────────────────────────────────
    @PostMapping("/datasets/{id}/assign")
    public String processAssign(
            @PathVariable Long id,
            @RequestParam(value = "annotateurIds", required = false) List<Long> annotateurIds,
            @RequestParam(value = "dateLimit", required = false) String dateLimitStr,
            RedirectAttributes redirectAttributes) {

        if (annotateurIds == null || annotateurIds.size() < 3) {
            redirectAttributes.addFlashAttribute("error",
                    "Veuillez sélectionner au moins 3 annotateurs (règle : ≥ 3 annotateurs par texte).");
            return "redirect:/admin/datasets/" + id + "/assign";
        }

        try {
            LocalDate dateLimit = (dateLimitStr != null && !dateLimitStr.isBlank())
                    ? LocalDate.parse(dateLimitStr)
                    : LocalDate.now().plusDays(30);

            tacheService.assignerAnnotateurs(id, annotateurIds, dateLimit);

            int nbTextes = datasetService.findById(id)
                    .map(d -> d.getCouplesTextes().size()).orElse(0);

            redirectAttributes.addFlashAttribute("success",
                    "✓ Assignation réussie ! " + nbTextes + " textes × 3 annotateurs = "
                            + (nbTextes * 3) + " tâches créées.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }

        return "redirect:/admin/datasets/" + id;
    }

    // ─── Gestion des annotateurs ──────────────────────────────────────────────
    @GetMapping("/annotateurs")
    public String listAnnotateurs(Model model) {
        model.addAttribute("annotateurs", annotateurService.findAll());
        return "admin/annotateurs/list";
    }

    @GetMapping("/annotateurs/new")
    public String newAnnotateurForm() {
        return "admin/annotateurs/form";
    }

    @PostMapping("/annotateurs/new")
    public String createAnnotateur(
            @RequestParam("nom") String nom,
            @RequestParam("prenom") String prenom,
            @RequestParam("login") String login,
            @RequestParam("password") String password,
            RedirectAttributes redirectAttributes) {
        try {
            annotateurService.creerAnnotateur(nom, prenom, login, password);
            redirectAttributes.addFlashAttribute("success",
                    "Annotateur " + prenom + " " + nom + " créé avec succès.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }
        return "redirect:/admin/annotateurs";
    }

    @PostMapping("/annotateurs/{id}/delete")
    public String deleteAnnotateur(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            annotateurService.deleteById(id);
            redirectAttributes.addFlashAttribute("success", "Annotateur supprimé.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Erreur lors de la suppression.");
        }
        return "redirect:/admin/annotateurs";
    }
    // ─── EXPORT des annotations d'un dataset ─────────────────────────────────────
// À ajouter dans AdminController.java
// Imports nécessaires :
// import org.springframework.http.HttpHeaders;
// import org.springframework.http.MediaType;
// import org.springframework.http.ResponseEntity;
// import com.fasterxml.jackson.databind.ObjectMapper;
// import java.nio.charset.StandardCharsets;

    @GetMapping("/datasets/{id}/export")
    public ResponseEntity<byte[]> exportAnnotations(
            @PathVariable Long id,
            @RequestParam(value = "format", defaultValue = "csv") String format) {

        Optional<Dataset> optDataset = datasetService.findById(id);
        if (optDataset.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Dataset dataset = optDataset.get();
        List<Annotation> annotations = annotationRepository.findByDatasetId(id);

        try {
            if ("json".equalsIgnoreCase(format)) {
                // ── Export JSON ──────────────────────────────────────────────────
                List<Map<String, Object>> rows = new ArrayList<>();
                for (Annotation a : annotations) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("texte1", a.getTache().getCoupleTexte().getTexte1());
                    row.put("texte2", a.getTache().getCoupleTexte().getTexte2());
                    row.put("annotateur", a.getTache().getAnnotateur().getLogin());
                    row.put("classe", a.getClasseChoisie());
                    rows.add(row);
                }
                ObjectMapper mapper = new ObjectMapper();
                byte[] jsonBytes = mapper.writerWithDefaultPrettyPrinter()
                        .writeValueAsBytes(rows);

                return ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=\"" + dataset.getNomDataset() + "_annotations.json\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(jsonBytes);

            } else {
                // ── Export CSV (défaut) ──────────────────────────────────────────
                StringBuilder csv = new StringBuilder();
                csv.append("texte1,texte2,annotateur,classe\n");

                for (Annotation a : annotations) {
                    String t1 = escapeCsv(a.getTache().getCoupleTexte().getTexte1());
                    String t2 = escapeCsv(
                            a.getTache().getCoupleTexte().getTexte2() != null
                                    ? a.getTache().getCoupleTexte().getTexte2() : "");
                    String annot = escapeCsv(a.getTache().getAnnotateur().getLogin());
                    String classe = escapeCsv(a.getClasseChoisie());
                    csv.append(t1).append(",")
                            .append(t2).append(",")
                            .append(annot).append(",")
                            .append(classe).append("\n");
                }

                byte[] csvBytes = csv.toString().getBytes(StandardCharsets.UTF_8);
                // BOM UTF-8 pour Excel
                byte[] bom = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
                byte[] result = new byte[bom.length + csvBytes.length];
                System.arraycopy(bom, 0, result, 0, bom.length);
                System.arraycopy(csvBytes, 0, result, bom.length, csvBytes.length);

                return ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=\"" + dataset.getNomDataset() + "_annotations.csv\"")
                        .contentType(new MediaType("text", "csv",
                                java.util.Map.of("charset", "UTF-8")))
                        .body(result);
            }

        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /** Échappe une valeur pour le format CSV (guillemets si virgule ou guillemet présent) */
    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}