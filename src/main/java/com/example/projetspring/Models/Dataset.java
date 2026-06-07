package com.example.projetspring.Models;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"classesPossibles", "coupleTextes"})  // ← ajouter exclude
public class Dataset {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nomDataset;
    private String description;

    @OneToMany(mappedBy = "dataset", cascade = CascadeType.ALL)
    private List<ClassePossible> classesPossibles = new ArrayList<>();

    @OneToMany(mappedBy = "dataset", cascade = CascadeType.ALL)
    private List<CoupleTexte> couplesTextes = new ArrayList<>();
}