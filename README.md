# Tabellone Basket – app Android

Il tablet mostra la console con tutti i comandi. Quando il tablet trasmette lo schermo alla TV
(Miracast: "Smart View", "Trasmetti schermo", "Schermo wireless") oppure è collegato via HDMI,
la TV mostra **solo il tabellone**.

Funziona senza Internet: la pagina è dentro l'app. Il pulsante "Collega TV" (modalità rete,
per TV con browser) resta disponibile e richiede Internet.

## Ottenere l'APK con GitHub (senza installare nulla)
1. Crea un repository su GitHub (es. `tabellone-android`) e carica **tutto il contenuto** di questa
   cartella, compresa la cartella nascosta `.github`.
   Sul Mac la cartella `.github` è nascosta: nel Finder premi **Cmd+Maiusc+.** per vederla.
   In alternativa, su GitHub usa *Add file → Create new file*, scrivi come nome
   `.github/workflows/build-apk.yml` e incolla il contenuto di quel file.
2. Vai nella scheda **Actions**: la compilazione "Compila APK" parte da sola (circa 3-5 minuti).
3. A compilazione finita (spunta verde) apri l'esecuzione e scarica **TabelloneBasket-apk** in fondo
   alla pagina: è uno zip che contiene `app-debug.apk`.

## Ottenere l'APK con Android Studio
Apri questa cartella con Android Studio → Build → Build APK(s).

## Installazione sul tablet
1. Copia `app-debug.apk` sul tablet (USB, Google Drive, e-mail…) e aprilo.
2. Consenti l'installazione da "origini sconosciute" quando richiesto
   (su Amazon Fire: Impostazioni → Sicurezza e privacy → App da origini sconosciute).

## Uso
1. Avvia il mirroring dal tablet verso la TV (sulla TV Fire: tieni premuto Home → Mirroring).
2. Apri l'app **Tabellone Basket**: sotto i comandi compare "📺 Schermo TV collegato".
   Se la apri prima del mirroring, si aggancia da sola quando la TV si collega.

## Aggiornare la pagina
La pagina è `app/src/main/assets/index.html` (la stessa della versione web): sostituiscila e
ricompila.
