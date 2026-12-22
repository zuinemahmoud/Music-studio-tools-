# Cahier des Charges — Melody Lab Studio V2

## Objectif Produit
Studio musical Android autonome et hybride (hors ligne par défaut, compatible IA cloud & APIs OpenAI-compatibles personnalisées).

## Exigences V2 Réalisées
1. **CI/CD & Reproductibilité**: Wrapper Gradle 9.3.1 complet (`gradlew`, `gradlew.bat`, JAR, properties) + workflow GitHub Actions séparant compilation APK et exécution des tests, avec SHA-256.
2. **Séquenceur Avancé**: 16/32/64 pas, banques Pattern A/B/C/D + chaîne, 13 voix drum, inspecteur par pas (vélocité, probabilité, ratchet ×1..×4, flam, accent, micro-timing, pan), générateur euclidien, 6 presets groove, fills, humanisation, reverse/shift/dup bar/clear/mute/solo/lock.
3. **Piano Roll Avancé**: Zoom horizontal, durée de note (`1/2/4`), snap gamme, playhead, lane de vélocité interactive, détection Audio-to-MIDI monophonique (autocorrélation hors ligne).
4. **Création (Lyrics / Scripts / Cover SVG)**:
   - Paroles multilingues (FR, EN, AR), rimes, régénération de section, édition directe, export TXT/Markdown, sauvegarde Room.
   - Scripts musicaux multi-formats (Simple, Détaillé, Structuré, JSON validé par schéma, Negative Prompt).
   - Concepteur de pochettes SVG vectorielles (5 styles, 5 palettes, aperçu temps réel, export `.svg` réel et `.png` `3000×3000 px`).
5. **IA Hybride & Sécurité**: Modes `OFFLINE` / `ONLINE` / `HYBRID`, CRUD multi-fournisseurs OpenAI-compatibles, test de connexion & failover automatique, chiffrement des clés API via Android Keystore (`AES-256-GCM`).
6. **Ergonomie**: Undo/Redo (25 niveaux), duplication de projet, favoris, 5 onglets adaptatifs (`NavigationBar` / `NavigationRail`).

## Limites Explicites (À venir en V3)
- Inférence locale GGUF native C++ (`llama.cpp`) non embarquée dans cet APK (poids téléchargés vérifiés SHA-256 uniquement).
- Transcription Audio-to-MIDI strictement monophonique (pas de polyphonie Basic Pitch).
