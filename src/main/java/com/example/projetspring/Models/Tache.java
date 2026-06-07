package com.example.projetspring.Models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"coupleTexte", "annotateur"})
public class Tache {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private LocalDate dateLimit;
    private int taille;

    @ManyToOne
    @JoinColumn(name = "couple_texte_id")
    private CoupleTexte coupleTexte;

    @ManyToOne
    @JoinColumn(name = "annotateur_id")
    private Annotateur annotateur;

    @OneToMany(mappedBy = "tache", cascade = CascadeType.ALL)
    private List<Annotation> annotations = new ArrayList<>();
}
