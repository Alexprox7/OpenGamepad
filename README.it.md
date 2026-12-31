<p align="center">
  <img src="docs/images/it/promo-hero.jpg" width="100%" alt="Un telefono appoggiato su un piano giallo, con il controller di OpenGamepad sullo schermo. Il telefono è già un controller.">
</p>

<h1 align="center">OpenGamepad</h1>

<p align="center">
  Il telefono Android diventa un controller per Windows, Linux, macOS, telefoni, tablet e TV Android,
  Fire TV e Nintendo Switch. Anche un Nintendo 3DS, per il PC.<br>
  Bluetooth, Wi‑Fi o USB. Gratis, a codice aperto, senza pubblicità e senza account.
</p>

<p align="center">
  <a href="https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.apk"><img src="docs/images/get-android.svg" height="54" alt="Scarica l'app Android"></a>
  <a href="https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-windows.exe"><img src="docs/images/get-windows.svg" height="54" alt="Scarica il companion per Windows"></a>
  <a href="https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-linux-x64.tar.gz"><img src="docs/images/get-linux.svg" height="54" alt="Scarica il companion per Linux"></a>
</p>

<p align="center">
  <a href="https://alexprox7.github.io/opengamepad/test"><img src="docs/images/it/test-controller.svg" width="576" alt="Prova il controller nel browser, con tre piccoli giochi"></a>
</p>

<p align="center">
  <a href="#download"><b>Download</b></a> ·
  <a href="#aiutami-a-provarla-su-google-play"><b>Provala su Google Play</b></a> ·
  <a href="#sostieni-il-progetto">Sostieni</a> ·
  <a href="README.md">English</a> ·
  <a href="docs/PROTOCOL.md">Protocollo</a> ·
  <a href="CONTRIBUTING.md">Contribuire</a>
</p>

<p align="center">
  <img src="docs/images/it/promo-where.jpg" width="32%" alt="Scegli dove giochi, poi premi Gioca">
  <img src="docs/images/it/promo-layouts.jpg" width="32%" alt="Il controller in orizzontale e in verticale; ogni pulsante si sposta, si ridimensiona o si nasconde">
  <img src="docs/images/it/promo-knobs.jpg" width="32%" alt="Il tema Tascabile, con manopole, tasti e un display">
</p>
<p align="center">
  <img src="docs/images/it/promo-wheel.jpg" width="32%" alt="Editor di una ruota radiale con sei spicchi">
  <img src="docs/images/it/promo-dark.jpg" width="32%" alt="Un tema scuro per giocare di notte">
  <img src="docs/images/it/promo-macros.jpg" width="32%" alt="Elenco di macro e ruote">
</p>

## Aiutami a provarla su Google Play

OpenGamepad sta per arrivare su Google Play. Prima della pubblicazione Google chiede che almeno 12 persone tengano
la versione di prova per 14 giorni di fila. Se hai un telefono Android puoi essere una di loro:

1. Apri il [gruppo dei tester](https://groups.google.com/g/opengamepad-testers/about), accedi con l'account Google che usi nel
   Play Store di quel telefono e tocca *Iscriviti al gruppo*. Serve solo per entrare nella prova: i membri non si vedono e non si scrivono tra
   loro, e il tuo indirizzo lo vedo solo io.
2. Apri la [pagina della prova](https://play.google.com/apps/testing/org.opengamepad) con lo stesso account, tocca *Diventa un tester*
   e installa l'app. Se dice che l'app non è disponibile, controlla che la pagina sia aperta con l'account iscritto
   al gruppo; se lo è, a Google serve qualche ora: riprova più tardi.
3. Giocaci, resta nella prova per almeno 14 giorni e dimmi che cosa non funziona: qui nelle
   [issue](https://github.com/Alexprox7/OpenGamepad/issues), oppure a
   [alex.dimauro.work@gmail.com](mailto:alex.dimauro.work@gmail.com?subject=Prova%20di%20OpenGamepad).

Usi già la versione di GitHub? Le due non si installano una sopra l'altra. Prima salva macro e layout
(*Opzioni → Layout e macro → Salva in un file*), poi disinstalla, installa la versione di Play e apri il file lì.

## Con che cosa funziona

| Dispositivo | Wi‑Fi / USB | Bluetooth (niente da installare dall'altra parte) |
|---|---|---|
| Windows 10/11 | Companion → controller Xbox 360 (XInput), o controller PlayStation con giroscopio | gamepad generico + tastiera; con il companion aperto, controller Xbox 360 (sperimentale) |
| Linux | Companion → controller Xbox 360 (uinput) | gamepad generico + tastiera |
| macOS | – | gamepad generico + tastiera (giochi SDL/Steam) |
| Telefono, tablet, Android TV, Google TV | – | gamepad + tastiera, riconosciuti nativamente |
| Fire TV / Fire TV Stick | Wi‑Fi tramite debug ADB → gamepad virtuale, nulla da installare sulla TV | gamepad + tastiera |
| Nintendo Switch con Atmosphère (CFW) | Sysmodule → Pro Controller | – |

Un [Nintendo 3DS](#nintendo-3ds-come-controller-per-il-pc) con homebrew può prendere il posto del telefono, in Wi‑Fi, con i companion per PC.

Il Bluetooth dipende dal telefono: alcuni produttori disattivano questa funzione.

## Funzioni

**Novità della 1.11.0**

- **Un Nintendo 3DS come controller per il PC**: pulsanti, Pad scorrevole, C‑Stick, touch screen e giroscopio, con le macro.
- **Il touchpad del controller PlayStation**, per ora da un New 3DS. La [prova del controller](https://alexprox7.github.io/opengamepad/test) lo disegna.

**Novità della 1.10.0**

- **Controller PlayStation su Windows**, con il giroscopio del telefono per i giochi che lo leggono.
- **Mira muovendo il telefono**, in ogni gioco: i piccoli movimenti muovono la levetta destra.
- **Cavo USB senza installare altro** su Windows: il companion ha già tutto dentro.

**Novità della 1.9.0**

- **Tre lingue in più**: spagnolo, portoghese e francese, nell'app, nei companion e nelle pagine web.
- **L'app avvisa quando c'è una versione nuova** e dice che cosa porta, con un breve avviso al massimo una volta a settimana. Lo chiede
  al sito del progetto una volta al giorno e non manda nulla di te; si spegne in *Opzioni → Avvisami delle versioni nuove*.
- **Un collegamento si può interrompere** mentre è in corso, anche in Bluetooth.

**Novità della 1.7.0**

- **Grilletti graduali**, se li attivi: LT e RT sono pieni al tocco e si alleggeriscono scorrendo il dito in basso, con
  corsa corta, media o lunga e un colpetto a fine corsa.

**Novità della 1.6.0**

- **Una nuova ruota radiale**, a colore pieno e con lo stile del tema, con 106 simboli disegnati in due stili, *Piene* e
  *Pixel*, entrambi gratuiti.
- **Un nuovo companion per Windows**, con l'aspetto del tema *Manifesto*: il codice QR da inquadrare, i telefoni che stanno
  giocando e niente da installare tranne il driver, che ti aiuta a scaricare.
- **Il companion si trova più facilmente**: l'app mostra l'indirizzo quando ti colleghi a un PC e lo invia dove ti serve.
- **Nub suona una nota a ogni passo** della guida iniziale.

**Novità della 1.5.0**

- **Una home che parte da dove giochi.** Scegli PC, Switch, TV o un altro dispositivo, poi il collegamento, e
  premi *Gioca*. La prima volta ti aiuta una guida in tre passi.
- **Temi.** *Manifesto*, *Tascabile* e *Su misura* cambiano menu, pulsanti e icona dell'app; *Forme* e
  *Salotto ’85* sono altre due serie di pulsanti. *Classico* conserva l'aspetto delle versioni precedenti, compreso il
  nero OLED. App e controller possono avere temi diversi, alcuni hanno più colori, e i preferiti possono
  alternarsi a ogni avvio.
- **I pulsanti dove vuoi tu.** Ogni comando si sposta, si ridimensiona o si nasconde; parti da un layout pronto
  (*Completo*, *Picchiaduro*, *Due tasti*) e salvane quanti ne vuoi, in orizzontale e in verticale.
- **Macro, ruote e layout in un file.** *Opzioni → Layout e macro* li salva tutti e li riapre su un altro
  telefono, o quando passi dalla versione di GitHub a quella di Google Play e viceversa. Aprire un file aggiunge
  a ciò che hai e si può annullare. Un file rovinato viene rifiutato.
- **Simboli PlayStation** sui pulsanti, con ogni tema, se li preferisci ad A B X Y.

**Sul controller**

- **Macro e ruote radiali**, con editor visuale. Una combinazione come **L3 + R3** esegue una sequenza di
  pulsanti del controller, **tasti PC** (Ctrl, Alt, Win, F1–F24…), movimenti delle levette e attese, anche in
  turbo, oppure apre una ruota con icone e spicchi colorati da scegliere con la levetta.
- **Levette mobili** che compaiono dove appoggi il pollice, e A B X Y in un tasto solo.
- **Sterzo inclinando il telefono e sensori di movimento.**
- **Anche un controller fisico**: collegalo al telefono (es. GameSir G8 Galileo) e i suoi comandi si uniscono a
  quelli touch.
- **Vibrazione e numero del giocatore** ricevuti dal gioco.
- **Lo schermo può restare spento mentre giochi**: uno strato nero per gli OLED, oppure il pannello spento davvero,
  anche LCD, con [Shizuku](https://shizuku.rikka.app/). Volume su lo riaccende; se l'app smette di rispondere ci
  pensa un watchdog entro 2,5 s.
- **Trova da solo PC e console nella rete**; le Fire TV salvate si collegano con un tocco.
- **Otto lingue**: inglese, italiano, spagnolo, portoghese, francese, cinese (semplificato e tradizionale) e giapponese, nell'app e nei companion.

## Download

Questi link danno sempre l'ultima versione. Il companion ha anche una [pagina tutta sua](https://alexprox7.github.io/opengamepad/pc), comoda da aprire sul PC;
le versioni precedenti sono nelle [Releases](../../releases):

- [`OpenGamepad.apk`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.apk) – l'app Android (Android 9 o successivo).
- [`OpenGamepadCompanion-windows.exe`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-windows.exe) – il companion per Windows 10/11.
- [`OpenGamepadCompanion-linux-x64.tar.gz`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-linux-x64.tar.gz) / [`-linux-arm64.tar.gz`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-linux-arm64.tar.gz) – il companion per Linux.
- [`OpenGamepad-Switch.zip`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad-Switch.zip) – il sysmodule per Switch con Atmosphère.
- [`OpenGamepad.cia`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.cia) / [`OpenGamepad.3dsx`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.3dsx) – l'app per Nintendo 3DS, per FBI o per l'Homebrew Launcher.
- [`OpenGamepad.ipa`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.ipa) – app iOS/iPadOS (16+) non firmata da installare con SideStore o AltStore:
  Wi‑Fi verso companion e Switch, comandi touch e controller fisici ([ios/README.md](ios/README.md)).

## Per iniziare

### Windows (Wi‑Fi e USB)

1. Avvia `OpenGamepadCompanion-windows.exe`. Non è firmato, quindi Windows può mostrare un avviso: *Ulteriori informazioni →
   Esegui comunque*. Consenti l'accesso alle reti private quando lo chiede il firewall.
2. Se manca il driver [ViGEmBus](https://github.com/nefarius/ViGEmBus/releases/latest), il companion ti porta al download e
   prosegue da solo appena è installato. Non serve altro.
3. Nell'app scegli *PC*.
   **Wi‑Fi:** tocca *Gioca*, poi *Cerca in rete*, oppure *Codice QR* per inquadrare quello del companion
   (o scrivi `IP:47800`).
   **USB:** attiva il debug USB sul telefono (l'app mostra come), collegalo e tocca *Gioca*.
4. I giochi vedono un controller Xbox 360. Per quelli che leggono il giroscopio scegli *PlayStation* dove ti colleghi e
   *Controller → Movimento → Sensore*. I giochi più vecchi possono vedere solo quello Xbox.

Per mirare in qualsiasi gioco, con qualsiasi controller, scegli *Controller → Movimento → Mira*: i piccoli movimenti del telefono
muovono la levetta destra, tenendo premuto LT oppure sempre.

### Linux (Wi‑Fi e USB)

1. Estrai l'archivio per la tua CPU e consenti al tuo utente di creare dispositivi virtuali (una volta):
   ```sh
   sudo modprobe uinput
   sudo cp 70-opengamepad-uinput.rules /etc/udev/rules.d/
   sudo udevadm control --reload && sudo udevadm trigger
   sudo usermod -aG input $USER   # poi esci e rientra
   ```
2. Avvia `./opengamepad-companion`: stampa un codice QR nel terminale. Collegati come su Windows
   (codice QR, *Cerca in rete* o `IP:47800`; per l'USB serve `adb` nel `PATH`). Se hai un firewall apri TCP 47800
   e UDP 47800–47801.

I giochi vedono un controller Xbox 360 cablato (stessa identità del driver `xpad` del kernel), con vibrazione.

### Nintendo 3DS, come controller per il PC

<p align="center"><img src="docs/images/3ds.png" width="100%" alt="L'app sui due schermi della console: collegata come controller PlayStation, la prova dei tasti con Nub, una macro in registrazione"></p>

Serve una console che esegue homebrew. L'ho provata su un New 3DS XL; è pensata anche
per i modelli precedenti, dove i pulsanti che mancano sono sullo schermo inferiore: se ne hai uno, dimmi come va nelle
[issue](https://github.com/Alexprox7/OpenGamepad/issues).

<img src="docs/images/3ds-fbi.png" width="180" align="right" alt="Codice QR con l'indirizzo di OpenGamepad.cia">

1. In FBI scegli *Remote Install → Scan QR Code* e inquadra questo codice: installa l'ultima versione. Oppure copia
   [`OpenGamepad.cia`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.cia) sulla scheda SD e installalo da lì;
   [`OpenGamepad.3dsx`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.3dsx) va in `/3ds/OpenGamepad/`, per l'Homebrew Launcher.
2. Apri il companion sul PC, versione 1.11.0 o successiva, sulla stessa rete. La console vede solo il Wi‑Fi a 2,4 GHz.
3. Apri l'app e tocca il PC, oppure *QR* per inquadrare il codice mostrato dal companion. Dalla seconda volta si collega da sola.

Comandi, macro e opzioni sono in [3ds/README.md](3ds/README.md) (in inglese).
<br clear="right">

### Nintendo Switch (Atmosphère)

1. Copia la cartella `atmosphere` di `OpenGamepad-Switch.zip` nella radice della scheda SD,
   poi avvia *OpenGamepad* da ovl-sysmodules nel menu Tesla (non parte all'avvio finché non lo
   abiliti lì).
2. Collega la Switch alla stessa rete Wi‑Fi del telefono. Nell'app scegli *Switch* e *Wi‑Fi*,
   poi *Cerca in rete* (oppure scrivi `<IP della Switch>:47800`; l'IP è in *Impostazioni di sistema → Internet*).
3. Compare un Pro Controller nero e blu; si possono collegare fino a quattro telefoni. I pulsanti
   seguono la disposizione Nintendo, per posizione (quello in basso è B).

#### Movimento

Apri il menu in alto sul controller e tocca *Sensore*: il controller virtuale ha un sensore di movimento come un
Joy-Con, alimentato da accelerometro e giroscopio del telefono, quindi i giochi leggono scosse e rotazione in modo
nativo. *Sterzo* è un'altra cosa: trasforma l'inclinazione del telefono in levetta sinistra, per i giochi senza
controlli di movimento; ne funziona uno alla volta. *Centra* fissa la posizione neutra. Il resto è in
*Controller → Movimento*: sensibilità, zona morta e assi, *Kart* per lo sterzo oppure *Lancio*. *Vibrazione*
attiva o disattiva la vibrazione del telefono (companion e Bluetooth; la Switch non fornisce il rumble ai
controller virtuali).

#### Amiibo

Con [emuiibo](https://github.com/XorTroll/emuiibo) installato sulla Switch, l'app può appoggiare un
amiibo su un lettore NFC virtuale: usa la funzione *Amiibo* del controller (oppure assegna la sua ruota
a una combinazione nell'editor delle macro) e sceglilo.

- *Telefono*: i dump `.bin` importati nella sezione *Amiibo* dell'app (singoli file, oppure
  una cartella le cui sottocartelle diventano gruppi). Al primo uso il sysmodule crea per ognuno un
  amiibo virtuale in `emuiibo/amiibo/OpenGamepad/` (vengono inviati solo id e UID; i salvataggi restano
  sulla console).
- *Switch*: gli amiibo virtuali già presenti in `sdmc:/emuiibo/amiibo`, con le loro cartelle.
- *Rimuovi* toglie l'amiibo dal lettore.

La prima volta l'emulazione di emuiibo viene attivata per te; un gioco già aperto va riavviato una
volta (l'app lo segnala), perché emuiibo intercetta solo i giochi avviati con l'emulazione attiva.

> **Nessun file amiibo è incluso o distribuito.** OpenGamepad legge solo i dump che crei tu dalle
> statuette che possiedi (o gli amiibo virtuali già configurati in emuiibo). Non chiedere, condividere
> né pubblicare dump amiibo nelle issue o nelle discussioni del progetto.

Sospensione, memoria e log sono descritti in [switch-sysmodule/README.md](switch-sysmodule/README.md).
Funziona solo sulle console con firmware modificato: su una Switch originale serve la via Bluetooth,
che richiede un telefono capace di cambiare la classe Bluetooth (quasi nessuno ci riesce senza root).

### Fire TV / Fire TV Stick (Wi‑Fi, configurazione facile)

Fire OS può non mostrare il telefono tra i controller Bluetooth. Scegliendo *TV* e *Wi‑Fi*
l'app si collega invece con il debug ADB: niente root, niente cavo e nulla da installare sulla TV.

1. Sulla TV, una volta: *Impostazioni → La mia Fire TV → Informazioni*, seleziona 7 volte il nome del
   dispositivo per far comparire *Opzioni sviluppatore*, poi *Opzioni sviluppatore → Debug ADB* attivo.
2. Leggi l'IP della TV in *Informazioni → Rete*, tocca *Gioca* nell'app, scrivilo e tocca *Collega*.
3. La prima volta la TV chiede di consentire il debug USB: scegli *Consenti sempre da questo computer*.

Il telefono copia il proprio APK sulla TV e ci avvia via ADB un piccolo ricevitore, che crea un gamepad
HID virtuale (lo stesso descrittore della modalità Bluetooth) con `/dev/uhid` di Linux. GeForce NOW,
Xbox Cloud Gaming e i giochi Android vedono un controller normale. Funziona con qualsiasi Android TV che
abbia il debug ADB in rete. Dopo un aggiornamento la prima connessione copia l'APK (circa 15 s); le
successive pochi secondi. Il ricevitore si ferma quando il telefono si scollega o la TV si riavvia:
tocca di nuovo *Gioca*. Vale la pena provare prima l'abbinamento Bluetooth da *Impostazioni →
Controller e dispositivi Bluetooth → Controller di gioco*.

*Ricorda questa TV* conserva l'indirizzo con un nome (*Soggiorno*, *Cucina*…): toccalo per collegarti. Con una Fire TV a IP fisso basta un tocco.

### Bluetooth (nessun programma da installare)

1. Nell'app scegli il dispositivo e *Bluetooth*, tocca *Gioca* e rendi visibile il telefono.
2. Sul PC, Mac, telefono o TV aggiungi un dispositivo Bluetooth e scegli il telefono.
3. Le volte successive il telefono si ricollega da solo all'avvio dell'app.

Ogni sistema numera i pulsanti a modo suo: con un computer l'app usa l'ordine di Windows, macOS e dei browser.
Se il PC usa Linux attiva *Il PC usa Linux* nella schermata Bluetooth dell'app. Via Bluetooth Windows vede un
gamepad generico, non uno Xbox, e a molti giochi basta.

**Un gioco non lo riconosce? Bluetooth con il companion (sperimentale, Windows).** Lascia il telefono collegato in Bluetooth e
apri il [companion per Windows](https://alexprox7.github.io/opengamepad/pc): i giochi vedono un controller Xbox 360, con grilletti
graduali e vibrazione. Servono app e companion 1.8.0 o successivi; un telefono già abbinato va rimosso dal PC e abbinato di
nuovo. Il controller Bluetooth resta negli elenchi di Windows, fermo: se un gioco chiede quale usare, scegli quello Xbox.
L'interruttore nel companion disattiva la funzione. Un'altra strada è Steam Input, che non chiede altro oltre a Steam.

Per vedere che cosa riceve il PC apri la [prova del controller](https://alexprox7.github.io/opengamepad/test) nel browser:
funziona con qualsiasi controller e ha tre piccoli giochi per provare ogni pulsante.

Su Android e Google TV gamepad e tastiera funzionano subito. Su macOS il gamepad è visto dai giochi
SDL e Steam; il framework GameController di Apple (giochi dell'App Store) accetta solo controller
Xbox, PlayStation e Switch, e macOS non ha un driver Xbox virtuale da usare con un companion.

Tieni OpenGamepad aperta sul telefono mentre giochi sulla TV: i comandi touch sono il controller. Se cambi
app sul telefono il collegamento Bluetooth resta attivo (notifica), ma i comandi non sono a schermo.

Con la modalità Bluetooth attiva l'app mostra la notifica "Gamepad Bluetooth attivo": Android
annulla i gamepad Bluetooth delle app che vanno in secondo piano. Se il telefono era già abbinato
con un'altra app gamepad, rimuovilo dal PC e abbinalo di nuovo: il PC memorizza il descrittore HID
al momento dell'abbinamento.

### Spegnere il pannello sui telefoni LCD

Installa e avvia [Shizuku](https://shizuku.rikka.app/) (debug wireless o ADB), poi tocca *Concedi*
in *Opzioni → Risparmio schermo*.

### Emergenza: riaccendere lo schermo

Dal più comodo all'ultima risorsa:

1. **Premi Volume su.** A pannello spento il servizio privilegiato legge il tasto direttamente dal
   dispositivo di input del kernel: funziona anche se l'app è bloccata o Android non consegna il tasto.
2. **Tieni premuti Back + Start per 1,5 s** sul controller fisico.
3. **Esci dall'app** (gesto Home o app recenti), oppure premi **Power** due volte: standby e
   risveglio ripristinano lo schermo normalmente.
4. Se l'app va in crash o viene chiusa, il watchdog riaccende il pannello entro **2,5 s**.
5. Da un PC con ADB: `adb shell input keyevent KEYCODE_VOLUME_UP`, oppure
   `adb shell am force-stop org.opengamepad` (al resto pensa il watchdog).
6. Tenendo premuto Power per ~10 s il telefono si riavvia, e lo schermo torna sempre acceso.

## Sostieni il progetto

OpenGamepad è gratis e qui lo resta. Se ti è utile puoi lasciare un contributo:

[![Ko-fi](https://img.shields.io/badge/Ko--fi-alexprox7-FF5E5B?logo=kofi&logoColor=white)](https://ko-fi.com/alexprox7)
[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-alex__prox7-FFDD00?logo=buymeacoffee&logoColor=black)](https://buymeacoffee.com/alex_prox7)

È un grazie: non sblocca niente. Aiuta altrettanto partecipare alla [prova su Google Play](#aiutami-a-provarla-su-google-play)
o [segnalare un problema](../../issues).

## Compilare dai sorgenti

| Parte | Requisiti | Comando |
|---|---|---|
| App Android | JDK 17+, Android SDK (platform 36) | `cd android && ./gradlew assembleGithubRelease` |
| Test | idem | `cd android && ./gradlew testGithubDebugUnitTest` |
| Companion Windows | .NET 8 SDK | `cd pc-companion/Windows && dotnet publish -c Release -r win-x64 --self-contained false -p:PublishSingleFile=true -o ../publish/win-x64` |
| Companion Linux | .NET 8 SDK | `cd pc-companion/Linux && dotnet publish -c Release -r linux-x64 --self-contained -p:PublishSingleFile=true -o ../publish/linux-x64` |
| App iOS | macOS, Xcode 15+, XcodeGen | `cd ios && xcodegen generate` (vedi [ios/README.md](ios/README.md)) |
| App Nintendo 3DS | [devkitPro](https://devkitpro.org/wiki/Getting_Started) `3ds-dev` | `cd 3ds && make` (vedi [3ds/README.md](3ds/README.md)) |
| Sysmodule Switch | [devkitPro](https://devkitpro.org/wiki/Getting_Started) `switch-dev` | `cd switch-sysmodule && make dist` |

L'APK di release viene firmato con la chiave indicata in `android/keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`); senza, si usa la chiave di debug.
Dettagli in [CONTRIBUTING.md](CONTRIBUTING.md).

## Struttura

```
android/          App Android (Kotlin, Jetpack Compose)
pc-companion/     Companion per PC (C#, .NET 8)
  Core/           protocollo, sessioni, ricerca in rete, ADB (condivisi)
  Windows/        app WinForms, controller ViGEmBus, tastiera SendInput
  Linux/          app da terminale, controller e tastiera uinput
switch-sysmodule/ sysmodule Atmosphère (C, libnx): Pro Controller virtuale via Wi‑Fi
3ds/              app Nintendo 3DS (C, libctru), Wi‑Fi verso i companion per PC
ios/              app iPhone/iPad (SwiftUI), solo Wi‑Fi
docs/             Specifica del protocollo e immagini
tools/            Script di supporto
```

## Crediti

- [ViGEmBus / ViGEm.Client](https://github.com/nefarius/ViGEmBus) (MIT/BSD‑3) – controller Xbox e PlayStation virtuali.
- [Android platform-tools](https://developer.android.com/tools/releases/platform-tools) (Apache‑2.0) – `adb` per il cavo USB, dentro
  il companion per Windows con le sue note di licenza.
- [Shizuku](https://github.com/RikkaApps/Shizuku-API) (Apache‑2.0) – spegnimento pannello.
- La tecnica di spegnimento del pannello segue [scrcpy](https://github.com/Genymobile/scrcpy) (Apache‑2.0).
- [dadb](https://github.com/mobile-dev-inc/dadb) (Apache‑2.0) – client ADB della modalità Fire TV; il
  controller virtuale con `/dev/uhid` segue scrcpy.
- Caratteri: Archivo, DSEG, M PLUS Rounded 1c, Roboto Flex e Saira Semi Condensed (SIL OFL), con le licenze in
  [android/licenses/fonts](android/licenses/fonts).
- Icone delle ruote: [Phosphor Icons](https://phosphoricons.com) e [Pixelarticons](https://pixelarticons.com) (MIT), con le
  licenze in [android/licenses/icons](android/licenses/icons); alcune sono disegnate per OpenGamepad.
- [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded) (Apache‑2.0) – lettore QR.
- [QRCoder](https://github.com/codebude/QRCoder) (MIT) – codice QR del companion.
- [emuiibo](https://github.com/XorTroll/emuiibo) (usato tramite il suo servizio IPC, non incluso) –
  emulazione amiibo sulla Switch.
- [libctru, citro3d e citro2d](https://github.com/devkitPro) (zlib), [quirc](https://github.com/dlbeer/quirc) (ISC) e
  [Noto Sans CJK](https://github.com/notofonts/noto-cjk) (SIL OFL) – app Nintendo 3DS.
- [libnx](https://github.com/switchbrew/libnx) (ISC) – sysmodule Switch; il controller virtuale HDLS
  segue l'approccio di [sys-botbase](https://github.com/olliz0r/sys-botbase) e
  [MissionControl](https://github.com/ndeadly/MissionControl).

OpenGamepad è stato sviluppato da Alexprox7 con l'aiuto di strumenti di intelligenza artificiale, tra cui
Claude di Anthropic.

## Licenza

[AGPL-3.0-or-later](LICENSE) per il codice dalla versione 1.3.0; le versioni fino alla 1.2.1 restano
disponibili con licenza MIT. La licenza non riguarda il nome e il logo di OpenGamepad.
Nintendo Switch, Nintendo 3DS, Joy-Con e amiibo sono marchi di Nintendo; Xbox è un marchio di Microsoft; gli altri
nomi appartengono ai rispettivi proprietari. OpenGamepad non è affiliato né approvato da loro.
