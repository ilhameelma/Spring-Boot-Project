package com.example.projetspring.Models;
import com.example.projetspring.Models.Tache;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Data
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"tache"})
public class Annotation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String classeChoisie;

    @ManyToOne
    @JoinColumn(name = "tache_id")
    private Tache tache;
}
