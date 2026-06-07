package com.example.projetspring.Controllers;

import com.example.projetspring.Services.StatistiquesService;
import com.example.projetspring.Services.StatistiquesService.DatasetStats;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/statistiques")
public class StatistiquesController {

    @Autowired
    private StatistiquesService statistiquesService;

    // ─── Dashboard stats global ───────────────────────────────────────────────
    @GetMapping
    public String dashboardStats(Model model) {
        List<DatasetStats> statsGlobales = statistiquesService.calculerStatsGlobales();
        model.addAttribute("statsGlobales", statsGlobales);

        long totalAnnotations = statsGlobales.stream().mapToLong(d -> d.nbAnnotations).sum();
        long totalTaches      = statsGlobales.stream().mapToLong(d -> d.nbTaches).sum();

        // ← NOUVEAU : calcul des spammeurs en Java, pas en SpEL
        List<StatistiquesService.AnnotateurStats> spammeurs = statsGlobales.stream()
                .flatMap(d -> d.statsAnnotateurs.stream())
                .filter(a -> a.estSpammeur)
                .collect(java.util.stream.Collectors.toList());

        long totalSpammeurs = spammeurs.stream()
                .map(a -> a.id)
                .distinct()
                .count();

        model.addAttribute("totalAnnotations", totalAnnotations);
        model.addAttribute("totalTaches", totalTaches);
        model.addAttribute("totalDatasets", statsGlobales.size());
        model.addAttribute("totalSpammeurs", totalSpammeurs);
        model.addAttribute("spammeurs", spammeurs);   // ← NOUVEAU

        return "admin/statistiques/dashboard";
    }

    // ─── Détail stats d'un dataset ────────────────────────────────────────────
    @GetMapping("/dataset/{id}")
    public String statsDataset(@PathVariable Long id, Model model) {
        DatasetStats stats = statistiquesService.calculerStatsDataset(id);
        model.addAttribute("stats", stats);
        model.addAttribute("kappaInterpretation",
                StatistiquesService.interpreterKappa(stats.fleissKappa));
        return "admin/statistiques/dataset";
    }

    // ─── Stats d'un annotateur spécifique ─────────────────────────────────────
    @GetMapping("/annotateur/{id}")
    public String statsAnnotateur(@PathVariable Long id, Model model) {
        Map<String, Object> stats = statistiquesService.calculerStatsAnnotateurGlobal(id);
        model.addAttribute("stats", stats);
        return "admin/statistiques/annotateur";
    }
}