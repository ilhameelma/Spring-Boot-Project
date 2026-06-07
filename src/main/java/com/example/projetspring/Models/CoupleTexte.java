package com.example.projetspring.Models;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;
import com.example.projetspring.Models.Tache;
@Entity
@Data
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"dataset"})
public class CoupleTexte {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String texte1;
    private String texte2; // null si tâche à texte simple

    @ManyToOne
    @JoinColumn(name = "dataset_id")
    private Dataset dataset;

    @OneToMany(mappedBy = "coupleTexte", cascade = CascadeType.ALL)
    private List<Tache> taches = new ArrayList<>();
}
