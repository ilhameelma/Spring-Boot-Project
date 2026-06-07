package com.example.projetspring.Services;

import com.example.projetspring.Models.*;
import com.example.projetspring.Repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class StatistiquesService {

    @Autowired
    private DatasetRepository datasetRepository;

    @Autowired
    private AnnotateurRepository annotateurRepository;

    @Autowired
    private TacheRepository tacheRepository;

    @Autowired
    private AnnotationRepository annotationRepository;

    // ─── DTO interne : stats par annotateur ──────────────────────────────────
    public static class AnnotateurStats {
        public Long id;
        public String nom;
        public String prenom;
        public String login;
        public int totalTaches;
        public int totalAnnotees;
        public double tauxCompletion;       // %
        public double tauxAccord;           // accord avec majorité (%)
        public double kappaCohen;           // kappa moyen avec tous les autres
        public boolean estSpammeur;
        public String raisonSpam;
        public Map<String, Integer> distributionClasses = new LinkedHashMap<>();
        public double entropyScore;         // entropie de la distribution (spammeur si proche de max)
    }

    // ─── DTO interne : stats globales d'un dataset ───────────────────────────
    public static class DatasetStats {
        public Long id;
        public String nom;
        public int nbTextes;
        public int nbAnnotateurs;
        public int nbTaches;
        public long nbAnnotations;
        public double tauxGlobal;
        public double fleissKappa;
        public Map<String, Long> distributionGlobale = new LinkedHashMap<>();
        public List<AnnotateurStats> statsAnnotateurs = new ArrayList<>();
    }

    // =========================================================================
    //  MÉTHODE PRINCIPALE : calcule toutes les stats d'un dataset
    // =========================================================================
    public DatasetStats calculerStatsDataset(Long datasetId) {
        Dataset dataset = datasetRepository.findById(datasetId)
                .orElseThrow(() -> new RuntimeException("Dataset introuvable"));

        DatasetStats ds = new DatasetStats();
        ds.id = dataset.getId();
        ds.nom = dataset.getNomDataset();
        ds.nbTextes = dataset.getCouplesTextes().size();

        List<Tache> toutesLesTaches = tacheRepository.findByDatasetId(datasetId);
        List<Annotation> toutesLesAnnotations = annotationRepository.findByDatasetId(datasetId);

        ds.nbTaches = toutesLesTaches.size();
        ds.nbAnnotations = toutesLesAnnotations.size();
        ds.tauxGlobal = ds.nbTaches > 0
                ? (ds.nbAnnotations * 100.0 / ds.nbTaches)
                : 0.0;

        // Distribution globale des classes
        for (Annotation a : toutesLesAnnotations) {
            ds.distributionGlobale.merge(a.getClasseChoisie(), 1L, Long::sum);
        }

        // Récupérer annotateurs distincts
        Map<Long, Annotateur> annotateursMap = toutesLesTaches.stream()
                .collect(Collectors.toMap(
                        t -> t.getAnnotateur().getId(),
                        Tache::getAnnotateur,
                        (a, b) -> a   // garder le premier en cas de doublon
                ));
        ds.nbAnnotateurs = annotateursMap.size();

        // Stats par annotateur
        for (Annotateur annotateur : annotateursMap.values()) {
            AnnotateurStats as = calculerStatsAnnotateur(annotateur, dataset, toutesLesTaches, toutesLesAnnotations);
            ds.statsAnnotateurs.add(as);
        }
        ds.statsAnnotateurs.sort(Comparator.comparing(a -> a.nom));

        // Fleiss' Kappa global
        ds.fleissKappa = calculerFleissKappa(dataset, toutesLesAnnotations);

        // Cohen's Kappa entre paires
        calculerKappaPaires(ds.statsAnnotateurs, dataset, toutesLesAnnotations);

        // Détection spammeurs
        detecterSpammeurs(ds.statsAnnotateurs, ds.distributionGlobale);

        return ds;
    }

    // =========================================================================
    //  Stats individuelles d'un annotateur sur un dataset
    // =========================================================================
    private AnnotateurStats calculerStatsAnnotateur(
            Annotateur annotateur,
            Dataset dataset,
            List<Tache> toutesLesTaches,
            List<Annotation> toutesLesAnnotations) {

        AnnotateurStats as = new AnnotateurStats();
        as.id = annotateur.getId();
        as.nom = annotateur.getNom();
        as.prenom = annotateur.getPrenom();
        as.login = annotateur.getLogin();

        // Tâches et annotations de cet annotateur
        List<Tache> sesTaches = toutesLesTaches.stream()
                .filter(t -> t.getAnnotateur().getId().equals(annotateur.getId()))
                .collect(Collectors.toList());

        Set<Long> sesTacheIds = sesTaches.stream().map(Tache::getId).collect(Collectors.toSet());

        List<Annotation> sesAnnotations = toutesLesAnnotations.stream()
                .filter(a -> sesTacheIds.contains(a.getTache().getId()))
                .collect(Collectors.toList());

        as.totalTaches = sesTaches.size();
        as.totalAnnotees = sesAnnotations.size();
        as.tauxCompletion = as.totalTaches > 0
                ? (as.totalAnnotees * 100.0 / as.totalTaches)
                : 0.0;

        // Distribution de ses classes
        for (Annotation a : sesAnnotations) {
            as.distributionClasses.merge(a.getClasseChoisie(), 1, Integer::sum);
        }

        // Entropie de la distribution (pour détecter l'uniformité = spam aléatoire)
        as.entropyScore = calculerEntropie(as.distributionClasses, as.totalAnnotees);

        // Taux d'accord avec la majorité
        as.tauxAccord = calculerTauxAccordMajorite(annotateur, dataset, toutesLesAnnotations);

        return as;
    }

    // =========================================================================
    //  Taux d'accord avec le vote majoritaire
    // =========================================================================
    private double calculerTauxAccordMajorite(
            Annotateur annotateur,
            Dataset dataset,
            List<Annotation> toutesLesAnnotations) {

        // Grouper les annotations par coupleTexte
        Map<Long, List<Annotation>> parCouple = toutesLesAnnotations.stream()
                .collect(Collectors.groupingBy(a -> a.getTache().getCoupleTexte().getId()));

        int total = 0;
        int accord = 0;

        for (Map.Entry<Long, List<Annotation>> entry : parCouple.entrySet()) {
            List<Annotation> annotationsCouple = entry.getValue();

            // Annotation de CET annotateur sur ce texte
            Optional<Annotation> sienne = annotationsCouple.stream()
                    .filter(a -> a.getTache().getAnnotateur().getId().equals(annotateur.getId()))
                    .findFirst();

            if (sienne.isEmpty()) continue;

            // Vote majoritaire (parmi tous les annotateurs)
            Map<String, Long> votes = annotationsCouple.stream()
                    .collect(Collectors.groupingBy(Annotation::getClasseChoisie, Collectors.counting()));

            String majoritaire = votes.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse("");

            total++;
            if (sienne.get().getClasseChoisie().equals(majoritaire)) {
                accord++;
            }
        }

        return total > 0 ? (accord * 100.0 / total) : 0.0;
    }

    // =========================================================================
    //  Fleiss' Kappa (multi-annotateurs)
    //  κ = (P̄ - P̄e) / (1 - P̄e)
    // =========================================================================
    private double calculerFleissKappa(Dataset dataset, List<Annotation> annotations) {
        if (annotations.isEmpty()) return 0.0;

        // Classes possibles
        List<String> classes = dataset.getClassesPossibles().stream()
                .map(ClassePossible::getLibelleClasse)
                .collect(Collectors.toList());

        if (classes.isEmpty()) return 0.0;

        // Grouper par coupleTexte
        Map<Long, List<Annotation>> parCouple = annotations.stream()
                .collect(Collectors.groupingBy(a -> a.getTache().getCoupleTexte().getId()));

        // Filtrer uniquement les couples avec au moins 2 annotations
        List<Map.Entry<Long, List<Annotation>>> couples = parCouple.entrySet().stream()
                .filter(e -> e.getValue().size() >= 2)
                .collect(Collectors.toList());

        if (couples.isEmpty()) return 0.0;

        int N = couples.size(); // nombre de sujets (textes)

        // Nombre d'annotateurs par texte (n_i) - on prend le mode
        // Pour simplifier, on prend le min comme référence (cas non-uniforme toléré)
        int n = couples.stream()
                .mapToInt(e -> e.getValue().size())
                .min().orElse(2);

        // P̄ = (1 / Nn(n-1)) * Σ_i Σ_j n_ij(n_ij - 1)
        double sumPi = 0.0;
        Map<String, Double> pjMap = new LinkedHashMap<>();
        long totalRatings = 0;

        // Compter p_j (proportion de chaque classe)
        Map<String, Long> totalParClasse = new LinkedHashMap<>();
        for (Map.Entry<Long, List<Annotation>> entry : couples) {
            for (Annotation a : entry.getValue()) {
                totalParClasse.merge(a.getClasseChoisie(), 1L, Long::sum);
                totalRatings++;
            }
        }

        for (String classe : classes) {
            long cnt = totalParClasse.getOrDefault(classe, 0L);
            pjMap.put(classe, totalRatings > 0 ? (double) cnt / totalRatings : 0.0);
        }

        // P̄e = Σ_j p_j²
        double Pe = pjMap.values().stream()
                .mapToDouble(p -> p * p)
                .sum();

        // Calculer P̄ = (1/Nn(n-1)) * Σ_i Σ_j n_ij(n_ij - 1)
        long sumNijNij1 = 0;
        for (Map.Entry<Long, List<Annotation>> entry : couples) {
            Map<String, Long> countClasses = entry.getValue().stream()
                    .collect(Collectors.groupingBy(Annotation::getClasseChoisie, Collectors.counting()));
            for (long nij : countClasses.values()) {
                sumNijNij1 += nij * (nij - 1);
            }
        }

        double Pbar = (N * (double) n * (n - 1)) > 0
                ? (double) sumNijNij1 / (N * (double) n * (n - 1))
                : 0.0;

        if (Math.abs(1.0 - Pe) < 1e-10) return 1.0;

        double kappa = (Pbar - Pe) / (1.0 - Pe);
        return Math.round(kappa * 1000.0) / 1000.0;
    }

    // =========================================================================
    //  Cohen's Kappa entre paires d'annotateurs
    //  On calcule la moyenne des kappas pour chaque annotateur
    // =========================================================================
    private void calculerKappaPaires(
            List<AnnotateurStats> statsAnnotateurs,
            Dataset dataset,
            List<Annotation> toutesLesAnnotations) {

        List<String> classes = dataset.getClassesPossibles().stream()
                .map(ClassePossible::getLibelleClasse)
                .collect(Collectors.toList());

        int n = statsAnnotateurs.size();
        if (n < 2) {
            for (AnnotateurStats as : statsAnnotateurs) as.kappaCohen = Double.NaN;
            return;
        }

        // Map annotateurId -> annotations indexées par coupleTexteId
        Map<Long, Map<Long, String>> annotationsParAnnotateur = new HashMap<>();
        for (Annotation a : toutesLesAnnotations) {
            Long aid = a.getTache().getAnnotateur().getId();
            Long cid = a.getTache().getCoupleTexte().getId();
            annotationsParAnnotateur
                    .computeIfAbsent(aid, k -> new HashMap<>())
                    .put(cid, a.getClasseChoisie());
        }

        // Kappa moyen pour chaque annotateur
        for (AnnotateurStats as : statsAnnotateurs) {
            double sommeKappa = 0.0;
            int pairesValides = 0;

            Map<Long, String> annot1 = annotationsParAnnotateur.getOrDefault(as.id, Collections.emptyMap());

            for (AnnotateurStats autre : statsAnnotateurs) {
                if (autre.id.equals(as.id)) continue;
                Map<Long, String> annot2 = annotationsParAnnotateur.getOrDefault(autre.id, Collections.emptyMap());

                double kappa = cohenKappaPaire(annot1, annot2, classes);
                if (!Double.isNaN(kappa)) {
                    sommeKappa += kappa;
                    pairesValides++;
                }
            }

            as.kappaCohen = pairesValides > 0
                    ? Math.round(sommeKappa / pairesValides * 1000.0) / 1000.0
                    : Double.NaN;
        }
    }

    private double cohenKappaPaire(
            Map<Long, String> annot1,
            Map<Long, String> annot2,
            List<String> classes) {

        // Textes annotés par les deux
        Set<Long> couplesCommunsIds = new HashSet<>(annot1.keySet());
        couplesCommunsIds.retainAll(annot2.keySet());

        if (couplesCommunsIds.size() < 2) return Double.NaN;

        int N = couplesCommunsIds.size();
        Map<String, Integer> classIndex = new HashMap<>();
        for (int i = 0; i < classes.size(); i++) classIndex.put(classes.get(i), i);

        int K = classes.size();
        int[][] confMatrix = new int[K][K];

        for (Long cid : couplesCommunsIds) {
            String c1 = annot1.get(cid);
            String c2 = annot2.get(cid);
            Integer i1 = classIndex.get(c1);
            Integer i2 = classIndex.get(c2);
            if (i1 != null && i2 != null) {
                confMatrix[i1][i2]++;
            }
        }

        // Po = accord observé
        double Po = 0.0;
        for (int i = 0; i < K; i++) Po += confMatrix[i][i];
        Po /= N;

        // Pe = accord attendu par hasard
        double Pe = 0.0;
        for (int i = 0; i < K; i++) {
            int rowSum = 0, colSum = 0;
            for (int j = 0; j < K; j++) {
                rowSum += confMatrix[i][j];
                colSum += confMatrix[j][i];
            }
            Pe += (double) rowSum * colSum;
        }
        Pe /= ((double) N * N);

        if (Math.abs(1.0 - Pe) < 1e-10) return 1.0;
        return (Po - Pe) / (1.0 - Pe);
    }

    // =========================================================================
    //  Entropie de Shannon normalisée (0 = uniforme sur 1 classe, 1 = uniforme max)
    // =========================================================================
    private double calculerEntropie(Map<String, Integer> distribution, int total) {
        if (total == 0 || distribution.isEmpty()) return 0.0;
        int K = distribution.size();
        if (K <= 1) return 0.0;

        double entropy = 0.0;
        for (int count : distribution.values()) {
            if (count > 0) {
                double p = (double) count / total;
                entropy -= p * (Math.log(p) / Math.log(2));
            }
        }
        double maxEntropy = Math.log(K) / Math.log(2);
        return maxEntropy > 0 ? entropy / maxEntropy : 0.0;
    }

    // =========================================================================
    //  Détection des spammeurs
    //  Critères :
    //    1. Entropie très haute (> 0.95) : distribution presque uniforme → aléatoire
    //    2. Kappa Cohen très bas (< 0.2) : peu d'accord avec les autres
    //    3. Taux d'accord avec majorité très bas (< 40%) : souvent en désaccord
    //    4. Une seule classe utilisée (monotonie absolue)
    // =========================================================================
    private void detecterSpammeurs(
            List<AnnotateurStats> stats,
            Map<String, Long> distributionGlobale) {

        for (AnnotateurStats as : stats) {
            if (as.totalAnnotees < 3) continue; // pas assez de données

            List<String> raisons = new ArrayList<>();

            // Critère 1 : entropie quasi-maximale (annotateur aléatoire)
            if (as.entropyScore > 0.95 && as.totalAnnotees >= 5) {
                raisons.add("Distribution quasi-uniforme (entropie=" +
                        String.format("%.2f", as.entropyScore) + ")");
            }

            // Critère 2 : kappa très faible
            if (!Double.isNaN(as.kappaCohen) && as.kappaCohen < 0.10) {
                raisons.add("Kappa Cohen très bas (" +
                        String.format("%.3f", as.kappaCohen) + ")");
            }

            // Critère 3 : taux d'accord avec majorité très bas
            if (as.tauxAccord < 35.0 && as.totalAnnotees >= 5) {
                raisons.add("Accord avec majorité trop faible (" +
                        String.format("%.1f", as.tauxAccord) + "%)");
            }

            // Critère 4 : une seule classe (monotonie)
            if (as.distributionClasses.size() == 1 && as.totalAnnotees >= 5) {
                String seule = as.distributionClasses.keySet().iterator().next();
                raisons.add("Classe unique utilisée : \"" + seule + "\"");
            }

            // Spam si ≥ 2 critères (pour éviter les faux positifs)
            if (raisons.size() >= 2) {
                as.estSpammeur = true;
                as.raisonSpam = String.join(" | ", raisons);
            }
        }
    }

    // =========================================================================
    //  Stats globales de TOUS les datasets (pour dashboard admin)
    // =========================================================================
    public List<DatasetStats> calculerStatsGlobales() {
        return datasetRepository.findAll().stream()
                .map(d -> calculerStatsDataset(d.getId()))
                .collect(Collectors.toList());
    }

    // =========================================================================
    //  Stats d'un annotateur TOUS datasets confondus
    // =========================================================================
    public Map<String, Object> calculerStatsAnnotateurGlobal(Long annotateurId) {
        Annotateur annotateur = annotateurRepository.findById(annotateurId)
                .orElseThrow(() -> new RuntimeException("Annotateur introuvable"));

        List<Tache> sesTaches = tacheRepository
                .findByAnnotateurOrderByCoupleTexteDatasetNomDataset(annotateur);

        Set<Long> sesTacheIds = sesTaches.stream().map(Tache::getId).collect(Collectors.toSet());

        List<Annotation> sesAnnotations = annotationRepository.findAll().stream()
                .filter(a -> sesTacheIds.contains(a.getTache().getId()))
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("annotateur", annotateur);
        result.put("totalTaches", sesTaches.size());
        result.put("totalAnnotees", sesAnnotations.size());
        result.put("tauxCompletion", sesTaches.isEmpty() ? 0.0
                : sesAnnotations.size() * 100.0 / sesTaches.size());

        // Distribution classes
        Map<String, Long> distrib = sesAnnotations.stream()
                .collect(Collectors.groupingBy(Annotation::getClasseChoisie, Collectors.counting()));
        result.put("distributionClasses", distrib);

        // Stats par dataset
        Set<Dataset> datasetsDistincts = sesTaches.stream()
                .map(t -> t.getCoupleTexte().getDataset())
                .collect(Collectors.toCollection(() ->
                        new TreeSet<>(Comparator.comparing(Dataset::getId))));

        List<Map<String, Object>> statsParDataset = new ArrayList<>();
        for (Dataset ds : datasetsDistincts) {
            List<Annotation> annots = annotationRepository.findByDatasetId(ds.getId());
            List<Tache> tachesDs = tacheRepository.findByAnnotateurAndDatasetId(annotateur, ds.getId());
            long done = tachesDs.stream()
                    .filter(t -> annots.stream().anyMatch(a -> a.getTache().getId().equals(t.getId())))
                    .count();

            Map<String, Object> dsStat = new LinkedHashMap<>();
            dsStat.put("dataset", ds);
            dsStat.put("totalTaches", tachesDs.size());
            dsStat.put("annotees", done);
            dsStat.put("taux", tachesDs.isEmpty() ? 0.0 : done * 100.0 / tachesDs.size());
            statsParDataset.add(dsStat);
        }
        result.put("statsParDataset", statsParDataset);

        return result;
    }

    // ─── Interprétation du Kappa ──────────────────────────────────────────────
    public static String interpreterKappa(double kappa) {
        if (Double.isNaN(kappa)) return "N/A";
        if (kappa < 0)    return "Désaccord";
        if (kappa < 0.20) return "Très faible";
        if (kappa < 0.40) return "Faible";
        if (kappa < 0.60) return "Modéré";
        if (kappa < 0.80) return "Bon";
        return "Excellent";
    }
}