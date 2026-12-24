# Cahier des Charges — Melody Lab Studio (État V2.3.0)

| Exigence | Statut | Notes |
| --- | --- | --- |
| Build Gradle, signature Debug APK & tests Robolectric | **Terminé et testé** | `versionName = "2.3.0"` (`versionCode = 5`). **51/51** tests réussis (0 échec, 0 ignoré) via `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`. APK signé V2 (`27M`, ABIs `arm64-v8a, armeabi-v7a, x86, x86_64`, SHA-256 `ddbd195ffc1f026bf390a8cc5e499d844fc0f9cccf21fffb2a257da8e78473e8`). |
| Théorie musicale, cohérence harmonique & variantes | **Terminé et testé** | Gammes et accords enrichis, inversions, `HarmonicCoherenceReport` + bouton `Fix Key`, générateur multi-variantes préservant les pistes/lignes verrouillées. |
| Synthétiseur DSP stéréo (16 presets, SVF, ADSR, LFO, Sidechain) | **Terminé et testé** | `SynthPresetLibrary` (16 presets), `PULSE`/`NOISE` SplitMix64, filtre Chamberlin SVF (`LP`/`HP`/`BP`) + résonance, ADSR multi-segments, unison/detune, LFO, sidechain continu 5ms/120ms (`GR` linéaire + dB), réverb/chorus bornés, `dspLock` + `sessionEpoch`. |
| Exports pro WAV 16/24 bits, Arrangement & Stems + MIDI | **Terminé et testé** | Export WAV stéréo réel **16/24 bits PCM**, export d'arrangement complet (jusqu'à 64 mesures), export de stems par piste avec SHA-256, export `.mid` 13 voix et export `.mid` Audio-to-MIDI. |
| Encodeurs MP3 / FLAC | **Non intégré** | Aucun encodeur natif MP3/FLAC Android embarqué dans l'APK. |
| Séquenceur 16/32/64 pas + 12 grooves + banques A/B/C/D | **Terminé et testé** | **12** presets groove, `patternChain` + répétitions, mode Arrangement, Copier/Coller slot, recherche presets, Euclidean, Humanize, Fill. |
| Piano Roll 64 pas | **Terminé et testé** | Full 64 pas, zoom X/Y, boucle `loopStartStep..loopEndStep`, vélocité, scale snap. |
| Audio-to-MIDI (Monophonique) + Export `.mid` | **Terminé et testé** | `OpenDocument` SAF → `MediaExtractor`/`MediaCodec` → BPM, tonalité Krumhansl-Schmuckler, sensibilité/confiance, export `.mid` direct. |
| Transcription polyphonique ML (Basic Pitch) | **Non intégré** | Modèle ONNX/TFLite dédié non embarqué. |
| Sample Library persistante (Room v3 + SAF) + provenance | **Terminé et testé** | Table `samples` (`MIGRATION_2_3`), permissions URI persistantes, waveform, trim non destructif, préécoute audio, BPM/clé, tags, favoris, recherche, champs auteur/source/licence/cache. |
| Catalogue Freesound API v2 (en ligne + cache) | **Implémenté mais à tester** | Client Moshi officiel (`FreesoundCatalogClient`), filtres `CC0`/`ATTRIBUTION`/`ALL`, drapeaux commercial/attribution (incl. `by-nc`), cache local privé 8 Mo. Tests unitaires OK ; appels réseau réels à tester avec un token utilisateur. |
| API personnalisées, Gemini Direct REST & routage 7 modes | **Terminé et testé** | 7 modes (`OFFLINE`, `LOCAL_FIRST`, `CLOUD_FIRST`, `BEST_AVAILABLE`, `ONLINE`, `HYBRID`, `MANUAL`), découverte de modèles (`/v1/models`, `/models`, `/api/tags`), `maxTokens` borné, `GeminiDirectClient` Moshi sans Firebase, Keystore AES-256-GCM, TLS par défaut, cap 256 Ko. |
| Catalogue LLM local & SHA-256 strict | **Partiellement implémenté** | Aucun hash fictif ; vérification stricte et re-vérification au démarrage ; empreintes officielles Hugging Face à épingler. |
| Runtime natif `llama.cpp` ARM64 | **Bloqué avec justification** | `cmake`/`ninja`/`clang++` et NDK absents du conteneur ; activation strictement bloquée tant que le binaire ARM64 `.so` n'est pas embarqué. |
| Studio créatif (Paroles, Scripts, Cover SVG/PNG) | **Terminé et testé** | Paroles FR/EN/AR (+ IA optionnelle), scripts multi-formats (+ IA optionnelle), 5 styles SVG distincts, photo `PickVisualMedia` (aperçu + export PNG `3000×3000`), galerie sauvegardée & favoris. |
| Génération d'images IA (pochette raster) | **Non intégré** | Cover Designer = compositeur vectoriel SVG uniquement. |
| Push Git / GitHub Actions depuis ce conteneur | **Bloqué avec justification** | Aucun dépôt `.git` ni accès GitHub dans l'environnement de build ; utiliser le panneau GitHub d'AI Studio. |
