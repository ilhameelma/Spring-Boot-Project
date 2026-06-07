// Services/NLPTrainingService.java
package com.example.projetspring.Services;

import com.example.projetspring.Models.*;
import com.example.projetspring.Repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.transaction.annotation.Transactional;
@Service
@RequiredArgsConstructor
public class NLPTrainingService {

    private final EntrainementNLPRepository entrainementRepo;
    private final DatasetRepository datasetRepo;
    private final AnnotationRepository annotationRepo;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    // Chemin vers les scripts Python (configurable)
    private static final String PYTHON_SCRIPTS_DIR = "src/main/resources/python";
    private static final String MODEL_DIR = "models";
    private static final String DATA_DIR = "data/exports";

    public SseEmitter lancerEntrainement(Long datasetId, Dataset dataset) {
        SseEmitter emitter = new SseEmitter(300_000L);

        // Charger les annotations ICI, dans le thread HTTP (avec session JPA ouverte)
        List<Annotation> annotations = annotationRepo.findByTacheCoupleTexteDatasetId(datasetId);

        executor.submit(() -> {
            EntrainementNLP entrainement = new EntrainementNLP();
            StringBuilder logs = new StringBuilder();

            try {
                entrainement.setDataset(dataset);
                entrainement.setDateEntrainement(LocalDateTime.now());
                entrainement.setStatut("EN_COURS");
                entrainement = entrainementRepo.save(entrainement);

                // Passer annotations directement à exportAnnotationsCSV
                String csvPath = exportAnnotationsCSV(datasetId, annotations);
                // ... reste identique
                sendEvent(emitter, "log", "[INFO] Export CSV généré : " + csvPath);

                // Construire la commande Python
                String pythonBin = System.getProperty("os.name").toLowerCase().contains("win") ? "python" : "python3";
                List<String> command = Arrays.asList(
                        pythonBin,
                        PYTHON_SCRIPTS_DIR + "/train.py",
                        "--data", csvPath,
                        "--model-dir", MODEL_DIR,
                        "--dataset-id", String.valueOf(datasetId)
                );

                ProcessBuilder pb = new ProcessBuilder(command);
                pb.redirectErrorStream(true);
                Process process = pb.start();

                // Lire les logs en temps réel
                String modelPath = null;
                Double accuracy = null, f1Score = null;
                String classesJson = null, confusionMatrixJson = null;

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        logs.append(line).append("\n");
                        sendEvent(emitter, "log", line);

                        // Parser les métriques
                        if (line.startsWith("[METRIC] accuracy=")) {
                            accuracy = Double.parseDouble(line.split("=")[1]);
                        } else if (line.startsWith("[METRIC] f1_score=")) {
                            f1Score = Double.parseDouble(line.split("=")[1]);
                        } else if (line.startsWith("[METRIC] classes=")) {
                            classesJson = line.substring("[METRIC] classes=".length());
                        } else if (line.startsWith("[METRIC] confusion_matrix=")) {
                            confusionMatrixJson = line.substring("[METRIC] confusion_matrix=".length());
                        } else if (line.contains("Modèle sauvegardé :")) {
                            modelPath = line.split(":")[1].trim();
                        }
                    }
                }

                int exitCode = process.waitFor();

                // Mettre à jour l'entrainement en BDD
                entrainement.setLogs(logs.toString());
                entrainement.setStatut(exitCode == 0 ? "TERMINE" : "ERREUR");
                entrainement.setAccuracy(accuracy);
                entrainement.setF1Score(f1Score);
                entrainement.setClassesJson(classesJson);
                entrainement.setConfusionMatrixJson(confusionMatrixJson);
                entrainement.setModelPath(modelPath);
                entrainementRepo.save(entrainement);

                sendEvent(emitter, "status", exitCode == 0 ? "TERMINE" : "ERREUR");
                sendEvent(emitter, "id", String.valueOf(entrainement.getId()));
                emitter.complete();

            } catch (Exception e) {
                logs.append("[ERROR] ").append(e.getMessage());
                entrainement.setLogs(logs.toString());
                entrainement.setStatut("ERREUR");
                try { entrainementRepo.save(entrainement); } catch (Exception ignored) {}
                try {
                    sendEvent(emitter, "log", "[ERROR] " + e.getMessage());
                    sendEvent(emitter, "status", "ERREUR");
                    emitter.complete();
                } catch (Exception ignored) {}
            }
        });

        return emitter;
    }

    private String exportAnnotationsCSV(Long datasetId, List<Annotation> annotations) throws IOException {
        Files.createDirectories(Paths.get(DATA_DIR));
        String csvPath = DATA_DIR + "/dataset_" + datasetId + "_annotations.csv";

        try (PrintWriter writer = new PrintWriter(new FileWriter(csvPath))) {
            writer.println("texte1,texte2,annotateur,classe");
            for (Annotation a : annotations) {
                String t1 = escapeCsv(a.getTache().getCoupleTexte().getTexte1());
                String t2 = escapeCsv(a.getTache().getCoupleTexte().getTexte2());
                String ann = a.getTache().getAnnotateur().getLogin();
                String cls = a.getClasseChoisie();
                writer.println(t1 + "," + t2 + "," + ann + "," + escapeCsv(cls));
            }
        }
        return csvPath;
    }


    private String escapeCsv(String val) {
        if (val == null) return "\"\"";
        return "\"" + val.replace("\"", "\"\"") + "\"";
    }

    private void sendEvent(SseEmitter emitter, String type, String data) throws IOException {
        emitter.send(SseEmitter.event().name(type).data(data));
    }

    public List<EntrainementNLP> getHistorique(Long datasetId) {
        return entrainementRepo.findByDatasetIdOrderByDateEntrainementDesc(datasetId);
    }

    public Optional<EntrainementNLP> getEntrainement(Long id) {
        return entrainementRepo.findById(id);
    }
}