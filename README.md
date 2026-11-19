# 🏷️ ProjetSpring — Plateforme d'annotation de textes pour le NLP

Application web **Spring Boot** permettant de **créer des datasets de textes**, de les faire **annoter par plusieurs annotateurs**, de **mesurer la qualité des annotations** (accord inter-annotateurs, détection de spammeurs) puis d'**entraîner un modèle de classification NLP** directement depuis l'interface d'administration.

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.6-6DB33F)
![MySQL](https://img.shields.io/badge/MySQL%20%2F%20MariaDB-4479A1)
![Python](https://img.shields.io/badge/Python-3%20%2B%20scikit--learn-3776AB)

---

## 📑 Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Technologies](#-technologies)
- [Architecture](#-architecture)
- [Prérequis](#-prérequis)
- [Installation et lancement](#-installation-et-lancement)
- [Initialisation de la base (rôles et comptes)](#-initialisation-de-la-base-rôles-et-comptes)
- [Utilisation](#-utilisation)
- [Statistiques et qualité des annotations](#-statistiques-et-qualité-des-annotations)
- [Entraînement du modèle NLP](#-entraînement-du-modèle-nlp)
- [Format des fichiers d'import et d'export](#-format-des-fichiers-dimport-et-dexport)
- [Routes principales](#-routes-principales)
- [Pistes d'amélioration](#-pistes-damélioration)

---

## ✨ Fonctionnalités

### 👤 Administrateur
- Créer un **dataset** (nom, description, classes possibles) avec import d'un fichier **CSV** ou **JSON** de textes
- Gérer les **annotateurs** (création, suppression)
- **Assigner** un dataset à des annotateurs : chaque texte est attribué aléatoirement à **3 annotateurs distincts** (minimum 3 annotateurs sélectionnés), avec une date limite (30 jours par défaut)
- **Exporter** les annotations d'un dataset en **CSV** ou **JSON**
- Consulter les **statistiques** : progression, distribution des classes, Fleiss' Kappa, Cohen's Kappa, accord avec la majorité
- **Détecter automatiquement les annotateurs « spammeurs »**
- **Entraîner un modèle NLP** en un clic, avec logs en temps réel et historique des entraînements

### ✍️ Annotateur
- Tableau de bord avec ses tâches regroupées par dataset et sa progression
- Interface d'annotation texte par texte (navigation, pré-remplissage des annotations existantes, passage automatique au texte suivant)
- Chaque annotateur n'a accès qu'à **ses propres tâches**

---

## 🧰 Technologies

| Couche | Technologie |
|---|---|
| Langage / Framework | Java 17, Spring Boot 4.0.6 |
| Web / Vues | Spring MVC, Thymeleaf, `thymeleaf-extras-springsecurity6` |
| Sécurité | Spring Security (authentification par formulaire, mots de passe BCrypt, rôles) |
| Persistance | Spring Data JPA / Hibernate, MySQL (driver `mysql-connector-j`) |
| Validation | Spring Boot Starter Validation |
| Utilitaires | Lombok, Jackson |
| Machine Learning | Python 3, scikit-learn (TF-IDF + Régression logistique) |
| Build | Maven (Maven Wrapper inclus) |

---

## 🗂️ Architecture

```
.
├── pom.xml
├── mvnw / mvnw.cmd                  # Maven Wrapper
├── data/exports/                    # CSV générés pour l'entraînement NLP
├── models/                          # Modèles entraînés (.pkl) : model_<id>.pkl, vectorizer_<id>.pkl
└── src/main
    ├── java/com/example/projetspring
    │   ├── ProjetSpringApplication.java
    │   ├── Controllers/             # Admin, Annotateur, Auth, NLP, Statistiques
    │   ├── Services/                # Dataset, Tache, Annotateur, Statistiques, NLPTraining
    │   ├── Repositories/            # Interfaces Spring Data JPA
    │   ├── Models/                  # Entités JPA
    │   └── Security/                # SecurityConfig, UserDetailsService, redirection après login
    └── resources
        ├── application.properties
        ├── python/train.py          # Script d'entraînement scikit-learn
        └── templates/               # Vues Thymeleaf (admin/, annotateur/, login.html)
```

### Modèle de données

```
Utilisateur (héritage JOINED) ──┬── Administrateur
   └─ N..N Role                 └── Annotateur
Dataset ──┬── 1..N ClassePossible
          └── 1..N CoupleTexte ── 1..N Tache (CoupleTexte × Annotateur) ── 0..1 Annotation
Dataset ── 1..N EntrainementNLP (statut, logs, accuracy, F1, matrice de confusion, chemin du modèle)
```

- **CoupleTexte** : un `texte1` et un `texte2` optionnel (tâche sur un texte simple ou sur une paire de textes)
- **Tache** : l'affectation d'un texte à un annotateur, avec date limite
- **Annotation** : la classe choisie par l'annotateur pour une tâche

---

## ✅ Prérequis

- **JDK 17** ou supérieur
- **MySQL** (ou MariaDB) en écoute sur `127.0.0.1:3306`
- **Python 3** avec **scikit-learn** (uniquement pour la fonction d'entraînement NLP)
  ```bash
  pip install scikit-learn
  ```
- Maven n'est pas nécessaire : le **Maven Wrapper** (`mvnw`) est fourni

---

## 🚀 Installation et lancement

### 1. Cloner le dépôt

```bash
git clone https://github.com/ilhameelma/Spring-Boot-Project.git
cd Spring-Boot-Project
```

### 2. Configurer la base de données

Le fichier `src/main/resources/application.properties` contient la configuration par défaut :

```properties
spring.datasource.url=jdbc:mysql://127.0.0.1:3306/nlp_annotation_db?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
spring.datasource.username=root
spring.datasource.password=
spring.jpa.hibernate.ddl-auto=update
```

- La base `nlp_annotation_db` est **créée automatiquement** si elle n'existe pas
- Les tables sont créées/mises à jour automatiquement (`ddl-auto=update`)
- Adaptez `username` et `password` à votre installation MySQL

### 3. Lancer l'application

```bash
# Linux / macOS
./mvnw spring-boot:run

# Windows
mvnw.cmd spring-boot:run
```

L'application est accessible sur **http://localhost:8080** (redirection automatique vers la page de connexion).

> ⚠️ **Important** : lancez l'application **depuis la racine du projet**. L'entraînement NLP utilise des chemins relatifs (`src/main/resources/python`, `models/`, `data/exports/`).

---

## 🔑 Initialisation de la base (rôles et comptes)

L'application **ne crée pas** automatiquement les rôles ni le premier administrateur. Après un premier lancement (qui crée les tables), il faut les insérer manuellement.

### 1. Générer un hash BCrypt

Au démarrage, l'application affiche dans la console un hash BCrypt du mot de passe `admin123` (bloc `HASH GENERE`). Copiez-le, ou générez-en un avec l'outil de votre choix.

### 2. Insérer les rôles et le compte administrateur

```sql
USE nlp_annotation_db;

-- Rôles
INSERT INTO roles (nom_role) VALUES ('ADMIN_ROLE'), ('ANNOTATOR_ROLE');

-- Compte administrateur (remplacer <HASH_BCRYPT> par le hash copié)
INSERT INTO utilisateur (nom, prenom, login, password)
VALUES ('Admin', 'Admin', 'admin', '<HASH_BCRYPT>');
SET @uid = LAST_INSERT_ID();

INSERT INTO administrateur (id) VALUES (@uid);
INSERT INTO utilisateur_roles (utilisateur_id, role_id)
SELECT @uid, id FROM roles WHERE nom_role = 'ADMIN_ROLE';
```

Connectez-vous ensuite avec `admin` et le mot de passe correspondant au hash. Les **annotateurs** se créent depuis l'interface d'administration (rubrique *Annotateurs*), ce qui nécessite que le rôle `ANNOTATOR_ROLE` existe.

---

## 📖 Utilisation

1. **Se connecter** en tant qu'administrateur → redirection vers `/admin/dashboard`
2. **Créer des annotateurs** (au moins 3 pour pouvoir assigner un dataset)
3. **Créer un dataset** : nom, description, classes séparées par des virgules (ex. `positive, negative, neutre`) et fichier CSV/JSON de textes
4. **Assigner** le dataset à au moins 3 annotateurs : chaque texte génère 3 tâches
5. Les **annotateurs** se connectent (redirection vers `/annotateur/dashboard`) et annotent leurs textes
6. L'administrateur suit la **progression et la qualité** dans *Statistiques*, puis peut **exporter** les annotations ou **entraîner un modèle**

---

## 📊 Statistiques et qualité des annotations

Calculées par `StatistiquesService` pour chaque dataset :

| Indicateur | Description |
|---|---|
| Taux de complétion | Annotations réalisées / tâches assignées (global et par annotateur) |
| Distribution des classes | Répartition globale et par annotateur |
| **Fleiss' Kappa** | Accord entre l'ensemble des annotateurs (interprété : Désaccord, Très faible, Faible, Modéré, Bon, Excellent) |
| **Cohen's Kappa** | Kappa moyen de chaque annotateur avec les autres, calculé par paires |
| Accord avec la majorité | % d'annotations identiques au vote majoritaire |
| Entropie de Shannon | Mesure d'uniformité de la distribution des classes choisies |

### 🚨 Détection des spammeurs

Un annotateur (≥ 3 annotations) est signalé comme spammeur lorsqu'il remplit **au moins 2 critères** parmi :

1. Entropie quasi-maximale (> 0,95) → réponses aléatoires
2. Kappa de Cohen très bas (< 0,10)
3. Accord avec la majorité inférieur à 35 %
4. Utilisation d'une seule classe pour toutes ses annotations (≥ 5 annotations)

---

## 🤖 Entraînement du modèle NLP

Depuis la page NLP d'un dataset (`/admin/nlp/dataset/{id}`), l'administrateur lance un entraînement :

1. Les annotations du dataset sont exportées vers `data/exports/dataset_<id>_annotations.csv`
2. Le script `src/main/resources/python/train.py` est exécuté par Java (`python` sous Windows, `python3` ailleurs)
3. Les **logs sont diffusés en temps réel** dans le navigateur (Server-Sent Events)
4. Les résultats sont enregistrés en base (`EntrainementNLP`) : statut, logs, accuracy, F1-score, matrice de confusion, chemin du modèle

**Pipeline du script :**

- Concaténation de `texte1` et `texte2` comme entrée
- Séparation train/test **80 / 20** (stratifiée)
- Vectorisation **TF-IDF** (5000 features max, uni-grammes et bi-grammes)
- Classifieur **Régression logistique**
- Métriques : accuracy, F1 pondéré, matrice de confusion
- Sauvegarde dans `models/model_<id>.pkl` et `models/vectorizer_<id>.pkl`

> Au minimum **10 annotations** sont nécessaires pour lancer l'entraînement.

Chaque entraînement est consultable dans l'historique (`/admin/nlp/entrainement/{id}`).

---

## 📁 Format des fichiers d'import et d'export

### Import CSV

La première ligne (en-tête) est ignorée ; la deuxième colonne est optionnelle.

```csv
texte1,texte2
"J'aime le développement Java","Spring Boot est puissant"
"Le machine learning est intéressant","L'annotation des données est importante"
```

### Import JSON

```json
[
  { "texte1": "J'aime le développement Java", "texte2": "Spring Boot est puissant" },
  { "texte1": "Un texte seul" }
]
```

### Export des annotations (`/admin/datasets/{id}/export?format=csv|json`)

```csv
texte1,texte2,annotateur,classe
"J'aime le développement Java","Spring Boot est puissant",karim,"positive"
```

---

## 🛣️ Routes principales

| Route | Rôle requis | Description |
|---|---|---|
| `/login` | public | Page de connexion |
| `/admin/dashboard` | ADMIN | Tableau de bord administrateur |
| `/admin/datasets` | ADMIN | Liste, création, détail, suppression des datasets |
| `/admin/datasets/{id}/assign` | ADMIN | Assignation aux annotateurs |
| `/admin/datasets/{id}/export` | ADMIN | Export CSV / JSON |
| `/admin/annotateurs` | ADMIN | Gestion des annotateurs |
| `/admin/statistiques` | ADMIN | Statistiques globales, par dataset et par annotateur |
| `/admin/nlp/dataset/{id}` | ADMIN | Page d'entraînement NLP et historique |
| `/annotateur/dashboard` | ANNOTATOR | Tâches et progression |
| `/annotateur/tache/{id}` | ANNOTATOR | Interface d'annotation |

---

## 🔧 Pistes d'amélioration

- Créer automatiquement les rôles et un compte administrateur au démarrage (seeder), et supprimer le `CommandLineRunner` qui affiche un hash de mot de passe
- Externaliser les identifiants de base de données (variables d'environnement) plutôt que de les laisser dans `application.properties`
- Retirer les `System.out.println` de debug (login, mot de passe en base dans `CustomUserDetailsService`, entraînement)
- Remplacer l'URL de déconnexion en dur (`http://localhost:8080/...`) par une URL relative
- Ajouter une prédiction avec le modèle entraîné (les fichiers `.pkl` sont déjà produits)
- Utiliser une bibliothèque CSV robuste pour l'import (les textes contenant des virgules ou des retours à la ligne ne sont pas gérés)
- Ajouter des tests (seul le test de chargement de contexte existe actuellement)

---

## 👩‍💻 Auteur

Projet réalisé par [@ilhameelma](https://github.com/ilhameelma).
