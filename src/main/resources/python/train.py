import sys
import json
import csv
import argparse
import os
from datetime import datetime

# pip install scikit-learn
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, f1_score, confusion_matrix
from sklearn.model_selection import train_test_split
import pickle

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--data', required=True, help='Chemin vers le CSV des annotations')
    parser.add_argument('--model-dir', required=True, help='Dossier de sortie du modèle')
    parser.add_argument('--dataset-id', required=True, help='ID du dataset')
    args = parser.parse_args()

    print(f"[INFO] Début de l'entraînement — {datetime.now().strftime('%H:%M:%S')}", flush=True)
    print(f"[INFO] Chargement des données : {args.data}", flush=True)

    # Charger le CSV
    texts, labels = [], []
    with open(args.data, 'r', encoding='utf-8') as f:
        reader = csv.DictReader(f)
        for row in reader:
            text = (row.get('texte1', '') + ' ' + row.get('texte2', '')).strip()
            label = row.get('classe', '').strip()
            if text and label:
                texts.append(text)
                labels.append(label)

    print(f"[INFO] {len(texts)} exemples chargés, {len(set(labels))} classes : {sorted(set(labels))}", flush=True)

    if len(texts) < 10:
        print("[ERROR] Pas assez de données (minimum 10 annotations requises)", flush=True)
        sys.exit(1)

    # Split train/test
    X_train, X_test, y_train, y_test = train_test_split(texts, labels, test_size=0.2, random_state=42, stratify=labels if len(set(labels)) > 1 else None)
    print(f"[INFO] Split : {len(X_train)} train / {len(X_test)} test", flush=True)

    # Vectorisation TF-IDF
    print("[INFO] Vectorisation TF-IDF...", flush=True)
    vectorizer = TfidfVectorizer(max_features=5000, ngram_range=(1, 2))
    X_train_vec = vectorizer.fit_transform(X_train)
    X_test_vec = vectorizer.transform(X_test)

    # Entraînement
    print("[INFO] Entraînement Logistic Regression...", flush=True)
    model = LogisticRegression(max_iter=1000, random_state=42)
    model.fit(X_train_vec, y_train)

    # Évaluation
    y_pred = model.predict(X_test_vec)
    accuracy = accuracy_score(y_test, y_pred)
    f1 = f1_score(y_test, y_pred, average='weighted', zero_division=0)
    classes = sorted(set(labels))
    cm = confusion_matrix(y_test, y_pred, labels=classes).tolist()

    print(f"[METRIC] accuracy={accuracy:.4f}", flush=True)
    print(f"[METRIC] f1_score={f1:.4f}", flush=True)
    print(f"[METRIC] classes={json.dumps(classes)}", flush=True)
    print(f"[METRIC] confusion_matrix={json.dumps(cm)}", flush=True)

    # Sauvegarde du modèle
    os.makedirs(args.model_dir, exist_ok=True)
    model_path = os.path.join(args.model_dir, f"model_{args.dataset_id}.pkl")
    vec_path = os.path.join(args.model_dir, f"vectorizer_{args.dataset_id}.pkl")
    with open(model_path, 'wb') as f:
        pickle.dump(model, f)
    with open(vec_path, 'wb') as f:
        pickle.dump(vectorizer, f)

    print(f"[INFO] Modèle sauvegardé : {model_path}", flush=True)
    print(f"[SUCCESS] Entraînement terminé — {datetime.now().strftime('%H:%M:%S')}", flush=True)

if __name__ == '__main__':
    main()