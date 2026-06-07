// Models/EntrainementNLP.java
package com.example.projetspring.Models;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Data
public class EntrainementNLP {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "dataset_id")
    private Dataset dataset;

    private LocalDateTime dateEntrainement;
    private String statut; // EN_COURS, TERMINE, ERREUR

    @Column(columnDefinition = "TEXT")
    private String logs;

    private Double accuracy;
    private Double f1Score;

    @Column(columnDefinition = "TEXT")
    private String confusionMatrixJson; // JSON

    @Column(columnDefinition = "TEXT")
    private String classesJson; // JSON

    private String modelPath;
}