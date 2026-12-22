# Cahier des Charges — Melody Lab Studio (État V2.1)

| Exigence | Statut | Notes |
| --- | --- | --- |
| Build CI Debug APK reproductible | **Terminé** | Secret `DEBUG_KEYSTORE_BASE64` ou génération `keytool` éphémère documentée ; `GOOGLE_SERVICES_JSON_BASE64` optionnel. |
| Moteur audio stéréo réel | **Terminé** | `CHANNEL_OUT_STEREO`, loi equal-power pan, micro-timing réel en échantillons, gain maître + détection clipping. |
| Séquenceur 16/32/64 pas + banques A/B/C/D + Pattern Chain | **Terminé** | Exécution réelle de `patternChain` + répétitions + mode Arrangement + Copier/Coller slot + recherche presets. |
| Piano Roll 64 pas | **Terminé** | Correction du plafond 32 → 64 pas, zoom X/Y, boucle `loopStartStep..loopEndStep`, vélocité. |
| Audio-to-MIDI depuis fichier réel (Monophonique) | **Terminé** | `OpenDocument` SAF → `MediaExtractor`/`MediaCodec` → BPM, tonalité Krumhansl-Schmuckler, sensibilité/confiance. |
| Bouton de test synthétique Audio-to-MIDI | **Démonstration** | Nommé honnêtement `Self-Test Sine`. |
| Transcription polyphonique ML (Basic Pitch) | **Non intégré** | Nécessite un modèle ONNX/TFLite dédié non embarqué. |
| API personnalisée sécurisée & routage Hybride | **Terminé** | Connectée à `AiMusicDirector`, `LyricsGenerator`, `MusicScriptGenerator` ; TLS par défaut (HTTP LAN uniquement), cap 256 Ko, test JSON structuré. |
| Catalogue LLM local & SHA-256 strict | **Partiel** | Aucun hash fictif ; vérification stricte et re-vérification au démarrage ; empreintes officielles à épingler. |
| Runtime natif `llama.cpp` ARM64 | **Non intégré** | Activation strictement bloquée tant que le binaire natif NDK n'est pas compilé dans l'APK. |
| Studio créatif (Paroles, Scripts, Cover SVG) | **Terminé** | Paroles FR/EN/AR (+ IA optionnelle), scripts multi-formats (+ IA optionnelle), Cover SVG + photo `PickVisualMedia` + favori + export SVG/PNG 3000px. |
| Génération d'images IA (pochette raster) | **Non intégré** | Cover Designer = compositeur vectoriel SVG uniquement. |
