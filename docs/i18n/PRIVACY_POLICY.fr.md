# Politique de Confidentialité — CadenceCue

**Date d'entrée en vigueur :** 27 décembre 2026  
**Développeur :** Northfield Software LTD (Maani Singh)  
**Adresse :** 89 Queens Head Road, Birmingham, Royaume-Uni  
**E-mail de Support :** maanindersinghsidhu@gmail.com  
**Lien Web :** https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#cadence-cue

## 1. Architecture Hors Ligne et Zéro Compte Obligatoire
CadenceCue exécute sa jauge de cadence WPM en direct, son détecteur d'activité vocale acoustique à noyau syllabique, son calcul de ratio de pause et sa détection de tics **100 % localement sur votre appareil**. Vous n'êtes jamais obligé de créer un compte, de vous connecter ou de téléverser l'audio du microphone pour utiliser les fonctionnalités principales de répétition.

## 2. Audio du Microphone (`RECORD_AUDIO`)
L'audio du microphone capturé lors de la répétition micro en direct est traité dans des tampons mémoire en temps réel sur l'appareil pour calculer les enveloppes d'énergie acoustique, les noyaux syllabiques et la variance de cadence. Les enregistrements audio bruts ne sont **pas** téléversés sur les serveurs de Northfield Software LTD. Lorsque la reconnaissance vocale sur l'appareil est active, la transcription est gérée par le service `SpeechRecognizer` d'Android.

## 3. Fonctionnalités Pro Optionnelles (Critique IA et Synchro Cloud)
- **Firebase AI Logic (`gemini-2.5-flash`)** : Uniquement lorsque vous appuyez explicitement sur **Analyser la prestation avec l'IA** dans CadenceCue Pro, la transcription de votre répétition et la télémétrie de cadence anonymisée (WPM, nombre de pauses, horodatages) sont envoyées à Firebase AI Logic pour générer des commentaires de rythme.
- **Connexion Google et Synchronisation Cloud Optionnelles** : Uniquement si vous choisissez de vous connecter avec Google dans les paramètres du studio, vos scripts de cartes, résumés de répétition et listes de surveillance personnalisées sont synchronisés dans votre chemin utilisateur privé au sein de la base de données Cloud Firestore nommée `cadence-cue`.

## 4. Google Play Billing
Les abonnements et les déblocages à vie sont traités en toute sécurité par Google Play Billing. Northfield Software LTD ne collecte ni ne stocke les détails des cartes de paiement.

## 5. Suppression des Données et Contact
Vous pouvez supprimer les cartes de script et les prises de répétition locales directement dans l'application, ou demander la suppression complète des données de compte cloud à tout moment en envoyant un e-mail à `maanindersinghsidhu@gmail.com`.
