# Cahier des Charges — Melody Lab Studio (État V2.2.2)

| Exigence | Statut | Notes |
| --- | --- | --- |
| Build CI Debug APK & tests Robolectric | **Terminé et testé** | Passage de JDK 17 → **JDK 21** dans `.github/workflows/android-apk.yml` (corrige `DefaultSdkProvider.java:170` sur API 36), nom d'artifact dynamique `v2.2.2`, contrôle signature/ABI, marquage `-UNVALIDATED` si les tests échouent. |
| Moteur audio stéréo réel & Sidechain Attack/Release | **Terminé et testé** | `CHANNEL_OUT_STEREO`, loi equal-power pan, filtre passe-bas, réverbération/chorus stéréo bornés, sidechain continu 5ms/120ms respectant Mute/Solo/Probabilité avec mesure réelle linéaire + dB, `dspLock` + `sessionEpoch`. |
| Séquenceur 16/32/64 pas + banques A/B/C/D + Pattern Chain | **Terminé et testé** | Exécution réelle de `patternChain` + répétitions + mode Arrangement + Copier/Coller slot + recherche presets. |
| Piano Roll 64 pas | **Terminé et testé** | Full 64 pas, zoom X/Y, boucle `loopStartStep..loopEndStep`, vélocité. |
| Audio-to-MIDI (Monophonique) + Export `.mid` | **Terminé et testé** | `OpenDocument` SAF → `MediaExtractor`/`MediaCodec` → BPM, tonalité Krumhansl-Schmuckler, sensibilité/confiance, export `.mid` direct. |
| Transcription polyphonique ML (Basic Pitch) | **Non intégré** | Nécessite un modèle ONNX/TFLite dédié non embarqué. |
| Sample Library persistante (Room v3 + SAF) | **Terminé et testé** | Table `samples` (`MIGRATION_2_3`), permissions URI persistantes, waveform, trim non destructif, préécoute audio réelle, BPM/clé, tags, favoris, recherche. |
| API personnalisée sécurisée & routage Hybride | **Terminé et testé** | Connectée à `AiMusicDirector`, `LyricsGenerator`, `MusicScriptGenerator` ; TLS par défaut (HTTP LAN uniquement), cap 256 Ko, test JSON structuré. |
| Catalogue LLM local & SHA-256 strict | **Fonctionnel mais partiel** | Aucun hash fictif ; vérification stricte et re-vérification au démarrage ; empreintes officielles à épingler. |
| Runtime natif `llama.cpp` ARM64 | **Non intégré** | Activation strictement bloquée tant que le binaire natif NDK ARM64 n'est pas compilé dans l'APK. |
| Studio créatif (Paroles, Scripts, Cover SVG/PNG) | **Terminé et testé** | Paroles FR/EN/AR (+ IA optionnelle), scripts multi-formats (+ IA optionnelle), 5 styles SVG distincts, photo `PickVisualMedia` (aperçu + export PNG `3000×3000`), galerie sauvegardée & favoris. |
| Génération d'images IA (pochette raster) | **Non intégré** | Cover Designer = compositeur vectoriel SVG uniquement. |
