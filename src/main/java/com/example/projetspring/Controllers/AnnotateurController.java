package com.example.projetspring.Controllers;

import com.example.projetspring.Models.*;
import com.example.projetspring.Repositories.AnnotationRepository;
import com.example.projetspring.Repositories.AnnotateurRepository;
import com.example.projetspring.Services.TacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/annotateur")
public class AnnotateurController {

    @Autowired
    private AnnotateurRepository annotateurRepository;

    @Autowired
    private TacheService tacheService;

    @Autowired
    private AnnotationRepository annotationRepository;

    // ─── Helper : récupère l'annotateur connecté ──────────────────────────────
    private Optional<Annotateur> getAnnotateurConnecte(Authentication auth) {
        // L'annotateur est un Utilisateur avec le login = auth.getName()
        // On cherche dans les annotateurs
        return annotateurRepository.findAll().stream()
                .filter(a -> a.getLogin().equals(auth.getName()))
                .findFirst();
    }

    // ─── Dashboard annotateur ─────────────────────────────────────────────────
    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        model.addAttribute("username", authentication.getName());

        Optional<Annotateur> optAnnotateur = getAnnotateurConnecte(authentication);
        if (optAnnotateur.isEmpty()) {
            model.addAttribute("taches", List.of());
            model.addAttribute("progression", new HashMap<>());
            return "annotateur/dashboard";
        }

        Annotateur annotateur = optAnnotateur.get();
        List<Tache> taches = tacheService.findTachesParAnnotateur(annotateur);

        // Grouper les tâches par dataset
        Map<Dataset, List<Tache>> tachesParDataset = taches.stream()
                .collect(Collectors.groupingBy(t -> t.getCoupleTexte().getDataset()));

        // Calculer la progression par dataset
        Map<Long, long[]> progressionParDataset = new HashMap<>();
        for (Map.Entry<Dataset, List<Tache>> entry : tachesParDataset.entrySet()) {
            Dataset dataset = entry.getKey();
            List<Tache> tachesDataset = entry.getValue();
            long total = tachesDataset.size();
            long faites = tachesDataset.stream()
                    .filter(t -> annotationRepository.findByTache(t).isPresent())
                    .count();
            progressionParDataset.put(dataset.getId(), new long[]{faites, total});
        }

        model.addAttribute("tachesParDataset", tachesParDataset);
        model.addAttribute("progressionParDataset", progressionParDataset);
        model.addAttribute("totalTaches", taches.size());
        model.addAttribute("totalAnnotees", taches.stream()
                .filter(t -> annotationRepository.findByTache(t).isPresent())
                .count());

        return "annotateur/dashboard";
    }

    // ─── Interface d'annotation pour un dataset ───────────────────────────────
    @GetMapping("/tache/{tacheId}")
    public String annoterTache(@PathVariable Long tacheId,
                               @RequestParam(value = "index", defaultValue = "0") int index,
                               Authentication authentication,
                               Model model) {

        Optional<Annotateur> optAnnotateur = getAnnotateurConnecte(authentication);
        if (optAnnotateur.isEmpty()) return "redirect:/annotateur/dashboard";

        Annotateur annotateur = optAnnotateur.get();
        Optional<Tache> optTache = tacheService.findById(tacheId);
        if (optTache.isEmpty()) return "redirect:/annotateur/dashboard";

        Tache tacheCible = optTache.get();
        // Sécurité : vérifier que la tâche appartient à cet annotateur
        if (!tacheCible.getAnnotateur().getId().equals(annotateur.getId())) {
            return "redirect:/annotateur/dashboard";
        }

        // Récupérer toutes les tâches de ce dataset pour cet annotateur
        Dataset dataset = tacheCible.getCoupleTexte().getDataset();
        List<Tache> tachesDataset = tacheService.findTachesParAnnotateur(annotateur)
                .stream()
                .filter(t -> t.getCoupleTexte().getDataset().getId().equals(dataset.getId()))
                .collect(Collectors.toList());

        if (tachesDataset.isEmpty()) return "redirect:/annotateur/dashboard";

        // Garantir que l'index est valide
        int idx = Math.max(0, Math.min(index, tachesDataset.size() - 1));
        Tache tacheCourante = tachesDataset.get(idx);
        CoupleTexte couple = tacheCourante.getCoupleTexte();

        // Annotation existante pour pré-remplissage
        Optional<Annotation> annotationExistante = annotationRepository.findByTache(tacheCourante);
        String classeSelectionnee = annotationExistante.map(Annotation::getClasseChoisie).orElse(null);

        // Progression
        long annoteesDone = tachesDataset.stream()
                .filter(t -> annotationRepository.findByTache(t).isPresent())
                .count();
        double progression = tachesDataset.isEmpty() ? 0
                : (annoteesDone * 100.0) / tachesDataset.size();

        model.addAttribute("tache", tacheCourante);
        model.addAttribute("dataset", dataset);
        model.addAttribute("currentCouple", couple);
        model.addAttribute("indexActuel", idx);
        model.addAttribute("totalTextes", tachesDataset.size());
        model.addAttribute("annotationsCount", annoteesDone);
        model.addAttribute("progression", String.format("%.0f", progression));
        model.addAttribute("classeSelectionnee", classeSelectionnee);
        model.addAttribute("tachesDataset", tachesDataset);

        return "annotateur/annotation";
    }

    // ─── Sauvegarder une annotation ───────────────────────────────────────────
    @PostMapping("/tache/{tacheId}/save")
    public String saveAnnotation(@PathVariable Long tacheId,
                                 @RequestParam("classe") String classe,
                                 @RequestParam(value = "index", defaultValue = "0") int index,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {

        Optional<Annotateur> optAnnotateur = getAnnotateurConnecte(authentication);
        if (optAnnotateur.isEmpty()) return "redirect:/annotateur/dashboard";

        Optional<Tache> optTache = tacheService.findById(tacheId);
        if (optTache.isEmpty()) return "redirect:/annotateur/dashboard";

        Tache tache = optTache.get();

        if (!tache.getAnnotateur().getId().equals(optAnnotateur.get().getId())) {
            return "redirect:/annotateur/dashboard";
        }

        if (classe == null || classe.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Veuillez sélectionner une classe.");
            return "redirect:/annotateur/tache/" + tacheId + "?index=" + index;
        }

        // Créer ou mettre à jour l'annotation
        Annotation annotation = annotationRepository.findByTache(tache)
                .orElse(new Annotation());
        annotation.setClasseChoisie(classe);
        annotation.setTache(tache);
        annotationRepository.save(annotation);

        // Passer au texte suivant automatiquement
        int nextIndex = index + 1;

        // Vérifier s'il reste des tâches dans ce dataset
        Dataset dataset = tache.getCoupleTexte().getDataset();
        List<Tache> tachesDataset = tacheService.findTachesParAnnotateur(optAnnotateur.get())
                .stream()
                .filter(t -> t.getCoupleTexte().getDataset().getId().equals(dataset.getId()))
                .collect(Collectors.toList());

        if (nextIndex >= tachesDataset.size()) {
            // Dataset terminé !
            redirectAttributes.addFlashAttribute("success",
                    "🎉 Félicitations ! Vous avez terminé toutes les annotations de ce dataset.");
            return "redirect:/annotateur/dashboard";
        }

        Tache prochaineTache = tachesDataset.get(nextIndex);
        return "redirect:/annotateur/tache/" + prochaineTache.getId()
                + "?index=" + nextIndex + "&saved=true";
    }
}