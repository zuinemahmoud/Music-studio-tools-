# CAHIER DES CHARGES — MELODY LAB STUDIO (V1 + AI AUTONOMOUS SYSTEM)

## Exigences Couvertes
1. **AI Music Director** centralisant Copilot, Autopilot (17 étapes avec Pause/Resume/Stop et snapshots non destructifs) et Random Creative (0–100 %, seed reproductible, verrous).
2. **Schema Validation Engine** strict bloquant les injections de code et validant BPM, tonalité, gamme, accords, drums, pistes, arrangement, mix, mastering et allowlist de commandes.
3. **Moteur Audio DSP Réel** (`AudioTrack` PCM 16-bit : Sine, Triangle, Saw, Square, Kick/Snare/Hi-Hat/Perc, oscilloscope temps réel, clavier virtuel, séquenceur 16 steps).
4. **Local Small LLM Manager** avec catalogue vérifié (<= 900 Mo cible / 1 Go plafond absolu), téléchargement HTTP réel avec reprise `Range`, vérification SHA-256 et télémétrie RAM.
5. **Offline-First** : fonctionne intégralement sans réseau grâce au moteur algorithmique déterministe.
6. **IA Cloud Optionnelle** : Gemini via Firebase AI Logic + App Check avec bascule transparente en cas d'indisponibilité.
7. **Export Réel** : MIDI Format 1 (`.mid`), WAV PCM 16-bit (`.wav`), Script Musical IA (`.txt`/partage).
8. **Thèmes Clair / Sombre / Système** + 4 palettes d'accentuation persistées via DataStore.
9. **Bibliothèque de Samples SAF** sans permission de stockage large.
10. **Limites Documentées** : l'inférence tensorielle native C++ `llama.cpp` n'est pas encore embarquée dans cet APK (planification hybride déterministe active en attendant le binaire NDK).
