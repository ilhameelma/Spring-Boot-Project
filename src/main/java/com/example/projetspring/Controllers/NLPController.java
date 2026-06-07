package com.example.projetspring.Controllers;

import com.example.projetspring.Models.Dataset;
import com.example.projetspring.Models.EntrainementNLP;
import com.example.projetspring.Repositories.DatasetRepository;
import com.example.projetspring.Services.NLPTrainingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@Controller
@RequestMapping("/admin/nlp")
@RequiredArgsConstructor
public class NLPController {

    private final NLPTrainingService nlpService;
    private final DatasetRepository datasetRepo;

    @GetMapping("/dataset/{id}")
    public String nlpPage(@PathVariable Long id, Model model) {
        Dataset dataset = datasetRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Dataset introuvable : " + id));
        model.addAttribute("dataset", dataset);
        model.addAttribute("historique", nlpService.getHistorique(id));
        return "admin/nlp/dashboard";
    }

    @GetMapping(value = "/dataset/{id}/train", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @ResponseBody
    public SseEmitter train(@PathVariable Long id) {
        System.out.println(">>> train() reçu id=" + id);  // ← à ajouter temporairement

        Dataset dataset = datasetRepo.findById(id).orElse(null);
        System.out.println(">>> dataset trouvé=" + dataset);

        if (dataset == null) {
            SseEmitter emitter = new SseEmitter(10_000L);
            try {
                emitter.send(SseEmitter.event().name("log")
                        .data("[ERROR] Dataset introuvable pour id=" + id));
                emitter.send(SseEmitter.event().name("status").data("ERREUR"));
                emitter.complete();
            } catch (Exception ignored) {}
            return emitter;
        }
        return nlpService.lancerEntrainement(id, dataset);
    }

    @GetMapping("/entrainement/{id}")
    public String detail(@PathVariable Long id, Model model) {
        EntrainementNLP e = nlpService.getEntrainement(id).orElseThrow();
        model.addAttribute("entrainement", e);
        model.addAttribute("dataset", e.getDataset());
        return "admin/nlp/detail";
    }

}